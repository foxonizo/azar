package ir.timeir.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ir.timeir.data.AppSettings
import ir.timeir.data.SoundChoice
import ir.timeir.di.AppContainer
import ir.timeir.domain.city.City
import ir.timeir.domain.prayer.AsrJuristic
import ir.timeir.domain.prayer.PrayerCalculationMethod
import ir.timeir.domain.prayer.PrayerType
import ir.timeir.ui.theme.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(container: AppContainer) : ViewModel() {

    private val settingsRepository = container.settingsRepository
    private val alarmScheduler = container.alarmScheduler
    private val dateNotification = container.dateNotification
    private val widgetUpdater = container.widgetUpdater

    val settings: StateFlow<AppSettings> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val cities: List<City> = container.citiesRepository.cities

    fun setTheme(mode: ThemeMode) = launch { settingsRepository.setThemeMode(mode) }

    fun setDateNotification(enabled: Boolean) = launch {
        settingsRepository.setDateNotificationEnabled(enabled)
        if (enabled) dateNotification.update() else dateNotification.cancel()
    }

    fun setCity(cityId: String) = launch {
        settingsRepository.setCity(cityId)
        refresh()
    }

    fun setCalculationMethod(method: PrayerCalculationMethod) = launch {
        settingsRepository.setCalculationMethod(method)
        refresh()
    }

    fun setAsrJuristic(asr: AsrJuristic) = launch {
        settingsRepository.setAsrJuristic(asr)
        refresh()
    }

    fun setPrayerEnabled(type: PrayerType, enabled: Boolean) = launch {
        settingsRepository.setPrayerEnabled(type, enabled)
        refresh()
    }

    fun setPrayerSound(type: PrayerType, sound: SoundChoice) = launch {
        settingsRepository.setPrayerSound(type, sound)
        refresh()
    }

    fun setPrayerOffset(type: PrayerType, minutes: Int) = launch {
        settingsRepository.setPrayerOffset(type, minutes)
        refresh()
    }

    fun setPrayerVolume(type: PrayerType, percent: Int) = launch {
        settingsRepository.setPrayerVolume(type, percent)
        refresh()
    }

    private suspend fun refresh() {
        alarmScheduler.rescheduleAll()
        dateNotification.update()
        widgetUpdater.updateAll()
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
