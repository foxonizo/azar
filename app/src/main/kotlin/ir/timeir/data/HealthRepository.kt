package ir.timeir.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import ir.timeir.domain.health.CycleProfile
import ir.timeir.domain.health.FlowLevel
import ir.timeir.domain.health.HealthData
import ir.timeir.domain.health.HealthLog
import ir.timeir.domain.health.Mood
import ir.timeir.domain.health.Symptom
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate

private val Context.healthDataStore by preferencesDataStore(name = "health")

/**
 * Persists the women's health tracker (cycle profile and one log per day) as a
 * single JSON document in its own Preferences DataStore. The data never leaves
 * the device: there is no network or analytics access anywhere in the feature.
 *
 * Like [PlannerRepository], every change is one atomic `edit`: read, transform
 * and write back. Malformed items are skipped individually and unreadable
 * documents fall back to empty data instead of crashing.
 */
class HealthRepository(
    context: Context,
    private val dataStore: DataStore<Preferences> = context.applicationContext.healthDataStore,
) {
    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val DATA = stringPreferencesKey("health_json")
    }

    /** The current health data; empty until something is saved. */
    val data: Flow<HealthData> = dataStore.data
        .map { prefs -> prefs[Keys.DATA]?.let(::decode) ?: HealthData() }
        .catch { emit(HealthData()) }

    suspend fun snapshot(): HealthData = data.first()

    /**
     * Saves the log of its date (replacing an earlier log of the same day).
     * An empty log removes the day instead.
     */
    suspend fun saveLog(log: HealthLog) {
        edit { it.withLog(log) }
    }

    /** Removes the log of [date], if any. */
    suspend fun deleteLog(date: LocalDate) {
        edit { it.withoutLog(date) }
    }

    /** Remembers that the user answered "No" to the period check-in of [date]. */
    suspend fun declinePeriodCheck(date: LocalDate) {
        edit { it.withPeriodCheckDecline(date) }
    }

    /** Stores the cycle profile; out-of-range values are clamped. */
    suspend fun setProfile(cycleLength: Int, periodLength: Int) {
        val profile = CycleProfile.clamped(cycleLength, periodLength)
        edit { it.copy(profile = profile) }
    }

    private suspend fun edit(transform: (HealthData) -> HealthData) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.DATA]?.let(::decode) ?: HealthData()
            prefs[Keys.DATA] = json.encodeToString(encode(transform(current)))
        }
    }

    private fun decode(raw: String): HealthData {
        val stored = runCatching { json.decodeFromString<StoredHealth>(raw) }.getOrNull() ?: return HealthData()
        val profile = CycleProfile.clamped(stored.profile.cycleLength, stored.profile.periodLength)
        val logs = stored.logs.mapNotNull(::decodeLog).distinctBy { it.date }.sortedBy { it.date }
        val declines = stored.periodCheckDeclines
            .mapNotNull { raw -> runCatching { LocalDate.parse(raw) }.getOrNull() }
            .distinct()
            .sorted()
        return HealthData(profile = profile, logs = logs, periodCheckDeclines = declines)
    }

    private fun decodeLog(dto: StoredLog): HealthLog? = runCatching {
        HealthLog(
            date = LocalDate.parse(dto.date),
            flow = runCatching { FlowLevel.valueOf(dto.flow) }.getOrDefault(FlowLevel.NONE),
            symptoms = dto.symptoms
                .mapNotNull { raw -> runCatching { Symptom.valueOf(raw) }.getOrNull() }
                .distinct(),
            mood = dto.mood?.let { raw -> runCatching { Mood.valueOf(raw) }.getOrNull() },
            note = dto.note,
        )
    }.getOrNull()?.takeUnless { it.isEmpty }

    private fun encode(data: HealthData) = StoredHealth(
        profile = StoredProfile(data.profile.cycleLength, data.profile.periodLength),
        logs = data.logs.filterNot { it.isEmpty }.map { log ->
            StoredLog(
                date = log.date.toString(),
                flow = log.flow.name,
                symptoms = log.symptoms.map { it.name },
                mood = log.mood?.name,
                note = log.note,
            )
        },
        periodCheckDeclines = data.periodCheckDeclines.map { it.toString() },
    )

    @Serializable
    private data class StoredProfile(
        val cycleLength: Int = CycleProfile.DEFAULT_CYCLE_LENGTH,
        val periodLength: Int = CycleProfile.DEFAULT_PERIOD_LENGTH,
    )

    @Serializable
    private data class StoredLog(
        val date: String,
        val flow: String = "NONE",
        val symptoms: List<String> = emptyList(),
        val mood: String? = null,
        val note: String = "",
    )

    @Serializable
    private data class StoredHealth(
        val version: Int = 1,
        val profile: StoredProfile = StoredProfile(),
        val logs: List<StoredLog> = emptyList(),
        val periodCheckDeclines: List<String> = emptyList(),
    )
}
