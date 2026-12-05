package com.example.chartmesi
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Locale

// وقتی فیلد قیمت ۱۸ عیار در فایل tgju پیدا نشود
private class NoKey(msg: String) : RuntimeException(msg)

// حباب خودکار: از قیمت گرم ۱۸ عیار tgju حساب می‌شود
object AutoBubble {
    // روشن یا خاموش (دکمه روی صفحه)
    var on by mutableStateOf(false)

    // حباب زنده (درصد)، برای کندل آخر
    var live: Double? = null

    // پیام برای نوشتن پایین صفحه
    var note = ""
    var priceNote = ""

    private const val KEY = "geram18"
    private var sp: SharedPreferences? = null
    private val ts = ArrayList<Long>()
    private val vs = ArrayList<Double>()

    // یک بار هنگام باز شدن برنامه
    fun init(context: Context) {
        if (sp != null) return
        val p = context.getSharedPreferences("bubble_auto", Context.MODE_PRIVATE)
        sp = p
        on = p.getBoolean("on", false)
        val s = p.getString("hist", "") ?: ""
        for (part in s.split(";")) {
            val a = part.split(":")
            if (a.size != 2) continue
            val t = a[0].toLongOrNull() ?: continue
            val v = a[1].toDoubleOrNull() ?: continue
            ts.add(t)
            vs.add(v)
        }
    }

    // دکمه روی صفحه
    fun toggle(state: ChartState) {
        on = !on
        sp?.edit()?.putBoolean("on", on)?.apply()
        state.rebuild()
    }

