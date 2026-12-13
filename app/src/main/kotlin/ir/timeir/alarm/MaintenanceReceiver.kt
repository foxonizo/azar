package ir.timeir.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import ir.timeir.TimeIrApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Runs on BOOT_COMPLETED, TIME_SET, TIMEZONE_CHANGED, DATE_CHANGED,
 * MY_PACKAGE_REPLACED, and the daily midnight alarm. Re-schedules azan alarms,
 * refreshes the persistent date notification and updates the widgets.
 */
class MaintenanceReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as TimeIrApp).container
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                container.alarmScheduler.rescheduleAll()
                container.dateNotification.update()
                container.widgetUpdater.updateAll()
            } finally {
                pending.finish()
            }
        }
    }
}
