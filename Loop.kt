package com.example.chartmesi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// گرفتن کندل‌های گذشته انس؛ کندل‌های جاافتاده خودکار پر می‌شوند
suspend fun ChartState.loadHistory() {
    val t = tf
    val cached = store.loadCandles(t.name)
    if (cached.isNotEmpty() && candles.isEmpty()) {
        candles = cached
        rebuild()
    }
    try {
        val base = withContext(Dispatchers.IO) { OunceSource.history(t) }
        val list = if (t.agg) aggregate(base, t.seconds) else base
        if (tf == t) {
            candles = list
            rebuild()
            store.saveCandles(t.name, list)
            status = "تاریخچه به‌روز شد"
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        status = "تاریخچه انس نیامد: " + (e.message ?: "خطا")
    }
}

// گرفتن قیمت دلار
suspend fun ChartState.refreshDollar(now: Long) {
    val manual = store.manualDollar
    if (manual > 0) {
        setDollar(manual, now)
        dollarNote = "دلار دستی"
        return
    }
    try {
        val v = withContext(Dispatchers.IO) { DollarSource.fetchToman() }
        setDollar(v, now)
        dollarNote = "دلار از tgju"
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        dollarNote = "دلار نیامد: " + (e.message ?: "خطا")
    }
}

// حلقه قیمت زنده: هر چند ثانیه یک بار کندل آخر را تکان می‌دهد
suspend fun ChartState.runLoop() {
    var lastHist = System.currentTimeMillis()
    var lastDollarAt = 0L; var wasDown = false
    while (true) {
        val nowMs = System.currentTimeMillis()
        val now = nowMs / 1000
        try {
            val p = withContext(Dispatchers.IO) { OunceSource.live() }
            applyTick(p, now); if (wasDown) { wasDown = false; lastHist = 0L }
            status = "زنده"
            lastUpdate = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(nowMs))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            status = "قطع: " + (e.message ?: "خطا"); wasDown = true
        }
        if (now - lastDollarAt >= maxOf(10, store.intervalSec)) {
            lastDollarAt = now
            refreshAll(now)
        }
        if (nowMs - lastHist > 120000) {
            lastHist = nowMs
            loadHistory()
        }
        rebuild()
        delay(store.intervalSec * 1000L)
    }
}

