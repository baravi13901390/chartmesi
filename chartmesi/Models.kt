package com.example.chartmesi
data class Candle(
    val time: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double
)

enum class Tf(
    val label: String,
    val seconds: Long,
    val yInterval: String,
    val yRange: String,
    val agg: Boolean
) {
    M1("1m", 60, "1m", "5d", false),
    M2("2m", 120, "2m", "1mo", false),
    M5("5m", 300, "5m", "1mo", false),
    M10("10m", 600, "5m", "1mo", true),
    M15("15m", 900, "15m", "1mo", false),
    M30("30m", 1800, "30m", "1mo", false),
    H1("1h", 3600, "60m", "3mo", false),
    H2("2h", 7200, "60m", "3mo", true),
    H4("4h", 14400, "60m", "3mo", true),
    H6("6h", 21600, "60m", "3mo", true),
    H12("12h", 43200, "60m", "3mo", true),
    D1("1D", 86400, "1d", "2y", false),
    W1("1W", 604800, "1wk", "5y", false),
    MO1("1M", 2592000, "1mo", "10y", false)
}

// ساختن کندل بزرگ‌تر از کندل‌های کوچک‌تر
fun aggregate(src: List<Candle>, sec: Long): List<Candle> {
    val out = ArrayList<Candle>()
    for (c in src) {
        val b = c.time - c.time % sec
        val l = out.lastOrNull()
        if (l != null && l.time == b) {
            out[out.size - 1] = l.copy(
                high = maxOf(l.high, c.high),
                low = minOf(l.low, c.low),
                close = c.close
            )
        } else {
            out.add(Candle(b, c.open, c.high, c.low, c.close))
        }
    }
    return out
}

// تبدیل عدد فارسی و عربی به عدد انگلیسی
fun latin(s: String): String {
    val sb = StringBuilder()
    for (ch in s.trim()) {
        when (ch) {
            in '۰'..'۹' -> sb.append(ch - '۰')
            in '٠'..'٩' -> sb.append(ch - '٠')
            '٫' -> sb.append('.')
            ',', '٬', '،' -> {}
            else -> sb.append(ch)
        }
    }
    return sb.toString()
}

