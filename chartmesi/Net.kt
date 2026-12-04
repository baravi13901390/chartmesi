package com.example.chartmesi
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object Net {
    fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10000
        c.readTimeout = 10000
        c.setRequestProperty(
            "User-Agent",
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0 Mobile Safari/537.36"
        )
        c.setRequestProperty("Accept", "*/*")
        try {
            val code = c.responseCode
            if (code !in 200..299) throw RuntimeException("HTTP " + code)
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }
}

// قیمت انس جهانی و کندل‌های گذشته
object OunceSource {
    private val hosts = listOf("query1", "query2")
    private val symbols = listOf("XAUUSD=X", "GC=F")

    private fun url(host: String, sym: String, interval: String, range: String): String {
        return "https://" + host + ".finance.yahoo.com/v8/finance/chart/" +
                URLEncoder.encode(sym, "UTF-8") + "?interval=" + interval + "&range=" + range
    }

    fun history(tf: Tf): List<Candle> {
        var err: Exception? = null
        for (h in hosts) {
            for (s in symbols) {
                try {
                    val list = parse(Net.get(url(h, s, tf.yInterval, tf.yRange)))
                    if (list.isNotEmpty()) return list
                } catch (e: Exception) {
                    err = e
                }
            }
        }
        throw err ?: RuntimeException("داده‌ای نیامد")
    }

    fun live(): Double {
        var err: Exception? = null
        for (h in hosts) {
            for (s in symbols) {
                try {
                    val r = JSONObject(Net.get(url(h, s, "1m", "1d")))
                        .getJSONObject("chart").getJSONArray("result").getJSONObject(0)
                    val p = r.getJSONObject("meta").optDouble("regularMarketPrice", 0.0)
                    if (p > 0) return p
                } catch (e: Exception) {
                    err = e
                }
            }
        }
        throw err ?: RuntimeException("قیمت زنده نیامد")
    }

    private fun parse(text: String): List<Candle> {
        val r = JSONObject(text).getJSONObject("chart").getJSONArray("result").getJSONObject(0)
        val ts = r.optJSONArray("timestamp") ?: return emptyList()
        val q = r.getJSONObject("indicators").getJSONArray("quote").getJSONObject(0)
        val o = q.getJSONArray("open")
        val h = q.getJSONArray("high")
        val l = q.getJSONArray("low")
        val c = q.getJSONArray("close")
        val out = ArrayList<Candle>()
        var nulls = 0
        for (i in 0 until ts.length()) {
            if (o.isNull(i) || h.isNull(i) || l.isNull(i) || c.isNull(i)) {
                nulls++
                val prev = out.lastOrNull()
                if (prev != null && nulls <= 3) out.add(Candle(ts.getLong(i), prev.close, prev.close, prev.close, prev.close))
                continue
            }
            nulls = 0
            out.add(Candle(ts.getLong(i), o.getDouble(i), h.getDouble(i), l.getDouble(i), c.getDouble(i)))
        }
        return out
    }
}

// قیمت دلار بازار ایران از tgju (تومان)
object DollarSource {
    private val hosts = listOf("call3", "call2", "call4", "call5")
    var from = ""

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

    fun fetchToman(): Double {
        var err: Exception? = null
        for (h in hosts) {
            try {
                val j = JSONObject(Net.get("https://" + h + ".tgju.org/ajax.json"))
                    .getJSONObject("current").getJSONObject("price_dollar_rl")
                val v = num(j.getString("p"))
                if (v > 0) {
                    from = h
                    return v / 10.0
                }
            } catch (e: Exception) {
                err = e
            }
        }
        try {
            val html = Net.get("https://www.tgju.org/profile/price_dollar_rl")
            val m = Regex("data-price=\"([0-9,\\.]+)\"").find(html)
            val v = if (m != null) num(m.groupValues[1]) else 0.0
            if (v > 0) {
                from = "profile"
                return v / 10.0
            }
        } catch (e: Exception) {
            err = e
        }
        throw err ?: RuntimeException("قیمت دلار پیدا نشد")
    }
}

