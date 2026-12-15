package ir.timeir.domain.format

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PersianDigitsTest {

    @Test
    fun `converts integers to Persian digits`() {
        assertEquals("۰", PersianDigits.toPersian(0))
        assertEquals("۲۲", PersianDigits.toPersian(22))
        assertEquals("۱۴۰۵", PersianDigits.toPersian(1405))
        assertEquals("۱۲۳۴۵۶۷۸۹۰", PersianDigits.toPersian(1234567890))
    }

    @Test
    fun `converts ascii digits inside strings`() {
        assertEquals("ساعت ۵:۳۰", PersianDigits.toPersian("ساعت 5:30"))
        assertEquals("۱۴۰۵", PersianDigits.toPersian("1405"))
    }

    @Test
    fun `converts arabic-indic digits to Persian`() {
        assertEquals("۱۴۰۵", PersianDigits.toPersian("١٤٠٥"))
    }

    @Test
    fun `leaves persian digits unchanged`() {
        assertEquals("۱۴۰۵", PersianDigits.toPersian("۱۴۰۵"))
    }

    @Test
    fun `formats time and date`() {
        assertEquals("۰۵:۳۰", DateFormatters.time(5, 30))
        assertEquals("۱۲:۰۵", DateFormatters.time(12, 5))
    }
}

class TextNormalizerTest {

    @Test
    fun `maps arabic yeh and kaf to persian`() {
        assertEquals("یک", TextNormalizer.normalize("يك")) // Arabic ك + ي
        assertEquals("کتاب", TextNormalizer.normalize("کتاب"))
    }

    @Test
    fun `drops zero-width non-joiner`() {
        assertEquals("میخواهم", TextNormalizer.normalize("می‌خواهم"))
        assertEquals("میخواهم", TextNormalizer.normalize("میخواهم"))
    }

    @Test
    fun `maps arabic digits to persian`() {
        assertEquals("۲۲", TextNormalizer.normalize("٢٢"))
    }
}

class PersianDigitsContainsTest {
    @Test
    fun `detects digits in all scripts`() {
        assertTrue(PersianDigits.containsDigit("۱۴۰۵"))
        assertTrue(PersianDigits.containsDigit("1405"))
        assertTrue(PersianDigits.containsDigit("١٤٠٥"))
        assertFalse(PersianDigits.containsDigit("تهران"))
    }
}
