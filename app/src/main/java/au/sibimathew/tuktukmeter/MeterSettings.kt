package au.sibimathew.tuktukmeter

import android.content.Context
import au.sibimathew.tuktukmeter.fare.FareOptions
import au.sibimathew.tuktukmeter.fare.FareRegion
import au.sibimathew.tuktukmeter.fare.FareRegions
import java.time.LocalDate

/** User settings, stored in SharedPreferences. */
data class MeterSettings(
    val regionId: String = FareRegions.default.id,
    /** How often to read GPS and update the fare, 1 to 5 seconds. */
    val updateIntervalSeconds: Int = DEFAULT_INTERVAL_SECONDS,
    val addPassengerLevy: Boolean = true,
    val maxiCab: Boolean = false,
    val nonCashPayment: Boolean = false,
    /** Treat today as a public holiday, for holidays the built-in calendar doesn't know. */
    val publicHolidayToday: Boolean = false,
) {
    val region: FareRegion get() = FareRegions.byId(regionId)

    val fareOptions: FareOptions
        get() = FareOptions(
            addPassengerLevy = addPassengerLevy,
            maxiCab = maxiCab,
            nonCashPayment = nonCashPayment,
        )

    companion object {
        const val MIN_INTERVAL_SECONDS = 1
        const val MAX_INTERVAL_SECONDS = 5
        const val DEFAULT_INTERVAL_SECONDS = 1
    }
}

class MeterSettingsStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("meter_settings", Context.MODE_PRIVATE)

    fun load(): MeterSettings = MeterSettings(
        regionId = prefs.getString(KEY_REGION, null) ?: FareRegions.default.id,
        updateIntervalSeconds = prefs.getInt(KEY_INTERVAL, MeterSettings.DEFAULT_INTERVAL_SECONDS)
            .coerceIn(MeterSettings.MIN_INTERVAL_SECONDS, MeterSettings.MAX_INTERVAL_SECONDS),
        addPassengerLevy = prefs.getBoolean(KEY_LEVY, true),
        maxiCab = prefs.getBoolean(KEY_MAXI, false),
        nonCashPayment = prefs.getBoolean(KEY_NON_CASH, false),
        publicHolidayToday = prefs.getString(KEY_HOLIDAY_DATE, null) == today().toString(),
    )

    fun save(settings: MeterSettings) {
        prefs.edit()
            .putString(KEY_REGION, settings.regionId)
            .putInt(KEY_INTERVAL, settings.updateIntervalSeconds)
            .putBoolean(KEY_LEVY, settings.addPassengerLevy)
            .putBoolean(KEY_MAXI, settings.maxiCab)
            .putBoolean(KEY_NON_CASH, settings.nonCashPayment)
            .putString(KEY_HOLIDAY_DATE, if (settings.publicHolidayToday) today().toString() else null)
            .apply()
    }

    private fun today(): LocalDate = LocalDate.now(storedRegion().state.timeZone)

    private fun storedRegion() = FareRegions.byId(prefs.getString(KEY_REGION, null))

    private companion object {
        const val KEY_REGION = "region"
        const val KEY_INTERVAL = "update_interval_seconds"
        const val KEY_LEVY = "passenger_levy"
        const val KEY_MAXI = "maxi_cab"
        const val KEY_NON_CASH = "non_cash"
        // Stored as a date so the override only lasts for the day it was set.
        const val KEY_HOLIDAY_DATE = "public_holiday_date"
    }
}
