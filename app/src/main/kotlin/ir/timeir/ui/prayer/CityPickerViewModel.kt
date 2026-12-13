package ir.timeir.ui.prayer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ir.timeir.data.SettingsRepository
import ir.timeir.di.AppContainer
import ir.timeir.domain.city.City
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CityPickerViewModel(container: AppContainer) : ViewModel() {

    private val citiesRepository = container.citiesRepository
    private val settingsRepository: SettingsRepository = container.settingsRepository

    var query by mutableStateOf("")
        private set

    val currentCityId: StateFlow<String> =
        settingsRepository.settings.map { it.cityId }.stateIn(viewModelScope, SharingStarted.Eagerly, "")

    val results: List<City>
        get() = if (query.isBlank()) citiesRepository.cities else citiesRepository.search(query)

    fun onQueryChanged(value: String) { query = value }

    fun select(city: City) {
        viewModelScope.launch { settingsRepository.setCity(city.id) }
    }

    fun selectNearest(latitude: Double, longitude: Double) {
        val nearest = citiesRepository.nearest(latitude, longitude) ?: return
        viewModelScope.launch { settingsRepository.setCity(nearest.id) }
    }
}
