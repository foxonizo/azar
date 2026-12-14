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
        // Ignore spoofed broadcasts: only the system actions we declare and our
        // own midnight alarm are allowed to trigger rescheduling work.
        if (intent.action !in HANDLED_ACTIONS) return
        val container = (context.applicationContext as TimeIrApp).container
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                container.refreshDerivedState()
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
            AlarmScheduler.ACTION_MIDNIGHT,
            // API 31+: the user granted/revoked exact-alarm access, so the
            // prayer alarms must be re-created as exact or inexact.
            AlarmScheduler.ACTION_EXACT_ALARM_STATE_CHANGED,
        )
    }
}
