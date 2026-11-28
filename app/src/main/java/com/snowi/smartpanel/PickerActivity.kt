package com.snowi.smartpanel

import android.app.Activity
import android.content.Intent
import android.content.pm.ResolveInfo
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

/** Pick which apps appear in the panel. Tap row to toggle the checkmark. */
class PickerActivity : Activity() {
    private lateinit var prefs: Prefs
    private val selected = LinkedHashSet<String>()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        prefs = Prefs(this)
        selected.addAll(prefs.apps)

        val pm = packageManager
        val items: List<ResolveInfo> = pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0
        ).filter { it.activityInfo.packageName != packageName }
            .sortedBy { it.loadLabel(pm).toString().lowercase() }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            rounded(C.GLASS, 26f, C.LINE, 1)
            setPadding(dp(16), dp(16), dp(16), dp(12))
        }
        card.addView(TextView(this).apply {
            text = "Pilih aplikasi"; setTextColor(C.TEXT); textSize = 18f
            setPadding(dp(6), 0, 0, dp(8))
        })
        val rv = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@PickerActivity)
            adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
                override fun getItemCount() = items.size
                override fun onCreateViewHolder(p: ViewGroup, t: Int): RecyclerView.ViewHolder {
                    val row = LinearLayout(p.context).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(8), dp(8), dp(8), dp(8))
                        layoutParams = ViewGroup.LayoutParams(-1, -2)
                        addView(ImageView(context).apply { id = 1 }, LinearLayout.LayoutParams(dp(40), dp(40)))
                        addView(TextView(context).apply {
                            id = 2; setTextColor(C.TEXT); textSize = 15f
                            setPadding(dp(14), 0, 0, 0)
                        }, LinearLayout.LayoutParams(0, -2, 1f))
                        addView(TextView(context).apply {
                            id = 3; textSize = 18f; gravity = Gravity.CENTER
                        }, LinearLayout.LayoutParams(dp(32), dp(32)))
                    }
                    return object : RecyclerView.ViewHolder(row) {}
                }
                override fun onBindViewHolder(h: RecyclerView.ViewHolder, pos: Int) {
                    val ri = items[pos]; val pkg = ri.activityInfo.packageName
                    val v = h.itemView
                    v.findViewById<ImageView>(1).setImageDrawable(ri.loadIcon(pm))
                    v.findViewById<TextView>(2).text = ri.loadLabel(pm)
                    val chk = v.findViewById<TextView>(3)
                    fun paint() {
                        val on = pkg in selected
                        chk.text = if (on) "✓" else ""
                        chk.setTextColor(Color.WHITE)
                        if (on) chk.gradient(16f) else chk.rounded(0, 16f, C.LINE, 1)
                    }
                    paint()
                    v.setOnClickListener {
                        if (!selected.add(pkg)) selected.remove(pkg)
                        paint()
                    }
                }
            }
        }
        card.addView(rv, LinearLayout.LayoutParams(-1, 0, 1f))
        card.addView(TextView(this).apply {
            text = "Selesai"; setTextColor(Color.WHITE); textSize = 15f
            gravity = Gravity.CENTER; gradient(16f)
            setPadding(0, dp(12), 0, dp(12))
            setOnClickListener { prefs.apps = selected.toList(); PanelService.refresh(this@PickerActivity); finish() }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

        val root = LinearLayout(this).apply {
            setPadding(dp(20), dp(60), dp(20), dp(40))
            setBackgroundColor(0x99000000.toInt())
            addView(card, LinearLayout.LayoutParams(-1, -1))
        }
        setContentView(root)
    }
}
