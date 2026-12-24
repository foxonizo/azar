package ir.azar.domain.calendar

import ir.azar.domain.event.EventsFileDto
import kotlinx.serialization.json.Json
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Measures how the app's conventional (tabular) Hijri calendar compares to
 * the published Hijri dates in the bundled catalog across all 233 events.
 *
 * The published Hijri dates are set by moon sighting and do not match any single
 * deterministic calendar exactly, so this is a bounded-sanity check (all offsets
 * within ±1 day) rather than an exact-match gate. The exact published values
 * must be verified against the official Iranian calendar (see
 * docs/EVENTS_TO_VERIFY.md).
 */
class HijriAlignmentTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `hijri calendar is within one day of published dates for all events`() {
        val text = javaClass.getResourceAsStream("/events/events.json")!!
            .bufferedReader(Charsets.UTF_8).readText()
        val dto = json.decodeFromString<EventsFileDto>(text)

        val offsetDist = HashMap<Long, Int>()
        for (e in dto.events) {
            val greg = LocalDate.of(e.dates.gregorian.year, e.dates.gregorian.month, e.dates.gregorian.day)
            val ours = HijriCalendar.fromGregorian(greg)
            val published = HijriDate(e.dates.hijri.year, e.dates.hijri.month, e.dates.hijri.day)
            val offset = ChronoUnit.DAYS.between(
                HijriCalendar.toGregorian(published),
                HijriCalendar.toGregorian(ours),
            )
            offsetDist[offset] = (offsetDist[offset] ?: 0) + 1
        }
        println("Hijri offset distribution (ours minus published, in days): $offsetDist")
        for ((offset, _) in offsetDist) {
            assertTrue("Hijri offset $offset out of range", offset in -1..1)
        }
    }
}
