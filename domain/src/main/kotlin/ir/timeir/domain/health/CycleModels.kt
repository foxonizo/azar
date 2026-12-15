package ir.timeir.domain.health

import java.time.LocalDate

/**
 * Amount of bleeding logged for a day. Any value other than [NONE] marks the
 * day as a period day (spotting included, as many users log spotting days as
 * part of their period).
 */
enum class FlowLevel(val persianName: String) {
    NONE("بدون خون‌ریزی"),
    SPOTTING("لکه‌بینی"),
    LIGHT("کم"),
    MEDIUM("متوسط"),
    HEAVY("شدید"),
}

/** How the user felt on a day. */
enum class Mood(val persianName: String) {
    HAPPY("شاد"),
    CALM("آرام"),
    ENERGETIC("پرانرژی"),
    SENSITIVE("حساس"),
    SAD("غمگین"),
    ANGRY("عصبانی"),
    ANXIOUS("مضطرب"),
}

/** Symptoms that can be logged with a day. */
enum class Symptom(val persianName: String) {
    CRAMPS("دل‌درد و گرفتگی"),
    HEADACHE("سردرد"),
    FATIGUE("خستگی"),
    BLOATING("نفخ"),
    BACK_PAIN("کمردرد"),
    BREAST_TENDERNESS("حساسیت پستان"),
    ACNE("جوش"),
    NAUSEA("تهوع"),
    CRAVINGS("هوس غذایی"),
    INSOMNIA("بی‌خوابی"),
    DIZZINESS("سرگیجه"),
    MOOD_SWINGS("نوسان خلق"),
}

/**
 * One day of logged health data. A day whose [flow] is not [FlowLevel.NONE] is
 * a period day. Days with no flow, symptoms, mood or note are considered empty
 * and are not stored.
 */
data class HealthLog(
    val date: LocalDate,
    val flow: FlowLevel = FlowLevel.NONE,
    val symptoms: List<Symptom> = emptyList(),
    val mood: Mood? = null,
    val note: String = "",
) {
    val isPeriodDay: Boolean get() = flow != FlowLevel.NONE

    val isEmpty: Boolean
        get() = flow == FlowLevel.NONE && symptoms.isEmpty() && mood == null && note.isBlank()
}

/**
 * Defaults used before enough periods have been logged, and the bounds the
 * editable profile is clamped to. The cycle math itself lives in
 * [CycleCalculator].
 */
data class CycleProfile(
    val cycleLength: Int = DEFAULT_CYCLE_LENGTH,
    val periodLength: Int = DEFAULT_PERIOD_LENGTH,
) {
    init {
        require(cycleLength in MIN_CYCLE_LENGTH..MAX_CYCLE_LENGTH) { "cycleLength out of range: $cycleLength" }
        require(periodLength in MIN_PERIOD_LENGTH..MAX_PERIOD_LENGTH) { "periodLength out of range: $periodLength" }
    }

    companion object {
        const val DEFAULT_CYCLE_LENGTH = 28
        const val DEFAULT_PERIOD_LENGTH = 5
        const val MIN_CYCLE_LENGTH = 18
        const val MAX_CYCLE_LENGTH = 45
        const val MIN_PERIOD_LENGTH = 2
        const val MAX_PERIOD_LENGTH = 10

        /** Days between ovulation and the next period (luteal phase). */
        const val LUTEAL_PHASE = 14

        /** The fertile window spans five days before ovulation and ovulation day + 1. */
        const val FERTILE_DAYS_BEFORE_OVULATION = 5
        const val FERTILE_DAYS_AFTER_OVULATION = 1

        /** PMS is assumed to start this many days before the next period. */
        const val PMS_DAYS_BEFORE_PERIOD = 5

        /** Returns a profile with both values clamped to the supported range. */
        fun clamped(cycleLength: Int, periodLength: Int): CycleProfile = CycleProfile(
            cycleLength = cycleLength.coerceIn(MIN_CYCLE_LENGTH, MAX_CYCLE_LENGTH),
            periodLength = periodLength.coerceIn(MIN_PERIOD_LENGTH, MAX_PERIOD_LENGTH),
        )
    }
}

/**
 * Everything the health tracker stores: the cycle profile, one log per day that
 * has anything recorded, and the days the user answered "No" to the period
 * check-in notification ("did your period start?"). Logs are kept sorted by
 * date.
 */
data class HealthData(
    val profile: CycleProfile = CycleProfile(),
    val logs: List<HealthLog> = emptyList(),
    /** Dates (sorted, distinct) where the user said their period had not started yet. */
    val periodCheckDeclines: List<LocalDate> = emptyList(),
) {
    /** Every logged period day. */
    val periodDays: Set<LocalDate> get() = logs.asSequence().filter { it.isPeriodDay }.map { it.date }.toSet()

    /** The log of [date], or null when nothing was logged that day. */
    fun logOn(date: LocalDate): HealthLog? = logs.firstOrNull { it.date == date }

    /**
     * Replaces (or removes, when empty) the log of its date and keeps the list
     * sorted. Logging a period day clears check-in declines of that day and
     * later days, because a new period starts a new cycle from that day.
     */
    fun withLog(log: HealthLog): HealthData {
        val others = logs.filterNot { it.date == log.date }
        val next = if (log.isEmpty) others else others + log.copy(note = log.note.trim())
        val nextDeclines = if (log.isPeriodDay) {
            periodCheckDeclines.filter { it < log.date }
        } else {
            periodCheckDeclines
        }
        return copy(logs = next.sortedBy { it.date }, periodCheckDeclines = nextDeclines)
    }

    fun withoutLog(date: LocalDate): HealthData = copy(logs = logs.filterNot { it.date == date })

    /** Whether the user already answered "No" to the check-in of [date]. */
    fun hasDeclinedPeriodCheck(date: LocalDate): Boolean = date in periodCheckDeclines

    /** Remembers a "No" answer for [date]; the day is not asked again. */
    fun withPeriodCheckDecline(date: LocalDate): HealthData =
        copy(periodCheckDeclines = (periodCheckDeclines + date).distinct().sorted())
}
