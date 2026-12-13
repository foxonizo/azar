package ir.timeir.domain.calendar

/**
 * Days of the week ordered Saturday-first, matching the Iranian calendar
 * convention where the week starts on شنبه (Saturday).
 */
enum class Weekday(val persianName: String) {
    SATURDAY("شنبه"),
    SUNDAY("یکشنبه"),
    MONDAY("دوشنبه"),
    TUESDAY("سه‌شنبه"),
    WEDNESDAY("چهارشنبه"),
    THURSDAY("پنجشنبه"),
    FRIDAY("جمعه");

    /** True if this day is a weekend day (Friday) in Iran. */
    val isWeekend: Boolean get() = this == FRIDAY

    companion object {
        /**
         * Maps a [java.time.DayOfWeek] to the Saturday-first [Weekday].
         * Saturday (value 6) maps to SATURDAY (index 0), Sunday (7) to index 1, etc.
         */
        fun fromDayOfWeek(dayOfWeek: java.time.DayOfWeek): Weekday {
            val index = (dayOfWeek.value + 1) % 7
            return entries[index]
        }
    }
}
