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
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            dateNotificationEnabled = prefs[Keys.DATE_NOTIFICATION] ?: true,
            onboardingCompleted = prefs[Keys.ONBOARDING] ?: false,
        )
    }

    suspend fun setOnboardingCompleted() = edit { it[Keys.ONBOARDING] = true }

    suspend fun setThemeMode(mode: ThemeMode) = edit { it[Keys.THEME] = mode.name }

    suspend fun setDateNotificationEnabled(enabled: Boolean) =
        edit { it[Keys.DATE_NOTIFICATION] = enabled }

    private suspend fun edit(transform: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.settingsDataStore.edit(transform)
    }
}
