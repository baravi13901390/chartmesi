package com.example.chartmesi

// Walks back over old candles, runs the same signals, and counts how often the price
// moved in the signal direction 10 candles later. Returns (signals, correct)
fun backtestTf(c: List<Candle>, tfSec: Long, dir: Int): Pair<Int, Int> {
    val ahead = 10
    val win = 200
    var n = 0
    var ok = 0
    val last = c.size - 1 - ahead
    var i = 60
    while (i <= last) {
        val sub = c.subList(maxOf(0, i - win + 1), i + 1)
        val res = analyzeTf(null, sub, tfSec)
        var up = 0.0
        var down = 0.0
        for (v in res.votes) {
            if (v.score > 0) up += v.score else if (v.score < 0) down -= v.score
        }
        val sum = up + down
        if (sum > 0.0) {
            val conf = (up - down) / sum
            val d = if (conf > 0.25) 1 else if (conf < -0.25) -1 else 0
            if (d == dir) {
                n++
                if ((c[i + ahead].close - c[i].close) * dir > 0.0) ok++
            }
        }
        i += 3
    }
    return Pair(n, ok)
}