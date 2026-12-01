package au.sibimathew.tuktukmeter.fare

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class NswPublicHolidaysTest {

    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)

    @Test
    fun easterDates() {
        assertEquals(d(2025, 4, 20), NswPublicHolidays.easterSunday(2025))
        assertEquals(d(2026, 4, 5), NswPublicHolidays.easterSunday(2026))
        assertEquals(d(2027, 3, 28), NswPublicHolidays.easterSunday(2027))
    }

    @Test
    fun holidays2026() {
        val expected = setOf(
            d(2026, 1, 1), // New Year's Day
            d(2026, 1, 26), // Australia Day
            d(2026, 4, 3), d(2026, 4, 4), d(2026, 4, 5), d(2026, 4, 6), // Easter
            d(2026, 4, 25), // Anzac Day
            d(2026, 6, 8), // King's Birthday
            d(2026, 10, 5), // Labour Day
            d(2026, 12, 25), d(2026, 12, 26), // Christmas (Fri), Boxing Day (Sat)
            d(2026, 12, 28), // additional day for Boxing Day on a Saturday
        )
        assertEquals(expected, NswPublicHolidays.holidaysFor(2026))
    }

    @Test
    fun weekendSubstitutes2027() {
        // Christmas 2027 is a Saturday and Boxing Day a Sunday.
        assertTrue(NswPublicHolidays.isPublicHoliday(d(2027, 12, 27)))
        assertTrue(NswPublicHolidays.isPublicHoliday(d(2027, 12, 28)))
        // King's Birthday 2027 is 14 June.
        assertTrue(NswPublicHolidays.isPublicHoliday(d(2027, 6, 14)))
    }

    @Test
    fun australiaDayMovesToMonday() {
        // 26 Jan 2025 was a Sunday, so the holiday was Monday 27 Jan.
        assertTrue(NswPublicHolidays.isPublicHoliday(d(2025, 1, 27)))
        assertFalse(NswPublicHolidays.isPublicHoliday(d(2025, 1, 26)))
    }

    @Test
    fun ordinaryDayIsNotHoliday() {
        assertFalse(NswPublicHolidays.isPublicHoliday(d(2026, 12, 1)))
    }
}
