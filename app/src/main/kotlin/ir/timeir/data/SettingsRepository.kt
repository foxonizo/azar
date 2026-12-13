package ir.timeir.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import ir.timeir.domain.prayer.AsrJuristic
import ir.timeir.domain.prayer.PrayerCalculationMethod
import ir.timeir.domain.prayer.PrayerOffsets
import ir.timeir.domain.prayer.PrayerType
import ir.timeir.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

/** Which sound to play when a prayer alarm fires. */
enum class SoundChoice { AZAN, BEEP, SILENT }

/** Per-prayer alarm configuration. */
data class PrayerSettings(
    val enabled: Map<PrayerType, Boolean>,
    val sound: Map<PrayerType, SoundChoice>,
    val offsets: PrayerOffsets,
    val volumePercent: Map<PrayerType, Int>,
) {
    fun isEnabled(type: PrayerType): Boolean = enabled[type] ?: (type in DEFAULT_ENABLED)
    fun soundFor(type: PrayerType): SoundChoice = sound[type] ?: SoundChoice.AZAN
    fun offsetFor(type: PrayerType): Int = offsets.offsetFor(type)
    fun volumeFor(type: PrayerType): Int = volumePercent[type] ?: 100

    companion object {
        // Azan is traditionally called for the three daily azan prayers.
        val DEFAULT_ENABLED = setOf(PrayerType.FAJR, PrayerType.DHUHR, PrayerType.MAGHRIB)
    }
}

/** The full, persisted user configuration. */
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dateNotificationEnabled: Boolean = true,
    val cityId: String = DEFAULT_CITY_ID,
    val calculationMethod: PrayerCalculationMethod = PrayerCalculationMethod.TEHRAN,
    val asrJuristic: AsrJuristic = AsrJuristic.SHAFI,
    val prayerSettings: PrayerSettings = defaultPrayerSettings(),
    val onboardingCompleted: Boolean = false,
) {
    companion object {
        const val DEFAULT_CITY_ID = "tehran"

        fun defaultPrayerSettings(): PrayerSettings = PrayerSettings(
            enabled = PrayerSettings.DEFAULT_ENABLED.associateWith { true },
            sound = PrayerSettings.DEFAULT_ENABLED.associateWith { SoundChoice.AZAN },
            offsets = PrayerOffsets(),
            volumePercent = emptyMap(),
        )
    }
}

// JSON DTO for persisting PrayerSettings (keys are PrayerType.name).
@kotlinx.serialization.Serializable
private data class StoredPrayerSettings(
    val enabled: Map<String, Boolean> = emptyMap(),
    val sound: Map<String, String> = emptyMap(),
    val offsets: Map<String, Int> = emptyMap(),
    val volume: Map<String, Int> = emptyMap(),
)

/**
 * Persists user settings in a Preferences DataStore and exposes them as a
 * single [Flow] of [AppSettings].
 */
class SettingsRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val DATE_NOTIFICATION = booleanPreferencesKey("date_notification_enabled")
        val CITY = stringPreferencesKey("city_id")
        val METHOD = stringPreferencesKey("calculation_method")
        val ASR = stringPreferencesKey("asr_juristic")
        val PRAYER = stringPreferencesKey("prayer_settings")
        val ONBOARDING = booleanPreferencesKey("onboarding_completed")
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            dateNotificationEnabled = prefs[Keys.DATE_NOTIFICATION] ?: true,
            cityId = prefs[Keys.CITY] ?: AppSettings.DEFAULT_CITY_ID,
            calculationMethod = prefs[Keys.METHOD]
                ?.let { runCatching { PrayerCalculationMethod.valueOf(it) }.getOrNull() }
                ?: PrayerCalculationMethod.TEHRAN,
            asrJuristic = prefs[Keys.ASR]
                ?.let { runCatching { AsrJuristic.valueOf(it) }.getOrNull() }
                ?: AsrJuristic.SHAFI,
            prayerSettings = prefs[Keys.PRAYER]?.let { decode(it) } ?: AppSettings.defaultPrayerSettings(),
            onboardingCompleted = prefs[Keys.ONBOARDING] ?: false,
        )
    }

    suspend fun setOnboardingCompleted() = edit { it[Keys.ONBOARDING] = true }

    suspend fun setThemeMode(mode: ThemeMode) = edit { it[Keys.THEME] = mode.name }

    suspend fun setDateNotificationEnabled(enabled: Boolean) =
        edit { it[Keys.DATE_NOTIFICATION] = enabled }

    suspend fun setCity(cityId: String) = edit { it[Keys.CITY] = cityId }

    suspend fun setCalculationMethod(method: PrayerCalculationMethod) =
        edit { it[Keys.METHOD] = method.name }

    suspend fun setAsrJuristic(asr: AsrJuristic) = edit { it[Keys.ASR] = asr.name }

    suspend fun setPrayerEnabled(type: PrayerType, enabled: Boolean) =
        updatePrayer { current -> current.copy(enabled = current.enabled + (type to enabled)) }

    suspend fun setPrayerSound(type: PrayerType, sound: SoundChoice) =
        updatePrayer { current -> current.copy(sound = current.sound + (type to sound)) }

    suspend fun setPrayerOffset(type: PrayerType, minutes: Int) =
        updatePrayer { current -> current.copy(offsets = current.offsets.with(type, minutes)) }

    suspend fun setPrayerVolume(type: PrayerType, percent: Int) =
        updatePrayer { current ->
            current.copy(volumePercent = current.volumePercent + (type to percent.coerceIn(0, 100)))
        }

    private suspend fun updatePrayer(transform: (PrayerSettings) -> PrayerSettings) {
        val current = settingsSnapshot()
        edit { it[Keys.PRAYER] = json.encodeToString(encode(transform(current))) }
    }

    private suspend fun settingsSnapshot(): PrayerSettings = settings.first().prayerSettings

    private suspend fun edit(transform: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.settingsDataStore.edit(transform)
    }

    private fun decode(raw: String): PrayerSettings {
        val stored = json.decodeFromString<StoredPrayerSettings>(raw)
        return PrayerSettings(
            enabled = stored.enabled.mapKeys { PrayerType.valueOf(it.key) },
            sound = stored.sound.mapKeys { PrayerType.valueOf(it.key) }
                .mapValues { runCatching { SoundChoice.valueOf(it.value) }.getOrDefault(SoundChoice.AZAN) },
            offsets = PrayerOffsets(
                fajr = stored.offsets[PrayerType.FAJR.name] ?: 0,
                sunrise = stored.offsets[PrayerType.SUNRISE.name] ?: 0,
                dhuhr = stored.offsets[PrayerType.DHUHR.name] ?: 0,
                asr = stored.offsets[PrayerType.ASR.name] ?: 0,
                sunset = stored.offsets[PrayerType.SUNSET.name] ?: 0,
                maghrib = stored.offsets[PrayerType.MAGHRIB.name] ?: 0,
                isha = stored.offsets[PrayerType.ISHA.name] ?: 0,
                midnight = stored.offsets[PrayerType.MIDNIGHT.name] ?: 0,
            ),
            volumePercent = stored.volume.mapKeys { PrayerType.valueOf(it.key) },
        )
    }

    private fun encode(settings: PrayerSettings): StoredPrayerSettings = StoredPrayerSettings(
        enabled = settings.enabled.mapKeys { it.key.name },
        sound = settings.sound.mapKeys { it.key.name }.mapValues { it.value.name },
        offsets = PrayerType.entries.associate { it.name to settings.offsets.offsetFor(it) },
        volume = settings.volumePercent.mapKeys { it.key.name },
    )
}

private fun PrayerOffsets.with(type: PrayerType, minutes: Int): PrayerOffsets = when (type) {
    PrayerType.FAJR -> copy(fajr = minutes)
    PrayerType.SUNRISE -> copy(sunrise = minutes)
    PrayerType.DHUHR -> copy(dhuhr = minutes)
    PrayerType.ASR -> copy(asr = minutes)
    PrayerType.SUNSET -> copy(sunset = minutes)
    PrayerType.MAGHRIB -> copy(maghrib = minutes)
    PrayerType.ISHA -> copy(isha = minutes)
    PrayerType.MIDNIGHT -> copy(midnight = minutes)
}
