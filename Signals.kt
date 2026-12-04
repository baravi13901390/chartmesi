package com.example.chartmesi
import kotlin.math.abs

// یک رأی: امتیاز بین ۱- (نزولی) و ۱ (صعودی)
class Vote(val name: String, val score: Double, val text: String)

// یک کف یا سقف برجسته
class Swing(val i: Int, val p: Double)

// دبلیو (top = false) یا ام (top = true)
class DoublePattern(
    val top: Boolean,
    val i1: Int,
    val i2: Int,
    val neck: Double,
    val height: Double,
    val confirmed: Boolean,
    val target: Double,
    val stop: Double
)

// جای خط بالا و پایین کانال روی آخرین کندل
class ChanNow(val up: Double, val down: Double)

// نتیجه تحلیل یک تایم‌فریم
class TfResult(
    val tfSec: Long,
    val votes: List<Vote>,
    val pattern: DoublePattern?,
    val chan: ChanNow?
)

// میانگین دامنه (بالا منهای پایین) چند کندل آخر
fun avgRange(c: List<Candle>, n: Int): Double {
    val k = minOf(n, c.size)
    if (k == 0) return 0.0
    var s = 0.0
    for (i in c.size - k until c.size) s += c[i].high - c[i].low
    return s / k
}

// میانگین متحرک n کندل که پیش از جای end تمام می‌شود
fun smaEnd(c: List<Candle>, n: Int, end: Int): Double? {
    if (end < n || end > c.size) return null
    var s = 0.0
    for (i in end - n until end) s += c[i].close
    return s / n
}

// RSI آخرین کندل
fun rsiNow(c: List<Candle>, n: Int): Double? {
    if (c.size < n + 2) return null
    var gain = 0.0
    var loss = 0.0
    for (i in 1..n) {
        val d = c[i].close - c[i - 1].close
        if (d > 0) gain += d else loss -= d
    }
    gain /= n
    loss /= n
    for (i in n + 1 until c.size) {
        val d = c[i].close - c[i - 1].close
        gain = (gain * (n - 1) + (if (d > 0) d else 0.0)) / n
        loss = (loss * (n - 1) + (if (d < 0) -d else 0.0)) / n
    }
    if (loss == 0.0) return 100.0
    return 100.0 - 100.0 / (1.0 + gain / loss)
}

// کف‌های برجسته: کندلی که k کندل دو طرفش بالاتر از آن‌اند
fun swingLows(c: List<Candle>, from: Int, k: Int): List<Swing> {
    val out = ArrayList<Swing>()
    for (i in maxOf(from, k)..(c.size - 1 - k)) {
        var ok = true
        for (j in 1..k) {
            if (c[i].low > c[i - j].low || c[i].low >= c[i + j].low) {
                ok = false
                break
            }
        }
        if (ok) out.add(Swing(i, c[i].low))
    }
    return out
}

// سقف‌های برجسته
fun swingHighs(c: List<Candle>, from: Int, k: Int): List<Swing> {
    val out = ArrayList<Swing>()
    for (i in maxOf(from, k)..(c.size - 1 - k)) {
        var ok = true
        for (j in 1..k) {
            if (c[i].high < c[i - j].high || c[i].high <= c[i + j].high) {
                ok = false
                break
            }
        }
        if (ok) out.add(Swing(i, c[i].high))
    }
    return out
}