    // حبابِ نمونه‌ی ذخیره‌شده برای زمان t. قبل از اولین نمونه، همان اولین نمونه
    private fun histAt(t: Long): Double? {
        val n = ts.size
        if (n == 0) return null
        if (t <= ts[0]) return vs[0]
        var lo = 0
        var hi = n - 1
        var best = 0
        while (lo <= hi) {
            val mid = (lo + hi) / 2
            if (ts[mid] <= t) {
                best = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        val liveB = live
        val t0 = ts[best]
        val v0 = vs[best]
        val nowSec = System.currentTimeMillis() / 1000
        val t1: Long
        val v1: Double
        if (best + 1 < n) {
            t1 = ts[best + 1]
            v1 = vs[best + 1]
        } else if (liveB != null && nowSec > t0) {
            t1 = nowSec
            v1 = liveB
        } else {
            return v0
        }
        if (t1 <= t0 || t >= t1) return v1
        return v0 + (v1 - v0) * (t - t0).toDouble() / (t1 - t0).toDouble()
    }

    private fun histAtOld(t: Long): Double? {
        if (ts.isEmpty()) return null
        var lo = 0
        var hi = ts.size - 1
        var best = 0
        while (lo <= hi) {
            val mid = (lo + hi) / 2
            if (ts[mid] <= t) {
                best = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return vs[best]
    }

    // ضریبی که روی قیمت کندل ضرب می‌شود. خاموش یا بی‌داده یعنی 1
    // manual همان حباب دستی ⚙ است که قبلاً در قیمت حساب شده
    fun ratio(t: Long, isLast: Boolean, manual: Double): Double {
        if (!on) return 1.0
        val b = (if (isLast) live else null) ?: histAt(t) ?: return 1.0
        return (1.0 + b / 100.0) / (1.0 + manual / 100.0)
    }

    // هر ۱۵ دقیقه یک نمونه ذخیره می‌شود. حداکثر ۳۰۰۰ نمونه
    private fun record(now: Long, b: Double) {
        val n = ts.size
        if (n > 0 && now - ts[n - 1] < 900) return
        ts.add(now)
        vs.add(b)
        while (ts.size > 3000) {
            ts.removeAt(0)
            vs.removeAt(0)
        }
        val sb = StringBuilder()
        for (i in ts.indices) {
            if (i > 0) sb.append(';')
            sb.append(ts[i]).append(':').append(vs[i])
        }
        sp?.edit()?.putString("hist", sb.toString())?.apply()
    }

    private fun num(s: String): Double {
        val sb = StringBuilder()
        for (ch in s) {
            when (ch) {
                in '0'..'9' -> sb.append(ch)
                in '۰'..'۹' -> sb.append(ch - '۰')
                '.' -> sb.append('.')
            }
        }
        return sb.toString().toDoubleOrNull() ?: 0.0
    }

    // price of every gold, ounce and dollar key in the tgju file, for finding the right one
    private fun priceList(o: JSONObject): String {
        val out = ArrayList<String>()
        val ks = o.keys()
        while (ks.hasNext()) {
            val k = ks.next()
            val l = k.lowercase()
            val hit = l.contains("geram") || l.contains("mesghal") || l.contains("abshode") ||
                l.contains("gold") || l.contains("ounce") || l.startsWith("ons") || l.contains("dollar")
            if (!hit) continue
            val v = num(o.optJSONObject(k)?.optString("p", "") ?: "")
            if (v > 0.0) out.add(k + "=" + v.toLong())
        }
        return out.take(20).joinToString(" ")
    }

    // اسم کلیدهای مربوط به طلا، برای وقتی که فیلد پیدا نشد
    private fun names(o: JSONObject): String {
        val out = ArrayList<String>()
        val ks = o.keys()
        while (ks.hasNext()) {
            val k = ks.next()
            val l = k.lowercase()
            if (l.contains("geram") || l.contains("gold") || l.contains("18") ||
                l.contains("mesghal") || l.contains("abshode")
            ) out.add(k)
        }
        return out.take(12).joinToString(",")
    }

    // قیمت گرم ۱۸ عیار از tgju (همان واحدی که در فایل هست)
    private fun fetchRaw(): Double {
        var err: Exception? = null
        val hosts = (listOf(DollarSource.from) + listOf("call3", "call2", "call4", "call5"))
            .filter { it.startsWith("call") }
            .distinct()
        for (h in hosts) {
            try {
                val cur = JSONObject(Net.get("https://" + h + ".tgju.org/ajax.json"))
                    .getJSONObject("current")
                priceNote = priceList(cur)
                val o = cur.optJSONObject(KEY)
                    ?: throw NoKey(KEY + " نبود. کلیدها: " + names(cur))
                val v = num(o.optString("p", ""))
                if (v > 0.0) return v
                throw RuntimeException(KEY + " قیمت نداشت")
            } catch (e: NoKey) {
                throw e
            } catch (e: Exception) {
                err = e
            }
        }
        throw err ?: RuntimeException("قیمت ۱۸ عیار نیامد")
    }

    // حباب را حساب می‌کند. هم ریال و هم تومان را امتحان می‌کند
    suspend fun refresh(state: ChartState, now: Long) {
        if (!on || sp == null) return
        if (state.ounce <= 0.0 || state.dollar <= 0.0) return
        try {
            val raw = withContext(Dispatchers.IO) { fetchRaw() }
            val implied = state.ounce * state.dollar / OUNCE_GRAMS * 0.75
            var b = 0.0
            var ok = false
            for (g in listOf(raw / 10.0, raw)) {
                val x = (g / implied - 1.0) * 100.0
                if (x > -50.0 && x < 100.0) {
                    b = x
                    ok = true
                    break
                }
            }
            if (!ok) {
                note = "حباب خودکار نامعتبر. قیمت ۱۸ عیار خوانده‌شده: " + raw.toLong()
                return
            }
            live = b
            record(now, b)
            note = "حباب خودکار: " + String.format(Locale.US, "%.2f", b) + "٪ | tgju: " + raw.toLong() + " | محاسبه: " + implied.toLong() + " | " + priceNote
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            note = "حباب خودکار نیامد: " + (e.message ?: "خطا")
        }
    }
}

// گرفتن دلار و آرشیو و حباب، با هم
suspend fun ChartState.refreshAll(now: Long) {
    refreshDollarAndArchive(now)
    AutoBubble.refresh(this, now)
    if (AutoBubble.on && AutoBubble.note.isNotEmpty()) dollarNote = dollarNote + " | " + AutoBubble.note
}
