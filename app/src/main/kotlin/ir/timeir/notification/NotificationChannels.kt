package ir.timeir.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import ir.timeir.R

/**
 * Creates the app's notification channels. Channel creation is idempotent and
 * safe to call from any entry point (app start, receivers).
 */
object NotificationChannels {

    const val REMINDERS = "reminders"
    const val ALARMS = "alarms"
    /**
     * High-priority, silent channel for the persistent date notification. The
     * id was bumped from "date" so existing installs (whose old channel was
     * stuck at IMPORTANCE_LOW) also get the new top-of-shade ranking.
     */
    const val DATE = "date_priority"
    const val HEALTH = "health"

    /** Old low-importance date channel; deleted on upgrade. */
    private const val LEGACY_DATE = "date"

    /** Channel id used by the removed azan feature; deleted on upgrade. */
    private const val LEGACY_AZAN = "azan"

    /**
     * Whether posting notifications is currently allowed: the runtime permission
     * on Android 13+, and the user-level notification toggle on older versions.
     * Every notification path checks this before calling `notify`.
     */
    fun canPost(context: Context): Boolean {
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun ensure(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)

        val reminders = NotificationChannel(
            REMINDERS,
            context.getString(R.string.reminder_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.reminder_channel_desc)
        }
        manager.createNotificationChannel(reminders)

        // Ringing alarms are a separate concept from notifications: the chosen
        // alarm sound is played by AlarmPlayer on the alarm audio stream, so this
        // channel itself stays silent while still showing a heads-up reminder
        // card with the stop action.
        val alarms = NotificationChannel(
            ALARMS,
            context.getString(R.string.alarm_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.alarm_channel_desc)
            setSound(null, null)
        }
        manager.createNotificationChannel(alarms)

        // High importance puts the ongoing date card at the top of the shade
        // (above ordinary notifications). Sound/vibration are disabled and the
        // notification is posted silent + onlyAlertOnce, so this ranking does
        // not turn it into a noisy alert.
        val date = NotificationChannel(
            DATE,
            context.getString(R.string.date_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.date_channel_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(date)

        val health = NotificationChannel(
            HEALTH,
            context.getString(R.string.health_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.health_channel_desc)
        }
        manager.createNotificationChannel(health)

        manager.deleteNotificationChannel(LEGACY_AZAN)
        manager.deleteNotificationChannel(LEGACY_DATE)
    }
}
