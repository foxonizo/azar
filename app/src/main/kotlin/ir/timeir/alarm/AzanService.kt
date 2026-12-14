package ir.timeir.alarm

import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.ServiceCompat
import ir.timeir.R
import ir.timeir.data.SoundChoice
import ir.timeir.domain.prayer.PrayerType
import ir.timeir.notification.NotificationChannels

/**
 * Foreground service (type `mediaPlayback`) that plays the azan/beep audio and
 * shows a high-importance notification with a "stop" action. Used only when a
 * sound must be played reliably; the "silent" choice is posted directly by
 * [AlarmReceiver] without starting a service.
 */
class AzanService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        // The channel must exist before startForeground() posts on it.
        NotificationChannels.ensure(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val prayer = intent?.getStringExtra(AlarmScheduler.EXTRA_PRAYER)
            ?.let { runCatching { PrayerType.valueOf(it) }.getOrNull() } ?: PrayerType.FAJR
        val triggerAt = intent?.getLongExtra(AlarmScheduler.EXTRA_TRIGGER_AT, 0L) ?: 0L
        val sound = intent?.getStringExtra(AlarmScheduler.EXTRA_SOUND)
            ?.let { runCatching { SoundChoice.valueOf(it) }.getOrNull() } ?: SoundChoice.AZAN
        val volume = intent?.getIntExtra(AlarmScheduler.EXTRA_VOLUME, 100) ?: 100

        val stopAction = PendingIntent.getService(
            this, 0,
            Intent(this, AzanService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = AzanNotifier.build(this, prayer, triggerAt, stopAction)
            .setOngoing(true)
            .build()

        // The "mediaPlayback" service type exists from API 29; below that the
        // type argument must be 0 (see ServiceCompat documentation).
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, serviceType)

        play(sound, volume)
        return START_NOT_STICKY
    }

    private fun play(sound: SoundChoice, volumePercent: Int) {
        when (sound) {
            SoundChoice.AZAN -> playAudio(R.raw.azan, volumePercent)
            SoundChoice.BEEP -> playAudio(R.raw.beep, volumePercent)
            SoundChoice.SILENT -> stopSelf()
        }
    }

    private fun playAudio(resId: Int, volumePercent: Int) {
        val player = runCatching { MediaPlayer.create(this, resId) }.getOrNull()
        if (player == null) {
            // Placeholder or missing audio: keep the notification visible a
            // short while, then stop. The app never crashes on a placeholder.
            handler.postDelayed({ stopSelf() }, NOTIFICATION_HOLD_MS)
            return
        }
        mediaPlayer = player
        val volume = (volumePercent.coerceIn(0, 100) / 100f)
        player.setVolume(volume, volume)
        player.setOnCompletionListener { stopSelf() }
        player.setOnErrorListener { _, _, _ -> stopSelf(); true }
        player.start()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        mediaPlayer?.release()
        mediaPlayer = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_SHOW = "ir.timeir.action.AZAN_SHOW"
        const val ACTION_STOP = "ir.timeir.action.AZAN_STOP"
        const val NOTIFICATION_ID = 2001
        private const val NOTIFICATION_HOLD_MS = 30_000L
    }
}
