package com.example.chartmesi
import kotlin.math.abs
import kotlin.math.sqrt

// میانگین نمایی (EMA)
private fun xEma(v: DoubleArray, n: Int): DoubleArray {
    val out = DoubleArray(v.size)
    if (v.isEmpty()) return out
    val k = 2.0 / (n + 1)
    out[0] = v[0]
    for (i in 1 until v.size) out[i] = v[i] * k + out[i - 1] * (1.0 - k)
    return out
}

// RSI برای همه کندل‌ها. جایی که هنوز حساب نمی‌شود -1 است
private fun xRsiSeries(c: List<Candle>, n: Int): DoubleArray {
    val out = DoubleArray(c.size) { -1.0 }
    if (c.size < n + 2) return out
    var gain = 0.0
    var loss = 0.0
    for (i in 1..n) {
        val d = c[i].close - c[i - 1].close
        if (d > 0) gain += d else loss -= d
    }
    gain /= n
    loss /= n
    out[n] = if (loss == 0.0) 100.0 else 100.0 - 100.0 / (1.0 + gain / loss)
    for (i in n + 1 until c.size) {
        val d = c[i].close - c[i - 1].close
        gain = (gain * (n - 1) + (if (d > 0) d else 0.0)) / n
        loss = (loss * (n - 1) + (if (d < 0) -d else 0.0)) / n
        out[i] = if (loss == 0.0) 100.0 else 100.0 - 100.0 / (1.0 + gain / loss)
    }
    return out
}

private fun xBody(k: Candle): Double = abs(k.close - k.open)
private fun xRange(k: Candle): Double = k.high - k.low
private fun xTop(k: Candle): Double = maxOf(k.open, k.close)
private fun xBot(k: Candle): Double = minOf(k.open, k.close)

// قبل از کندل i روند نزولی بوده؟
private fun xDownBefore(c: List<Candle>, i: Int): Boolean {
    val m = smaEnd(c, 10, i) ?: return false
    return c[i - 1].close < m
}

// قبل از کندل i روند صعودی بوده؟
private fun xUpBefore(c: List<Candle>, i: Int): Boolean {
    val m = smaEnd(c, 10, i) ?: return false
    return c[i - 1].close > m
}

