package com.example.chartmesi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToLong

// متن کارت تحلیل و زمان آخرین تحلیل (برای شمردن ۱۰ ثانیه)
object AnalysisHub {
    var text by mutableStateOf("")
    var stamp by mutableStateOf(0L)
    private var busy = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    fun hide() {
        text = ""
    }

    // هر بار دکمه «تحلیل» زده شود، از اول حساب می‌کند
    fun start(state: ChartState, hub: ChannelHub) {
        if (busy) return
        busy = true
        text = "در حال تحلیل... کندل تایم‌فریم‌ها گرفته می‌شود"
        stamp = System.currentTimeMillis()
        scope.launch {
            try {
                text = runAnalysis(state, hub)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                text = "تحلیل انجام نشد: " + (e.message ?: "خطا")
            } finally {
                busy = false
                stamp = System.currentTimeMillis()
            }
        }
    }
}

// داده‌ی یک تایم‌فریم: کندل‌های تومانی، نتیجه نشانه‌ها و وزن
class TfData(val tf: Tf, val candles: List<Candle>, val res: TfResult, val w: Double)

// وزن تایم‌فریم: ۵ دقیقه یک، و هر دو برابر شدن تایم‌فریم نیم واحد بیشتر
fun tfWeight(sec: Long): Double {
    val x = maxOf(sec, 300L) / 300.0
    return 1.0 + 0.5 * (ln(x) / ln(2.0))
}

// تبدیل کندل‌های انس (دلار) به تومانِ گرم یا مثقال، مثل rebuild ولی برای هر لیستی
fun ChartState.convertTo(list: List<Candle>): List<Candle> {
    if (dollar <= 0.0) return emptyList()
    val hist = store.dollarHist
    val k = 0.75 / OUNCE_GRAMS * (1.0 + bubble / 100.0) * (if (mithqal) MITHQAL_GRAMS else 1.0)
    val out = ArrayList<Candle>(list.size)
    var j = -1
    for ((i, c) in list.withIndex()) {
        val d: Double
        if (i == list.lastIndex) {
            d = dollar
        } else {
            while (j + 1 < hist.size && hist[j + 1].first <= c.time) j++
            d = if (j >= 0) hist[j].second else DollarArchive.pick(c.time, if (hist.isNotEmpty()) hist[0].second else dollar)
        }
        val m = k * d * AutoBubble.ratio(c.time, i == list.lastIndex, bubble)
        out.add(Candle(c.time, c.open * m, c.high * m, c.low * m, c.close * m))
    }
    return out
}

// کندل‌های یک تایم‌فریم به تومان. تایم‌فریم فعلی همان shown است
// برای بقیه، تازه از اینترنت می‌گیرد و ذخیره می‌کند. اگر نشد، از حافظه گوشی
suspend fun ChartState.candlesFor(t: Tf): List<Candle> {
    if (t == tf) return shown
    var raw: List<Candle> = emptyList()
    try {
        val base = withContext(Dispatchers.IO) { OunceSource.history(t) }
        raw = if (t.agg) aggregate(base, t.seconds) else base
        store.saveCandles(t.name, raw)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        raw = store.loadCandles(t.name)
    }
    return convertTo(raw)
}
// هدف قیمت و جای ابطال: از تایم‌فریمی شروع می‌کند که وزنش بیشتر است
// اول دبلیو یا ام هم‌جهت، بعد خط مقابل کانال، بعد حمایت یا مقاومت
class Plan(val dist: Double, val stop: Double?, val from: String, val how: String)

fun makePlan(list: List<TfData>, up: Boolean): Plan? {
    for (d in list.sortedByDescending { it.w }) {
        val c = d.candles
        if (c.size < 2) continue
        val close = c[c.size - 1].close
        val p = d.res.pattern
        if (p != null && p.top != up) {
            val dist = if (up) p.target - close else close - p.target
            if (dist > 0.0) return Plan(dist, p.stop, d.tf.label, if (p.top) "ام" else "دبلیو")
        }
        val ch = d.res.chan
        if (ch != null) {
            val dist = if (up) ch.up - close else close - ch.down
            if (dist > 0.0) return Plan(dist, if (up) ch.down else ch.up, d.tf.label, "کانال")
        }
        val lv = findLevels(c)
        val tgt = if (up) lv.resist else lv.support
        val st = if (up) lv.support else lv.resist
        if (tgt != null) {
            val dist = if (up) tgt - close else close - tgt
            if (dist > 0.0) return Plan(dist, st, d.tf.label, if (up) "مقاومت" else "حمایت")
        }
    }
    return null
}

// یک دلیل برای متن پیام و وزنش (مثبت صعودی، منفی نزولی)
class Reason(val text: String, val w: Double)

