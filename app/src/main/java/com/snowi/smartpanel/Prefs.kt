package com.snowi.smartpanel

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Clip(val type: String, val value: String, val ts: Long = System.currentTimeMillis())

class Prefs(c: Context) {
    private val sp = c.applicationContext.getSharedPreferences("smartpanel", Context.MODE_PRIVATE)

    private fun int(k: String, d: Int) = sp.getInt(k, d)
    private fun put(k: String, v: Int) = sp.edit().putInt(k, v).apply()

    var enabled: Boolean
        get() = sp.getBoolean("enabled", false)
        set(v) = sp.edit().putBoolean("enabled", v).apply()

    /** true = handle on the left edge, false = right edge */
    var left: Boolean
        get() = sp.getBoolean("left", false)
        set(v) = sp.edit().putBoolean("left", v).apply()

    var freeform: Boolean
        get() = sp.getBoolean("freeform", false)
        set(v) = sp.edit().putBoolean("freeform", v).apply()

    // Handle (closed panel): 5..120 dp
    var handleW: Int get() = int("hw", 6); set(v) = put("hw", v.coerceIn(5, 120))
    var handleH: Int get() = int("hh", 80); set(v) = put("hh", v.coerceIn(5, 120))

    // Open panel: 5..120 units (width 1 unit = 3dp, height 1 unit = 5dp)
    var panelW: Int get() = int("pw", 30); set(v) = put("pw", v.coerceIn(5, 120))
    var panelH: Int get() = int("ph", 70); set(v) = put("ph", v.coerceIn(5, 120))

    var cols: Int get() = int("cols", 1); set(v) = put("cols", v.coerceIn(1, 3))

    /** vertical position of handle / panel, 0..1000 (permille of screen height) */
    var handleY: Int get() = int("hy", 500); set(v) = put("hy", v.coerceIn(0, 1000))
    var panelY: Int get() = int("py", 500); set(v) = put("py", v.coerceIn(0, 1000))

    var apps: List<String>
        get() = sp.getString("apps", "")!!.split(",").filter { it.isNotBlank() }
        set(v) = sp.edit().putString("apps", v.joinToString(",")).apply()

    var clips: List<Clip>
        get() {
            val out = ArrayList<Clip>()
            try {
                val a = JSONArray(sp.getString("clips", "[]"))
                for (i in 0 until a.length()) {
                    val o = a.getJSONObject(i)
                    out.add(Clip(o.getString("t"), o.getString("v"), o.optLong("ts")))
                }
            } catch (_: Exception) {}
            return out
        }
        set(v) {
            val a = JSONArray()
            v.forEach { a.put(JSONObject().put("t", it.type).put("v", it.value).put("ts", it.ts)) }
            sp.edit().putString("clips", a.toString()).apply()
        }

    /** packages the user switched to freeform mode: "pkg" -> "free" | "portrait" | "full" */
    fun mode(pkg: String): String = sp.getString("mode_$pkg", if (freeform) "free" else "full")!!
    fun setMode(pkg: String, m: String) = sp.edit().putString("mode_$pkg", m).apply()
}
