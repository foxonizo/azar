package ir.timeir.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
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

    private suspend fun edit(transform: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.settingsDataStore.edit(transform)
    }
}
