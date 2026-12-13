package ir.timeir.domain.event

import ir.timeir.domain.calendar.JalaliCalendar
import ir.timeir.domain.calendar.JalaliDate
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class EventParserTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun loadResource(path: String): String =
        javaClass.getResourceAsStream(path)!!.bufferedReader(Charsets.UTF_8).readText()

    private fun loadCatalog(): EventCatalog =
        EventParser.parse(loadResource("/events/events.json"))

    @Test
    fun `parses the provided events file completely`() {
        val catalog = loadCatalog()
        assertEquals(1405, catalog.sourceYear)
        assertEquals(233, catalog.eventCount)
        assertEquals(29, catalog.holidayCount)
        // The three calendar anchors are all represented.
        val calendars = catalog.rules.map { it.calendar }.toSet()
        assertTrue(EventCalendar.JALALI in calendars)
        assertTrue(EventCalendar.GREGORIAN in calendars)
        assertTrue(EventCalendar.HIJRI in calendars)
    }

    @Test
    fun `every event's jalali date matches its gregorian date`() {
        val dto = json.decodeFromString<EventsFileDto>(loadResource("/events/events.json"))
        var checked = 0
        for (e in dto.events) {
            val greg = LocalDate.of(e.dates.gregorian.year, e.dates.gregorian.month, e.dates.gregorian.day)
            val jalali = JalaliCalendar.fromGregorian(greg)
            assertEquals(
                "event ${e.id} ($${e.title})",
                Triple(e.dates.jalali.year, e.dates.jalali.month, e.dates.jalali.day),
                Triple(jalali.year, jalali.month, jalali.day),
            )
            checked++
        }
        assertEquals(233, checked)
    }

    @Test
    fun `resolver reproduces the source-year jalali date for every event`() {
        val catalog = loadCatalog()
        val resolver = catalog.resolver()
        val occurrences = resolver.occurrencesForYear(catalog.sourceYear)

        val dateByKey = HashMap<String, JalaliDate>()
        for ((date, occs) in occurrences) {
            for (o in occs) {
                assertNull("duplicate resolution for ${o.rule.key}", dateByKey.put(o.rule.key, date))
            }
        }
        assertEquals(catalog.eventCount, dateByKey.size)
        for (rule in catalog.rules) {
            assertEquals(
                "rule ${rule.key}",
                JalaliDate(catalog.sourceYear, rule.sourceJalaliMonth, rule.sourceJalaliDay),
                dateByKey[rule.key],
            )
        }
    }

    @Test
    fun `hijri events are unverified outside the source year`() {
        val catalog = loadCatalog()
        val resolver = catalog.resolver()
        val hijriRules = catalog.rules.filter { it.calendar == EventCalendar.HIJRI }

        // In the source year they are verified.
        val source = resolver.occurrencesForDate(JalaliDate(1405, 1, 1))
        val sourceHijri = source.filter { it.rule.calendar == EventCalendar.HIJRI }
        if (sourceHijri.isNotEmpty()) {
            assertTrue(sourceHijri.all { it.verified })
        }

        // In a different year they are not.
        val other = resolver.occurrencesForYear(1406)
        val otherHijri = other.values.flatten().filter { it.rule.calendar == EventCalendar.HIJRI }
        assertTrue(otherHijri.isNotEmpty())
        assertTrue(otherHijri.all { !it.verified })
        assertTrue(hijriRules.isNotEmpty())
    }

    @Test
    fun `known holiday resolves to the right date`() {
        val resolver = loadCatalog().resolver()
        // Nowruz (1 Farvardin) is a holiday on 1 Farvardin 1405.
        val nowruz = resolver.occurrencesForDate(JalaliDate(1405, 1, 1))
        assertTrue(nowruz.any { it.rule.isHoliday && "نوروز" in it.rule.title })
    }

    @Test(expected = IllegalArgumentException::class)
    fun `unknown calendar throws`() {
        EventParser.parse(buildJson(calendar = "weird"))
    }

    @Test(expected = Exception::class)
    fun `missing title throws`() {
        EventParser.parse(buildJson(omitTitle = true))
    }

    @Test(expected = Exception::class)
    fun `missing dates throws`() {
        EventParser.parse(buildJson(omitDates = true))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `month summaries must be twelve`() {
        EventParser.parse(buildJson(monthsJson = "[]"))
    }

    // -- JSON builders -------------------------------------------------------

    private fun buildJson(
        calendar: String = "jalali",
        omitTitle: Boolean = false,
        omitDates: Boolean = false,
        monthsJson: String? = null,
    ): String {
        val months = monthsJson ?: (1..12).joinToString(",", "[", "]") {
            """{"month":$it,"name":"م","eventCount":0,"holidayCount":0}"""
        }
        val titleField = if (omitTitle) "" else """"title":"تست","""
        val event = if (omitDates) {
            """{"id":1,$titleField"month":1,"monthName":"فروردین","calendar":"$calendar","dateLabel":"۱ فروردین","isHoliday":false,"isRecurring":true}"""
        } else {
            """{"id":1,$titleField"month":1,"monthName":"فروردین","calendar":"$calendar","dateLabel":"۱ فروردین","isHoliday":false,"isRecurring":true,"dates":{"jalali":{"year":1405,"month":1,"day":1,"weekday":"شنبه"},"gregorian":{"year":2026,"month":3,"day":21,"weekday":"Saturday"},"hijri":{"year":1447,"month":10,"day":1,"weekday":"السبت"}}}"""
        }
        return """{"source":"test","fetchedAt":"2026-01-01T00:00:00Z","year":1405,"counts":{"months":12,"events":1,"holidays":0},"months":$months,"events":[$event]}"""
    }
}
