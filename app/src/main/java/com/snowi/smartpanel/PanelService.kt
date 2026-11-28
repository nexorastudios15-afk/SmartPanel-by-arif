package com.snowi.smartpanel

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat

class PanelService : Service() {

    companion object {
        private var inst: PanelService? = null
        fun start(c: Context) {
            try { ContextCompat.startForegroundService(c, Intent(c, PanelService::class.java)) } catch (_: Exception) {}
        }
        fun stop(c: Context) { c.stopService(Intent(c, PanelService::class.java)) }
        fun refresh(c: Context) { inst?.rebuild() }
    }

    private lateinit var wm: WindowManager
    private lateinit var prefs: Prefs
    private var handle: FrameLayout? = null
    private var panel: PanelView? = null
    private var menu: View? = null

    private val sw get() = resources.displayMetrics.widthPixels
    private val sh get() = resources.displayMetrics.heightPixels
    private val flagsBase = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        inst = this
        prefs = Prefs(this)
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        startAsForeground()
        rebuild()
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (!prefs.enabled) { stopSelf(); return START_NOT_STICKY }
        return START_STICKY
    }

    private fun startAsForeground() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(NotificationChannel("sp", "Smart Panel", NotificationManager.IMPORTANCE_MIN))
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val nb = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "sp") else Notification.Builder(this)
        val n = nb
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("Smart Panel aktif")
            .setContentText("Geser garis di tepi layar untuk membuka panel")
            .setContentIntent(pi).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 34)
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, n)
    }

    // ---------------- handle (the edge line) ----------------
    fun rebuild() {
        closePanel(false); closeMenu()
        handle?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        handle = null
        if (!prefs.enabled || !OnboardActivity.overlayOk(this)) return

        val left = prefs.left
        val bw = dp(prefs.handleW); val bh = dp(prefs.handleH)
        val touchW = bw + dp(14)
        val box = FrameLayout(this)
        val bar = View(this).apply { gradient(bw / 2f / resources.displayMetrics.density, true); alpha = 0.9f }
        box.addView(bar, FrameLayout.LayoutParams(bw, bh, (if (left) Gravity.LEFT else Gravity.RIGHT) or Gravity.CENTER_VERTICAL))

        var downX = 0f; var opened = false
        box.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = e.rawX; opened = false; bar.animate().alpha(1f).scaleX(1.4f).setDuration(120).start() }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    if (!opened && (if (left) dx else -dx) > dp(14)) { opened = true; openPanel() }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> bar.animate().alpha(0.9f).scaleX(1f).setDuration(160).start()
            }
            true
        }
        val lp = WindowManager.LayoutParams(
            touchW, bh + dp(30), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flagsBase, PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or (if (left) Gravity.LEFT else Gravity.RIGHT)
            y = (prefs.handleY / 1000f * sh).toInt() - height / 2
        }
        try { wm.addView(box, lp); handle = box } catch (_: Exception) {}
    }

    // ---------------- panel ----------------
    fun panelWidthPx() = minOf(dp(prefs.panelW * 3), (sw * 0.92f).toInt()).coerceAtLeast(dp(60))
    fun panelHeightPx() = minOf(dp(prefs.panelH * 5), (sh * 0.92f).toInt()).coerceAtLeast(dp(120))

    fun openPanel() {
        if (panel != null) return
        val left = prefs.left
        val v = PanelView(this, this, prefs)
        val lp = WindowManager.LayoutParams(
            panelWidthPx(), panelHeightPx(), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flagsBase or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH, PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or (if (left) Gravity.LEFT else Gravity.RIGHT)
            x = dp(6)
            y = (prefs.panelY / 1000f * sh).toInt() - height / 2
            y = y.coerceIn(0, (sh - height).coerceAtLeast(0))
        }
        try { wm.addView(v, lp) } catch (_: Exception) { return }
        panel = v
        v.translationX = (if (left) -1 else 1) * panelWidthPx().toFloat()
        v.alpha = 0f
        v.animate().translationX(0f).alpha(1f).setDuration(260).start()
    }

    fun closePanel(animate: Boolean = true) {
        val v = panel ?: return
        panel = null
        closeMenu()
        val remove = { try { wm.removeView(v) } catch (_: Exception) {} }
        if (animate) v.animate().translationX((if (prefs.left) -1 else 1) * v.width.toFloat()).alpha(0f)
            .setDuration(200).withEndAction { remove() }.start()
        else remove()
    }

    fun movePanel(rawY: Float, commit: Boolean) {
        val v = panel ?: return
        val lp = v.layoutParams as WindowManager.LayoutParams
        lp.y = (rawY - lp.height / 2f).toInt().coerceIn(0, (sh - lp.height).coerceAtLeast(0))
        try { wm.updateViewLayout(v, lp) } catch (_: Exception) {}
        if (commit) prefs.panelY = ((lp.y + lp.height / 2f) / sh * 1000).toInt()
    }

    // ---------------- app actions ----------------
    fun launch(pkg: String, modeOverride: String? = null) {
        val intent = packageManager.getLaunchIntentForPackage(pkg) ?: return
        val mode = modeOverride ?: prefs.mode(pkg)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val opt = ActivityOptions.makeBasic()
        try {
            when (mode) {
                "free", "portrait" -> {
                    val w = sw; val h = sh
                    val r = if (mode == "free") Rect((w * .1f).toInt(), (h * .2f).toInt(), (w * .9f).toInt(), (h * .7f).toInt())
                    else Rect((w * .2f).toInt(), (h * .12f).toInt(), (w * .8f).toInt(), (h * .78f).toInt())
                    intent.addFlags(Intent.FLAG_ACTIVITY_MULTIPLE_TASK or Intent.FLAG_ACTIVITY_NEW_DOCUMENT)
                    opt.setLaunchBounds(r)
                    ActivityOptions::class.java.getMethod("setLaunchWindowingMode", Int::class.javaPrimitiveType)
                        .invoke(opt, 5)
                }
                else -> ActivityOptions::class.java.getMethod("setLaunchWindowingMode", Int::class.javaPrimitiveType)
                    .invoke(opt, 1)
            }
        } catch (_: Throwable) {}
        try { startActivity(intent, opt.toBundle()) } catch (_: Exception) {
            try { startActivity(intent) } catch (_: Exception) { toast("Gagal membuka aplikasi") }
        }
        closePanel()
    }

    fun kill(pkg: String) {
        (getSystemService(ACTIVITY_SERVICE) as ActivityManager).killBackgroundProcesses(pkg)
        toast("Aplikasi ditutup")
    }

    fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

    fun addAppsPicker() {
        startActivity(Intent(this, PickerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        closePanel()
    }

    // ---------------- long-press menu ----------------
    fun showMenu(pkg: String) {
        closeMenu()
        val items = listOf(
            "Freeform" to { prefs.setMode(pkg, "free"); launch(pkg) },
            "Freeform potret" to { prefs.setMode(pkg, "portrait"); launch(pkg) },
            "Layar penuh" to { prefs.setMode(pkg, "full"); launch(pkg) },
            "Keluar (tutup app)" to { kill(pkg); closeMenu() },
            "Hapus dari panel" to { prefs.apps = prefs.apps - pkg; closeMenu(); panel?.reload() }
        )
        val col = object : android.widget.LinearLayout(this) {
            override fun onTouchEvent(e: MotionEvent): Boolean {
                if (e.action == MotionEvent.ACTION_OUTSIDE) closeMenu(); return super.onTouchEvent(e)
            }
        }.apply {
            orientation = android.widget.LinearLayout.VERTICAL
            rounded(C.GLASS, 18f, C.LINE, 1)
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        items.forEach { (t, a) ->
            col.addView(TextView(this).apply {
                text = t; textSize = 14f; setTextColor(if (t.startsWith("Keluar")) 0xFFFF6B7A.toInt() else C.TEXT)
                setPadding(dp(16), dp(11), dp(16), dp(11)); setOnClickListener { a() }
            })
        }
        val left = prefs.left
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flagsBase or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH, PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER_VERTICAL or (if (left) Gravity.LEFT else Gravity.RIGHT)
            x = panelWidthPx() + dp(14)
        }
        try { wm.addView(col, lp); menu = col } catch (_: Exception) {}
    }

    fun closeMenu() { menu?.let { try { wm.removeView(it) } catch (_: Exception) {} }; menu = null }

    // ---------------- anti-kill ----------------
    override fun onTaskRemoved(rootIntent: Intent?) {
        scheduleRestart(); super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        closePanel(false); closeMenu()
        handle?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        inst = null
        if (prefs.enabled) scheduleRestart()
        super.onDestroy()
    }

    private fun scheduleRestart() {
        val pi = PendingIntent.getBroadcast(
            this, 9, Intent(this, BootReceiver::class.java).setAction("com.snowi.smartpanel.RESTART"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        (getSystemService(ALARM_SERVICE) as AlarmManager)
            .set(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + 1500, pi)
    }
}