// الگوهای کندلی روی آخرین کندل تمام‌شده. فقط قوی‌ترین الگو رأی می‌دهد
private fun xCandleVote(c: List<Candle>): Vote? {
    val n = c.size
    if (n < 30) return null
    val a = c[n - 2]
    val b = c[n - 3]
    val d = c[n - 4]
    val avg = avgRange(c, 14)
    if (avg <= 0.0) return null
    val ba = xBody(a)
    val bb = xBody(b)
    val bd = xBody(d)

    // سه سرباز سفید
    if (xDownBefore(c, n - 4) &&
        d.close > d.open && b.close > b.open && a.close > a.open &&
        b.close > d.close && a.close > b.close &&
        b.open > d.open && b.open < d.close &&
        a.open > b.open && a.open < b.close &&
        bd >= 0.4 * avg && bb >= 0.4 * avg && ba >= 0.4 * avg
    ) return Vote("سه سرباز", 1.0, "سه کندل صعودی پشت‌سرهم بعد از ریزش")

    // سه کلاغ سیاه
    if (xUpBefore(c, n - 4) &&
        d.close < d.open && b.close < b.open && a.close < a.open &&
        b.close < d.close && a.close < b.close &&
        b.open < d.open && b.open > d.close &&
        a.open < b.open && a.open > b.close &&
        bd >= 0.4 * avg && bb >= 0.4 * avg && ba >= 0.4 * avg
    ) return Vote("سه کلاغ", -1.0, "سه کندل نزولی پشت‌سرهم بعد از صعود")

    // ستاره صبحگاهی
    if (xDownBefore(c, n - 4) &&
        d.close < d.open && bd >= 0.6 * avg &&
        bb <= 0.35 * bd &&
        a.close > a.open && a.close > (d.open + d.close) / 2.0
    ) return Vote("ستاره صبح", 1.0, "ستاره صبحگاهی بعد از ریزش")

    // ستاره عصرگاهی
    if (xUpBefore(c, n - 4) &&
        d.close > d.open && bd >= 0.6 * avg &&
        bb <= 0.35 * bd &&
        a.close < a.open && a.close < (d.open + d.close) / 2.0
    ) return Vote("ستاره عصر", -1.0, "ستاره عصرگاهی بعد از صعود")

    // پوشای صعودی
    if (xDownBefore(c, n - 3) &&
        b.close < b.open && a.close > a.open &&
        a.open <= b.close && a.close >= b.open &&
        ba > bb && ba >= 0.6 * avg
    ) return Vote("پوشا", 0.75, "پوشای صعودی بعد از ریزش")

    // پوشای نزولی
    if (xUpBefore(c, n - 3) &&
        b.close > b.open && a.close < a.open &&
        a.open >= b.close && a.close <= b.open &&
        ba > bb && ba >= 0.6 * avg
    ) return Vote("پوشا", -0.75, "پوشای نزولی بعد از صعود")

    // چکش، مرد آویزان، ستاره دنباله‌دار، چکش وارونه
    val ra = xRange(a)
    if (ra >= 0.6 * avg) {
        val lower = xBot(a) - a.low
        val upper = a.high - xTop(a)
        val hammerShape = lower >= 2.0 * ba && lower >= 0.55 * ra && upper <= 0.15 * ra
        val invertShape = upper >= 2.0 * ba && upper >= 0.55 * ra && lower <= 0.15 * ra
        if (hammerShape && xDownBefore(c, n - 2)) return Vote("چکش", 0.75, "کندل چکش بعد از ریزش")
        if (hammerShape && xUpBefore(c, n - 2)) return Vote("مرد آویزان", -0.5, "کندل مرد آویزان بعد از صعود")
        if (invertShape && xUpBefore(c, n - 2)) return Vote("ستاره دنباله‌دار", -0.75, "ستاره دنباله‌دار بعد از صعود")
        if (invertShape && xDownBefore(c, n - 2)) return Vote("چکش وارونه", 0.5, "چکش وارونه بعد از ریزش")
    }

    // هارامی: کندل کوچک داخل بدنه کندل بزرگ قبلی
    if (bb >= 0.8 * avg && ba < 0.5 * bb && xBot(a) >= xBot(b) && xTop(a) <= xTop(b)) {
        if (b.close < b.open && xDownBefore(c, n - 3)) return Vote("هارامی", 0.5, "هارامی صعودی بعد از ریزش")
        if (b.close > b.open && xUpBefore(c, n - 3)) return Vote("هارامی", -0.5, "هارامی نزولی بعد از صعود")
    }
    return null
}
// MACD: فقط وقتی در ۳ کندل تمام‌شده‌ی اخیر تقاطع شده رأی می‌دهد
private fun xMacdVote(c: List<Candle>): Vote? {
    val n = c.size
    if (n < 40) return null
    val cl = DoubleArray(n) { c[it].close }
    val e12 = xEma(cl, 12)
    val e26 = xEma(cl, 26)
    val macd = DoubleArray(n) { e12[it] - e26[it] }
    val sig = xEma(macd, 9)
    val last = n - 2
    for (i in last downTo (last - 2)) {
        val prev = macd[i - 1] - sig[i - 1]
        val cur = macd[i] - sig[i]
        if (prev <= 0.0 && cur > 0.0) {
            if (macd[i] < 0.0) return Vote("MACD", 1.0, "تقاطع صعودی MACD زیر خط صفر")
            return Vote("MACD", 0.5, "تقاطع صعودی MACD")
        }
        if (prev >= 0.0 && cur < 0.0) {
            if (macd[i] > 0.0) return Vote("MACD", -1.0, "تقاطع نزولی MACD بالای خط صفر")
            return Vote("MACD", -0.5, "تقاطع نزولی MACD")
        }
    }
    return null
}

// باند بولینگر (۲۰ و ۲): فقط وقتی کندل تمام‌شده بیرون باند بسته شده
private fun xBollVote(c: List<Candle>): Vote? {
    val n = c.size
    if (n < 25) return null
    val i = n - 2
    var s = 0.0
    for (j in (i - 19)..i) s += c[j].close
    val mean = s / 20.0
    var v = 0.0
    for (j in (i - 19)..i) {
        val d = c[j].close - mean
        v += d * d
    }
    val sd = sqrt(v / 20.0)
    if (sd <= 0.0) return null
    val x = c[i].close
    if (x < mean - 2.0 * sd) return Vote("بولینگر", 0.5, "قیمت زیر باند پایین بولینگر بسته شد")
    if (x > mean + 2.0 * sd) return Vote("بولینگر", -0.5, "قیمت بالای باند بالای بولینگر بسته شد")
    return null
}

