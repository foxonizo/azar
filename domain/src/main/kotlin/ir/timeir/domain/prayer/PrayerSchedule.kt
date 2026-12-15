package ir.timeir.domain.prayer

import java.time.ZonedDateTime

/**
 * Pure scheduling logic: finds the next prayer after a given instant, spanning
 * today and tomorrow. Kept free of Android APIs so it can be unit-tested with a
 * synthetic "now".
 */
object PrayerSchedule {

    /**
     * Returns the earliest prayer (of [today] or [tomorrow]) that is strictly
     * after [now] and whose type is in [enabled], or null if none qualifies
     * (which should not happen as long as at least one prayer is enabled and
     * [tomorrow] is provided).
     */
    fun nextTrigger(
        now: ZonedDateTime,
        today: DailyPrayerTimes,
        tomorrow: DailyPrayerTimes,
        enabled: Set<PrayerType>,
    ): PrayerTime? {
        val candidates = ArrayList<PrayerTime>()
        today.times.forEach { (type, time) -> if (type in enabled) candidates += PrayerTime(type, time) }
        tomorrow.times.forEach { (type, time) -> if (type in enabled) candidates += PrayerTime(type, time) }
        return candidates
            .filter { it.time.toInstant().isAfter(now.toInstant()) }
            .minByOrNull { it.time.toInstant() }
    }

    /**
     * All prayer times of [today] and [tomorrow] after [now], in chronological
     * order. Useful for scheduling every alarm of a day.
     */
    fun upcoming(
        now: ZonedDateTime,
        today: DailyPrayerTimes,
        tomorrow: DailyPrayerTimes,
        enabled: Set<PrayerType>,
    ): List<PrayerTime> {
        val candidates = ArrayList<PrayerTime>()
        today.times.forEach { (type, time) -> if (type in enabled) candidates += PrayerTime(type, time) }
        tomorrow.times.forEach { (type, time) -> if (type in enabled) candidates += PrayerTime(type, time) }
        return candidates
            .filter { it.time.toInstant().isAfter(now.toInstant()) }
            .sortedBy { it.time.toInstant() }
    }
}
