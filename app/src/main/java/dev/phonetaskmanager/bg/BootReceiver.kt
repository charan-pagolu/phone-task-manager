package dev.phonetaskmanager.bg

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.phonetaskmanager.widget.PulseWidget
import kotlin.concurrent.thread

/** After a restart or an app update, redraw the widget with fresh numbers and restart the background checks. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> Unit
            else -> return
        }
        val pending = goAsync()
        thread {
            try {
                runCatching { Background.ensureScheduled(context) }
                runCatching { if (PulseWidget.hasWidgets(context)) Background.refreshWidget(context) }
            } finally {
                pending.finish()
            }
        }
    }
}
