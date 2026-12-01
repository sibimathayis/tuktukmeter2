package au.sibimathew.tuktukmeter.fare

import au.sibimathew.tuktukmeter.fare.nsw.NswCountryRegion
import au.sibimathew.tuktukmeter.fare.nsw.NswUrbanRegion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class NswFareRegionsTest {

    private val holidays: (LocalDate) -> Boolean = NswPublicHolidays::isPublicHoliday

    // 2026-12-01 is a Tuesday.
    private val tuesdayNoon = LocalDateTime.of(2026, 12, 1, 12, 0)

    @Test
    fun urbanDaytimeUsesDayRateWithoutPeak() {
        val tariff = NswUrbanRegion.tariffFor(tuesdayNoon, holidays)
        assertEquals(RateKind.DAY, tariff.rateKind)
        assertEquals(5.17, tariff.hiringCharge, 0.0)
        assertEquals(0.0, tariff.peakHiringCharge, 0.0)
        assertEquals(2.61, tariff.distanceRate.firstBandPerKm, 0.0)
        assertEquals(2.37, tariff.distanceRate.thereafterPerKm, 0.0)
        assertEquals(1.13, tariff.waitingPerMinute, 1e-9)
        assertEquals(26.0, tariff.waitingSpeedThresholdKmh, 0.0)
    }

    @Test
    fun urbanWeeknightUsesNightRateWithoutPeak() {
        val tariff = NswUrbanRegion.tariffFor(LocalDateTime.of(2026, 12, 1, 22, 0), holidays)
        assertEquals(RateKind.NIGHT, tariff.rateKind)
        assertEquals(3.10, tariff.distanceRate.firstBandPerKm, 0.0)
        assertEquals(2.82, tariff.distanceRate.thereafterPerKm, 0.0)
        assertFalse(tariff.isPeak)
    }

    @Test
    fun urbanNightEndsAt6am() {
        assertEquals(RateKind.NIGHT, NswUrbanRegion.tariffFor(LocalDateTime.of(2026, 12, 2, 5, 59), holidays).rateKind)
        assertEquals(RateKind.DAY, NswUrbanRegion.tariffFor(LocalDateTime.of(2026, 12, 2, 6, 0), holidays).rateKind)
        assertEquals(RateKind.DAY, NswUrbanRegion.tariffFor(LocalDateTime.of(2026, 12, 2, 21, 59), holidays).rateKind)
    }

    @Test
    fun urbanPeakOnFridayAndSaturdayNights() {
        // Friday 4 Dec 2026, 11pm.
        assertTrue(NswUrbanRegion.tariffFor(LocalDateTime.of(2026, 12, 4, 23, 0), holidays).isPeak)
        // Early Saturday morning still belongs to Friday night.
        assertTrue(NswUrbanRegion.tariffFor(LocalDateTime.of(2026, 12, 5, 3, 0), holidays).isPeak)
        // Early Sunday morning belongs to Saturday night.
        assertTrue(NswUrbanRegion.tariffFor(LocalDateTime.of(2026, 12, 6, 3, 0), holidays).isPeak)
        // Sunday night is not peak (Monday 7 Dec is not a holiday).
        assertFalse(NswUrbanRegion.tariffFor(LocalDateTime.of(2026, 12, 6, 23, 0), holidays).isPeak)
        // Early Monday morning belongs to Sunday night: not peak.
        assertFalse(NswUrbanRegion.tariffFor(LocalDateTime.of(2026, 12, 7, 3, 0), holidays).isPeak)
        val peak = NswUrbanRegion.tariffFor(LocalDateTime.of(2026, 12, 4, 23, 0), holidays)
        assertEquals(2.65, peak.peakHiringCharge, 0.0)
    }

    @Test
    fun urbanPeakOnNightBeforePublicHoliday() {
        // Thursday 24 Dec 2026, the night before Christmas Day.
        assertTrue(NswUrbanRegion.tariffFor(LocalDateTime.of(2026, 12, 24, 22, 30), holidays).isPeak)
        // Sunday 4 Oct 2026, the night before Labour Day.
        assertTrue(NswUrbanRegion.tariffFor(LocalDateTime.of(2026, 10, 4, 23, 0), holidays).isPeak)
    }

    @Test
    fun countryRates() {
        val day = NswCountryRegion.tariffFor(tuesdayNoon, holidays)
        assertEquals(RateKind.DAY, day.rateKind)
        assertEquals(5.29, day.hiringCharge, 0.0)
        assertEquals(2.49, day.distanceRate.firstBandPerKm, 0.0)
        assertEquals(3.41, day.distanceRate.thereafterPerKm, 0.0)
        assertEquals(1.081, day.waitingPerMinute, 1e-9)
        assertFalse(day.isPeak)

        val night = NswCountryRegion.tariffFor(LocalDateTime.of(2026, 12, 1, 23, 0), holidays)
        assertEquals(RateKind.NIGHT, night.rateKind)
        assertEquals(2.97, night.distanceRate.firstBandPerKm, 0.0)
        assertEquals(4.07, night.distanceRate.thereafterPerKm, 0.0)
    }

    @Test
    fun countryHolidayRateOnSundaysAndPublicHolidays() {
        // Sunday 6 Dec 2026, midday.
        assertEquals(RateKind.HOLIDAY, NswCountryRegion.tariffFor(LocalDateTime.of(2026, 12, 6, 12, 0), holidays).rateKind)
        // Christmas Day 2026 (Friday), midday.
        assertEquals(RateKind.HOLIDAY, NswCountryRegion.tariffFor(LocalDateTime.of(2026, 12, 25, 12, 0), holidays).rateKind)
        // Manual override for a one-off holiday.
        assertEquals(RateKind.HOLIDAY, NswCountryRegion.tariffFor(tuesdayNoon) { true }.rateKind)
        // Night rate wins at night, even on a Sunday.
        assertEquals(RateKind.NIGHT, NswCountryRegion.tariffFor(LocalDateTime.of(2026, 12, 6, 23, 0), holidays).rateKind)
    }

    @Test
    fun distanceRateBands() {
        val rate = NswUrbanRegion.DAY_RATE
        assertEquals(2.61 * 10, rate.chargeBetween(0.0, 10.0), 1e-9)
        assertEquals(2.61 * 12 + 2.37 * 3, rate.chargeBetween(0.0, 15.0), 1e-9)
        // A segment straddling the 12 km boundary.
        assertEquals(2.61 * 1 + 2.37 * 1, rate.chargeBetween(11.0, 13.0), 1e-9)
        assertEquals(0.0, rate.chargeBetween(5.0, 5.0), 0.0)
    }

    @Test
    fun registryFindsRegions() {
        assertEquals(NswUrbanRegion, FareRegions.byId("nsw-urban"))
        assertEquals(NswCountryRegion, FareRegions.byId("nsw-country"))
        assertEquals(FareRegions.default, FareRegions.byId("unknown"))
        assertEquals(2, FareRegions.forState(AustralianState.NSW).size)
    }
}
