package ir.timeir.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import ir.timeir.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

/** The full, persisted user configuration. */
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dateNotificationEnabled: Boolean = true,
    val onboardingCompleted: Boolean = false,
    /** Whether the prayer-times screen is offered in the bottom menu. */
    val prayerTimesEnabled: Boolean = true,
    /** Id of the city used for prayer times, see `assets/cities.json`. */
    val prayerCityId: String = "tehran",
    /** Whether the evening "no work logged today" nudge is armed. */
    val workLogReminderEnabled: Boolean = true,
    /**
     * URI string of the alarm sound chosen in system settings. Empty means the
     * system default alarm sound (`Settings.System.DEFAULT_ALARM_ALERT_URI`).
     */
    val alarmSoundUri: String = "",
    /** Playback volume of ringing alarms, 0f..1f. */
    val alarmVolume: Float = 1f,
    /** Optional 4-digit PIN protecting locked journal entries (empty = not set yet). */
    val journalPin: String = "",
    /** Whether the women's health (cycle tracking) feature is enabled. */
    val womenHealthEnabled: Boolean = false,
    /** Cycle reminder switches; only used while [womenHealthEnabled] is true. */
    val periodReminderEnabled: Boolean = true,
    val pmsReminderEnabled: Boolean = true,
    val fertilityReminderEnabled: Boolean = true,
    /** Optional extra text-size multiplier (1 = normal) for easier reading. */
    val fontScale: Float = 1f,
    /** Stronger foreground/background contrast for low-vision users. */
    val highContrast: Boolean = false,
    /** Background opacity (0.2..1) of the transparent cute calendar widget. */
    val calendarWidgetAlpha: Float = 0.82f,
)

/**
 * Persists user settings in a Preferences DataStore and exposes them as a
 * single [Flow] of [AppSettings].
 */
class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val DATE_NOTIFICATION = booleanPreferencesKey("date_notification_enabled")
        val ONBOARDING = booleanPreferencesKey("onboarding_completed")
        val PRAYER_ENABLED = booleanPreferencesKey("prayer_times_enabled")
        val PRAYER_CITY = stringPreferencesKey("prayer_city_id")
        val WORK_LOG_REMINDER = booleanPreferencesKey("work_log_reminder_enabled")
        val ALARM_SOUND = stringPreferencesKey("alarm_sound_uri")
        val ALARM_VOLUME = floatPreferencesKey("alarm_volume")
        val JOURNAL_PIN = stringPreferencesKey("journal_pin")
        val WOMEN_HEALTH = booleanPreferencesKey("women_health_enabled")
        val PERIOD_REMINDER = booleanPreferencesKey("period_reminder_enabled")
        val PMS_REMINDER = booleanPreferencesKey("pms_reminder_enabled")
        val FERTILITY_REMINDER = booleanPreferencesKey("fertility_reminder_enabled")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val HIGH_CONTRAST = booleanPreferencesKey("high_contrast")
        val CALENDAR_WIDGET_ALPHA = floatPreferencesKey("calendar_widget_alpha")
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            dateNotificationEnabled = prefs[Keys.DATE_NOTIFICATION] ?: true,
            onboardingCompleted = prefs[Keys.ONBOARDING] ?: false,
            prayerTimesEnabled = prefs[Keys.PRAYER_ENABLED] ?: true,
            prayerCityId = prefs[Keys.PRAYER_CITY] ?: "tehran",
            workLogReminderEnabled = prefs[Keys.WORK_LOG_REMINDER] ?: true,
            alarmSoundUri = prefs[Keys.ALARM_SOUND] ?: "",
            alarmVolume = (prefs[Keys.ALARM_VOLUME] ?: 1f).coerceIn(0f, 1f),
            journalPin = prefs[Keys.JOURNAL_PIN] ?: "",
            womenHealthEnabled = prefs[Keys.WOMEN_HEALTH] ?: false,
            periodReminderEnabled = prefs[Keys.PERIOD_REMINDER] ?: true,
            pmsReminderEnabled = prefs[Keys.PMS_REMINDER] ?: true,
            fertilityReminderEnabled = prefs[Keys.FERTILITY_REMINDER] ?: true,
            fontScale = (prefs[Keys.FONT_SCALE] ?: 1f).coerceIn(0.85f, 1.4f),
            highContrast = prefs[Keys.HIGH_CONTRAST] ?: false,
            calendarWidgetAlpha = (prefs[Keys.CALENDAR_WIDGET_ALPHA] ?: 0.82f).coerceIn(0.2f, 1f),
        )
    }

    suspend fun setOnboardingCompleted() = edit { it[Keys.ONBOARDING] = true }

    suspend fun setThemeMode(mode: ThemeMode) = edit { it[Keys.THEME] = mode.name }

    suspend fun setDateNotificationEnabled(enabled: Boolean) =
        edit { it[Keys.DATE_NOTIFICATION] = enabled }

    suspend fun setPrayerTimesEnabled(enabled: Boolean) =
        edit { it[Keys.PRAYER_ENABLED] = enabled }

    suspend fun setPrayerCityId(cityId: String) = edit { it[Keys.PRAYER_CITY] = cityId }

    suspend fun setWorkLogReminderEnabled(enabled: Boolean) =
        edit { it[Keys.WORK_LOG_REMINDER] = enabled }

    suspend fun setAlarmSoundUri(uri: String) = edit { it[Keys.ALARM_SOUND] = uri }

    suspend fun setAlarmVolume(volume: Float) = edit { it[Keys.ALARM_VOLUME] = volume.coerceIn(0f, 1f) }

    suspend fun setJournalPin(pin: String) = edit { it[Keys.JOURNAL_PIN] = pin }

    suspend fun setWomenHealthEnabled(enabled: Boolean) = edit { it[Keys.WOMEN_HEALTH] = enabled }

    suspend fun setPeriodReminderEnabled(enabled: Boolean) = edit { it[Keys.PERIOD_REMINDER] = enabled }

    suspend fun setPmsReminderEnabled(enabled: Boolean) = edit { it[Keys.PMS_REMINDER] = enabled }

    suspend fun setFertilityReminderEnabled(enabled: Boolean) = edit { it[Keys.FERTILITY_REMINDER] = enabled }

    suspend fun setFontScale(scale: Float) = edit { it[Keys.FONT_SCALE] = scale.coerceIn(0.85f, 1.4f) }

    suspend fun setHighContrast(enabled: Boolean) = edit { it[Keys.HIGH_CONTRAST] = enabled }

    suspend fun setCalendarWidgetAlpha(alpha: Float) = edit { it[Keys.CALENDAR_WIDGET_ALPHA] = alpha.coerceIn(0.2f, 1f) }

    private suspend fun edit(transform: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.settingsDataStore.edit(transform)
    }
}
