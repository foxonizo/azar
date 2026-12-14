package ir.timeir.alarm

import android.app.Notification
import android.app.PendingIntent
import android.annotation.SuppressLint
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import ir.timeir.R
import ir.timeir.domain.format.DateFormatters
import ir.timeir.domain.prayer.PrayerType
import ir.timeir.notification.NotificationChannels
import java.time.Instant
import java.time.ZoneId

/**
 * Builds and posts the azan notification (high importance, on the dedicated
 * azan channel). Shared by the silent path (receiver) and the foreground
 * service (which adds a "stop" action).
 */
object AzanNotifier {

    const val ID = 2001

    // canPost() checks POST_NOTIFICATIONS/notification settings, and notify() is
    // additionally wrapped in runCatching, so the platform call cannot crash us.
    @SuppressLint("MissingPermission")
    fun notify(context: Context, prayer: PrayerType, triggerAt: Long, stopAction: PendingIntent?) {
        NotificationChannels.ensure(context)
        if (!NotificationChannels.canPost(context)) return
        val notification = build(context, prayer, triggerAt, stopAction).build()
        runCatching { NotificationManagerCompat.from(context).notify(ID, notification) }
    }

    fun build(
        context: Context,
        prayer: PrayerType,
        triggerAt: Long,
        stopAction: PendingIntent?,
    ): NotificationCompat.Builder {
        val time = Instant.ofEpochMilli(triggerAt).atZone(IRAN_ZONE)
        val builder = NotificationCompat.Builder(context, NotificationChannels.AZAN)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.azan_notification_title))
            .setContentText(
                context.getString(
                    R.string.azan_notification_body,
                    prayer.persianName,
                    DateFormatters.time(time.hour, time.minute),
                ),
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
        if (stopAction != null) {
            builder.addAction(0, context.getString(R.string.azan_stop), stopAction)
        }
        return builder
    }
}

/** Iran is on fixed UTC+3:30 (no DST since 2022). */
val IRAN_ZONE: ZoneId = ZoneId.of("Asia/Tehran")
