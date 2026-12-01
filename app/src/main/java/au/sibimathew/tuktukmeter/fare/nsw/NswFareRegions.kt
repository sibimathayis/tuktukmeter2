package au.sibimathew.tuktukmeter.fare.nsw

import au.sibimathew.tuktukmeter.fare.AppliedTariff
import au.sibimathew.tuktukmeter.fare.AustralianState
import au.sibimathew.tuktukmeter.fare.DistanceRate
import au.sibimathew.tuktukmeter.fare.FareRegion
import au.sibimathew.tuktukmeter.fare.FareSource
import au.sibimathew.tuktukmeter.fare.NswPublicHolidays
import au.sibimathew.tuktukmeter.fare.RateKind
import au.sibimathew.tuktukmeter.fare.RegionExtras
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Maximum rank and hail taxi fares in NSW, from the
 * Point to Point Transport (Fares) Order 2026, effective 1 June 2026.
 *
 * Booked taxi fares are not regulated in NSW, so these are the most a passenger
 * can be charged for a taxi hailed in the street or taken from a rank.
 */
object NswFares2026 {
    val source = FareSource(
        title = "Point to Point Transport (Fares) Order 2026 (NSW)",
        url = "https://legislation.nsw.gov.au/view/pdf/asmade/sl-2026-201",
        effectiveFrom = LocalDate.of(2026, 6, 1),
    )

    /** Passenger-friendly summary of the same fares from Transport for NSW. */
    const val SUMMARY_URL =
        "https://transportnsw.info/travel-info/ways-to-get-around/taxi-hire-vehicle/rank-hail-taxi-fares-charges"

    const val WAITING_SPEED_THRESHOLD_KMH = 26.0
    const val BAND_KM = 12.0

    val extras = RegionExtras(
        passengerLevy = 1.32,
        passengerLevyLabel = "Passenger Service Levy",
        maxiCabMultiplier = 1.5,
        maxNonCashSurcharge = 0.05,
    )

    /** Night rates apply to journeys commencing between 10pm and 6am. */
    fun isNight(start: LocalDateTime): Boolean = start.hour >= 22 || start.hour < 6
}

/**
 * Urban Area: the Metropolitan, Newcastle and Wollongong transport districts,
 * the Blue Mountains, Central Coast and Shellharbour LGAs, and listed townships.
 */
object NswUrbanRegion : FareRegion {
    override val id = "nsw-urban"
    override val state = AustralianState.NSW
    override val displayName = "NSW Urban"
    override val description =
        "Sydney, Newcastle, Wollongong, Blue Mountains, Central Coast and nearby urban areas"
    override val source = NswFares2026.source
    override val extras = NswFares2026.extras
    override val publicHolidays = NswPublicHolidays

    const val HIRING_CHARGE = 5.17
    const val PEAK_HIRING_CHARGE = 2.65
    const val WAITING_PER_MINUTE = 1.130
    val DAY_RATE = DistanceRate(NswFares2026.BAND_KM, 2.61, 2.37)
    val NIGHT_RATE = DistanceRate(NswFares2026.BAND_KM, 3.10, 2.82)

    override fun tariffFor(start: LocalDateTime, isPublicHoliday: (LocalDate) -> Boolean): AppliedTariff {
        val night = NswFares2026.isNight(start)
        return AppliedTariff(
            regionId = id,
            rateKind = if (night) RateKind.NIGHT else RateKind.DAY,
            hiringCharge = HIRING_CHARGE,
            peakHiringCharge = if (isPeak(start, isPublicHoliday)) PEAK_HIRING_CHARGE else 0.0,
            distanceRate = if (night) NIGHT_RATE else DAY_RATE,
            waitingPerMinute = WAITING_PER_MINUTE,
            waitingSpeedThresholdKmh = NswFares2026.WAITING_SPEED_THRESHOLD_KMH,
        )
    }

    /**
     * Peak time: a journey commencing between 10pm on a Friday, Saturday or the
     * day before a public holiday and 6am the next day.
     */
    fun isPeak(start: LocalDateTime, isPublicHoliday: (LocalDate) -> Boolean): Boolean {
        val peakEvening: LocalDate = when {
            start.hour >= 22 -> start.toLocalDate()
            start.hour < 6 -> start.toLocalDate().minusDays(1)
            else -> return false
        }
        return peakEvening.dayOfWeek == DayOfWeek.FRIDAY ||
            peakEvening.dayOfWeek == DayOfWeek.SATURDAY ||
            isPublicHoliday(peakEvening.plusDays(1))
    }
}

/** Country Area: everywhere in NSW outside the Urban Area (some border towns are exempt). */
object NswCountryRegion : FareRegion {
    override val id = "nsw-country"
    override val state = AustralianState.NSW
    override val displayName = "NSW Country"
    override val description = "Regional NSW outside the urban areas"
    override val source = NswFares2026.source
    override val extras = NswFares2026.extras
    override val publicHolidays = NswPublicHolidays

    const val HIRING_CHARGE = 5.29
    const val WAITING_PER_MINUTE = 1.081
    val DAY_RATE = DistanceRate(NswFares2026.BAND_KM, 2.49, 3.41)
    val NIGHT_RATE = DistanceRate(NswFares2026.BAND_KM, 2.97, 4.07)
    val HOLIDAY_RATE = DistanceRate(NswFares2026.BAND_KM, 2.97, 4.07)

    override fun tariffFor(start: LocalDateTime, isPublicHoliday: (LocalDate) -> Boolean): AppliedTariff {
        val kind = when {
            NswFares2026.isNight(start) -> RateKind.NIGHT
            start.dayOfWeek == DayOfWeek.SUNDAY || isPublicHoliday(start.toLocalDate()) -> RateKind.HOLIDAY
            else -> RateKind.DAY
        }
        return AppliedTariff(
            regionId = id,
            rateKind = kind,
            hiringCharge = HIRING_CHARGE,
            peakHiringCharge = 0.0,
            distanceRate = when (kind) {
                RateKind.DAY -> DAY_RATE
                RateKind.NIGHT -> NIGHT_RATE
                RateKind.HOLIDAY -> HOLIDAY_RATE
            },
            waitingPerMinute = WAITING_PER_MINUTE,
            waitingSpeedThresholdKmh = NswFares2026.WAITING_SPEED_THRESHOLD_KMH,
        )
    }
}
