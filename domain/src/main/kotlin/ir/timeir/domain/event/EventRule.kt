package ir.timeir.domain.event

import ir.timeir.domain.calendar.JalaliDate

/**
 * The calendar an event is anchored to. The event's [dateLabel] and native
 * (month, day) are expressed in this calendar.
 */
enum class EventCalendar {
    JALALI,
    GREGORIAN,
    HIJRI;

    companion object {
        /** Maps the JSON `calendar` string to an [EventCalendar]. */
        fun fromJson(value: String): EventCalendar = when (value) {
            "jalali" -> JALALI
            "gregorian" -> GREGORIAN
            "hijri" -> HIJRI
            else -> throw IllegalArgumentException("Unknown event calendar: $value")
        }
    }
}

/**
 * A resolved, recurring event rule. `nativeMonth`/`nativeDay` are expressed in
 * [calendar]; `sourceJalaliMonth`/`sourceJalaliDay` are the event's Jalali date
 * in the data's source year (used directly for that year, and for grouping).
 */
data class EventRule(
    val id: Int,
    val title: String,
    val calendar: EventCalendar,
    val nativeMonth: Int,
    val nativeDay: Int,
    val isHoliday: Boolean,
    val isRecurring: Boolean,
    val dateLabel: String,
    val sourceJalaliMonth: Int,
    val sourceJalaliDay: Int,
    val description: String?,
    val reference: String?,
    val imageUrl: String?,
) {
    /**
     * Stable unique key. The source data can reuse the time.ir `id` for a lunar
     * occasion that lands twice in one Jalali year (e.g. two Eids al-Fitr), so
     * `id` alone is not unique; the full combination is.
     */
    val key: String
        get() = "$id-$calendar-$nativeMonth-$nativeDay-$sourceJalaliMonth-$sourceJalaliDay"
}

/**
 * An [EventRule] resolved to a concrete Jalali [date].
 *
 * @param verified false for Hijri (lunar) events resolved to years other than
 *   the data's source year, because Iran observes lunar occasions by moon
 *   sighting and the computed date can shift by one day.
 */
data class EventOccurrence(
    val rule: EventRule,
    val date: JalaliDate,
    val verified: Boolean,
)
