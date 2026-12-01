package au.sibimathew.tuktukmeter.fare

import java.time.LocalDate

/** Where a set of fare rules came from, so the app can cite it. */
data class FareSource(
    val title: String,
    val url: String,
    val effectiveFrom: LocalDate,
)

/**
 * A per-kilometre rate that changes after a set distance, e.g. NSW charges one
 * rate for the first 12 km of a journey and another rate after that.
 */
data class DistanceRate(
    val firstBandKm: Double,
    val firstBandPerKm: Double,
    val thereafterPerKm: Double,
) {
    /** Charge (in dollars) for travelling from [fromKm] to [toKm] of chargeable distance. */
    fun chargeBetween(fromKm: Double, toKm: Double): Double {
        if (toKm <= fromKm) return 0.0
        val inFirstBand = (minOf(toKm, firstBandKm) - fromKm).coerceAtLeast(0.0)
        val afterBand = (toKm - maxOf(fromKm, firstBandKm)).coerceAtLeast(0.0)
        return inFirstBand * firstBandPerKm + afterBand * thereafterPerKm
    }

    companion object {
        fun flat(perKm: Double) = DistanceRate(Double.MAX_VALUE, perKm, perKm)
    }
}

/** Which kind of distance rate applies to a journey. */
enum class RateKind(val label: String) {
    DAY("Day rate"),
    NIGHT("Night rate"),
    HOLIDAY("Holiday rate"),
}

/**
 * The rules that apply to one particular journey, fixed when the journey starts.
 * All amounts are in dollars (AUD).
 */
data class AppliedTariff(
    val regionId: String,
    val rateKind: RateKind,
    val hiringCharge: Double,
    /** Extra fixed charge for journeys that start in a peak period, 0 if none. */
    val peakHiringCharge: Double,
    val distanceRate: DistanceRate,
    val waitingPerMinute: Double,
    /** Below this speed the meter charges waiting time; at or above it, distance. */
    val waitingSpeedThresholdKmh: Double,
) {
    val isPeak: Boolean get() = peakHiringCharge > 0.0
}
