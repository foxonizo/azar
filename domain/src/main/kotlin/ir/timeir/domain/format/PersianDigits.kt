package ir.timeir.domain.format

/**
 * Converts Western (ASCII) and Arabic-Indic digits to Persian digits (۰-۹) and
 * formats numbers/strings for display. This is the single source of truth for
 * digit formatting so the UI never shows Latin digits, regardless of the
 * device's locale.
 */
object PersianDigits {

    private const val ASCII_ZERO = '0'
    private const val ARABIC_INDIC_ZERO = '\u0660' // ٠
    private val PERSIAN = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    /** Formats a non-negative integer using Persian digits. */
    fun toPersian(value: Int): String = toPersian(value.toLong())

    /** Formats a non-negative long using Persian digits. */
    fun toPersian(value: Long): String {
        require(value >= 0) { "Cannot format negative number as Persian digits: $value" }
        if (value == 0L) return "۰"
        val sb = StringBuilder()
        var v = value
        while (v > 0) {
            sb.append(PERSIAN[(v % 10).toInt()])
            v /= 10
        }
        return sb.reverse().toString()
    }

    /**
     * Replaces every ASCII (0-9) and Arabic-Indic (٠-٩) digit in [text] with the
     * equivalent Persian digit, leaving all other characters unchanged.
     */
    fun toPersian(text: String): String {
        if (text.none { it.isDigit() }) return text
        val sb = StringBuilder(text.length)
        for (ch in text) {
            when (ch) {
                in '0'..'9' -> sb.append(PERSIAN[ch - ASCII_ZERO])
                in '\u0660'..'\u0669' -> sb.append(PERSIAN[ch - ARABIC_INDIC_ZERO])
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Returns `true` if [text] contains any digit in the ASCII, Persian, or
     * Arabic-Indic ranges.
     */
    fun containsDigit(text: String): Boolean =
        text.any { it in '0'..'9' || it in '\u0660'..'\u0669' || it in '\u06F0'..'\u06F9' }
}
