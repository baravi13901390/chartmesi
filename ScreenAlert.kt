package com.example.chartmesi

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlin.math.abs

// Strength between -1 (all down) and 1 (all up), same voting as runAnalysis
fun strengthOf(list: List<TfData>): Double? {
    var upS = 0.0
    var downS = 0.0
    for (d in list) {
        for (v in d.res.votes) {
            if (v.score > 0) upS += v.score * d.w
            else if (v.score < 0) downS -= v.score * d.w
        }
    }
    val sum = upS + downS
    if (sum == 0.0) return null
    return (upS - downS) / sum
}

// While the app is open: every 5 minutes check the strength.
// Above AlertCheck.LIMIT the analysis card opens by itself.
// The same direction is not repeated within 2 hours
suspend fun ChartState.screenAlertLoop(hub: ChannelHub) {
    var lastDir = 0
    var lastAt = 0L
    delay(60000L)
    while (true) {
        try {
            if (dollar > 0.0 && shown.isNotEmpty()) {
                val list = ArrayList<TfData>()
                for (t in Tf.values()) {
                    if (t.name !in shownTfs && t != tf) continue
                    val c = candlesFor(t)
                    list.add(TfData(t, c, analyzeTf(hub, c, t.seconds), tfWeight(t.seconds)))
                }
                val conf = strengthOf(list)
                if (conf != null && abs(conf) > AlertCheck.LIMIT) {
                    val dir = if (conf > 0) 1 else -1
                    val now = System.currentTimeMillis()
                    if (dir != lastDir || now - lastAt > 2 * 3600 * 1000L) {
                        lastDir = dir
                        lastAt = now
                        AnalysisHub.start(this, hub)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // ignore: the next round will try again
        }
        delay(300000L)
    }
}