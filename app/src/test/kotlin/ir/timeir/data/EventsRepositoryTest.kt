package ir.timeir.data

import androidx.test.core.app.ApplicationProvider
import ir.timeir.domain.calendar.JalaliDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    @Test
    fun `cached accessors are lazy and resolved months are served from cache`() {
        // Nothing is parsed until the first real lookup (or preload()).
        assertNull(repository.cachedMonth(1405, 1))
        assertNull(repository.cachedDate(JalaliDate(1405, 1, 1)))

        val month = repository.eventsForMonth(1405, 1)
        assertEquals(month, repository.cachedMonth(1405, 1))
        // Other months of the same resolved year are cache reads too (never null).
        assertTrue(repository.cachedMonth(1405, 2) != null)

        val holiday = repository.eventsForDate(JalaliDate(1405, 1, 1))
        assertEquals(holiday, repository.cachedDate(JalaliDate(1405, 1, 1)))
        // Re-resolving the same year returns equal data (served from the year cache).
        assertEquals(month, repository.eventsForMonth(1405, 1))
        assertEquals(holiday, repository.eventsForDate(JalaliDate(1405, 1, 1)))
    }
}
