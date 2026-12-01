package au.sibimathew.tuktukmeter.meter

import au.sibimathew.tuktukmeter.fare.FareOptions
import au.sibimathew.tuktukmeter.fare.formatDollars
import au.sibimathew.tuktukmeter.fare.nsw.NswUrbanRegion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class FareMeterTest {

    private val dayTariff = NswUrbanRegion.tariffFor(LocalDateTime.of(2026, 12, 1, 12, 0)) { false }

    /** Sydney CBD-ish starting point. */
    private val startLat = -33.8688
    private val startLon = 151.2093

    /** Degrees of latitude per metre (approximately). */
    private val degPerMetre = 1.0 / 111_195.0

    private fun sample(northMetres: Double, timeSeconds: Double, speedMps: Double? = null, accuracy: Double? = 5.0) =
        LocationSample(
            latitude = startLat + northMetres * degPerMetre,
            longitude = startLon,
            timeMillis = (timeSeconds * 1000).toLong(),
            speedMps = speedMps,
            accuracyM = accuracy,
        )

    private fun meter(options: FareOptions = FareOptions(addPassengerLevy = false)) =
        FareMeter(NswUrbanRegion, dayTariff, sample(0.0, 0.0), options)

    @Test
    fun startsAtFlagfall() {
        val reading = meter().reading()
        assertEquals(517L, reading.fare.totalCents)
        assertEquals(0.0, reading.totalDistanceM, 0.0)
    }

    @Test
    fun drivingAtSpeedChargesDistance() {
        val m = meter()
        // 1 km at 15 m/s (54 km/h), one fix per second.
        var reading = m.reading()
        val metres = 1000.0
        val steps = (metres / 15.0).toInt()
        for (i in 1..steps) reading = m.onLocation(sample(i * 15.0, i.toDouble(), speedMps = 15.0))
        val travelled = steps * 15.0
        assertEquals(travelled, reading.chargedDistanceM, 1.0)
        assertEquals(0L, reading.waitingMillis)
        assertFalse(reading.isWaiting)
        assertEquals(54.0, reading.currentSpeedKmh, 0.5)
        val expectedCents = 517 + Math.round(travelled / 1000.0 * 2.61 * 100)
        assertEquals(expectedCents.toDouble(), reading.fare.totalCents.toDouble(), 1.0)
    }

    @Test
    fun slowTrafficChargesWaitingTime() {
        val m = meter()
        // 60 seconds crawling at 2 m/s (7.2 km/h).
        var reading = m.reading()
        for (i in 1..60) reading = m.onLocation(sample(i * 2.0, i.toDouble(), speedMps = 2.0))
        assertTrue(reading.isWaiting)
        assertEquals(60_000L, reading.waitingMillis)
        assertEquals(0.0, reading.chargedDistanceM, 0.0)
        assertEquals(120.0, reading.totalDistanceM, 1.0)
        // One minute of waiting time = $1.13.
        assertEquals(517L + 113L, reading.fare.totalCents)
    }

    @Test
    fun stationaryGpsDriftIsIgnored() {
        val m = meter()
        var reading = m.reading()
        for (i in 1..30) {
            val drift = if (i % 2 == 0) 3.0 else -3.0
            reading = m.onLocation(sample(drift, i.toDouble(), speedMps = 0.2, accuracy = 8.0))
        }
        assertEquals(0.0, reading.totalDistanceM, 0.0)
        assertEquals(0.0, reading.currentSpeedKmh, 0.0)
        assertEquals(30_000L, reading.waitingMillis)
    }

    @Test
    fun inaccurateAndImpossibleFixesAreDropped() {
        val m = meter()
        m.onLocation(sample(15.0, 1.0, speedMps = 15.0))
        // A 2 km jump in one second.
        val jumped = m.onLocation(sample(2015.0, 2.0, speedMps = 15.0))
        assertEquals(15.0, jumped.totalDistanceM, 0.5)
        // A fix with 200 m accuracy.
        val vague = m.onLocation(sample(30.0, 2.0, speedMps = 15.0, accuracy = 200.0))
        assertEquals(15.0, vague.totalDistanceM, 0.5)
        // The next good fix covers the gap.
        val good = m.onLocation(sample(45.0, 3.0, speedMps = 15.0))
        assertEquals(45.0, good.totalDistanceM, 0.5)
        assertEquals(3000L, good.elapsedMillis)
    }

    @Test
    fun longGapUsesAverageSpeed() {
        val m = meter()
        // Tunnel: no fixes for 60 s, then 1 km further on, reported speed just 3 m/s at the exit.
        val reading = m.onLocation(sample(1000.0, 60.0, speedMps = 3.0))
        assertFalse(reading.isWaiting)
        assertEquals(1000.0, reading.chargedDistanceM, 1.0)
    }

    @Test
    fun crossingTwelveKilometresSwitchesRate() {
        val m = meter()
        var reading = m.reading()
        // 15 km at 20 m/s.
        var t = 0.0
        var d = 0.0
        while (d < 15_000.0) {
            d += 20.0
            t += 1.0
            reading = m.onLocation(sample(d, t, speedMps = 20.0))
        }
        val expected = 517 + Math.round((12 * 2.61 + 3 * 2.37) * 100)
        assertEquals(expected.toDouble(), reading.fare.totalCents.toDouble(), 3.0)
    }

    @Test
    fun extrasAndTolls() {
        val m = meter(FareOptions(addPassengerLevy = true, maxiCab = true, nonCashPayment = true))
        val reading = m.addToll(4.0)
        val fare = reading.fare
        assertEquals(517L, fare.hiringCents)
        assertEquals(259L, fare.maxiCabCents) // 50% of $5.17, rounded
        assertEquals(132L, fare.levyCents)
        assertEquals(400L, fare.tollsCents)
        assertEquals(Math.round((517 + 259 + 132 + 400) * 0.05), fare.nonCashSurchargeCents)
        assertEquals(517L + 259 + 132 + 400 + 65, fare.totalCents)
    }

    @Test
    fun formatsDollars() {
        assertEquals("$0.00", formatDollars(0))
        assertEquals("$5.17", formatDollars(517))
        assertEquals("$123.05", formatDollars(12305))
    }
}
