package com.example.chartmesi
import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

// آرشیو روزانه دلار (تومان) از bonbast، از گیت‌هاب SamadiPour
// برای هر روز یک قیمت دارد. روی گوشی ذخیره می‌شود و هر ۱۲ ساعت یک بار تازه می‌شود
object DollarArchive {
    private const val URL1 =
        "https://raw.githubusercontent.com/SamadiPour/rial-exchange-rates-archive/data/gregorian_imp.min.json"
    private const val URL2 =
        "https://cdn.jsdelivr.net/gh/SamadiPour/rial-exchange-rates-archive@data/gregorian_imp.min.json"

    // شروع روز به وقت ایران (۳ ساعت و ۳۰ دقیقه جلوتر از UTC)
    private const val IRAN_OFFSET = 12600L

    private class Data(val t: LongArray, val p: DoubleArray)

    @Volatile
    private var data = Data(LongArray(0), DoubleArray(0))
    private var sp: SharedPreferences? = null
    private var lastOk = 0L
    private var lastTry = 0L

    // پیام وضعیت آرشیو، برای نمایش پایین صفحه
    var note = ""

    // یک بار هنگام باز شدن برنامه: داده‌ی ذخیره‌شده را می‌خواند
    fun init(context: Context) {
        if (sp != null) return
        val p = context.getSharedPreferences("dollar_archive", Context.MODE_PRIVATE)
        sp = p
        lastOk = p.getLong("ok", 0L)
        load(p.getString("data", "") ?: "")
        if (data.t.isNotEmpty()) note = "آرشیو دلار: " + data.t.size + " روز (ذخیره‌شده)"
    }

    private fun load(s: String) {
        val ts = ArrayList<Long>()
        val ps = ArrayList<Double>()
        for (part in s.split(";")) {
            val a = part.split(":")
            if (a.size != 2) continue
            val t = a[0].toLongOrNull() ?: continue
            val v = a[1].toDoubleOrNull() ?: continue
            ts.add(t)
            ps.add(v)
        }
        data = Data(ts.toLongArray(), ps.toDoubleArray())
    }

    private fun setData(list: List<Pair<Long, Double>>) {
        data = Data(
            LongArray(list.size) { list[it].first },
            DoubleArray(list.size) { list[it].second }
        )
    }

    private fun save(list: List<Pair<Long, Double>>, nowSec: Long) {
        val sb = StringBuilder()
        for ((i, e) in list.withIndex()) {
            if (i > 0) sb.append(';')
            sb.append(e.first).append(':').append(e.second)
        }
        sp?.edit()?.putString("data", sb.toString())?.putLong("ok", nowSec)?.apply()
    }

    // دلار آخرین روزی که زمان t به آن می‌رسد. اگر آرشیو چیزی نداشت 0 می‌دهد
    fun at(t: Long): Double {
        val d = data
        var lo = 0
        var hi = d.t.size - 1
        var best = -1
        while (lo <= hi) {
            val mid = (lo + hi) / 2
            if (d.t[mid] <= t) {
                best = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return if (best >= 0) d.p[best] else 0.0
    }

    // اگر آرشیو جواب داشت همان را می‌دهد، وگرنه fallback
    fun pick(t: Long, fallback: Double): Double {
        val a = at(t)
        return if (a > 0.0) a else fallback
    }

    // فایل گیت‌هاب را می‌خواند و فقط دلار را جدا می‌کند
    private fun parse(text: String): List<Pair<Long, Double>> {
        val root = JSONObject(text)
        val fmt = SimpleDateFormat("yyyy/MM/dd", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        val out = ArrayList<Pair<Long, Double>>()
        val keys = root.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val u = root.optJSONObject(k)?.optJSONObject("usd") ?: continue
            val sell = u.optDouble("sell", 0.0)
            val buy = u.optDouble("buy", 0.0)
            val v = if (sell > 0.0 && buy > 0.0) (sell + buy) / 2.0 else maxOf(sell, buy)
            if (v <= 0.0) continue
            val d = try {
                fmt.parse(k)
            } catch (e: Exception) {
                null
            }
            if (d == null) continue
            out.add(Pair(d.time / 1000 - IRAN_OFFSET, v))
        }
        out.sortBy { it.first }
        return out
    }

    private fun download(): List<Pair<Long, Double>> {
        var err: Exception? = null
        for (u in listOf(URL1, URL2)) {
            try {
                val list = parse(Net.get(u))
                if (list.size > 100) return list
            } catch (e: Exception) {
                err = e
            }
        }
        throw err ?: RuntimeException("آرشیو خالی بود")
    }

    // هر ۱۲ ساعت یک بار دانلود می‌کند. اگر نشد، ۳۰ دقیقه صبر می‌کند
    suspend fun refresh(nowSec: Long) {
        if (sp == null) return
        if (data.t.isNotEmpty() && nowSec - lastOk < 12 * 3600) return
        if (nowSec - lastTry < 1800) return
        lastTry = nowSec
        try {
            val list = withContext(Dispatchers.IO) { download() }
            setData(list)
            save(list, nowSec)
            lastOk = nowSec
            note = "آرشیو دلار: " + list.size + " روز"
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            note = "آرشیو نیامد: " + (e.message ?: "خطا")
        }
    }
}

// اول دلار زنده، بعد آرشیو. پیام آرشیو به متن وضعیت پایین صفحه اضافه می‌شود
suspend fun ChartState.refreshDollarAndArchive(now: Long) {
    refreshDollar(now)
    DollarArchive.refresh(now)
    if (DollarArchive.note.isNotEmpty()) dollarNote = dollarNote + " | " + DollarArchive.note
}
