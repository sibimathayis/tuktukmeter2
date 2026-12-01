package au.sibimathew.tuktukmeter.meter

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** One GPS fix, independent of Android's Location class so it can be unit tested. */
data class LocationSample(
    val latitude: Double,
    val longitude: Double,
    /**
     * Time of the fix in milliseconds. Only differences are used, so a monotonic
     * clock (e.g. Android's elapsed realtime) is preferred over wall-clock time.
     */
    val timeMillis: Long,
    /** Speed reported by the GPS (Doppler), in metres per second, if available. */
    val speedMps: Double? = null,
    /** Horizontal accuracy radius in metres, if available. */
    val accuracyM: Double? = null,
)

object Geo {
    private const val EARTH_RADIUS_M = 6_371_008.8

    /** Great-circle distance between two points in metres (haversine formula). */
    fun distanceMetres(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dPhi = Math.toRadians(lat2 - lat1)
        val dLambda = Math.toRadians(lon2 - lon1)
        val a = sin(dPhi / 2).pow(2) + cos(phi1) * cos(phi2) * sin(dLambda / 2).pow(2)
        return 2 * EARTH_RADIUS_M * asin(sqrt(a.coerceIn(0.0, 1.0)))
    }

    fun distanceMetres(a: LocationSample, b: LocationSample): Double =
        distanceMetres(a.latitude, a.longitude, b.latitude, b.longitude)
}
