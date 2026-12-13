package ir.timeir.ui.prayer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ir.timeir.data.AppSettings
import ir.timeir.data.PrayerTimesProvider
import ir.timeir.di.AppContainer
import ir.timeir.domain.city.City
import ir.timeir.domain.prayer.DailyPrayerTimes
import ir.timeir.domain.prayer.PrayerSchedule
import ir.timeir.domain.prayer.PrayerTime
import ir.timeir.domain.prayer.PrayerType
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

data class PrayerUiState(
    val cityName: String = "",
    val times: List<PrayerTime> = emptyList(),
    val nextPrayer: PrayerTime? = null,
    val countdownSeconds: Long = 0,
    val isLoaded: Boolean = false,
)

class PrayerViewModel(container: AppContainer) : ViewModel() {

    private val settingsRepository = container.settingsRepository
    private val citiesRepository = container.citiesRepository
    private val prayerProvider: PrayerTimesProvider = container.prayerTimesProvider

    private val settings: StateFlow<AppSettings> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val city: StateFlow<City?> =
        settings.map { citiesRepository.findById(it.cityId) }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // Recomputed only when settings or city change.
    private val dailyTimes: StateFlow<Pair<DailyPrayerTimes, DailyPrayerTimes>?> =
        combine(settings, city) { s, c ->
            if (c == null) null else prayerProvider.todayAndTomorrow(c, prayerProvider.parameters(s))
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val ticker = MutableStateFlow(Instant.now())

    init {
        viewModelScope.launch {
            while (true) {
                ticker.value = Instant.now()
                delay(1000)
            }
        }
    }

    val uiState: StateFlow<PrayerUiState> = combine(dailyTimes, city, ticker) { daily, c, now ->
        buildState(c, daily, now)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, PrayerUiState())

    private fun buildState(
        city: City?,
        daily: Pair<DailyPrayerTimes, DailyPrayerTimes>?,
        nowInstant: Instant,
    ): PrayerUiState {
        if (city == null) return PrayerUiState(cityName = "", isLoaded = false)
        if (daily == null) return PrayerUiState(cityName = city.name, isLoaded = true)

        val zone: ZoneId = city.timezone
        val now: ZonedDateTime = nowInstant.atZone(zone)
        val (today, tomorrow) = daily
        val next = PrayerSchedule.nextTrigger(now, today, tomorrow, PrayerType.entries.toSet())
        val countdown = next?.let { Duration.between(now, it.time).seconds.coerceAtLeast(0) } ?: 0

        return PrayerUiState(
            cityName = city.name,
            times = today.ordered,
            nextPrayer = next,
            countdownSeconds = countdown,
            isLoaded = true,
        )
    }
}