// دبلیو یا ام در ۲۰ کندل آخر. کف یا سقف دوم باید در ۱۰ کندل آخر باشد
// دو کف وقتی شبیه‌اند که اختلافشان کمتر از ۲۵٪ ارتفاع الگو باشد
// ارتفاع الگو باید حداقل دو برابر میانگین دامنه کندل‌ها باشد
fun findDouble(c: List<Candle>, top: Boolean, look: Int = 10, scan: Int = 20): DoublePattern? {
    val n = c.size
    if (n < scan + 2) return null
    val from = n - scan
    val sw = if (top) swingHighs(c, from, 2) else swingLows(c, from, 2)
    if (sw.size < 2) return null
    val s2 = sw.last()
    if (s2.i < n - look) return null
    val s1 = sw.lastOrNull { s2.i - it.i >= 3 } ?: return null
    var neck = if (top) Double.MAX_VALUE else -Double.MAX_VALUE
    for (j in s1.i..s2.i) {
        neck = if (top) minOf(neck, c[j].low) else maxOf(neck, c[j].high)
    }
    val base = (s1.p + s2.p) / 2
    val height = if (top) base - neck else neck - base
    if (height <= 0.0) return null
    if (height < 2 * avgRange(c, 14)) return null
    if (abs(s1.p - s2.p) > 0.25 * height) return null
    val close = c[n - 1].close
    // اگر قیمت از کف‌ها (یا سقف‌ها) رد شده باشد، الگو باطل است
    if (!top && close < minOf(s1.p, s2.p)) return null
    if (top && close > maxOf(s1.p, s2.p)) return null
    val confirmed = if (top) close < neck else close > neck
    val target = if (top) neck - height else neck + height
    val stop = if (top) maxOf(s1.p, s2.p) else minOf(s1.p, s2.p)
    return DoublePattern(top, s1.i, s2.i, neck, height, confirmed, target, stop)
}

// اگر هم دبلیو و هم ام پیدا شد، تازه‌تر را برمی‌دارد
fun bestDouble(c: List<Candle>): DoublePattern? {
    val w = findDouble(c, false)
    val m = findDouble(c, true)
    if (w == null) return m
    if (m == null) return w
    return if (m.i2 > w.i2) m else w
}
// نزدیک‌ترین حمایت (زیر قیمت) و مقاومت (بالای قیمت) از ۱۰۰ کندل آخر
class Levels(val support: Double?, val resist: Double?)

fun findLevels(c: List<Candle>): Levels {
    if (c.size < 10) return Levels(null, null)
    val from = maxOf(0, c.size - 100)
    val close = c[c.size - 1].close
    var sup: Double? = null
    var res: Double? = null
    for (s in swingLows(c, from, 3)) {
        val cur = sup
        if (s.p < close && (cur == null || s.p > cur)) sup = s.p
    }
    for (s in swingHighs(c, from, 3)) {
        val cur = res
        if (s.p > close && (cur == null || s.p < cur)) res = s.p
    }
    return Levels(sup, res)
}

// دوجی: بدنه کندل کمتر از ۱۰٪ دامنه آن
fun isDoji(k: Candle): Boolean {
    val r = k.high - k.low
    if (r <= 0.0) return false
    return abs(k.close - k.open) < 0.1 * r
}

// جای خط بالا و پایین کانال روی آخرین کندل
// اول کانال انتخاب‌شده، بعد آخرین کانال همین تایم‌فریم، و اگر نبود یک کانال موقت خودکار
fun chanNow(hub: ChannelHub?, c: List<Candle>, tfSec: Long): ChanNow? {
    if (c.size < 16) return null
    val pos = (c.size - 1).toDouble()
    val sel = hub?.selId ?: -1
    val own = hub?.list?.filter { it.tfSec == tfSec } ?: emptyList()
    val s = own.firstOrNull { it.id == sel } ?: own.lastOrNull()
    if (s != null) {
        val pL = barPos(c, s.tL, tfSec)
        val pR = barPos(c, s.tR, tfSec)
        val slope = if (pR > pL) (s.uR - s.uL) / (pR - pL) else 0.0
        val up = s.uL + slope * (pos - pL)
        return ChanNow(up, up - s.gap)
    }
    val tmp = ChannelState()
    tmp.len = 15
    tmp.auto(c)
    val pc = tmp.chan ?: return null
    val p0 = barPos(c, pc.t0, tfSec)
    val up = pc.upper0 + pc.slope * (pos - p0)
    val down = pc.lower0 + pc.slope * (pos - p0)
    return ChanNow(up, down)
}

