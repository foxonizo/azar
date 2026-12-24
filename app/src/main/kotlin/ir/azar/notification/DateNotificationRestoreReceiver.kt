package ir.azar.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import ir.azar.AzarApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Runs when the user swipes the persistent date card away. Android 13+ lets the
 * user dismiss a foreground-service notification and Android 14+ allows it even
 * with `setOngoing(true)`, so this receiver re-posts the card immediately (and
 * asks the foreground service to re-attach it) while the setting is enabled.
 */
class DateNotificationRestoreReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DateNotification.ACTION_RESTORE) return
        val appContext = context.applicationContext
        val container = (appContext as AzarApp).container
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val enabled = container.settingsRepository.settings.first().dateNotificationEnabled
                if (enabled) {
                    container.dateNotification.update()
                    // Best effort: starting a foreground service from the
                    // background may be restricted on some Android versions, but
                    // the direct update above has already restored the card.
                    DateNotificationService.start(appContext)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
