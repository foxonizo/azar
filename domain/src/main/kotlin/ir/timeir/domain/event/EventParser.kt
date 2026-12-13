package ir.timeir.domain.event

import kotlinx.serialization.json.Json

/**
 * A parsed events file: the Jalali year it describes and the resolved rules.
 */
data class EventCatalog(
    val sourceYear: Int,
    val rules: List<EventRule>,
) {
    fun resolver(): EventResolver = EventResolver(rules, sourceYear)

    val eventCount: Int get() = rules.size
    val holidayCount: Int get() = rules.count { it.isHoliday }
}

/**
 * Parses the bundled events JSON files into an [EventCatalog].
 *
 * Parsing is strict for the fields the schema requires: a missing or malformed
 * required field (or an unknown `calendar` value, or an out-of-range date) throws
 * [IllegalArgumentException] so a corrupt file fails loudly instead of showing
 * wrong data.
 */
object EventParser {

    private val json = Json { ignoreUnknownKeys = true }

    /** @throws IllegalArgumentException or kotlinx.serialization exceptions on malformed input. */
    fun parse(text: String): EventCatalog {
        val dto = json.decodeFromString<EventsFileDto>(text)
        require(dto.months.size == 12) { "Expected 12 month summaries, got ${dto.months.size}" }
        val rules = dto.events.map(::toRule)
        return EventCatalog(sourceYear = dto.year, rules = rules)
    }

    private fun toRule(dto: EventDto): EventRule {
        val calendar = EventCalendar.fromJson(dto.calendar)
        val (nativeMonth, nativeDay) = when (calendar) {
            EventCalendar.JALALI -> dto.dates.jalali.month to dto.dates.jalali.day
            EventCalendar.GREGORIAN -> dto.dates.gregorian.month to dto.dates.gregorian.day
            EventCalendar.HIJRI -> dto.dates.hijri.month to dto.dates.hijri.day
        }
        require(nativeMonth in 1..12) { "Event ${dto.id}: invalid native month $nativeMonth" }
        require(nativeDay in 1..31) { "Event ${dto.id}: invalid native day $nativeDay" }
        require(dto.dates.jalali.month in 1..12 && dto.dates.jalali.day in 1..31) {
            "Event ${dto.id}: invalid source Jalali date"
        }
        return EventRule(
            id = dto.id,
            title = dto.title,
            calendar = calendar,
            nativeMonth = nativeMonth,
            nativeDay = nativeDay,
            isHoliday = dto.isHoliday,
            isRecurring = dto.isRecurring,
            dateLabel = dto.dateLabel,
            sourceJalaliMonth = dto.dates.jalali.month,
            sourceJalaliDay = dto.dates.jalali.day,
            description = dto.description,
            reference = dto.reference,
            imageUrl = dto.image?.url,
        )
    }
}
