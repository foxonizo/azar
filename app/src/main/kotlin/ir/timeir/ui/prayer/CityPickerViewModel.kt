package ir.timeir.ui.prayer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ir.timeir.di.AppContainer
import ir.timeir.domain.city.City
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CityPickerViewModel(private val container: AppContainer) : ViewModel() {

    private val citiesRepository = container.citiesRepository
    private val settingsRepository = container.settingsRepository

    var query by mutableStateOf("")
        private set

    val currentCityId: StateFlow<String> =
        settingsRepository.settings.map { it.cityId }.stateIn(viewModelScope, SharingStarted.Eagerly, "")

    val results: List<City>
        get() = if (query.isBlank()) citiesRepository.cities else citiesRepository.search(query)

    fun onQueryChanged(value: String) { query = value }

    fun select(city: City) = applyCity(city)

    fun selectNearest(latitude: Double, longitude: Double) {
        applyCity(citiesRepository.nearest(latitude, longitude) ?: return)
    }

    /**
     * Stores the city and immediately re-schedules the azan alarms and refreshes
     * the date notification and widgets, because the prayer times just changed.
     */
    private fun applyCity(city: City) {
        viewModelScope.launch {
            settingsRepository.setCity(city.id)
            container.refreshDerivedState()
        }
    }
}
