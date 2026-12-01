package au.sibimathew.tuktukmeter

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import au.sibimathew.tuktukmeter.fare.formatDollars
import au.sibimathew.tuktukmeter.meter.LocationSample

/**
 * Foreground service that keeps reading GPS while the meter is running, even
 * with the screen off, and passes each fix to [MeterRepository].
 */
class MeterService : Service() {

    private lateinit var locationManager: LocationManager
    private lateinit var notificationManager: NotificationManager
    private var listening = false

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            MeterRepository.onLocation(location.toSample(), wallClockMillis = System.currentTimeMillis())
            updateNotification()
        }

        override fun onProviderEnabled(provider: String) {
            MeterRepository.setGpsDisabled(false)
        }

        override fun onProviderDisabled(provider: String) {
            MeterRepository.setGpsDisabled(true)
        }
    }

    override fun onCreate() {
        super.onCreate()
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, getString(R.string.notification_channel), NotificationManager.IMPORTANCE_LOW)
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                MeterRepository.stop()
                stopSelfCleanly()
                return START_NOT_STICKY
            }
            else -> {
                val intervalSeconds = intent?.getIntExtra(EXTRA_INTERVAL_SECONDS, 1) ?: 1
                startInForeground()
                startLocationUpdates(intervalSeconds)
            }
        }
        return START_NOT_STICKY
    }

    private fun startInForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    @SuppressLint("MissingPermission") // Checked below.
    private fun startLocationUpdates(intervalSeconds: Int) {
        if (listening) return
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) {
            MeterRepository.reset()
            stopSelfCleanly()
            return
        }
        val intervalMillis = intervalSeconds.coerceIn(
            MeterSettings.MIN_INTERVAL_SECONDS,
            MeterSettings.MAX_INTERVAL_SECONDS,
        ) * 1000L
        MeterRepository.setGpsDisabled(!locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER))
        locationManager.requestLocationUpdates(
            LocationManager.GPS_PROVIDER,
            intervalMillis,
            0f,
            listener,
            Looper.getMainLooper(),
        )
        listening = true
    }

    private fun stopSelfCleanly() {
        if (listening) {
            locationManager.removeUpdates(listener)
            listening = false
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (listening) locationManager.removeUpdates(listener)
        listening = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun updateNotification() {
        notificationManager.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, MeterService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val text = when (val state = MeterRepository.state.value) {
            is MeterState.Running -> getString(
                R.string.notification_running,
                formatDollars(state.reading.fare.totalCents),
                state.reading.totalDistanceM / 1000.0,
            )
            else -> getString(R.string.notification_acquiring)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_meter_notification)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setContentIntent(openApp)
            .addAction(0, getString(R.string.stop_meter), stop)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "meter"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_STOP = "au.sibimathew.tuktukmeter.STOP"
        private const val EXTRA_INTERVAL_SECONDS = "interval_seconds"

        fun start(context: Context, settings: MeterSettings) {
            MeterRepository.beginTrip(settings)
            val intent = Intent(context, MeterService::class.java)
                .putExtra(EXTRA_INTERVAL_SECONDS, settings.updateIntervalSeconds)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.startService(Intent(context, MeterService::class.java).setAction(ACTION_STOP))
        }
    }
}

private fun Location.toSample() = LocationSample(
    latitude = latitude,
    longitude = longitude,
    timeMillis = elapsedRealtimeNanos / 1_000_000L,
    speedMps = if (hasSpeed()) speed.toDouble() else null,
    accuracyM = if (hasAccuracy()) accuracy.toDouble() else null,
)
