package ir.timeir.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import ir.timeir.TimeIrApp
import ir.timeir.notification.DateNotificationService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Runs on BOOT_COMPLETED, TIME_SET, TIMEZONE_CHANGED, DATE_CHANGED,
 * MY_PACKAGE_REPLACED, the daily midnight alarm and exact-alarm permission
 * changes. Re-schedules reminders, refreshes the persistent date notification
 * and updates the widgets. After a reboot it also restarts the small foreground
 * service that owns the date notification.
 */
class MaintenanceReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        // Ignore spoofed broadcasts: only the system actions we declare and our
        // own midnight alarm are allowed to trigger rescheduling work.
        if (intent.action !in HANDLED_ACTIONS) return
        val container = (context.applicationContext as TimeIrApp).container
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                container.refreshDerivedState()
                val rebooted = intent.action == Intent.ACTION_BOOT_COMPLETED ||
                    intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
                if (rebooted && container.settingsRepository.settings.first().dateNotificationEnabled) {
                    DateNotificationService.start(context)
                }
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val HANDLED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            ReminderScheduler.ACTION_MIDNIGHT,
            // API 31+: the user granted or revoked exact-alarm access, so
            // reminders must be re-created as exact or inexact alarms.
            ReminderScheduler.ACTION_EXACT_ALARM_STATE_CHANGED,
        )
    }
}
