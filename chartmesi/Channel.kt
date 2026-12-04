package com.example.chartmesi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs
import kotlin.math.roundToInt

// دو خط موازی: بالا و پایین. شیب یعنی تغییر قیمت در هر کندل
class PriceChannel(val t0: Long, val upper0: Double, val lower0: Double, val slope: Double)

// اطلاعات آخرین کشیدن چارت، برای تبدیل لمس به زمان و قیمت
class ChartView(
    val w: Float,
    val h: Float,
    val cw: Float,
    val endIdx: Int,
    val lo: Double,
    val span: Double,
    val candles: List<Candle>,
    val tfSec: Long
)

fun timeAt(c: List<Candle>, pos: Int, tfSec: Long): Long {
    val n = c.size
    return when {
        pos < 0 -> c[0].time + pos * tfSec
        pos >= n -> c[n - 1].time + (pos - (n - 1)) * tfSec
        else -> c[pos].time
    }
}

// جای یک زمان روی چارت، بر حسب شماره کندل
fun barPos(c: List<Candle>, t: Long, tfSec: Long): Double {
    val n = c.size
    if (t > c[n - 1].time) return (n - 1) + (t - c[n - 1].time).toDouble() / tfSec
    if (t < c[0].time) return -(c[0].time - t).toDouble() / tfSec
    var lo = 0
    var hi = n - 1
    while (lo < hi) {
        val mid = (lo + hi + 1) / 2
        if (c[mid].time <= t) lo = mid else hi = mid - 1
    }
    return lo.toDouble()
}

class ChannelState {
    var chan by mutableStateOf<PriceChannel?>(null)
    var len by mutableStateOf(15)
    var manual by mutableStateOf(false)
    var pts by mutableStateOf<List<Pair<Int, Double>>>(emptyList())
    var msg by mutableStateOf("کانالی کشیده نشده")
    var view: ChartView? = null

    fun clear() {
        chan = null
        manual = false
        pts = emptyList()
        msg = "کانالی کشیده نشده"
    }

    fun startManual() {
        chan = null
        manual = true
        pts = emptyList()
    }

    // دو نقطه بالا (یا پایین) یک خط می‌سازند و خط دوم موازی آن از دورترین نقطه می‌گذرد
    private fun pick(w: List<Candle>, high: Boolean): Triple<Double, Double, Double>? {
        var i1 = 0
        for (i in w.indices) {
            val better = if (high) w[i].high > w[i1].high else w[i].low < w[i1].low
            if (better) i1 = i
        }
        var i2 = -1
        for (i in w.indices) {
            if (abs(i - i1) < 3) continue
            val better = if (i2 == -1) true else if (high) w[i].high > w[i2].high else w[i].low < w[i2].low
            if (better) i2 = i
        }
        if (i2 == -1) return null
        val a = minOf(i1, i2)
        val b = maxOf(i1, i2)
        val ya = if (high) w[a].high else w[a].low
        val yb = if (high) w[b].high else w[b].low
        val s = (yb - ya) / (b - a)
        var u = -Double.MAX_VALUE
        var l = Double.MAX_VALUE
        for (i in w.indices) {
            u = maxOf(u, w[i].high - s * i)
            l = minOf(l, w[i].low - s * i)
        }
        return Triple(s, u, l)
    }

    // کانال خودکار از روی آخرین ۱۰ یا ۱۵ کندل
    fun auto(c: List<Candle>) {
        manual = false
        pts = emptyList()
        if (c.size < len) {
            chan = null
            msg = "کندل کافی نیست"
            return
        }
        val w = c.subList(c.size - len, c.size)
        val a = pick(w, true)
        val b = pick(w, false)
        val best = if (a != null && b != null) {
            if (a.second - a.third <= b.second - b.third) a else b
        } else a ?: b
        if (best == null) {
            chan = null
            msg = "کانال پیدا نشد"
            return
        }
        chan = PriceChannel(w[0].time, best.second, best.third, best.first)
        msg = ""
    }

    // کانال دستی: دو نقطه خط اول، یک نقطه خط موازی
    fun tap(x: Float, y: Float) {
        if (!manual) return
        val v = view ?: return
        if (v.candles.isEmpty() || x > v.w || y > v.h) return
        val k = (v.endIdx + 0.5f - (v.w - x) / v.cw).roundToInt()
        val price = v.lo + (v.h - y) / v.h * v.span
        pts = pts + Pair(k, price)
        if (pts.size < 3) return
        val (k1, p1) = pts[0]
        val (k2, p2) = pts[1]
        val (k3, p3) = pts[2]
        val s = if (k2 != k1) (p2 - p1) / (k2 - k1) else 0.0
        val other = p3 - s * (k3 - k1)
        chan = PriceChannel(timeAt(v.candles, k1, v.tfSec), maxOf(p1, other), minOf(p1, other), s)
        manual = false
        pts = emptyList()
        msg = ""
    }

    fun statusText(c: List<Candle>, tfSec: Long): String {
        if (manual) return "نقطه " + (pts.size + 1) + " از ۳ را روی چارت لمس کن"
        val ch = chan ?: return msg
        if (c.isEmpty()) return msg
        val p0 = barPos(c, ch.t0, tfSec)
        val pos = (c.size - 1).toDouble()
        val up = ch.upper0 + ch.slope * (pos - p0)
        val down = ch.lower0 + ch.slope * (pos - p0)
        val close = c[c.size - 1].close
        return if (close > up) "کانال شکسته شد: بالا (صعودی)"
        else if (close < down) "کانال شکسته شد: پایین (نزولی)"
        else "قیمت داخل کانال است"
    }
}
