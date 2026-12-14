package ir.timeir.ui.converter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * The converter is the screen most likely to go subtly wrong, because the same
 * three fields are reinterpreted when the source calendar changes.
 */
class ConverterViewModelTest {

    private fun viewModelAt(gregorian: LocalDate): ConverterViewModel {
        val viewModel = ConverterViewModel()
        val jalali = ir.timeir.domain.calendar.JalaliDate.fromGregorian(gregorian)
        viewModel.updateYear(jalali.year)
        viewModel.updateMonth(jalali.month)
        viewModel.updateDay(jalali.day)
        return viewModel
    }

    @Test
    fun `nowruz 1405 converts to 21 march 2026`() {
        val viewModel = viewModelAt(LocalDate.of(2026, 3, 21))
        val result = viewModel.result()
        assertNotNull(result)
        assertEquals(1405, result!!.jalali.year)
        assertEquals(1, result.jalali.month)
        assertEquals(1, result.jalali.day)
        assertEquals(LocalDate.of(2026, 3, 21), result.gregorian)
    }

    @Test
    fun `switching to the gregorian source shows the gregorian fields`() {
        val viewModel = viewModelAt(LocalDate.of(2026, 3, 21))
        viewModel.selectSource(CalendarKind.GREGORIAN)

        assertEquals(2026, viewModel.year)
        assertEquals(3, viewModel.month)
        assertEquals(21, viewModel.day)
    }

    @Test
    fun `switching calendars preserves the physical day`() {
        val viewModel = viewModelAt(LocalDate.of(2026, 3, 21))
        viewModel.selectSource(CalendarKind.HIJRI)

        // The lunar fields are now Hijri, but they must still denote 21 March 2026.
        assertEquals(1447, viewModel.year)
        assertEquals(LocalDate.of(2026, 3, 21), viewModel.result()?.gregorian)
    }

    @Test
    fun `months and days are clamped to the source calendar`() {
        val viewModel = viewModelAt(LocalDate.of(2026, 3, 21))
        viewModel.updateMonth(15)
        assertEquals(12, viewModel.month)

        viewModel.updateMonth(7)
        viewModel.updateDay(31)
        // Meher has 30 days, so the day must fall back to 30.
        assertEquals(30, viewModel.day)
        assertTrue(viewModel.result() != null)
    }

    @Test
    fun `editing a leap esfand day is accepted`() {
        val viewModel = viewModelAt(LocalDate.of(2026, 3, 21))
        viewModel.updateYear(1403)
        viewModel.updateMonth(12)
        viewModel.updateDay(30)

        assertEquals(30, viewModel.day)
        assertEquals(30, viewModel.maxDay())
        assertNotNull(viewModel.result())
    }
}
