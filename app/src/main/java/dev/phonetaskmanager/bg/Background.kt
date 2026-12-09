package dev.phonetaskmanager.bg

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.TrafficStats
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.phonetaskmanager.MainActivity
import dev.phonetaskmanager.R
import dev.phonetaskmanager.core.AlertKind
import dev.phonetaskmanager.core.AlertLogic
import dev.phonetaskmanager.core.HistPoint
import dev.phonetaskmanager.data.AlertStore
import dev.phonetaskmanager.data.BatteryReader
import dev.phonetaskmanager.data.BatterySnapshot
import dev.phonetaskmanager.data.HistoryStore
import dev.phonetaskmanager.data.MemoryReader
import dev.phonetaskmanager.data.StorageReader
import dev.phonetaskmanager.widget.PulseWidget
import dev.phonetaskmanager.widget.WidgetData
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * The work the app does while it is closed: every 15 minutes (sooner when an alert is close) it saves a
 * reading for the History page, checks the battery alerts and refreshes the home screen widget.
 */
object Background {
    private const val PERIODIC = "pulse-periodic"
    private const val SOON = "pulse-soon"
    const val CHANNEL = "battery-alerts"

    /** Starts the 15-minute check if it isn't running. Safe to call any time. */
    fun ensureScheduled(context: Context) {
        val req = PeriodicWorkRequestBuilder<PulseWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    /** Runs one check right away, e.g. after the alert settings change. */
    fun checkNow(context: Context) = scheduleSoon(context, 0L)

    fun scheduleSoon(context: Context, delayMs: Long) {
        val req = OneTimeWorkRequestBuilder<PulseWorker>().setInitialDelay(delayMs, TimeUnit.MILLISECONDS).build()
        WorkManager.getInstance(context).enqueueUniqueWork(SOON, ExistingWorkPolicy.REPLACE, req)
    }

    fun cancelSoon(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(SOON)
    }

    /** Reads everything once, saves it, checks alerts and refreshes the widget. */
    fun runCheck(context: Context) {
        val app = context.applicationContext
        val now = System.currentTimeMillis()
        val bat = BatteryReader(app).read()
        val mem = runCatching { MemoryReader(app).read() }.getOrNull()
        val storage = runCatching { StorageReader(app).read() }.getOrNull()

        HistoryStore.record(app, pointFrom(now, bat, mem?.usedFraction?.toFloat() ?: 0f))

        val settings = AlertStore.settings(app)
        val (fire, memory) = AlertLogic.evaluate(
            settings, AlertStore.memory(app), bat.levelPercent, bat.isCharging, bat.temperatureC, now,
        )
        AlertStore.saveMemory(app, memory)
        fire.forEach { notify(app, it, bat) }

        val soon = AlertLogic.nextCheckDelayMs(settings, bat.levelPercent, bat.isCharging, bat.temperatureC)
        if (soon != null) scheduleSoon(app, soon)

        PulseWidget.update(
            app,
            WidgetData(
                batteryPct = bat.levelPercent,
                charging = bat.isCharging,
                tempC = bat.temperatureC,
                memFraction = mem?.usedFraction ?: 0.0,
                memUsedBytes = mem?.usedBytes ?: 0,
                storageFraction = storage?.usedFraction ?: 0.0,
                storageFreeBytes = storage?.freeBytes ?: 0,
                updatedMs = now,
            ),
        )
    }

    fun pointFrom(now: Long, bat: BatterySnapshot, memUsed: Float) = HistPoint(
        t = now,
        battery = bat.levelPercent,
        charging = bat.isCharging,
        tempC = bat.temperatureC?.toFloat(),
        memUsed = memUsed,
        rx = TrafficStats.getTotalRxBytes(),
        tx = TrafficStats.getTotalTxBytes(),
        mobileRx = TrafficStats.getMobileRxBytes(),
        mobileTx = TrafficStats.getMobileTxBytes(),
    )

    // ------------------------------------------------------------ Notifications

    fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Battery alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Charge level, low battery and battery heat alerts"
                },
            )
        }
    }

    @android.annotation.SuppressLint("MissingPermission")
    fun notify(context: Context, kind: AlertKind, bat: BatterySnapshot, test: Boolean = false) {
        if (!canNotify(context)) return
        ensureChannel(context)
        val temp = bat.temperatureC?.let { String.format(Locale.US, "%.0f°C", it) } ?: "hot"
        val (title, body) = when (kind) {
            AlertKind.Charged -> "Charged to ${bat.levelPercent}%" to "Unplug now to go easy on your battery."
            AlertKind.Low -> "Battery at ${bat.levelPercent}%" to "Time to find a charger, or turn on Battery Saver."
            AlertKind.Hot -> "Battery is running hot: $temp" to "Let it cool down: unplug it, close games and the camera, and take off the case."
        }
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_pulse)
            .setColor(0xFF14B8A6.toInt())
            .setContentTitle(if (test) "Test: $title" else title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(kind.ordinal + 1, n) }
    }
}

class PulseWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        runCatching { Background.runCheck(applicationContext) }
        return Result.success()
    }
}
