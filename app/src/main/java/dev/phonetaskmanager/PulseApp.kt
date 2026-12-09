package dev.phonetaskmanager

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import dev.phonetaskmanager.bg.Background
import dev.phonetaskmanager.widget.PulseWidget
import java.util.concurrent.Executors

/**
 * Keeps the home screen widget in step with the phone while the app's process is running (it starts
 * whenever the app, the widget or a background check runs, and Android keeps it a while after).
 * Android 8+ doesn't let apps hear these system events while they're not running, so this is a bonus on
 * top of the scheduled refreshes, not a replacement for them.
 */
class PulseApp : Application() {

    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "widget-refresh").apply { isDaemon = true } }

    override fun onCreate() {
        super.onCreate()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        runCatching { ContextCompat.registerReceiver(this, events, filter, ContextCompat.RECEIVER_NOT_EXPORTED) }
    }

    private val events = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val app = context.applicationContext
            val needed = when (intent.action) {
                // Plugged in or out: the bolt and the numbers should change at once.
                Intent.ACTION_POWER_CONNECTED, Intent.ACTION_POWER_DISCONNECTED -> true
                // Screen on or unlocked: catch up if the widget is more than half a minute old.
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> (PulseWidget.ageMs() ?: Long.MAX_VALUE) > 30_000L
                // Battery level or charging state changed (Android also sends this for small voltage and
                // temperature changes, so redraw only when what the widget shows would change).
                Intent.ACTION_BATTERY_CHANGED -> {
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                    val pct = if (level >= 0 && scale > 0) level * 100 / scale else -1
                    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
                    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
                    val shown = PulseWidget.shownBattery()
                    shown != null && pct >= 0 && (shown.first != pct || shown.second != charging)
                }
                else -> false
            }
            if (!needed) return
            worker.execute {
                runCatching { if (PulseWidget.hasWidgets(app)) Background.refreshWidget(app) }
            }
        }
    }
}
