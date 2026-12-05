package com.example.chartmesi
import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt

// Background check every 15 minutes: runs the same analysis as the Analysis button
// and shows a notification when the direction strength is above AlertCheck.LIMIT
class AlertWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        try {
            val conf = AlertCheck.strength(applicationContext)
            if (conf != null && abs(conf) > AlertCheck.LIMIT) {
                AlertCheck.notifyUser(applicationContext, conf)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // ignore: the next run will try again
        }
        return Result.success()
    }

    companion object {
        // Safe to call on every app start: KEEP means the existing job is not replaced
        fun schedule(ctx: Context) {
            val cons = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<AlertWorker>(15, TimeUnit.MINUTES)
                .setConstraints(cons)
                .build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
                "conf_alert",
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }

        // Android 13 and newer need the user to allow notifications
        fun askPermission(a: Activity) {
            if (Build.VERSION.SDK_INT < 33) return
            val ok = ContextCompat.checkSelfPermission(a, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            if (ok) return
            ActivityCompat.requestPermissions(a, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 77)
        }
    }
}

object AlertCheck {
    // 0.7 means 70 percent direction strength
    const val LIMIT = 0.7
    private const val CHANNEL = "conf_alert"

    // Same voting as runAnalysis, but returns the strength number
    // between -1 (all down) and 1 (all up). Null if there is no data
    suspend fun strength(ctx: Context): Double? {
        val store = Store(ctx)
        DollarArchive.init(ctx)
        AutoBubble.init(ctx)
        val state = ChartState(store)
        val now = System.currentTimeMillis() / 1000
        val p = withContext(Dispatchers.IO) { OunceSource.live() }
        state.ounce = p
        state.refreshAll(now)
        state.loadHistory()
        state.applyTick(p, now)
        state.rebuild()
        if (state.dollar <= 0.0 || state.shown.isEmpty()) return null
        val hub = ChannelHub()
        var upS = 0.0
        var downS = 0.0
        for (t in Tf.values()) {
            if (t.name !in state.shownTfs && t != state.tf) continue
            val c = state.candlesFor(t)
            val res = analyzeTf(hub, c, t.seconds)
            val w = tfWeight(t.seconds)
            for (v in res.votes) {
                if (v.score > 0) upS += v.score * w
                else if (v.score < 0) downS -= v.score * w
            }
        }
        val sum = upS + downS
        if (sum == 0.0) return null
        return (upS - downS) / sum
    }

    // The same direction is not repeated within 2 hours
    @SuppressLint("MissingPermission")
    fun notifyUser(ctx: Context, conf: Double) {
        if (Build.VERSION.SDK_INT >= 33) {
            val ok = ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            if (!ok) return
        }
        val sp = ctx.getSharedPreferences("alert_state", Context.MODE_PRIVATE)
        val dir = if (conf > 0) 1 else -1
        val nowMs = System.currentTimeMillis()
        if (sp.getInt("dir", 0) == dir && nowMs - sp.getLong("at", 0L) < 2 * 3600 * 1000L) return
        sp.edit().putInt("dir", dir).putLong("at", nowMs).apply()

        if (Build.VERSION.SDK_INT >= 26) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Analysis alert", NotificationManager.IMPORTANCE_HIGH)
            )
        }
        val open = Intent(ctx, ChartActivity::class.java)
        val pi = PendingIntent.getActivity(
            ctx, 0, open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val pct = (abs(conf) * 100).roundToInt()
        val title = if (dir == 1) "هشدار: تحلیل صعودی" else "هشدار: تحلیل نزولی"
        val text = "قدرت جهت " + pct + " درصد. برنامه را باز کن و دکمه تحلیل را بزن"
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        NotificationManagerCompat.from(ctx).notify(1001, n)
    }
}