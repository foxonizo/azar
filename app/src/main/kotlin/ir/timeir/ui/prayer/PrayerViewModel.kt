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

/** What the prayer screen shows. */
data class PrayerUiState(
    val cityName: String = "",
    val cityId: String = "",
    val times: List<PrayerTime> = emptyList(),
    val nextPrayer: PrayerTime? = null,
    val countdownSeconds: Long = 0,
    val isLoaded: Boolean = false,
    val failed: Boolean = false,
)

/**
 * Computes and ticks the prayer times of the configured city. The times are
 * recalculated when the city changes and when the city's local date rolls over,
 * so a screen left open at midnight shows the new day without a restart.
 *
 * Prayer times are calculated offline with the bundled University of Tehran
 * method; no network, location permission or background work is involved.
 */
class PrayerViewModel(private val container: AppContainer) : ViewModel() {

    private val settingsRepository = container.settingsRepository
    private val citiesRepository = container.citiesRepository
    private val prayerProvider: PrayerTimesProvider = container.prayerTimesProvider

    private val settings: StateFlow<AppSettings> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val city: StateFlow<City?> =
        settings.map { citiesRepository.findById(it.prayerCityId) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val ticker = MutableStateFlow(Instant.now())

    init {
        viewModelScope.launch {
            while (true) {
                ticker.value = Instant.now()
                delay(1_000)
            }
        }
    }

    /** The city's local date, re-emitted only when the day changes. */
    private val currentDate: Flow<LocalDate?> =
        combine(city, ticker) { c, now -> c?.let { now.atZone(it.timezone).toLocalDate() } }
            .distinctUntilChanged()

    // Recomputed when the city or the local date changes.
    private val dailyTimes: StateFlow<Pair<DailyPrayerTimes, DailyPrayerTimes>?> =
        combine(city, currentDate) { c, date ->
            when {
                c == null || date == null -> null
                else -> runCatching { prayerProvider.todayAndTomorrow(c, today = date) }.getOrNull()
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val uiState: StateFlow<PrayerUiState> = combine(dailyTimes, city, ticker) { daily, c, now ->
        buildState(c, daily, now)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, PrayerUiState())

    /** The cities matching [query], for the city picker dialog. */
    fun searchCities(query: String): List<City> =
        if (query.isBlank()) citiesRepository.all() else citiesRepository.search(query)

    /** Stores the new city and refreshes everything derived from it. */
    fun selectCity(cityId: String) {
        viewModelScope.launch {
            settingsRepository.setPrayerCityId(cityId)
            container.refreshDerivedState()
        }
    }

    private fun buildState(
        city: City?,
        daily: Pair<DailyPrayerTimes, DailyPrayerTimes>?,
        nowInstant: Instant,
    ): PrayerUiState {
        if (city == null) return PrayerUiState(isLoaded = false)
        if (daily == null) return PrayerUiState(cityName = city.name, cityId = city.id, isLoaded = true, failed = true)

        val zone: ZoneId = city.timezone
        val now: ZonedDateTime = nowInstant.atZone(zone)
        val (today, tomorrow) = daily
        val next = PrayerSchedule.nextTrigger(now, today, tomorrow, PrayerType.AZAN_TYPES)
        val countdown = next?.let { Duration.between(now, it.time).seconds.coerceAtLeast(0) } ?: 0

        return PrayerUiState(
            cityName = city.name,
            cityId = city.id,
            times = today.ordered,
            nextPrayer = next,
            countdownSeconds = countdown,
            isLoaded = true,
        )
    }
}
