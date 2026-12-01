package au.sibimathew.tuktukmeter

import au.sibimathew.tuktukmeter.fare.AppliedTariff
import au.sibimathew.tuktukmeter.fare.FareRegion
import au.sibimathew.tuktukmeter.meter.FareMeter
import au.sibimathew.tuktukmeter.meter.LocationSample
import au.sibimathew.tuktukmeter.meter.MeterReading
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

sealed interface MeterState {
    data object Idle : MeterState

    /** Start pressed; waiting for the first GPS fix to record the start location. */
    data class AcquiringGps(val settings: MeterSettings, val gpsDisabled: Boolean = false) : MeterState

    data class Running(
        val region: FareRegion,
        val tariff: AppliedTariff,
        val startedAt: LocalDateTime,
        val reading: MeterReading,
    ) : MeterState

    data class Finished(
        val region: FareRegion,
        val tariff: AppliedTariff,
        val startedAt: LocalDateTime,
        val reading: MeterReading,
    ) : MeterState
}

/**
 * Holds the current trip. Shared by the foreground [MeterService], which feeds it
 * GPS fixes, and the UI, which observes [state].
 */
object MeterRepository {
    private val _state = MutableStateFlow<MeterState>(MeterState.Idle)
    val state: StateFlow<MeterState> = _state.asStateFlow()

    private var meter: FareMeter? = null

    fun beginTrip(settings: MeterSettings) {
        meter = null
        _state.value = MeterState.AcquiringGps(settings)
    }

    fun setGpsDisabled(disabled: Boolean) {
        val current = _state.value
        if (current is MeterState.AcquiringGps) _state.value = current.copy(gpsDisabled = disabled)
    }

    @Synchronized
    fun onLocation(sample: LocationSample, wallClockMillis: Long) {
        when (val current = _state.value) {
            is MeterState.AcquiringGps -> startMeter(current.settings, sample, wallClockMillis)
            is MeterState.Running -> {
                val m = meter ?: return
                _state.value = current.copy(reading = m.onLocation(sample))
            }
            else -> Unit
        }
    }

    private fun startMeter(settings: MeterSettings, start: LocationSample, wallClockMillis: Long) {
        val region = settings.region
        val zone = region.state.timeZone
        val startTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(wallClockMillis), zone)
        val today = startTime.toLocalDate()
        val isHoliday: (LocalDate) -> Boolean = { date ->
            region.publicHolidays.isPublicHoliday(date) ||
                (settings.publicHolidayToday && date == today)
        }
        val tariff = region.tariffFor(startTime, isHoliday)
        val newMeter = FareMeter(region, tariff, start, settings.fareOptions)
        meter = newMeter
        _state.value = MeterState.Running(region, tariff, startTime, newMeter.reading())
    }

    @Synchronized
    fun addToll(amountDollars: Double) {
        val current = _state.value as? MeterState.Running ?: return
        val m = meter ?: return
        _state.value = current.copy(reading = m.addToll(amountDollars))
    }

    @Synchronized
    fun stop() {
        _state.value = when (val current = _state.value) {
            is MeterState.Running ->
                MeterState.Finished(current.region, current.tariff, current.startedAt, current.reading)
            is MeterState.AcquiringGps -> MeterState.Idle
            else -> current
        }
        meter = null
    }

    fun reset() {
        meter = null
        _state.value = MeterState.Idle
    }
}
