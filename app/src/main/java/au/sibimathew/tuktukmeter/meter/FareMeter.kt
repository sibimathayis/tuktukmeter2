package au.sibimathew.tuktukmeter.meter

import au.sibimathew.tuktukmeter.fare.AppliedTariff
import au.sibimathew.tuktukmeter.fare.FareBreakdown
import au.sibimathew.tuktukmeter.fare.FareOptions
import au.sibimathew.tuktukmeter.fare.FareRegion

/**
 * What the meter shows at a point in time.
 */
data class MeterReading(
    val startLocation: LocationSample,
    val lastLocation: LocationSample,
    val elapsedMillis: Long,
    /** All distance travelled, in metres (for display). */
    val totalDistanceM: Double,
    /** Distance travelled at or above the waiting threshold, which is charged per km. */
    val chargedDistanceM: Double,
    /** Time spent below the waiting threshold, which is charged per minute. */
    val waitingMillis: Long,
    val currentSpeedKmh: Double,
    /** True when the latest segment was charged as waiting time. */
    val isWaiting: Boolean,
    val tollsDollars: Double,
    val fare: FareBreakdown,
)

/**
 * A passenger-side taxi meter. Feed it GPS fixes with [onLocation]; it works out
 * the speed and distance of each segment between fixes and charges it the way a
 * NSW taxi meter does: per kilometre while moving at or above the threshold
 * speed (26 km/h in NSW), per minute of waiting time below it.
 *
 * Pure Kotlin, no Android dependencies.
 */
class FareMeter(
    val region: FareRegion,
    val tariff: AppliedTariff,
    val startLocation: LocationSample,
    private var options: FareOptions = FareOptions(),
) {
    private var anchor: LocationSample = startLocation
    private var lastTimeMillis: Long = startLocation.timeMillis
    private var lastSample: LocationSample = startLocation

    private var totalDistanceM = 0.0
    private var chargedDistanceM = 0.0
    private var waitingMillis = 0L
    private var distanceCharge = 0.0
    private var waitingCharge = 0.0
    private var tolls = 0.0
    private var currentSpeedKmh = 0.0
    private var isWaiting = true

    /** Process one GPS fix and return the updated reading. */
    fun onLocation(sample: LocationSample): MeterReading {
        val dtMillis = sample.timeMillis - lastTimeMillis
        if (dtMillis <= 0) return reading()

        val accuracy = sample.accuracyM
        if (accuracy != null && accuracy > MAX_ACCURACY_M) {
            // Too inaccurate to trust. Time keeps running; the next good fix covers the gap.
            return reading()
        }

        val dtSeconds = dtMillis / 1000.0
        val displacement = Geo.distanceMetres(anchor, sample)
        val averageSpeedMps = displacement / dtSeconds
        if (averageSpeedMps > MAX_PLAUSIBLE_SPEED_MPS) {
            // A GPS jump, not real movement. Drop the fix.
            return reading()
        }

        // Prefer the GPS Doppler speed for short gaps; for long gaps (e.g. after a
        // tunnel) the average over the gap is a better description of the segment.
        val reportedSpeed = sample.speedMps
        val longGap = dtMillis > LONG_GAP_MILLIS
        val speedMps = if (reportedSpeed != null && !longGap) reportedSpeed else averageSpeedMps

        // Ignore GPS drift while stopped: small displacement within the accuracy radius.
        val jitterRadius = maxOf(MIN_MOVEMENT_M, accuracy ?: 0.0)
        val isJitter = displacement < jitterRadius && speedMps < STATIONARY_SPEED_MPS
        val segmentDistance = if (isJitter) 0.0 else displacement

        currentSpeedKmh = if (isJitter) 0.0 else speedMps * 3.6
        isWaiting = currentSpeedKmh < tariff.waitingSpeedThresholdKmh

        if (isWaiting) {
            waitingMillis += dtMillis
            waitingCharge += tariff.waitingPerMinute * (dtSeconds / 60.0)
        } else {
            val fromKm = chargedDistanceM / 1000.0
            val toKm = (chargedDistanceM + segmentDistance) / 1000.0
            distanceCharge += tariff.distanceRate.chargeBetween(fromKm, toKm)
            chargedDistanceM += segmentDistance
        }
        totalDistanceM += segmentDistance

        if (!isJitter) anchor = sample
        lastTimeMillis = sample.timeMillis
        lastSample = sample
        return reading()
    }

    fun addToll(amountDollars: Double): MeterReading {
        if (amountDollars > 0) tolls += amountDollars
        return reading()
    }

    fun updateOptions(newOptions: FareOptions): MeterReading {
        options = newOptions
        return reading()
    }

    fun reading(): MeterReading = MeterReading(
        startLocation = startLocation,
        lastLocation = lastSample,
        elapsedMillis = lastTimeMillis - startLocation.timeMillis,
        totalDistanceM = totalDistanceM,
        chargedDistanceM = chargedDistanceM,
        waitingMillis = waitingMillis,
        currentSpeedKmh = currentSpeedKmh,
        isWaiting = isWaiting,
        tollsDollars = tolls,
        fare = FareBreakdown.calculate(
            tariff = tariff,
            extras = region.extras,
            options = options,
            distanceCharge = distanceCharge,
            waitingCharge = waitingCharge,
            tolls = tolls,
        ),
    )

    companion object {
        /** Fixes less accurate than this (metres) are ignored. */
        const val MAX_ACCURACY_M = 50.0
        /** About 250 km/h; anything faster between fixes is a GPS glitch. */
        const val MAX_PLAUSIBLE_SPEED_MPS = 70.0
        /** Below this speed (about 3.6 km/h) small movements are treated as GPS drift. */
        const val STATIONARY_SPEED_MPS = 1.0
        const val MIN_MOVEMENT_M = 5.0
        const val LONG_GAP_MILLIS = 10_000L
    }
}
