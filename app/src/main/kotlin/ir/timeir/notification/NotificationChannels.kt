package ir.timeir.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import ir.timeir.R

/**
 * Creates the app's notification channels. Channel creation is idempotent and
 * safe to call from any entry point (app start, receivers, service).
 */
object NotificationChannels {

    const val AZAN = "azan"
    const val DATE = "date"

    fun ensure(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)

        val azan = NotificationChannel(
            AZAN,
            context.getString(R.string.azan_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.azan_channel_desc)
            // Sound is played by AzanService; the channel itself stays silent so
            // the per-prayer sound choice (azan/beep/silent) is honored.
            setSound(null, null)
            enableVibration(false)
        }
        manager.createNotificationChannel(azan)

        val date = NotificationChannel(
            DATE,
            context.getString(R.string.date_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = context.getString(R.string.date_channel_desc)
            setSound(null, null)
            enableVibration(false)
        }
        manager.createNotificationChannel(date)
    }
}
