package au.sibimathew.tuktukmeter.fare

import kotlin.math.abs
import kotlin.math.roundToLong

/** Passenger choices that change the fare. */
data class FareOptions(
    val addPassengerLevy: Boolean = true,
    val maxiCab: Boolean = false,
    val nonCashPayment: Boolean = false,
)

/** Itemised fare, every amount in whole cents. */
data class FareBreakdown(
    val hiringCents: Long,
    val peakHiringCents: Long,
    val distanceCents: Long,
    val waitingCents: Long,
    val maxiCabCents: Long,
    val levyCents: Long,
    val tollsCents: Long,
    val nonCashSurchargeCents: Long,
) {
    val totalCents: Long
        get() = hiringCents + peakHiringCents + distanceCents + waitingCents +
            maxiCabCents + levyCents + tollsCents + nonCashSurchargeCents

    companion object {
        fun calculate(
            tariff: AppliedTariff,
            extras: RegionExtras,
            options: FareOptions,
            distanceCharge: Double,
            waitingCharge: Double,
            tolls: Double,
        ): FareBreakdown {
            val hiring = tariff.hiringCharge.toCents()
            val peak = tariff.peakHiringCharge.toCents()
            val distance = distanceCharge.toCents()
            val waiting = waitingCharge.toCents()
            val metered = hiring + peak + distance + waiting
            val maxi = if (options.maxiCab && extras.maxiCabMultiplier > 1.0) {
                (metered * (extras.maxiCabMultiplier - 1.0)).roundToLong()
            } else {
                0L
            }
            val levy = if (options.addPassengerLevy) extras.passengerLevy.toCents() else 0L
            val tollCents = tolls.toCents()
            val beforeSurcharge = metered + maxi + levy + tollCents
            val surcharge = if (options.nonCashPayment) {
                (beforeSurcharge * extras.maxNonCashSurcharge).roundToLong()
            } else {
                0L
            }
            return FareBreakdown(hiring, peak, distance, waiting, maxi, levy, tollCents, surcharge)
        }
    }
}

fun Double.toCents(): Long = (this * 100.0).roundToLong()

/** Formats cents as dollars, e.g. 1234 -> "$12.34". */
fun formatDollars(cents: Long): String {
    val sign = if (cents < 0) "-" else ""
    val amount = abs(cents)
    val dollars = amount / 100
    val remainder = (amount % 100).toString().padStart(2, '0')
    return sign + "$" + dollars + "." + remainder
}