// تحلیل یک تایم‌فریم. c باید کندل‌های تومانی (گرم یا مثقال) باشد
// هر نشانه یک رأی می‌دهد: عدد مثبت صعودی، منفی نزولی، صفر بی‌نظر (ثبت نمی‌شود)
fun analyzeTf(hub: ChannelHub?, c: List<Candle>, tfSec: Long): TfResult {
    val votes = ArrayList<Vote>()
    if (c.size < 30) return TfResult(tfSec, votes, null, null)
    val n = c.size
    val close = c[n - 1].close

    // دبلیو و ام: در حال ساخته شدن نیم‌رأی، تایید‌شده رأی کامل
    val pat = bestDouble(c)
    if (pat != null) {
        val name = if (pat.top) "ام" else "دبلیو"
        val sg = if (pat.top) -1.0 else 1.0
        if (pat.confirmed) {
            votes.add(Vote(name, sg, name + " تایید شد، خط گردن شکسته"))
        } else {
            votes.add(Vote(name, sg * 0.5, name + " در حال ساخته شدن، خط گردن هنوز نشکسته"))
        }
    }

    // کانال و خط وسط
    val ch = chanNow(hub, c, tfSec)
    if (ch != null && ch.up > ch.down) {
        val mid = (ch.up + ch.down) / 2
        if (close > ch.up) {
            votes.add(Vote("کانال", 1.0, "کانال به بالا شکسته شد"))
        } else if (close < ch.down) {
            votes.add(Vote("کانال", -1.0, "کانال به پایین شکسته شد"))
        } else if (close > mid) {
            votes.add(Vote("خط وسط", 0.5, "قیمت بالای خط وسط کانال است"))
        } else {
            votes.add(Vote("خط وسط", -0.5, "قیمت پایین خط وسط کانال است"))
        }
    }

    // میانگین متحرک ۲۰ و ۵۰
    val m20 = smaEnd(c, 20, n)
    val m50 = smaEnd(c, 50, n)
    if (m20 != null) {
        if (m50 != null && close > m20 && m20 > m50) {
            votes.add(Vote("میانگین", 1.0, "قیمت بالای میانگین ۲۰ و ۵۰ است"))
        } else if (m50 != null && close < m20 && m20 < m50) {
            votes.add(Vote("میانگین", -1.0, "قیمت پایین میانگین ۲۰ و ۵۰ است"))
        } else if (close > m20) {
            votes.add(Vote("میانگین", 0.5, "قیمت بالای میانگین ۲۰ است"))
        } else {
            votes.add(Vote("میانگین", -0.5, "قیمت پایین میانگین ۲۰ است"))
        }
    }

    // RSI: زیر ۳۰ صعودی، بالای ۷۰ نزولی
    val r = rsiNow(c, 14)
    if (r != null) {
        if (r < 30.0) votes.add(Vote("RSI", 1.0, "RSI پایین است (" + r.toInt() + ")"))
        else if (r > 70.0) votes.add(Vote("RSI", -1.0, "RSI بالا است (" + r.toInt() + ")"))
    }

    // حمایت و مقاومت: نزدیک یعنی کمتر از ۱٪ قیمت
    val lv = findLevels(c)
    val sup = lv.support
    val res = lv.resist
    var nearS = false
    var nearR = false
    if (sup != null && close - sup < 0.01 * close) nearS = true
    if (res != null && res - close < 0.01 * close) nearR = true
    if (nearS && !nearR) votes.add(Vote("حمایت", 1.0, "قیمت کنار حمایت " + money(sup ?: close) + " است"))
    if (nearR && !nearS) votes.add(Vote("مقاومت", -1.0, "قیمت کنار مقاومت " + money(res ?: close) + " است"))

    // دوجی: کندل قبلی را می‌بیند چون کندل آخر هنوز تمام نشده
    if (isDoji(c[n - 2])) {
        if (nearS && !nearR) votes.add(Vote("دوجی", 0.5, "دوجی کنار حمایت"))
        else if (nearR && !nearS) votes.add(Vote("دوجی", -0.5, "دوجی کنار مقاومت"))
    }
    votes.addAll(extraVotes(c)); return TfResult(tfSec, votes, pat, ch)
}