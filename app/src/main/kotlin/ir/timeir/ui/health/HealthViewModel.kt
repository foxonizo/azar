package ir.timeir.ui.health

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ir.timeir.di.AppContainer
import ir.timeir.domain.health.HealthData
import ir.timeir.domain.health.HealthLog
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * State holder for the women's health tracker. Exposes the stored logs/profile
 * as a [StateFlow] and the master switch so both the health screen and the
 * calendar can show cycle marks only while the feature is enabled.
 *
 * Every mutation refreshes the derived state, which re-arms the cycle
 * reminders and updates the ongoing notification/widgets.
 */
class HealthViewModel(private val container: AppContainer) : ViewModel() {

    private val repository = container.healthRepository
    private val settingsRepository = container.settingsRepository

    val data: StateFlow<HealthData> =
        repository.data.stateIn(viewModelScope, SharingStarted.Eagerly, HealthData())

    val enabled: StateFlow<Boolean> =
        settingsRepository.settings
            .map { it.womenHealthEnabled }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** Saves [log]; an empty log removes that day's entry. */
    fun saveLog(log: HealthLog) = mutate { repository.saveLog(log) }

    /** Removes all data logged for [date]. */
    fun clearLog(date: LocalDate) = mutate { repository.deleteLog(date) }

    /** Updates the default cycle/period lengths (clamped by the domain). */
    fun setProfile(cycleLength: Int, periodLength: Int) = mutate {
        repository.setProfile(cycleLength, periodLength)
    }

    private fun mutate(block: suspend () -> Unit) {
        viewModelScope.launch {
            block()
            container.refreshDerivedState()
        }
    }
}
