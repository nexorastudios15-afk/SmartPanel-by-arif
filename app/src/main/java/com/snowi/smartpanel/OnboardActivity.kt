package com.snowi.smartpanel

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class OnboardActivity : Activity() {

    private class Step(val title: String, val desc: String, val ok: (Context) -> Boolean, val go: (Activity) -> Unit)

    companion object {
        fun overlayOk(c: Context) = Settings.canDrawOverlays(c)
        fun notifOk(c: Context) = Build.VERSION.SDK_INT < 33 ||
            c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        fun batteryOk(c: Context) =
            (c.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(c.packageName)
        fun allOk(c: Context) = overlayOk(c) && notifOk(c) && batteryOk(c)
    }

    private val steps = listOf(
        Step("Tampil di atas aplikasi", "Wajib agar panel & garis tepi bisa muncul di atas aplikasi lain.",
            { overlayOk(it) }) {
            it.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${it.packageName}")))
        },
        Step("Notifikasi", "Dibutuhkan agar layanan Smart Panel tetap hidup di latar belakang.",
            { notifOk(it) }) {
            if (Build.VERSION.SDK_INT >= 33) it.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7)
        },
        Step("Abaikan optimasi baterai", "Anti-kill: cegah sistem mematikan Smart Panel.",
            { batteryOk(it) }) {
            @SuppressLint("BatteryLife")
            val i = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${it.packageName}"))
            it.startActivity(i)
        }
    )

    private lateinit var list: LinearLayout

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(C.BG)
            setPadding(dp(22), dp(56), dp(22), dp(24))
        }
        root.addView(TextView(this).apply {
            text = "Selamat datang"
            setTextColor(C.TEXT); textSize = 30f
        })
        root.addView(TextView(this).apply {
            text = "Aktifkan perizinan berikut sekali saja agar Smart Panel berjalan terus."
            setTextColor(C.SUB); textSize = 14f
            setPadding(0, dp(6), 0, dp(22))
        })
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(ScrollView(this).apply { addView(list) }, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        if (allOk(this)) {
            startActivity(Intent(this, MainActivity::class.java))
            finish(); return
        }
        render()
    }

    override fun onRequestPermissionsResult(r: Int, p: Array<out String>, g: IntArray) {
        super.onRequestPermissionsResult(r, p, g); render()
    }

    private fun render() {
        list.removeAllViews()
        var firstPending = true
        steps.forEachIndexed { idx, s ->
            val done = s.ok(this)
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                rounded(C.CARD, 20f, if (done) C.A2 else C.LINE, 1)
                setPadding(dp(18), dp(16), dp(18), dp(16))
                alpha = 0f; translationY = dp(24).toFloat()
                animate().alpha(1f).translationY(0f).setStartDelay(idx * 90L).setDuration(380).start()
            }
            card.addView(TextView(this).apply {
                text = (if (done) "✓  " else "${idx + 1}.  ") + s.title
                setTextColor(if (done) C.A2 else C.TEXT); textSize = 17f
            })
            card.addView(TextView(this).apply {
                text = s.desc; setTextColor(C.SUB); textSize = 13f
                setPadding(0, dp(4), 0, dp(10))
            })
            if (!done) {
                card.addView(TextView(this).apply {
                    text = "Aktifkan"; setTextColor(Color_WHITE); textSize = 14f
                    gravity = Gravity.CENTER
                    gradient(14f)
                    setPadding(dp(18), dp(10), dp(18), dp(10))
                    setOnClickListener { s.go(this@OnboardActivity) }
                }, LinearLayout.LayoutParams(-1, -2))
                firstPending = false
            }
            list.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) })
        }
    }

    private val Color_WHITE = 0xFFFFFFFF.toInt()
}
