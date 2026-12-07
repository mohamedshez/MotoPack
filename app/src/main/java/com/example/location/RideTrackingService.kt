package com.example.location

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.MotoPackPreferences
import com.example.data.local.RiderSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch

/**
 * Foreground Location Service responsible for keeping convoy GPS telemetry and speed-scaled
 * turn-by-turn / off-route haptic cues firing even when the rider locks the screen.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RideTrackingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val telemetryMonitor by lazy { DeviceTelemetryMonitor(this) }
    private val preferences by lazy { MotoPackPreferences(this) }

    private val intentEcoMode = MutableStateFlow(false)
    private val latestFixFlow = MutableStateFlow<LiveGpsFix?>(null)
    private var monitorJob: Job? = null

    @Volatile
    internal var latestDispatchResult: NavigationHapticDispatchResult = NavigationHapticDispatchResult()
        private set

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            monitorJob?.cancel()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val packName = intent?.getStringExtra(EXTRA_PACK_NAME) ?: "Active Pack"
        val ecoMode = intent?.getBooleanExtra(EXTRA_ECO_MODE, false) ?: false
        val hapticsEnabled = intent?.getBooleanExtra(EXTRA_HAPTICS_ENABLED, true) ?: true
        intentEcoMode.value = ecoMode

        MotoPackNotificationHelper.ensureChannels(this)
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, RideTrackingService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusLine = when {
            ecoMode && hapticsEnabled -> "Battery-Saver GPS (20s) + Turn Haptics (Screen-off ready)"
            ecoMode -> "Battery-Saver GPS pulse (20s) • Encrypted E2E"
            hapticsEnabled -> "Live Convoy Radar & Screen-Off Turn Haptics"
            else -> "Live Convoy Radar (5s) • Encrypted E2E"
        }

        val notification = NotificationCompat.Builder(this, MotoPackNotificationHelper.CHANNEL_RIDE_SERVICE)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("MotoPack Ride Active • $packName")
            .setContentText(statusLine)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(0, "End Ride", stopIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                MotoPackNotificationHelper.RIDE_SERVICE_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            startForeground(MotoPackNotificationHelper.RIDE_SERVICE_NOTIFICATION_ID, notification)
        }

        startBackgroundNavigationHapticsLoop()
        return START_STICKY
    }

    private fun startBackgroundNavigationHapticsLoop() {
        if (monitorJob?.isActive == true) return
        monitorJob = serviceScope.launch {
            if (telemetryMonitor.hasLocationPermission()) {
                launch {
                    combine(
                        preferences.settingsFlow,
                        intentEcoMode
                    ) { settings, forcedEco ->
                        forcedEco || settings.ecoRideMode || settings.smartBatterySaverEnabled
                    }
                        .distinctUntilChanged()
                        .flatMapLatest { useEco ->
                            telemetryMonitor.observeLocationFixes(ecoMode = useEco)
                                .catch { }
                        }
                        .collect { fix ->
                            latestFixFlow.value = fix
                        }
                }
            }

            combine(
                latestFixFlow,
                TurnHapticFeedbackManager.activeNavigationSnapshot,
                preferences.settingsFlow,
                telemetryMonitor.observeBatteryState().catch { emit(DeviceBatteryState()) }
            ) { fix, navSnapshot, settings, battery ->
                HapticEvalInputs(
                    fix = fix,
                    navSnapshot = navSnapshot,
                    settings = settings,
                    smartBatterySaver = intentEcoMode.value ||
                        settings.smartBatterySaverEnabled ||
                        settings.ecoRideMode ||
                        (battery.percent <= 20 && !battery.isCharging)
                )
            }.collectLatest { inputs ->
                val fix = inputs.fix ?: return@collectLatest
                handleLocationFixForHaptics(
                    fix = fix,
                    navSnapshot = inputs.navSnapshot,
                    settings = inputs.settings,
                    smartBatterySaver = inputs.smartBatterySaver
                )
            }
        }
    }

    internal fun handleLocationFixForHaptics(
        fix: LiveGpsFix,
        navSnapshot: ActiveNavigationRouteSnapshot = TurnHapticFeedbackManager.activeNavigationSnapshot.value,
        settings: RiderSettings = RiderSettings(),
        smartBatterySaver: Boolean = settings.smartBatterySaverEnabled || settings.ecoRideMode,
        nowMs: Long = System.currentTimeMillis()
    ): NavigationHapticDispatchResult {
        val result = TurnHapticFeedbackManager.evaluateAndTriggerNavigationHaptics(
            context = this,
            route = navSnapshot.route,
            fix = fix,
            hudHapticsEnabled = settings.hudHapticsEnabled,
            smartBatterySaver = smartBatterySaver,
            intensity = settings.hapticIntensity,
            overrideIdx = navSnapshot.manualStepOverrideIndex,
            nowMs = nowMs
        )
        latestDispatchResult = result
        return result
    }

    override fun onDestroy() {
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private data class HapticEvalInputs(
        val fix: LiveGpsFix?,
        val navSnapshot: ActiveNavigationRouteSnapshot,
        val settings: RiderSettings,
        val smartBatterySaver: Boolean
    )

    companion object {
        const val ACTION_START = "com.example.action.START_RIDE"
        const val ACTION_STOP = "com.example.action.STOP_RIDE"
        const val EXTRA_PACK_NAME = "extra_pack_name"
        const val EXTRA_ECO_MODE = "extra_eco_mode"
        const val EXTRA_HAPTICS_ENABLED = "extra_haptics_enabled"

        fun start(
            context: Context,
            packName: String,
            ecoMode: Boolean,
            hapticsEnabled: Boolean = true
        ) {
            val intent = Intent(context, RideTrackingService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PACK_NAME, packName)
                putExtra(EXTRA_ECO_MODE, ecoMode)
                putExtra(EXTRA_HAPTICS_ENABLED, hapticsEnabled)
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, RideTrackingService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching {
                context.startService(intent)
            }
        }
    }
}
