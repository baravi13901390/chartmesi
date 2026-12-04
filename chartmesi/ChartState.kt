package com.example.chartmesi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

const val OUNCE_GRAMS = 31.1035
const val MITHQAL_GRAMS = 4.6083195

fun money(v: Double): String = String.format(Locale.US, "%,.0f", v)

// وضعیت برنامه: قیمت‌ها، کندل‌ها و تنظیمات
class ChartState(val store: Store) {
    var tf by mutableStateOf(runCatching { Tf.valueOf(store.tf) }.getOrDefault(Tf.M5))
    var candles by mutableStateOf<List<Candle>>(emptyList())
    var shown by mutableStateOf<List<Candle>>(emptyList())
    var ounce by mutableStateOf(0.0)
    var dollar by mutableStateOf(store.lastDollar)
    var mithqal by mutableStateOf(store.mithqal)
    var bubble by mutableStateOf(store.bubble)
    var shownTfs by mutableStateOf(store.shownTfs)
    var status by mutableStateOf("در حال اتصال...")
    var dollarNote by mutableStateOf("")
    var lastUpdate by mutableStateOf("")

    val price: Double
        get() = shown.lastOrNull()?.close ?: 0.0

    fun selectTf(t: Tf) {
        if (t == tf) return
        tf = t
        store.tf = t.name
        candles = emptyList()
        shown = emptyList()
    }

    fun toggleTf(t: Tf) {
        val s = shownTfs.toMutableSet()
        if (t.name in s) {
            if (t != tf) s.remove(t.name)
        } else {
            s.add(t.name)
        }
        shownTfs = s
        store.shownTfs = s
    }

    fun setUnit(m: Boolean) {
        mithqal = m
        store.mithqal = m
        rebuild()
    }

    fun applySettings(b: Double, manual: Double, interval: Int) {
        store.bubble = b
        store.manualDollar = manual
        store.intervalSec = interval.coerceIn(1, 60)
        bubble = b
        if (manual > 0) setDollar(manual, System.currentTimeMillis() / 1000)
        rebuild()
    }

    fun setDollar(v: Double, now: Long) {
        if (v != dollar) {
            dollar = v
            store.lastDollar = v
            store.addDollar(now, v)
        }
    }

    // قیمت تازه انس: کندل آخر را تکان می‌دهد یا کندل جدید می‌سازد
    fun applyTick(p: Double, now: Long) {
        ounce = p
        val l = candles.lastOrNull()
        if (l == null) {
            candles = listOf(Candle(now - now % tf.seconds, p, p, p, p))
        } else if (now < l.time + tf.seconds) {
            candles = candles.dropLast(1) + Candle(l.time, l.open, maxOf(l.high, p), minOf(l.low, p), p)
        } else {
            val start = l.time + ((now - l.time) / tf.seconds) * tf.seconds
            candles = candles + Candle(start, p, p, p, p)
        }
    }

    // تبدیل کندل‌های انس (دلار) به قیمت گرم یا مثقال ۱۸ عیار به تومان
    fun rebuild() {
        if (dollar <= 0.0) {
            shown = emptyList()
            return
        }
        val hist = store.dollarHist
        val k = 0.75 / OUNCE_GRAMS * (1.0 + bubble / 100.0) * (if (mithqal) MITHQAL_GRAMS else 1.0)
        val out = ArrayList<Candle>(candles.size)
        var j = -1
        for ((i, c) in candles.withIndex()) {
            val d: Double
            if (i == candles.lastIndex) {
                d = dollar
            } else {
                while (j + 1 < hist.size && hist[j + 1].first <= c.time) j++
                d = if (j >= 0) hist[j].second else DollarArchive.pick(c.time, if (hist.isNotEmpty()) hist[0].second else dollar)
            }
            val m = k * d * AutoBubble.ratio(c.time, i == candles.lastIndex, bubble)
            out.add(Candle(c.time, c.open * m, c.high * m, c.low * m, c.close * m))
        }
        shown = out
    }
}

