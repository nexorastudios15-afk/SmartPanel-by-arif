package com.snowi.smartpanel

import android.animation.ValueAnimator
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.app.Activity

class MainActivity : Activity() {
    private lateinit var prefs: Prefs
    private lateinit var knob: View
    private lateinit var track: FrameLayout
    private lateinit var status: TextView
    private lateinit var glow: View
    private var pulse: ValueAnimator? = null

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        prefs = Prefs(this)
        if (!OnboardActivity.allOk(this)) {
            startActivity(Intent(this, OnboardActivity::class.java)); finish(); return
        }
        build()
        if (prefs.enabled) { PanelService.start(this); KeepAliveJob.schedule(this) }
    }

    override fun onResume() {
        super.onResume()
        if (!OnboardActivity.allOk(this)) {
            startActivity(Intent(this, OnboardActivity::class.java)); finish()
        }
    }

    private fun build() {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(56), dp(22), dp(40))
        }
        col.addView(label("Smart Panel", 30f, C.TEXT))
        col.addView(label("Panel samping cepat, lembut, minimalis", 13f, C.SUB).apply { setPadding(0, dp(4), 0, dp(26)) })

        // ---- hero toggle card ----
        val hero = FrameLayout(this).apply { rounded(C.CARD, 28f, C.LINE, 1) }
        glow = View(this).apply { gradient(28f); alpha = 0f }
        hero.addView(glow, FrameLayout.LayoutParams(-1, -1))
        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(22), dp(22), dp(22), dp(22))
        }
        val txt = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        txt.addView(label("Aktifkan panel", 18f, C.TEXT))
        status = label("", 13f, C.SUB); txt.addView(status)
        inner.addView(txt, LinearLayout.LayoutParams(0, -2, 1f))
        track = FrameLayout(this)
        knob = View(this).apply { rounded(Color.WHITE, 15f) }
        track.addView(knob, FrameLayout.LayoutParams(dp(30), dp(30)).apply { gravity = Gravity.CENTER_VERTICAL; leftMargin = dp(4) })
        inner.addView(track, LinearLayout.LayoutParams(dp(64), dp(38)))
        track.setOnClickListener { setEnabled(!prefs.enabled, true) }
        hero.addView(inner, FrameLayout.LayoutParams(-1, -2))
        col.addView(hero, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(24) })
        setEnabled(prefs.enabled, false)

        // ---- settings ----
        col.addView(label("PENGATURAN", 12f, C.SUB).apply { setPadding(dp(4), 0, 0, dp(10)) })
        col.addView(chips("Sisi layar", listOf("Kiri", "Kanan"), if (prefs.left) 0 else 1) { prefs.left = it == 0; refresh() })
        col.addView(slider("Lebar garis (panel tertutup)", 5, 120, prefs.handleW, "dp") { prefs.handleW = it; refresh() })
        col.addView(slider("Tinggi garis (panel tertutup)", 5, 120, prefs.handleH, "dp") { prefs.handleH = it; refresh() })
        col.addView(slider("Lebar panel (terbuka)", 5, 120, prefs.panelW, "") { prefs.panelW = it; refresh() })
        col.addView(slider("Tinggi panel (terbuka)", 5, 120, prefs.panelH, "") { prefs.panelH = it; refresh() })
        col.addView(chips("Aplikasi per baris", listOf("1", "2", "3"), prefs.cols - 1) { prefs.cols = it + 1; refresh() })
        col.addView(chips("Freeform (default semua app)", listOf("Mati", "Hidup"), if (prefs.freeform) 1 else 0) { prefs.freeform = it == 1; refresh() })
        col.addView(button("Kelola aplikasi di panel") { startActivity(Intent(this, PickerActivity::class.java)) })
        col.addView(label("Freeform butuh opsi pengembang: \"Aktifkan jendela freeform\" dan \"Paksa aktivitas dapat diubah ukurannya\".", 12f, C.SUB)
            .apply { setPadding(dp(4), dp(14), dp(4), 0) })

        setContentView(ScrollView(this).apply { setBackgroundColor(C.BG); addView(col) })
    }

    private fun setEnabled(on: Boolean, user: Boolean) {
        prefs.enabled = on
        val end = if (on) dp(64 - 30 - 4).toFloat() - dp(4) else 0f
        if (user) knob.animate().translationX(end).setDuration(320).setInterpolator(OvershootInterpolator()).start()
        else knob.translationX = end
        track.rounded(if (on) C.A1 else 0xFF2A2A3A.toInt(), 19f)
        if (on) track.gradient(19f)
        status.text = if (on) "Aktif — geser garis di tepi layar" else "Mati"
        pulse?.cancel()
        if (on) {
            pulse = ValueAnimator.ofFloat(0.05f, 0.22f).apply {
                duration = 1600; repeatMode = ValueAnimator.REVERSE; repeatCount = ValueAnimator.INFINITE
                addUpdateListener { glow.alpha = it.animatedValue as Float }; start()
            }
            if (user) { PanelService.start(this); KeepAliveJob.schedule(this) }
        } else {
            glow.alpha = 0f
            if (user) { PanelService.stop(this); KeepAliveJob.cancel(this) }
        }
    }

    private fun refresh() { PanelService.refresh(this) }

    // ---------- small UI builders ----------
    private fun label(t: String, size: Float, color: Int) = TextView(this).apply {
        text = t; textSize = size; setTextColor(color)
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        rounded(C.CARD, 20f, C.LINE, 1)
        setPadding(dp(18), dp(14), dp(18), dp(14))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) }
    }

    private fun slider(name: String, lo: Int, hi: Int, cur: Int, unit: String, onChange: (Int) -> Unit): View {
        val c = card()
        val head = label("$name: $cur$unit", 14f, C.TEXT)
        c.addView(head)
        c.addView(SeekBar(this).apply {
            max = hi - lo; progress = cur - lo
            progressTintList = ColorStateList.valueOf(C.A2)
            thumbTintList = ColorStateList.valueOf(C.A1)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) {
                    head.text = "$name: ${p + lo}$unit"
                    if (u) onChange(p + lo)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        })
        return c
    }

    private fun chips(name: String, opts: List<String>, sel: Int, onPick: (Int) -> Unit): View {
        val c = card()
        c.addView(label(name, 14f, C.TEXT))
        val row = LinearLayout(this).apply { setPadding(0, dp(10), 0, 0) }
        val views = ArrayList<TextView>()
        fun paint(s: Int) = views.forEachIndexed { i, v ->
            if (i == s) { v.gradient(14f); v.setTextColor(Color.WHITE) }
            else { v.rounded(0xFF1D1D2A.toInt(), 14f); v.setTextColor(C.SUB) }
        }
        opts.forEachIndexed { i, o ->
            val v = label(o, 14f, C.SUB).apply {
                gravity = Gravity.CENTER; setPadding(0, dp(9), 0, dp(9))
                setOnClickListener { paint(i); onPick(i) }
            }
            views.add(v)
            row.addView(v, LinearLayout.LayoutParams(0, -2, 1f).apply { if (i > 0) leftMargin = dp(8) })
        }
        paint(sel); c.addView(row)
        return c
    }

    private fun button(t: String, onClick: () -> Unit): View = label(t, 15f, Color.WHITE).apply {
        gravity = Gravity.CENTER; gradient(18f); setPadding(0, dp(14), 0, dp(14))
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(-1, -2)
    }
}
