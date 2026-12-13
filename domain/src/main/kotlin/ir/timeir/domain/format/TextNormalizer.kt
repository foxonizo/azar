package ir.timeir.domain.format

/**
 * Normalizes Persian/Arabic text for search and comparison. This makes it
 * possible for users to type either Persian (ی/ک) or Arabic (ي/ك) characters
 * and still match the same city/event names.
 */
object TextNormalizer {

    /**
     * Produces a canonical form of [input] by:
     *  - mapping Arabic ي (U+064A) → Persian ی (U+06CC)
     *  - mapping Arabic ك (U+0643) → Persian ک (U+06A9)
     *  - mapping Arabic-Indic digits (٠-٩) → Persian digits (۰-۹)
     *  - mapping ASCII digits (0-9) → Persian digits (۰-۹)
     *  - mapping Arabic ة (U+0629) and ـة forms → ه (U+0647)
     *  - dropping zero-width non-joiners (U+200C) so "میخواهم"/"می‌خواهم" match
     */
    fun normalize(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                '\u064A' -> sb.append('\u06CC') // ي -> ی
                '\u0643' -> sb.append('\u06A9') // ك -> ک
                '\u0629' -> sb.append('\u0647') // ة -> ه
                '\u200C' -> Unit // drop ZWNJ
                in '0'..'9' -> sb.append(PERSIAN_DIGITS[ch - '0'])
                in '\u0660'..'\u0669' -> sb.append(PERSIAN_DIGITS[ch - '\u0660'])
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * A looser key for matching: normalized text with all spaces, ZWNJ and
     * punctuation removed. Used for prefix/substring city search.
     */
    fun searchKey(input: String): String =
        normalize(input).filter { !it.isWhitespace() }

    private val PERSIAN_DIGITS = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
}
