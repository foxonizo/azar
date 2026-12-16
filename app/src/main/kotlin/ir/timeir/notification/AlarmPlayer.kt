package ir.timeir.notification

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import ir.timeir.R

/**
 * Plays the user's chosen ringing-alarm sound. Alarms are deliberately
 * separate from notifications: an alarm rings through the alarm audio stream
 * (looping until stopped or until [MAX_RING_MS] passes), while a notification
 * stays silent on its own dedicated channel and only tells the user what
 * happened. Everything is wrapped in `runCatching` so a missing/unreadable
 * ringtone URI can never crash a reminder broadcast; the system alarm sound is
 * used as a fallback.
 */
object AlarmPlayer {

    /** Safety stop for a forgotten ringing alarm (2 minutes). */
    const val MAX_RING_MS = 120_000L

    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var ringtone: Ringtone? = null
    private val stopRunnable = Runnable { stop() }

    /** The URI that should actually be played for [soundUri] (empty = default alarm). */
    fun resolveUri(context: Context, soundUri: String): Uri {
        val fallback = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI
        if (soundUri.isBlank()) return fallback
        return runCatching { Uri.parse(soundUri) }.getOrNull() ?: fallback
    }

    /** Human-readable name of the chosen alarm sound for the Settings row. */
    fun soundTitle(context: Context, soundUri: String): String {
        if (soundUri.isBlank()) return context.getString(R.string.settings_alarm_sound_default)
        val uri = resolveUri(context, soundUri)
        val title = runCatching { RingtoneManager.getRingtone(context, uri)?.getTitle(context) }.getOrNull()
        if (!title.isNullOrBlank()) return title
        val fallbackTitle = runCatching {
            RingtoneManager.getRingtone(context, resolveUri(context, "")).getTitle(context)
        }.getOrNull()
        return fallbackTitle?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.settings_alarm_sound_default)
    }

    /**
     * Starts ringing [soundUri] on the alarm stream, replacing any alarm that is
     * already ringing. Returns true when playback started.
     */
    fun play(
        context: Context,
        soundUri: String,
        maxDurationMs: Long = MAX_RING_MS,
        volume: Float = 1f,
    ): Boolean {
        stop()
        val appContext = context.applicationContext
        val level = volume.coerceIn(0f, 1f)
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        fun startMediaPlayer(uri: Uri): Boolean = runCatching {
            val mp = MediaPlayer()
            mp.setAudioAttributes(attributes)
            mp.setDataSource(appContext, uri)
            mp.isLooping = true
            mp.prepare()
            mp.setVolume(level, level)
            mp.start()
            player = mp
            true
        }.getOrElse {
            runCatching { player?.release() }
            player = null
            false
        }

        val started = startMediaPlayer(resolveUri(appContext, soundUri)) ||
            (soundUri.isNotBlank() && startMediaPlayer(resolveUri(appContext, "")))

        if (!started) {
            // Last-resort fallback: system Ringtone (plays once).
            runCatching {
                val uri = resolveUri(appContext, soundUri)
                val tone = RingtoneManager.getRingtone(appContext, uri)
                tone.audioAttributes = attributes
                tone.play()
                ringtone = tone
            }
        }
        handler.removeCallbacks(stopRunnable)
        handler.postDelayed(stopRunnable, maxDurationMs.coerceIn(1_000L, MAX_RING_MS))
        return started || ringtone != null
    }

    /** Stops any ringing alarm and releases its resources. */
    fun stop() {
        handler.removeCallbacks(stopRunnable)
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        runCatching { ringtone?.stop() }
        ringtone = null
    }

    /** Whether an alarm is currently ringing (used by tests and the UI). */
    fun isRinging(): Boolean = runCatching { player?.isPlaying == true }.getOrDefault(false) ||
        runCatching { ringtone?.isPlaying == true }.getOrDefault(false)
}
