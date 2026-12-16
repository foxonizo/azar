package ir.timeir.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ir.timeir.backup.BackupSummary
import ir.timeir.data.AppSettings
import ir.timeir.di.AppContainer
import ir.timeir.domain.city.City
import ir.timeir.ui.theme.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    private val settingsRepository = container.settingsRepository

    val settings: StateFlow<AppSettings> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    fun setTheme(mode: ThemeMode) = launch { settingsRepository.setThemeMode(mode) }

    /**
     * Stores the date-notification switch. [ir.timeir.MainActivity] keeps the
     * foreground service in sync with the setting, which is what starts/stops
     * the actual ongoing notification.
     */
    fun setDateNotification(enabled: Boolean) = launch {
        settingsRepository.setDateNotificationEnabled(enabled)
    }

    fun setWorkLogReminder(enabled: Boolean) = launch {
        settingsRepository.setWorkLogReminderEnabled(enabled)
        container.refreshDerivedState()
    }

    fun setAlarmSoundUri(uri: String) = launch {
        settingsRepository.setAlarmSoundUri(uri)
    }

    fun setAlarmVolume(volume: Float) = launch {
        settingsRepository.setAlarmVolume(volume)
    }

    fun setPrayerTimesEnabled(enabled: Boolean) = launch {
        settingsRepository.setPrayerTimesEnabled(enabled)
    }

    fun setPrayerCity(cityId: String) = launch {
        settingsRepository.setPrayerCityId(cityId)
    }

    /** Master switch of the women's health feature; re-arms/cancels its reminders. */
    fun setWomenHealthEnabled(enabled: Boolean) = launch {
        settingsRepository.setWomenHealthEnabled(enabled)
        container.refreshDerivedState()
    }

    fun setPeriodReminder(enabled: Boolean) = launch {
        settingsRepository.setPeriodReminderEnabled(enabled)
        container.refreshDerivedState()
    }

    fun setPmsReminder(enabled: Boolean) = launch {
        settingsRepository.setPmsReminderEnabled(enabled)
        container.refreshDerivedState()
    }

    fun setFertilityReminder(enabled: Boolean) = launch {
        settingsRepository.setFertilityReminderEnabled(enabled)
        container.refreshDerivedState()
    }

    /** Applies an extra font-size multiplier (1 = normal) across all Compose UI. */
    fun setFontScale(scale: Float) = launch { settingsRepository.setFontScale(scale) }

    /** Switches to the higher-contrast color scheme. */
    fun setHighContrast(enabled: Boolean) = launch { settingsRepository.setHighContrast(enabled) }

    /** Stores the calendar widget opacity and refreshes home-screen widgets. */
    fun setCalendarWidgetAlpha(alpha: Float) = launch {
        settingsRepository.setCalendarWidgetAlpha(alpha)
        container.refreshDerivedState()
    }

    fun exportBackup(uri: Uri, onResult: (Result<BackupSummary>) -> Unit) = launch {
        onResult(container.backupManager.exportTo(uri))
    }

    fun importBackup(uri: Uri, onResult: (Result<BackupSummary>) -> Unit) = launch {
        onResult(container.backupManager.importFrom(uri))
    }

    fun restartAfterImport() = container.backupManager.restartApp()

    /** City list for the picker, filtered by [query]. */
    fun searchCities(query: String): List<City> =
        if (query.isBlank()) container.citiesRepository.all() else container.citiesRepository.search(query)

    /** Persian name of the configured city, or an empty string when unknown. */
    fun cityName(cityId: String): String = container.citiesRepository.findById(cityId)?.name.orEmpty()

    /** Posts an immediate test reminder; returns false when notifications are blocked. */
    fun sendTestReminder(): Boolean = container.sendTestReminder()

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
