package ir.timeir.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ir.timeir.data.AppSettings
import ir.timeir.di.AppContainer
import ir.timeir.ui.theme.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    private val settingsRepository = container.settingsRepository
    private val dateNotification = container.dateNotification

    val settings: StateFlow<AppSettings> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    fun setTheme(mode: ThemeMode) = launch { settingsRepository.setThemeMode(mode) }

    fun setDateNotification(enabled: Boolean) = launch {
        settingsRepository.setDateNotificationEnabled(enabled)
        if (enabled) dateNotification.update() else dateNotification.cancel()
    }

    /** Posts an immediate test reminder; returns false when notifications are blocked. */
    fun sendTestReminder(): Boolean = container.sendTestReminder()

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
