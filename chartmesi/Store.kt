package com.example.chartmesi
import android.content.Context
import org.json.JSONArray

// ذخیره تنظیمات، کندل‌ها و قیمت‌های دلار روی گوشی
class Store(context: Context) {
    private val sp = context.getSharedPreferences("chart_messi", Context.MODE_PRIVATE)

    private fun getD(key: String): Double = sp.getString(key, null)?.toDoubleOrNull() ?: 0.0

    private fun putD(key: String, v: Double) {
        sp.edit().putString(key, v.toString()).apply()
    }

    var bubble: Double
        get() = getD("bubble")
        set(v) { putD("bubble", v) }

    var manualDollar: Double
        get() = getD("manualDollar")
        set(v) { putD("manualDollar", v) }

    var lastDollar: Double
        get() = getD("lastDollar")
        set(v) { putD("lastDollar", v) }

    var intervalSec: Int
        get() = sp.getInt("intervalSec", 3)
        set(v) { sp.edit().putInt("intervalSec", v).apply() }

    var mithqal: Boolean
        get() = sp.getBoolean("mithqal", false)
        set(v) { sp.edit().putBoolean("mithqal", v).apply() }

    var tf: String
        get() = sp.getString("tf", "M5") ?: "M5"
        set(v) { sp.edit().putString("tf", v).apply() }

    var shownTfs: Set<String>
        get() {
            val s = sp.getString("shownTfs", "M5,M10,M15") ?: "M5,M10,M15"
            return s.split(",").filter { it.isNotEmpty() }.toSet()
        }
        set(v) { sp.edit().putString("shownTfs", v.joinToString(",")).apply() }

    // تاریخچه قیمت دلار: زمان و قیمت
    val dollarHist = ArrayList<Pair<Long, Double>>()

    init {
        val s = sp.getString("dollarHist", "") ?: ""
        for (part in s.split(";")) {
            val a = part.split(":")
            if (a.size == 2) {
                val t = a[0].toLongOrNull()
                val v = a[1].toDoubleOrNull()
                if (t != null && v != null) dollarHist.add(Pair(t, v))
            }
        }
    }

    fun addDollar(t: Long, v: Double) {
        dollarHist.add(Pair(t, v))
        while (dollarHist.size > 3000) dollarHist.removeAt(0)
        val text = dollarHist.joinToString(";") { it.first.toString() + ":" + it.second.toString() }
        sp.edit().putString("dollarHist", text).apply()
    }

    fun saveCandles(name: String, list: List<Candle>) {
        val arr = JSONArray()
        for (c in list.takeLast(1500)) {
            val a = JSONArray()
            a.put(c.time)
            a.put(c.open)
            a.put(c.high)
            a.put(c.low)
            a.put(c.close)
            arr.put(a)
        }
        sp.edit().putString("c_" + name, arr.toString()).apply()
    }

    fun loadCandles(name: String): List<Candle> {
        val s = sp.getString("c_" + name, null) ?: return emptyList()
        return try {
            val arr = JSONArray(s)
            val out = ArrayList<Candle>(arr.length())
            for (i in 0 until arr.length()) {
                val a = arr.getJSONArray(i)
                out.add(Candle(a.getLong(0), a.getDouble(1), a.getDouble(2), a.getDouble(3), a.getDouble(4)))
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }
}

