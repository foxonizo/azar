package ir.timeir.domain.format

import ir.timeir.domain.calendar.JalaliDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class AgeCalculatorTest {

    private fun jalali(y: Int, m: Int, d: Int): LocalDate = JalaliDate(y, m, d).toGregorian()

    @Test
    fun `exact age counts jalali years months and days`() {
        val birth = jalali(1370, 5, 10)
        val on = jalali(1405, 9, 24)
        val age = AgeCalculator.between(birth, on)!!
        assertEquals(35, age.years)
        assertEquals(4, age.months)
        assertEquals(14, age.days)
    }

    @Test
    fun `age borrows days from the previous month`() {
        val birth = jalali(1400, 1, 20)
        val on = jalali(1401, 2, 5)
        val age = AgeCalculator.between(birth, on)!!
        assertEquals(1, age.years)
        assertEquals(0, age.months)
        assertEquals(16, age.days) // 11 remaining in Farvardin + 5 in Ordibehesht
    }

    @Test
    fun `age on the birthday itself has zero months and days`() {
        val birth = jalali(1400, 9, 12)
        val age = AgeCalculator.between(birth, jalali(1405, 9, 12))!!
        assertEquals(5, age.years)
        assertEquals(0, age.months)
        assertEquals(0, age.days)
        assertEquals(0, age.daysToNextBirthday)
    }

    @Test
    fun `birth date after the reference date is rejected`() {
        assertNull(AgeCalculator.between(jalali(1410, 1, 1), jalali(1405, 1, 1)))
    }

    @Test
    fun `next birthday clamps 30 esfand in a common year`() {
        // 1403 is leap (30 Esfand exists), 1405 is common (29 Esfand).
        val birth = jalali(1403, 12, 30)
        val on = jalali(1405, 1, 1)
        val next = AgeCalculator.nextBirthday(birth, on)
        assertEquals(jalali(1405, 12, 29), next)
        val age = AgeCalculator.between(birth, on)!!
        assertEquals(next, age.nextBirthday)
        assertEquals(364L, age.daysToNextBirthday)
    }
}
