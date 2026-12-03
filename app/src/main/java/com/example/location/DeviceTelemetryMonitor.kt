package com.example.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

data class DeviceBatteryState(
    val percent: Int = 100,
    val isCharging: Boolean = false
)

data class LiveGpsFix(
    val lat: Double,
    val lng: Double,
    val speedKmh: Double,
    val headingDeg: Float,
    val altitudeM: Double,
    val timestampMs: Long
)

data class AmbientLightState(
    val lux: Float = -1f,
    val hasLightSensor: Boolean = false,
    val isLowLightNight: Boolean = false
)

object AmbientLightThreshold {
    const val ENTER_NIGHT_LUX = 20f
    const val EXIT_NIGHT_LUX = 45f
    const val TRANSITION_DWELL_MS = 2_500L

    fun nextLowLightState(
        lux: Float,
        currentlyLowLight: Boolean,
        enterNightLux: Float = ENTER_NIGHT_LUX,
        exitNightLux: Float = EXIT_NIGHT_LUX
    ): Boolean {
        return if (!currentlyLowLight && lux <= enterNightLux) {
            true
        } else if (currentlyLowLight && lux >= exitNightLux) {
            false
        } else {
            currentlyLowLight
        }
    }

    /**
     * Prevents rapid sensor spikes from flickering night/day states by requiring the
     * opposite state to hold continuously for [dwellMs] before committing the switch.
     */
    fun nextStableLowLightState(
        lux: Float,
        committedLowLight: Boolean,
        pendingTargetState: Boolean?,
        pendingSinceMs: Long,
        nowMs: Long,
        dwellMs: Long = TRANSITION_DWELL_MS,
        enterNightLux: Float = ENTER_NIGHT_LUX,
        exitNightLux: Float = EXIT_NIGHT_LUX
    ): Triple<Boolean, Boolean?, Long> {
        val candidate = nextLowLightState(lux, committedLowLight, enterNightLux, exitNightLux)
        if (candidate == committedLowLight) {
            return Triple(committedLowLight, null, 0L)
        }
        if (pendingTargetState != candidate) {
            return Triple(committedLowLight, candidate, nowMs)
        }
        return if ((nowMs - pendingSinceMs) >= dwellMs) {
            Triple(candidate, null, 0L)
        } else {
            Triple(committedLowLight, pendingTargetState, pendingSinceMs)
        }
    }
}

class DeviceTelemetryMonitor(private val context: Context) {