// گرد کردن مبلغ به نزدیک‌ترین step و نوشتن با جداکننده
fun roundMoney(v: Double, step: Double): String {
    val r = (v / step).roundToLong() * step.toLong()
    if (r <= 0L) return "کمتر از " + money(step)
    return money(r.toDouble())
}

// تحلیل همه تایم‌فریم‌هایی که انتخاب شده‌اند، و ساختن متن پیام
suspend fun runAnalysis(state: ChartState, hub: ChannelHub): String {
    if (state.dollar <= 0.0) return "قیمت دلار نیامده است. تحلیل ممکن نیست."
    val list = ArrayList<TfData>()
    for (t in Tf.values()) {
        if (t.name !in state.shownTfs && t != state.tf) continue
        val c = state.candlesFor(t)
        list.add(TfData(t, c, analyzeTf(hub, c, t.seconds), tfWeight(t.seconds)))
    }
    var upS = 0.0
    var downS = 0.0
    var upN = 0
    var downN = 0
    val reasons = ArrayList<Reason>()
    for (d in list) {
        for (v in d.res.votes) {
            val w = v.score * d.w
            if (v.score > 0) {
                upS += w
                upN++
            } else if (v.score < 0) {
                downS -= w
                downN++
            }
            reasons.add(Reason(v.text + " (" + d.tf.label + ")", w))
        }
    }
    val sum = upS + downS
    if (sum == 0.0) return "تحلیل: نشانه‌ای پیدا نشد. شاید کندل کافی نیست."
    val conf = (upS - downS) / sum
    val dir = if (conf > 0.25) 1 else if (conf < -0.25) -1 else 0

    val sb = StringBuilder()
    sb.append("تحلیل ").append(list.size).append(" تایم‌فریم\n")
    val dirText = if (dir == 1) "صعودی" else if (dir == -1) "نزولی" else "نظرها مخالف است، جهت مشخص نیست"
    sb.append("نتیجه: ").append(dirText)
        .append(" (").append(upN).append(" نشانه صعودی، ").append(downN).append(" نزولی)\n")

    val big = list.maxByOrNull { it.w }
    if (big != null) {
        var s = 0.0
        for (v in big.res.votes) s += v.score
        val t = if (s > 0.4) "صعودی" else if (s < -0.4) "نزولی" else "خنثی"
        sb.append("بزرگ‌ترین تایم‌فریم (").append(big.tf.label).append("): ").append(t).append("\n")
    }
    for (d in list) {
        val p = d.res.pattern ?: continue
        val name = if (p.top) "ام" else "دبلیو"
        val st = if (p.confirmed) "تایید شد" else "در حال ساخته شدن"
        sb.append(name).append(" در ").append(d.tf.label).append(": ").append(st).append("\n")
    }

    if (dir != 0) {
        val up = dir == 1
        val plan = makePlan(list, up)
        val step = if (state.mithqal) 250000.0 else 50000.0
        val unit = if (state.mithqal) "مثقال" else "گرم"
        if (plan != null) {
            sb.append(if (up) "تمایل: خرید. احتمال صعود تا حدود " else "تمایل: فروش. احتمال ریزش تا حدود ")
            sb.append(roundMoney(plan.dist, step)).append(" تومان (هر ").append(unit).append(")\n")
            sb.append("هدف از: ").append(plan.how).append(" در ").append(plan.from).append("\n")
            val stop = plan.stop
            if (stop != null) sb.append("جای ابطال: ").append(money(stop)).append("\n")
        } else {
            sb.append("هدف قیمت پیدا نشد\n")
        }
        val pro = reasons.filter { it.w * dir > 0 }.sortedByDescending { abs(it.w) }.take(3)
        val con = reasons.filter { it.w * dir < 0 }.sortedByDescending { abs(it.w) }.take(2)
        if (pro.isNotEmpty()) sb.append("دلیل: ").append(pro.joinToString("، ") { it.text }).append("\n")
        if (con.isNotEmpty()) sb.append("نشانه مخالف: ").append(con.joinToString("، ") { it.text }).append("\n")
    }
    if (dir != 0) {
        val parts = ArrayList<String>()
        var tn = 0
        var tw = 0
        for (d in list) {
            val r = withContext(Dispatchers.Default) { backtestTf(d.candles, d.tf.seconds, dir) }
            if (r.first < 5) continue
            tn += r.first
            tw += r.second
            parts.add(d.tf.label + " " + (r.second * 100 / r.first) + "٪")
        }
        if (tn > 0) {
            sb.append("درصد از داده‌ی گذشته (سیگنال ").append(if (dir == 1) "صعودی" else "نزولی").append("): ")
                .append(tw * 100 / tn).append("٪ از ").append(tn).append(" مورد. ").append(parts.joinToString("، ")).append("\n")
        }
    }
    sb.append("این تضمین آینده نیست.")
    return sb.toString()
}