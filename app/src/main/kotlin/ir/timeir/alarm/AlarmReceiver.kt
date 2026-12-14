package ir.timeir.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import ir.timeir.TimeIrApp
import ir.timeir.data.SoundChoice
import ir.timeir.domain.prayer.PrayerType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Fired by a scheduled prayer alarm. Shows the azan notification (starting a
 * foreground service when a sound must be played) and re-schedules the next
 * window of alarms.
 */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AlarmScheduler.ACTION_ALARM_FIRED) return

        val prayer = intent.getStringExtra(AlarmScheduler.EXTRA_PRAYER)
            ?.let { runCatching { PrayerType.valueOf(it) }.getOrNull() } ?: return
        val triggerAt = intent.getLongExtra(AlarmScheduler.EXTRA_TRIGGER_AT, 0L)
        val sound = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND)
            ?.let { runCatching { SoundChoice.valueOf(it) }.getOrNull() } ?: SoundChoice.AZAN
        val volume = intent.getIntExtra(AlarmScheduler.EXTRA_VOLUME, 100)

        if (sound == SoundChoice.SILENT) {
            AzanNotifier.notify(context, prayer, triggerAt, null)
        } else {
            val serviceIntent = Intent(context, AzanService::class.java).apply {
                action = AzanService.ACTION_SHOW
                putExtra(AlarmScheduler.EXTRA_PRAYER, prayer.name)
                putExtra(AlarmScheduler.EXTRA_TRIGGER_AT, triggerAt)
                putExtra(AlarmScheduler.EXTRA_SOUND, sound.name)
                putExtra(AlarmScheduler.EXTRA_VOLUME, volume)
            }
            // minSdk is 26, so startForegroundService is always available.
            context.startForegroundService(serviceIntent)
        }

        reschedule(context)
    }

    /**
     * After a prayer fires, the "next prayer" shown in the ongoing date
     * notification and in the widgets is stale, so refresh everything.
     */
    private fun reschedule(context: Context) {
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
}
