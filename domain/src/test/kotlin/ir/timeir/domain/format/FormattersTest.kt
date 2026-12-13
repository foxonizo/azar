package ir.timeir.domain.format

import ir.timeir.domain.city.City
import ir.timeir.domain.city.CitySearch
import ir.timeir.domain.prayer.GeoCoordinates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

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

class CitySearchTest {

    private val cities = listOf(
        city("tehran", "تهران", "تهران"),
        city("tabriz", "تبریز", "آذربایجان شرقی"),
        city("shiraz", "شیراز", "فارس"),
        city("kerman", "کرمان", "کرمان"),
        city("kermanshah", "کرمانشاه", "کرمانشاه"),
    )

    private fun city(id: String, name: String, province: String) =
        City(id, name, province, GeoCoordinates(35.0, 51.0), ZoneId.of("Asia/Tehran"))

    @Test
    fun `search by persian name`() {
        val result = CitySearch.search("تهران", cities)
        assertEquals(listOf("تهران"), result.map { it.name })
    }

    @Test
    fun `search normalizes arabic characters`() {
        // Type the Arabic ي (U+064A) form of شیراز
        val result = CitySearch.search("شيراز", cities) // Arabic ي
        assertEquals(listOf("شیراز"), result.map { it.name })
    }

    @Test
    fun `prefix match ranks before substring`() {
        val result = CitySearch.search("کرمان", cities)
        // Both "کرمان" and "کرمانشاه" start with کرمان; shorter (exact) first.
        assertEquals("کرمان", result.first().name)
    }

    @Test
    fun `search by province`() {
        val result = CitySearch.search("فارس", cities)
        assertEquals(listOf("شیراز"), result.map { it.name })
    }

    @Test
    fun `empty query returns all`() {
        assertEquals(cities.size, CitySearch.search("", cities).size)
    }

    @Test
    fun `no match returns empty`() {
        assertTrue(CitySearch.search("ناموجود", cities).isEmpty())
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
