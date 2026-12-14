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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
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

    private val ticker = MutableStateFlow(Instant.now())

    init {
        viewModelScope.launch {
            while (true) {
                ticker.value = Instant.now()
                delay(1000)
            }
        }
    }

    /** The city's local date, re-emitted only when the day changes. */
    private val currentDate: Flow<LocalDate?> =
        combine(city, ticker) { c, now -> c?.let { now.atZone(it.timezone).toLocalDate() } }
            .distinctUntilChanged()

    // Recomputed when the settings, the city or the local date change, so the
    // times roll over at midnight even if the screen stays open.
    private val dailyTimes: StateFlow<Pair<DailyPrayerTimes, DailyPrayerTimes>?> =
        combine(settings, city, currentDate) { s, c, date ->
            if (c == null || date == null) null
            else prayerProvider.todayAndTomorrow(c, prayerProvider.parameters(s), date)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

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
        val next = PrayerSchedule.nextTrigger(now, today, tomorrow, PrayerType.AZAN_TYPES)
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
