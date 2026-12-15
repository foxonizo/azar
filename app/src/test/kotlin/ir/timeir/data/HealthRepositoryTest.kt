package ir.timeir.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import ir.timeir.domain.health.CycleProfile
import ir.timeir.domain.health.FlowLevel
import ir.timeir.domain.health.HealthData
import ir.timeir.domain.health.HealthLog
import ir.timeir.domain.health.Mood
import ir.timeir.domain.health.Symptom
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class HealthRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var scope: CoroutineScope
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var repository: HealthRepository

    private val day1: LocalDate = LocalDate.of(2026, 3, 1)
    private val day2: LocalDate = LocalDate.of(2026, 3, 2)
    private val jsonKey = stringPreferencesKey("health_json")

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        dataStore = PreferenceDataStoreFactory.create(scope = scope) {
            File(tempFolder.root, "health.preferences_pb")
        }
        repository = HealthRepository(context, dataStore = dataStore)
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `logs and profile survive a round trip through the JSON store`() = runBlocking {
        repository.setProfile(cycleLength = 30, periodLength = 6)
        repository.saveLog(
            HealthLog(
                date = day1,
                flow = FlowLevel.HEAVY,
                symptoms = listOf(Symptom.CRAMPS, Symptom.FATIGUE),
                mood = Mood.SAD,
                note = "  روز اول  ",
            ),
        )
        repository.saveLog(HealthLog(date = day2, flow = FlowLevel.LIGHT))

        // A second repository instance reads the same DataStore, proving the
        // data really went through encoding/decoding rather than memory.
        val reader = HealthRepository(context, dataStore = dataStore)
        val snapshot = reader.snapshot()
        assertEquals(CycleProfile(30, 6), snapshot.profile)
        assertEquals(listOf(day1, day2), snapshot.logs.map { it.date })

        val first = snapshot.logs.first()
        assertEquals(FlowLevel.HEAVY, first.flow)
        assertEquals(listOf(Symptom.CRAMPS, Symptom.FATIGUE), first.symptoms)
        assertEquals(Mood.SAD, first.mood)
        assertEquals("روز اول", first.note)
        assertTrue(day1 in snapshot.periodDays)
        assertTrue(day2 in snapshot.periodDays)
    }

    @Test
    fun `saving a day replaces it and an empty log removes the day`() = runBlocking {
        repository.saveLog(HealthLog(day1, flow = FlowLevel.MEDIUM, note = "الف"))
        repository.saveLog(HealthLog(day1, flow = FlowLevel.SPOTTING, symptoms = listOf(Symptom.HEADACHE)))

        val updated = repository.snapshot().logs.single()
        assertEquals(FlowLevel.SPOTTING, updated.flow)
        assertEquals(listOf(Symptom.HEADACHE), updated.symptoms)
        assertEquals("", updated.note)

        // An entry with nothing in it deletes the day.
        repository.saveLog(HealthLog(day1))
        assertTrue(repository.snapshot().logs.isEmpty())
        assertTrue(repository.snapshot().periodDays.isEmpty())

        // Deleting a day without a log is a harmless no-op.
        repository.deleteLog(day2)
        assertTrue(repository.snapshot().logs.isEmpty())
    }

    @Test
    fun `profile values are clamped to the supported range`() = runBlocking {
        repository.setProfile(cycleLength = 2, periodLength = 99)
        assertEquals(CycleProfile(18, 10), repository.snapshot().profile)
        repository.setProfile(cycleLength = 30, periodLength = 6)
        val reader = HealthRepository(context, dataStore = dataStore)
        assertEquals(CycleProfile(30, 6), reader.snapshot().profile)
    }

    @Test
    fun `period check-in declines are persisted, deduplicated and bad dates are ignored`() = runBlocking {
        repository.declinePeriodCheck(day2)
        repository.declinePeriodCheck(day1)
        repository.declinePeriodCheck(day2)

        val reader = HealthRepository(context, dataStore = dataStore)
        assertEquals(listOf(day1, day2), reader.snapshot().periodCheckDeclines)
        assertTrue(reader.snapshot().hasDeclinedPeriodCheck(day1))
        assertTrue(reader.snapshot().hasDeclinedPeriodCheck(day2))

        dataStore.edit {
            it[jsonKey] = """{"periodCheckDeclines":["bad-date","2026-03-03","2026-03-03"]}"""
        }
        assertEquals(listOf(LocalDate.of(2026, 3, 3)), repository.snapshot().periodCheckDeclines)
    }

    @Test
    fun `unreadable data falls back to empty and broken entries are skipped`() = runBlocking {
        dataStore.edit { it[jsonKey] = "not json at all" }
        assertEquals(HealthData(), repository.snapshot())

        dataStore.edit { prefs ->
            prefs[jsonKey] = """
                {"version":1,"profile":{"cycleLength":99,"periodLength":1},"logs":[
                  {"date":"2026-03-05","flow":"UNKNOWN","mood":"NOPE","symptoms":["CRAMPS","BOGUS"],"note":"x"},
                  {"date":"bad-date","flow":"LIGHT"},
                  {"date":"2026-03-06","flow":"LIGHT","mood":"CALM"}
                ]}
            """.trimIndent()
        }
        val snapshot = repository.snapshot()
        assertEquals(CycleProfile(45, 2), snapshot.profile)
        assertEquals(listOf(LocalDate.of(2026, 3, 5), LocalDate.of(2026, 3, 6)), snapshot.logs.map { it.date })
        val tolerant = snapshot.logs.first()
        assertEquals(FlowLevel.NONE, tolerant.flow)
        assertEquals(listOf(Symptom.CRAMPS), tolerant.symptoms)
        assertNull(tolerant.mood)
        assertEquals(Mood.CALM, snapshot.logs.last().mood)
    }
}
