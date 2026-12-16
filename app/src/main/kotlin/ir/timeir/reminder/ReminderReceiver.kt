package ir.timeir.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import ir.timeir.AzarApp
import ir.timeir.domain.planner.ReminderKind
import ir.timeir.notification.AlarmPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Receives fired reminder alarms and the "done" action of a task reminder.
 * Both re-validate against the stored planner data before doing anything, so a
 * stale alarm for a deleted or completed task never posts a notification.
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as AzarApp).container
        when (intent.action) {
            ReminderScheduler.ACTION_REMINDER -> {
                val kind = intent.getStringExtra(ReminderScheduler.EXTRA_KIND)
                    ?.let { runCatching { ReminderKind.valueOf(it) }.getOrNull() } ?: return
                val itemId = intent.getStringExtra(ReminderScheduler.EXTRA_ITEM_ID) ?: return
                val date = parseReminderDate(intent.getStringExtra(ReminderScheduler.EXTRA_DATE)) ?: return
                val pending = goAsync()
                CoroutineScope(Dispatchers.Default).launch {
                    try {
                        container.reminderDelivery.deliver(kind, itemId, date)
                        container.refreshDerivedState()
                    } finally {
                        pending.finish()
                    }
                }
            }

            ACTION_STOP_ALARM -> {
                AlarmPlayer.stop()
            }

            ACTION_MARK_DONE -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
                val pending = goAsync()
                CoroutineScope(Dispatchers.Default).launch {
                    try {
                        container.reminderDelivery.markTaskDone(taskId)
                        container.refreshDerivedState()
                    } finally {
                        pending.finish()
                    }
                }
            }

            ACTION_PERIOD_CHECK_YES, ACTION_PERIOD_CHECK_NO -> {
                val date = parseReminderDate(intent.getStringExtra(EXTRA_PERIOD_DATE)) ?: return
                val started = intent.action == ACTION_PERIOD_CHECK_YES
                val pending = goAsync()
                CoroutineScope(Dispatchers.Default).launch {
                    try {
                        container.reminderDelivery.respondToPeriodCheck(date, started)
                        container.refreshDerivedState()
                    } finally {
                        pending.finish()
                    }
                }
            }

            else -> return
        }
    }

    companion object {
        const val ACTION_MARK_DONE = "ir.timeir.action.MARK_TASK_DONE"
        const val ACTION_STOP_ALARM = "ir.timeir.action.STOP_ALARM"
        const val EXTRA_TASK_ID = "extra_task_id"

        /** "Yes" / "No" actions of the period check-in notification. */
        const val ACTION_PERIOD_CHECK_YES = "ir.timeir.action.PERIOD_CHECK_YES"
        const val ACTION_PERIOD_CHECK_NO = "ir.timeir.action.PERIOD_CHECK_NO"
        const val EXTRA_PERIOD_DATE = "extra_period_date"
    }
}