    fun observeBatteryState(): Flow<DeviceBatteryState> = callbackFlow {
        fun readBattery(intent: Intent?): DeviceBatteryState {
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 85
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            return DeviceBatteryState(percent = pct, isCharging = charging)
        }

        val initialIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        trySend(readBattery(initialIntent))

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                trySend(readBattery(intent))
            }
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        awaitClose { runCatching { context.unregisterReceiver(receiver) } }
    }.distinctUntilChanged()

    fun observeAmbientLightLux(
        enterNightLux: Float = AmbientLightThreshold.ENTER_NIGHT_LUX,
        exitNightLux: Float = AmbientLightThreshold.EXIT_NIGHT_LUX
    ): Flow<AmbientLightState> = callbackFlow {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val lightSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)
        if (sensorManager == null || lightSensor == null) {
            trySend(AmbientLightState(lux = -1f, hasLightSensor = false, isLowLightNight = false))
            awaitClose { }
            return@callbackFlow
        }

        var isLowLight = false
        var pendingTarget: Boolean? = null
        var pendingSinceMs = 0L
        var lastDispatchedLight = false
        trySend(AmbientLightState(lux = -1f, hasLightSensor = true, isLowLightNight = false))

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val luxValue = event?.values?.firstOrNull() ?: return
                val (stableLight, nextPending, nextPendingSince) =
                    AmbientLightThreshold.nextStableLowLightState(
                        lux = luxValue,
                        committedLowLight = isLowLight,
                        pendingTargetState = pendingTarget,
                        pendingSinceMs = pendingSinceMs,
                        nowMs = System.currentTimeMillis(),
                        enterNightLux = enterNightLux,
                        exitNightLux = exitNightLux
                    )
                isLowLight = stableLight
                pendingTarget = nextPending
                pendingSinceMs = nextPendingSince
                if (isLowLight != lastDispatchedLight) {
                    lastDispatchedLight = isLowLight
                    trySend(
                        AmbientLightState(
                            lux = luxValue,
                            hasLightSensor = true,
                            isLowLightNight = isLowLight
                        )
                    )
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        sensorManager.registerListener(listener, lightSensor, SensorManager.SENSOR_DELAY_UI)
        awaitClose {
            runCatching { sensorManager.unregisterListener(listener) }
        }
    }.distinctUntilChanged()

    fun observeNetworkConnected(): Flow<Boolean> = callbackFlow {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

        fun checkCurrent(): Boolean {
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }

        trySend(checkCurrent())

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(true)
            }

            override fun onLost(network: Network) {
                trySend(checkCurrent())
            }
        }
        cm.registerDefaultNetworkCallback(callback)
        awaitClose { runCatching { cm.unregisterNetworkCallback(callback) } }
    }.distinctUntilChanged()

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    fun observeLocationFixes(ecoMode: Boolean): Flow<LiveGpsFix> = callbackFlow {
        if (!hasLocationPermission()) {
            awaitClose { }
            return@callbackFlow
        }

        val client = LocationServices.getFusedLocationProviderClient(context)
        val cancellationSource = CancellationTokenSource()

        val intervalMs = if (ecoMode) 20_000L else 5_000L
        val priority = if (ecoMode) {
            Priority.PRIORITY_BALANCED_POWER_ACCURACY
        } else {
            Priority.PRIORITY_HIGH_ACCURACY
        }

        val request = LocationRequest.Builder(priority, intervalMs)
            .setMinUpdateIntervalMillis(if (ecoMode) 10_000L else 2_500L)
            .setMinUpdateDistanceMeters(if (ecoMode) 15f else 5f)
            .setMaxUpdateDelayMillis(if (ecoMode) 30_000L else 8_000L)
            .setWaitForAccurateLocation(false)
            .build()

        runCatching {
            client.lastLocation.addOnSuccessListener { loc ->
                if (loc != null) {
                    trySend(
                        LiveGpsFix(
                            lat = loc.latitude,
                            lng = loc.longitude,
                            speedKmh = (loc.speed * 3.6).coerceAtLeast(0.0),
                            headingDeg = loc.bearing,
                            altitudeM = loc.altitude,
                            timestampMs = loc.time
                        )
                    )
                }
            }
        }
        runCatching {
            client.getCurrentLocation(priority, cancellationSource.token).addOnSuccessListener { loc ->
                if (loc != null) {
                    trySend(
                        LiveGpsFix(
                            lat = loc.latitude,
                            lng = loc.longitude,
                            speedKmh = (loc.speed * 3.6).coerceAtLeast(0.0),
                            headingDeg = loc.bearing,
                            altitudeM = loc.altitude,
                            timestampMs = loc.time
                        )
                    )
                }
            }
        }

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                trySend(
                    LiveGpsFix(
                        lat = loc.latitude,
                        lng = loc.longitude,
                        speedKmh = (loc.speed * 3.6).coerceAtLeast(0.0),
                        headingDeg = loc.bearing,
                        altitudeM = loc.altitude,
                        timestampMs = loc.time
                    )
                )
            }
        }

        try {
            client.requestLocationUpdates(request, callback, Looper.getMainLooper())
        } catch (_: SecurityException) {
            close()
            return@callbackFlow
        }
        awaitClose {
            cancellationSource.cancel()
            runCatching { client.removeLocationUpdates(callback) }
        }
    }
}
