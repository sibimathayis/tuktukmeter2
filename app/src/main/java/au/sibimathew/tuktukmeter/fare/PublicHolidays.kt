package au.sibimathew.tuktukmeter.fare

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Public holiday rules for one state or territory. */
interface PublicHolidayCalendar {
    fun isPublicHoliday(date: LocalDate): Boolean
}

/**
 * NSW public holidays under the Public Holidays Act 2010 (NSW), computed from the
 * standing rules. One-off holidays proclaimed by the Minister are not included;
 * the app lets the passenger mark today as a public holiday for those.
 */
object NswPublicHolidays : PublicHolidayCalendar {

    override fun isPublicHoliday(date: LocalDate): Boolean = date in holidaysFor(date.year)

    private val cache = mutableMapOf<Int, Set<LocalDate>>()

    fun holidaysFor(year: Int): Set<LocalDate> = synchronized(cache) {
        cache.getOrPut(year) { compute(year) }
    }

    private fun compute(year: Int): Set<LocalDate> {
        val days = mutableSetOf<LocalDate>()

        // New Year's Day, plus the following Monday if it falls on a weekend.
        val newYear = LocalDate.of(year, 1, 1)
        days += newYear
        if (newYear.isWeekend()) days += newYear.with(TemporalAdjusters.next(DayOfWeek.MONDAY))

        // Australia Day moves to the Monday if it falls on a weekend.
        val australiaDay = LocalDate.of(year, 1, 26)
        days += if (australiaDay.isWeekend()) {
            australiaDay.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
        } else {
            australiaDay
        }

        // Easter: Good Friday to Easter Monday.
        val easterSunday = easterSunday(year)
        days += easterSunday.minusDays(2)
        days += easterSunday.minusDays(1)
        days += easterSunday
        days += easterSunday.plusDays(1)

        // Anzac Day (no substitute day in NSW).
        days += LocalDate.of(year, 4, 25)

        // King's Birthday: second Monday in June.
        days += LocalDate.of(year, 6, 1)
            .with(TemporalAdjusters.dayOfWeekInMonth(2, DayOfWeek.MONDAY))

        // Labour Day: first Monday in October.
        days += LocalDate.of(year, 10, 1)
            .with(TemporalAdjusters.firstInMonth(DayOfWeek.MONDAY))

        // Christmas Day and Boxing Day, with additional days when they fall on a weekend.
        val christmas = LocalDate.of(year, 12, 25)
        val boxing = LocalDate.of(year, 12, 26)
        days += christmas
        days += boxing
        when (christmas.dayOfWeek) {
            DayOfWeek.FRIDAY -> days += LocalDate.of(year, 12, 28) // Boxing Day on Saturday
            DayOfWeek.SATURDAY -> {
                days += LocalDate.of(year, 12, 27) // Monday for Christmas
                days += LocalDate.of(year, 12, 28) // Tuesday for Boxing Day
            }
            DayOfWeek.SUNDAY -> days += LocalDate.of(year, 12, 27) // Tuesday for Christmas
            else -> Unit
        }

        return days
    }

    private fun LocalDate.isWeekend() =
        dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY

    /** Anonymous Gregorian algorithm (Meeus/Jones/Butcher). */
    internal fun easterSunday(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = ((h + l - 7 * m + 114) % 31) + 1
        return LocalDate.of(year, month, day)
    }
}