// واگرایی RSI: هشدار زودهنگام برای برگشت، قبل از کامل شدن دبلیو یا ام
private fun xDivVote(c: List<Candle>): Vote? {
    val n = c.size
    if (n < 40) return null
    val r = xRsiSeries(c, 14)
    val from = n - 40
    var best: Vote? = null
    var bestI = -1
    val lows = swingLows(c, from, 2)
    if (lows.size >= 2) {
        val s2 = lows[lows.size - 1]
        val s1 = lows[lows.size - 2]
        if (s2.i >= n - 12 && s2.i - s1.i >= 5 && r[s1.i] >= 0.0 && r[s2.i] >= 0.0 &&
            s2.p < s1.p && r[s2.i] > r[s1.i] + 2.0
        ) {
            best = Vote("واگرایی", 0.75, "واگرایی صعودی RSI: قیمت کف پایین‌تر زد ولی RSI بالاتر ماند")
            bestI = s2.i
        }
    }
    val highs = swingHighs(c, from, 2)
    if (highs.size >= 2) {
        val s2 = highs[highs.size - 1]
        val s1 = highs[highs.size - 2]
        if (s2.i >= n - 12 && s2.i - s1.i >= 5 && r[s1.i] >= 0.0 && r[s2.i] >= 0.0 &&
            s2.p > s1.p && r[s2.i] < r[s1.i] - 2.0 && s2.i > bestI
        ) {
            best = Vote("واگرایی", -0.75, "واگرایی نزولی RSI: قیمت سقف بالاتر زد ولی RSI پایین‌تر ماند")
            bestI = s2.i
        }
    }
    return best
}

// دبلیو یا ام زودهنگام: فقط یک کف (یا سقف) برجسته داریم و قیمت دارد به آن برمی‌گردد
private fun xEarlyDouble(c: List<Candle>): Vote? {
    val n = c.size
    if (n < 30) return null
    if (bestDouble(c) != null) return null
    val atr = avgRange(c, 14)
    if (atr <= 0.0) return null
    val from = n - 25
    val close = c[n - 1].close
    var best: Vote? = null
    var bestI = -1

    val s = swingLows(c, from, 2).lastOrNull { it.i <= n - 6 }
    if (s != null) {
        var neck = -Double.MAX_VALUE
        var neckI = -1
        var lowest = Double.MAX_VALUE
        for (j in (s.i + 1) until n) {
            if (c[j].high > neck) {
                neck = c[j].high
                neckI = j
            }
            lowest = minOf(lowest, c[j].low)
        }
        val h = neck - s.p
        if (h >= 2.0 * atr && neckI <= n - 3 && lowest >= s.p - 0.25 * h && close - s.p <= 0.25 * h) {
            best = Vote("دبلیو زودهنگام", 0.25, "قیمت به کف قبلی برگشته. اگر همین‌جا برگردد دبلیو می‌شود")
            bestI = s.i
        }
    }

    val t = swingHighs(c, from, 2).lastOrNull { it.i <= n - 6 }
    if (t != null) {
        var neck = Double.MAX_VALUE
        var neckI = -1
        var highest = -Double.MAX_VALUE
        for (j in (t.i + 1) until n) {
            if (c[j].low < neck) {
                neck = c[j].low
                neckI = j
            }
            highest = maxOf(highest, c[j].high)
        }
        val h = t.p - neck
        if (h >= 2.0 * atr && neckI <= n - 3 && highest <= t.p + 0.25 * h &&
            t.p - close <= 0.25 * h && t.i > bestI
        ) {
            best = Vote("ام زودهنگام", -0.25, "قیمت به سقف قبلی برگشته. اگر همین‌جا برگردد ام می‌شود")
        }
    }
    return best
}

// همه‌ی رأی‌های جدید با هم. از تحلیل اصلی صدا زده می‌شود
fun extraVotes(c: List<Candle>): List<Vote> {
    val out = ArrayList<Vote>()
    if (c.size < 30) return out
    xCandleVote(c)?.let { out.add(it) }
    xMacdVote(c)?.let { out.add(it) }
    xBollVote(c)?.let { out.add(it) }
    xDivVote(c)?.let { out.add(it) }
    xEarlyDouble(c)?.let { out.add(it) }
    return out
}
