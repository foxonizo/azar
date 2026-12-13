package ir.timeir.domain.city

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CityParserTest {

    private fun loadCities(): String =
        javaClass.getResourceAsStream("/cities.json")!!.bufferedReader(Charsets.UTF_8).readText()

    @Test
    fun `parses the full city database`() {
        val cities = CityParser.parse(loadCities())
        assertTrue("expected at least 100 cities", cities.size >= 100)

        // Unique ids.
        assertEquals(cities.size, cities.map { it.id }.toSet().size)
        // Every city is in Iran's timezone.
        assertTrue(cities.all { it.timezone.id == "Asia/Tehran" })
        // Tehran is present and is the default.
        assertTrue(cities.any { it.id == "tehran" && it.name == "تهران" })
    }

    @Test
    fun `every city has valid coordinates`() {
        val cities = CityParser.parse(loadCities())
        for (c in cities) {
            assertTrue("${c.id} latitude", c.coordinates.latitude in 24.0..40.0)
            assertTrue("${c.id} longitude", c.coordinates.longitude in 44.0..63.5)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun `duplicate ids throw`() {
        val json = """[
            {"id":"a","name":"آ","province":"پ","latitude":35.0,"longitude":51.0,"timezone":"Asia/Tehran"},
            {"id":"a","name":"ب","province":"پ","latitude":36.0,"longitude":52.0,"timezone":"Asia/Tehran"}
        ]"""
        CityParser.parse(json)
    }

    @Test(expected = Exception::class)
    fun `missing name throws`() {
        val json = """[{"id":"a","province":"پ","latitude":35.0,"longitude":51.0}]"""
        CityParser.parse(json)
    }
}
