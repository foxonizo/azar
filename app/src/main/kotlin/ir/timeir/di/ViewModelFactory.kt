package ir.timeir.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import ir.timeir.TimeIrApp
import ir.timeir.ui.calendar.CalendarViewModel
import ir.timeir.ui.converter.ConverterViewModel
import ir.timeir.ui.prayer.CityPickerViewModel
import ir.timeir.ui.prayer.PrayerViewModel
import ir.timeir.ui.settings.SettingsViewModel

/** Manual ViewModel factory backed by the shared [AppContainer]. */
class AppViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(CalendarViewModel::class.java) -> CalendarViewModel(container) as T
        modelClass.isAssignableFrom(ConverterViewModel::class.java) -> ConverterViewModel() as T
        modelClass.isAssignableFrom(PrayerViewModel::class.java) -> PrayerViewModel(container) as T
        modelClass.isAssignableFrom(CityPickerViewModel::class.java) -> CityPickerViewModel(container) as T
        modelClass.isAssignableFrom(SettingsViewModel::class.java) -> SettingsViewModel(container) as T
        else -> throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
    }
}

@Composable
fun appContainer(): AppContainer =
    (LocalContext.current.applicationContext as TimeIrApp).container

@Composable
inline fun <reified VM : ViewModel> appViewModel(): VM {
    val container = appContainer()
    val factory = remember(container) { AppViewModelFactory(container) }
    return viewModel(factory = factory)
}
