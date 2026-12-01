package au.sibimathew.tuktukmeter.fare

import au.sibimathew.tuktukmeter.fare.nsw.NswCountryRegion
import au.sibimathew.tuktukmeter.fare.nsw.NswUrbanRegion
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

enum class AustralianState(val code: String, val displayName: String, val timeZone: ZoneId) {
    NSW("NSW", "New South Wales", ZoneId.of("Australia/Sydney")),
    VIC("VIC", "Victoria", ZoneId.of("Australia/Melbourne")),
    QLD("QLD", "Queensland", ZoneId.of("Australia/Brisbane")),
    SA("SA", "South Australia", ZoneId.of("Australia/Adelaide")),
    WA("WA", "Western Australia", ZoneId.of("Australia/Perth")),
    TAS("TAS", "Tasmania", ZoneId.of("Australia/Hobart")),
    ACT("ACT", "Australian Capital Territory", ZoneId.of("Australia/Sydney")),
    NT("NT", "Northern Territory", ZoneId.of("Australia/Darwin")),
}

/** Optional charges a region allows on top of the metered fare. */
data class RegionExtras(
    /** Fixed levy that may be added to each trip (e.g. NSW Passenger Service Levy), 0 if none. */
    val passengerLevy: Double = 0.0,
    val passengerLevyLabel: String = "Passenger levy",
    /** Multiplier for a maxi cab (5+ passengers), 1.0 if not allowed. */
    val maxiCabMultiplier: Double = 1.0,
    /** Maximum surcharge for card / non-cash payment, as a fraction (0.05 = 5%). */
    val maxNonCashSurcharge: Double = 0.0,
)

/**
 * The fare rules for one area of one state or territory. To support a new
 * region, implement this interface and add it to [FareRegions.all].
 */
interface FareRegion {
    /** Stable id stored in settings, e.g. "nsw-urban". */
    val id: String
    val state: AustralianState
    val displayName: String
    val description: String
    val source: FareSource
    val extras: RegionExtras
    val publicHolidays: PublicHolidayCalendar

    /**
     * The tariff for a journey that starts at [start] (local time in the region's
     * state). [isPublicHoliday] lets the caller override holiday detection.
     */
    fun tariffFor(start: LocalDateTime, isPublicHoliday: (LocalDate) -> Boolean): AppliedTariff
}

object FareRegions {
    val all: List<FareRegion> = listOf(NswUrbanRegion, NswCountryRegion)

    val default: FareRegion = NswUrbanRegion

    fun byId(id: String?): FareRegion = all.firstOrNull { it.id == id } ?: default

    fun forState(state: AustralianState): List<FareRegion> = all.filter { it.state == state }
}
