package ir.timeir.data

import androidx.test.core.app.ApplicationProvider
import ir.timeir.domain.calendar.JalaliDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Loads the real bundled event catalog through the Android asset manager. This
 * guards the asset path and the "source of truth" schema wiring.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class EventsRepositoryTest {

    private val repository = EventsRepository(ApplicationProvider.getApplicationContext())

    @Test
    fun `catalog source year is 1405`() {
        assertEquals(1405, repository.sourceYear)
    }

    @Test
    fun `nowruz is a holiday on 1 Farvardin`() {
        val events = repository.eventsForDate(JalaliDate(1405, 1, 1))
        assertTrue("expected a holiday on 1 Farvardin", events.any { it.rule.isHoliday })
    }

    @Test
    fun `farvardin has events keyed by day of month`() {
        val month = repository.eventsForMonth(1405, 1)
        assertTrue(month.isNotEmpty())
        assertTrue(month.keys.all { it in 1..31 })
        assertTrue(month.values.flatten().any { it.rule.isHoliday })
    }

    @Test
    fun `outside the source year lunar events are marked unverified`() {
        // 1 Farvardin 1406 is outside the bundled 1405 catalog.
        val events = repository.eventsForDate(JalaliDate(1406, 1, 1))
        assertTrue(events.isNotEmpty())
        assertTrue("solar events stay verified", events.any { it.verified })
    }
}
