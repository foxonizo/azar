package ir.azar.notification

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import ir.azar.AzarApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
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
 * To keep the card at the top of the shade (especially on Samsung One UI, which
 * orders notifications by recency within a priority tier), the notification is
 * re-posted with a fresh ranking timestamp every minute and whenever the screen
 * turns on / the user unlocks the phone. The channel is silent and the card is
 * `onlyAlertOnce`, so these bumps never make a sound or show a heads-up.
 *
 * The service has no wake lock and no polling of user data: it starts the date
 * notification once, keeps it current through normal [DateNotification.update]
 * calls, and otherwise sleeps.
 */
class DateNotificationService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var updateJob: Job? = null
    private var tickerJob: Job? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> refreshNow()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val container = (application as AzarApp).container
        // A foreground service must show its notification immediately; post a
        // static placeholder and fill in the summary right after.
        startAsForeground(container.dateNotification.placeholder())
        registerScreenReceiver()
        startRankRefreshLoop()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        refreshNow()
        // START_STICKY: if the OS reclaims the service it is restarted (with a
        // null intent) and re-posts the notification.
        return START_STICKY
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(screenReceiver) }
        scope.cancel()
        super.onDestroy()
    }

    private fun refreshNow() {
        val container = (application as AzarApp).container
        updateJob?.cancel()
        updateJob = scope.launch {
            container.dateNotification.update()
        }
    }

    private fun startRankRefreshLoop() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (isActive) {
                delay(RANK_REFRESH_INTERVAL_MS)
                refreshNow()
            }
        }
    }

    private fun registerScreenReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        // Both actions are protected system broadcasts, so an exported receiver
        // only ever receives them from the OS.
        runCatching {
            ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
        }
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
        /**
         * How often the card's ranking timestamp is refreshed. One minute keeps
         * it within the top one or two cards without noticeable battery cost.
         */
        const val RANK_REFRESH_INTERVAL_MS = 60_000L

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
