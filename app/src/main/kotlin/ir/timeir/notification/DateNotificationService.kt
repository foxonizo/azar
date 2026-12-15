package ir.timeir.notification

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import ir.timeir.TimeIrApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Lightweight foreground service whose only job is to own the ongoing date
 * notification.
 *
 * A plain notification (even `setOngoing`) is removed when the task is
 * dismissed from the recent-tasks list on many launchers/OEM ROMs. Since the
 * date must stay visible until the user force-stops the app, the notification
 * is posted as this service's foreground notification and the service is
 * declared with `android:stopWithTask="false"`, so swiping the task away does
 * not stop it.
 *
 * The service has no wake lock, no polling and no timers: it starts the date
 * notification once, keeps it current through normal [DateNotification.update]
 * calls, and otherwise sleeps.
 */
class DateNotificationService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var updateJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val container = (application as TimeIrApp).container
        // A foreground service must show its notification immediately; post a
        // static placeholder and fill in the summary right after.
        startAsForeground(container.dateNotification.placeholder())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val container = (application as TimeIrApp).container
        updateJob?.cancel()
        updateJob = scope.launch {
            container.dateNotification.update()
        }
        // START_STICKY: if the OS reclaims the service it is restarted (with a
        // null intent) and re-posts the notification.
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun startAsForeground(notification: android.app.Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                DateNotification.ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(DateNotification.ID, notification)
        }
    }

    companion object {
        /** Starts the service when notifications are enabled; ignores background restrictions. */
        fun start(context: Context) {
            val intent = Intent(context, DateNotificationService::class.java)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, DateNotificationService::class.java))
        }
    }
}
