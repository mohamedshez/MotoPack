package com.example.location

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.data.remote.ComputedMotoRoute
import com.example.data.remote.MotoRouteAndWeatherRepository
import com.example.data.remote.RouteNavigationStep
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import kotlin.math.cos
import kotlin.math.hypot

enum class HapticIntensity(
    val label: String,
    val amplitudeMultiplier: Float,
    val durationMultiplier: Float,
    val maxAmplitudeCap: Int
) {
    LOW("Low", 0.55f, 0.85f, 150),
    MEDIUM("Medium", 0.80f, 0.94f, 215),
    HIGH("High", 1.0f, 1.0f, 255)
}

enum class TurnHapticCueType(
    val label: String,
    val title: String,
    val patternSummary: String
) {
    LEFT_TURN(
        label = "Left (2 pulses)",
        title = "Left Turn",
        patternSummary = "Two crisp pulses (dit-dit) to signal a left turn."
    ),
    RIGHT_TURN(
        label = "Right (1 long pulse)",
        title = "Right Turn",
        patternSummary = "One long decisive pulse (dah) to signal a right turn."
    ),
    SHARP_OR_UTURN(
        label = "Sharp / U-Turn (3 alert pulses)",
        title = "Sharp Turn / U-Turn",
        patternSummary = "Three rapid urgent pulses for hairpins and U-turns."
    ),
    ROUNDABOUT(
        label = "Roundabout (3 rising pulses)",
        title = "Roundabout",
        patternSummary = "Three ascending pulses signaling a roundabout ahead."
    ),
    ARRIVE(
        label = "Destination (2 arrival pulses)",
        title = "Destination Arrived",
        patternSummary = "Two celebratory long pulses on arrival."
    ),
    STRAIGHT_CHECKPOINT(
        label = "Continue (1 light tick)",
        title = "Straight / Checkpoint",
        patternSummary = "One light confirmation tick for continuing straight."
    ),
    OFF_ROUTE(
        label = "Off-Route (4 urgent alerts)",
        title = "Off-Route Alert",
        patternSummary = "Two rapid double-buzzes when riding off the planned corridor."
    )
}

enum class TurnHapticWindow {
    STEP,
    APPROACH,
    FINAL
}

data class SpeedScaledHapticThresholds(
    val approachMeters: Int,
    val finalMeters: Int
)

data class TurnHapticPattern(
    val cueType: TurnHapticCueType,
    val window: TurnHapticWindow,
    val timingsMs: LongArray,
    val amplitudes: IntArray,
    val smartBatterySaverApplied: Boolean,
    val intensity: HapticIntensity = HapticIntensity.HIGH
) {
    val totalDurationMs: Long
        get() = timingsMs.sum()
}

data class ActiveNavigationRouteSnapshot(
    val route: ComputedMotoRoute? = null,
    val manualStepOverrideIndex: Int? = null
)

data class ResolvedTurnStepSnapshot(
    val stepIndex: Int,
    val totalSteps: Int,
    val step: RouteNavigationStep,
    val distanceToTurnMeters: Int
)

data class NavigationHapticDispatchResult(
    val turnPattern: TurnHapticPattern? = null,
    val offRoutePattern: TurnHapticPattern? = null,
    val isOffRoute: Boolean = false,
    val offRouteDistanceMeters: Int = 0
)

object TurnHapticFeedbackManager {

    const val APPROACH_THRESHOLD_METERS = 450
    const val FINAL_THRESHOLD_METERS = 120
    const val OFF_ROUTE_THRESHOLD_METERS = 95.0
    const val OFF_ROUTE_COOLDOWN_MS = 20_000L
    const val BASELINE_SPEED_KMH = 50.0

    private val cueLock = Any()

    @Volatile
    private var lastDispatchedTurnKey: String? = null

    @Volatile
    private var lastOffRouteTriggeredAtMs: Long = 0L

    @Volatile
    private var lastTrackedRouteKey: String? = null

    private val _activeNavigationSnapshot = MutableStateFlow(ActiveNavigationRouteSnapshot())
    val activeNavigationSnapshot: StateFlow<ActiveNavigationRouteSnapshot> =
        _activeNavigationSnapshot.asStateFlow()

    private val _lastDispatchedPattern = MutableStateFlow<TurnHapticPattern?>(null)
    val lastDispatchedPattern: StateFlow<TurnHapticPattern?> = _lastDispatchedPattern.asStateFlow()

    fun updateActiveNavigation(
        route: ComputedMotoRoute?,
        manualStepOverrideIndex: Int? = null
    ) {
        val nextRouteKey = route?.let { "${it.routeName}|${it.encodedPolyline}|${it.navigationSteps.size}" }
        synchronized(cueLock) {
            if (nextRouteKey != lastTrackedRouteKey) {
                lastTrackedRouteKey = nextRouteKey
                lastDispatchedTurnKey = null
                lastOffRouteTriggeredAtMs = 0L
            }
        }
        _activeNavigationSnapshot.value = ActiveNavigationRouteSnapshot(
            route = route,
            manualStepOverrideIndex = manualStepOverrideIndex
        )
    }

    fun resetNavigationCueHistory() {
        synchronized(cueLock) {
            lastDispatchedTurnKey = null
            lastOffRouteTriggeredAtMs = 0L
            lastTrackedRouteKey = null
        }
        _lastDispatchedPattern.value = null
    }

    /**
     * Scales APPROACH (~32 s ahead, bounded 280–1000 m) and FINAL (~9 s ahead, bounded 90–320 m)
     * trigger distances continuously with current speed so riders get equivalent reaction time
     * whether cruising at city speeds or riding at motorway pace.
     */
    fun computeSpeedScaledThresholds(speedKmh: Double): SpeedScaledHapticThresholds {
        val safeSpeedKmh = speedKmh.coerceIn(0.0, 220.0)
        val speedMps = safeSpeedKmh / 3.6
        val finalMeters = (speedMps * 9.0).toInt().coerceIn(90, 320)
        val approachMeters = (speedMps * 32.0).toInt()
            .coerceIn(280, 1000)
            .coerceAtLeast(finalMeters + 120)
        return SpeedScaledHapticThresholds(
            approachMeters = approachMeters,
            finalMeters = finalMeters
        )
    }

    fun resolveWindow(
        distanceMeters: Int,
        speedKmh: Double = BASELINE_SPEED_KMH
    ): TurnHapticWindow {
        val thresholds = computeSpeedScaledThresholds(speedKmh)
        return when {
            distanceMeters <= thresholds.finalMeters -> TurnHapticWindow.FINAL
            distanceMeters <= thresholds.approachMeters -> TurnHapticWindow.APPROACH
            else -> TurnHapticWindow.STEP
        }
    }

    fun classifyManeuver(maneuver: String): TurnHapticCueType {
        val m = maneuver.uppercase(Locale.US)
        return when {
            m.contains("OFF_ROUTE") || m.contains("OFFROUTE") || m.contains("REROUTE") ->
                TurnHapticCueType.OFF_ROUTE
            m.contains("SHARP") || m.contains("UTURN") -> TurnHapticCueType.SHARP_OR_UTURN
            m.contains("ROUNDABOUT") -> TurnHapticCueType.ROUNDABOUT
            m.contains("ARRIVE") || m.contains("DESTINATION") -> TurnHapticCueType.ARRIVE
            m.contains("LEFT") -> TurnHapticCueType.LEFT_TURN
            m.contains("RIGHT") -> TurnHapticCueType.RIGHT_TURN
            else -> TurnHapticCueType.STRAIGHT_CHECKPOINT
        }
    }

    /**
     * In Smart Battery Saver mode, we preserve all OFF_ROUTE alerts, FINAL cues, and active turn
     * APPROACH cues, while dropping distant STEP ticks and straight-road APPROACH reminders.
     */
    fun shouldTriggerHaptic(
        window: TurnHapticWindow,
        cueType: TurnHapticCueType,
        smartBatterySaver: Boolean
    ): Boolean {
        if (cueType == TurnHapticCueType.OFF_ROUTE) return true
        if (!smartBatterySaver) return true
        return when (window) {
            TurnHapticWindow.FINAL -> true
            TurnHapticWindow.APPROACH -> cueType != TurnHapticCueType.STRAIGHT_CHECKPOINT
            TurnHapticWindow.STEP -> false
        }
    }

    fun buildPatternForManeuver(
        maneuver: String,
        window: TurnHapticWindow,
        smartBatterySaver: Boolean,
        intensity: HapticIntensity = HapticIntensity.HIGH
    ): TurnHapticPattern {
        val cueType = classifyManeuver(maneuver)
        val rawTimings: LongArray
        val rawAmplitudes: IntArray

        when (cueType) {
            TurnHapticCueType.LEFT_TURN -> {
                // Two distinct pulses ("dit-dit") so riders identify Left without looking
                rawTimings = longArrayOf(0L, 85L, 70L, 145L)
                rawAmplitudes = intArrayOf(0, 210, 0, 240)
            }
            TurnHapticCueType.RIGHT_TURN -> {
                // Single decisive long pulse ("dah") so riders distinguish Right from Left
                rawTimings = longArrayOf(0L, 250L)
                rawAmplitudes = intArrayOf(0, 240)
            }
            TurnHapticCueType.SHARP_OR_UTURN -> {
                // Rapid triple warning pulse for hairpins and U-turns
                rawTimings = longArrayOf(0L, 95L, 55L, 95L, 55L, 230L)
                rawAmplitudes = intArrayOf(0, 225, 0, 235, 0, 255)
            }
            TurnHapticCueType.ROUNDABOUT -> {
                // Three ascending pulses
                rawTimings = longArrayOf(0L, 65L, 65L, 100L, 65L, 140L)
                rawAmplitudes = intArrayOf(0, 150, 0, 200, 0, 245)
            }
            TurnHapticCueType.ARRIVE -> {
                // Double arrival signature
                rawTimings = longArrayOf(0L, 140L, 90L, 280L)
                rawAmplitudes = intArrayOf(0, 190, 0, 245)
            }
            TurnHapticCueType.STRAIGHT_CHECKPOINT -> {
                // Subtle single tick
                rawTimings = longArrayOf(0L, 60L)
                rawAmplitudes = intArrayOf(0, 140)
            }
            TurnHapticCueType.OFF_ROUTE -> {
                // Two urgent double-buzzes ("bzz-bzz ... BZZ-BZZ")
                rawTimings = longArrayOf(0L, 120L, 65L, 120L, 140L, 160L, 65L, 200L)
                rawAmplitudes = intArrayOf(0, 235, 0, 245, 0, 255, 0, 255)
            }
        }

        val windowDurationScale = when (window) {
            TurnHapticWindow.FINAL -> if (smartBatterySaver) 0.78f else 1.0f
            TurnHapticWindow.APPROACH -> if (smartBatterySaver) 0.65f else 0.85f
            TurnHapticWindow.STEP -> if (smartBatterySaver) 0.55f else 0.7f
        }
        val durationScale = windowDurationScale * intensity.durationMultiplier

        val windowAmpScale = when (window) {
            TurnHapticWindow.FINAL -> if (smartBatterySaver) 0.75f else 1.0f
            TurnHapticWindow.APPROACH -> if (smartBatterySaver) 0.62f else 0.82f
            TurnHapticWindow.STEP -> if (smartBatterySaver) 0.5f else 0.65f
        }
        val ampScale = windowAmpScale * intensity.amplitudeMultiplier

        val scaledTimings = LongArray(rawTimings.size) { index ->
            if (index == 0) 0L else (rawTimings[index] * durationScale).toLong().coerceAtLeast(35L)
        }
        val maxCap = if (smartBatterySaver) {
            minOf(195, intensity.maxAmplitudeCap)
        } else {
            intensity.maxAmplitudeCap
        }
        val scaledAmps = IntArray(rawAmplitudes.size) { index ->
            val v = rawAmplitudes[index]
            if (v <= 0) 0 else (v * ampScale).toInt().coerceIn(45, maxCap)
        }

        return TurnHapticPattern(
            cueType = cueType,
            window = window,
            timingsMs = scaledTimings,
            amplitudes = scaledAmps,
            smartBatterySaverApplied = smartBatterySaver,
            intensity = intensity
        )
    }

    /**
     * Computes minimum distance in meters from [fix] to the planned route polyline (or step anchors).
     */
    fun distanceToRouteMeters(route: ComputedMotoRoute, fix: LiveGpsFix): Double {
        val corridorPoints: List<LatLng> = when {
            route.points.size >= 2 -> route.points
            route.points.size == 1 -> route.points
            route.navigationSteps.isNotEmpty() -> route.navigationSteps.map { LatLng(it.endLat, it.endLng) }
            else -> return 0.0
        }
        if (corridorPoints.size == 1) {
            val pt = corridorPoints.first()
            return MotoRouteAndWeatherRepository.haversineKm(fix.lat, fix.lng, pt.latitude, pt.longitude) * 1000.0
        }

        val cosLat = cos(Math.toRadians(fix.lat)).coerceAtLeast(0.1)
        val metersPerDegLat = 111_320.0
        val metersPerDegLng = 111_320.0 * cosLat

        var minDistM = Double.MAX_VALUE
        for (i in 0 until corridorPoints.lastIndex) {
            val a = corridorPoints[i]
            val b = corridorPoints[i + 1]
            val ax = (a.longitude - fix.lng) * metersPerDegLng
            val ay = (a.latitude - fix.lat) * metersPerDegLat
            val bx = (b.longitude - fix.lng) * metersPerDegLng
            val by = (b.latitude - fix.lat) * metersPerDegLat
            val dx = bx - ax
            val dy = by - ay
            val lenSq = dx * dx + dy * dy
            val segDistM = if (lenSq < 1e-6) {
                hypot(ax, ay)
            } else {
                val t = (-(ax * dx + ay * dy) / lenSq).coerceIn(0.0, 1.0)
                hypot(ax + t * dx, ay + t * dy)
            }
            if (segDistM < minDistM) {
                minDistM = segDistM
            }
        }
        return if (minDistM == Double.MAX_VALUE) 0.0 else minDistM
    }

    /**
     * Returns true when a moving rider (>= [minMovingSpeedKmh]) is farther than [thresholdMeters]
     * from the active route corridor. Parked riders stay silent to avoid false alarms at stops.
     */
    fun isOffRoute(
        route: ComputedMotoRoute?,
        fix: LiveGpsFix,
        thresholdMeters: Double = OFF_ROUTE_THRESHOLD_METERS,
        minMovingSpeedKmh: Double = 5.0
    ): Boolean {
        if (route == null) return false
        if (route.points.size < 2 && route.navigationSteps.isEmpty()) return false
        if (fix.speedKmh < minMovingSpeedKmh) return false
        return distanceToRouteMeters(route, fix) > thresholdMeters
    }

    fun resolveCurrentStep(
        route: ComputedMotoRoute?,
        fix: LiveGpsFix,
        overrideIdx: Int? = null
    ): ResolvedTurnStepSnapshot? {
        val steps = route?.navigationSteps.orEmpty()
        if (route == null || steps.isEmpty()) return null

        val resolvedIdx = if (overrideIdx != null) {
            overrideIdx.coerceIn(0, steps.lastIndex)
        } else {
            val upcomingIdx = steps.indexOfFirst { step ->
                MotoRouteAndWeatherRepository.haversineKm(
                    fix.lat,
                    fix.lng,
                    step.endLat,
                    step.endLng
                ) * 1000.0 > 35.0
            }
            if (upcomingIdx >= 0) upcomingIdx else steps.lastIndex
        }

        val currentStep = steps[resolvedIdx]
        val liveDistToStepEndM = (MotoRouteAndWeatherRepository.haversineKm(
            fix.lat,
            fix.lng,
            currentStep.endLat,
            currentStep.endLng
        ) * 1000.0).toInt().coerceAtLeast(10)

        val displayTurnDistM = if (overrideIdx != null || liveDistToStepEndM > currentStep.distanceMeters * 3) {
            currentStep.distanceMeters
        } else {
            liveDistToStepEndM
        }

        return ResolvedTurnStepSnapshot(
            stepIndex = resolvedIdx,
            totalSteps = steps.size,
            step = currentStep,
            distanceToTurnMeters = displayTurnDistM
        )
    }

    /**
     * Shared navigation cue evaluator invoked by both [RideTrackingService] (screen-off background)
     * and [com.example.ui.screens.RiderHudScreen] (foreground preview). Uses atomic deduplication so
     * a cue never double-vibrates for the same turn window or inside the off-route cooldown.
     */
    fun evaluateAndTriggerNavigationHaptics(
        context: Context,
        route: ComputedMotoRoute?,
        fix: LiveGpsFix,
        hudHapticsEnabled: Boolean,
        smartBatterySaver: Boolean,
        intensity: HapticIntensity = HapticIntensity.MEDIUM,
        overrideIdx: Int? = null,
        nowMs: Long = System.currentTimeMillis()
    ): NavigationHapticDispatchResult {
        if (route == null) {
            return NavigationHapticDispatchResult()
        }

        val offRouteDistM = distanceToRouteMeters(route, fix)
        val offRoute = isOffRoute(route, fix)
        if (!hudHapticsEnabled) {
            return NavigationHapticDispatchResult(
                isOffRoute = offRoute,
                offRouteDistanceMeters = offRouteDistM.toInt()
            )
        }

        if (offRoute) {
            val claimedOffRoute = synchronized(cueLock) {
                val canAlert = lastOffRouteTriggeredAtMs == 0L ||
                    (nowMs - lastOffRouteTriggeredAtMs) >= OFF_ROUTE_COOLDOWN_MS
                if (canAlert) {
                    lastOffRouteTriggeredAtMs = nowMs
                }
                canAlert
            }
            val offRoutePattern = if (claimedOffRoute) {
                triggerOffRouteHaptic(
                    context = context,
                    smartBatterySaver = smartBatterySaver,
                    intensity = intensity
                )
            } else {
                null
            }
            return NavigationHapticDispatchResult(
                offRoutePattern = offRoutePattern,
                isOffRoute = true,
                offRouteDistanceMeters = offRouteDistM.toInt()
            )
        }

        val stepSnap = resolveCurrentStep(route, fix, overrideIdx)
            ?: return NavigationHapticDispatchResult()
        val window = resolveWindow(stepSnap.distanceToTurnMeters, fix.speedKmh)
        val routeId = route.routeName.ifBlank { "route" }
        val cueKey = "$routeId|${stepSnap.stepIndex}|${window.name}"

        val claimedTurn = synchronized(cueLock) {
            if (lastDispatchedTurnKey == cueKey) {
                false
            } else {
                lastDispatchedTurnKey = cueKey
                true
            }
        }
        val turnPattern = if (claimedTurn) {
            triggerTurnNavigationHaptic(
                context = context,
                maneuver = stepSnap.step.maneuver,
                distanceMeters = stepSnap.distanceToTurnMeters,
                speedKmh = fix.speedKmh,
                smartBatterySaver = smartBatterySaver,
                intensity = intensity,
                windowOverride = window
            )
        } else {
            null
        }

        return NavigationHapticDispatchResult(
            turnPattern = turnPattern,
            isOffRoute = false,
            offRouteDistanceMeters = offRouteDistM.toInt()
        )
    }

    fun triggerTurnNavigationHaptic(
        context: Context,
        maneuver: String,
        distanceMeters: Int,
        smartBatterySaver: Boolean,
        speedKmh: Double = BASELINE_SPEED_KMH,
        intensity: HapticIntensity = HapticIntensity.HIGH,
        windowOverride: TurnHapticWindow? = null
    ): TurnHapticPattern? {
        val window = windowOverride ?: resolveWindow(distanceMeters, speedKmh)
        val cueType = classifyManeuver(maneuver)
        if (!shouldTriggerHaptic(window, cueType, smartBatterySaver)) {
            return null
        }
        val pattern = buildPatternForManeuver(
            maneuver = maneuver,
            window = window,
            smartBatterySaver = smartBatterySaver,
            intensity = intensity
        )
        vibratePattern(context, pattern)
        return pattern
    }

    fun triggerOffRouteHaptic(
        context: Context,
        smartBatterySaver: Boolean,
        intensity: HapticIntensity = HapticIntensity.MEDIUM
    ): TurnHapticPattern {
        return triggerHapticPreview(
            context = context,
            cueType = TurnHapticCueType.OFF_ROUTE,
            smartBatterySaver = smartBatterySaver,
            intensity = intensity
        )
    }

    fun triggerHapticPreview(
        context: Context,
        cueType: TurnHapticCueType,
        smartBatterySaver: Boolean,
        intensity: HapticIntensity = HapticIntensity.MEDIUM
    ): TurnHapticPattern {
        val maneuver = when (cueType) {
            TurnHapticCueType.LEFT_TURN -> "TURN_LEFT"
            TurnHapticCueType.RIGHT_TURN -> "TURN_RIGHT"
            TurnHapticCueType.SHARP_OR_UTURN -> "TURN_SHARP_LEFT"
            TurnHapticCueType.ROUNDABOUT -> "ROUNDABOUT_RIGHT"
            TurnHapticCueType.ARRIVE -> "ARRIVE"
            TurnHapticCueType.STRAIGHT_CHECKPOINT -> "STRAIGHT"
            TurnHapticCueType.OFF_ROUTE -> "OFF_ROUTE"
        }
        val pattern = buildPatternForManeuver(
            maneuver = maneuver,
            window = TurnHapticWindow.FINAL,
            smartBatterySaver = smartBatterySaver,
            intensity = intensity
        )
        vibratePattern(context, pattern)
        return pattern
    }

    private fun vibratePattern(context: Context, pattern: TurnHapticPattern) {
        _lastDispatchedPattern.value = pattern
        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator == null || !vibrator.hasVibrator()) return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = if (vibrator.hasAmplitudeControl()) {
                    VibrationEffect.createWaveform(pattern.timingsMs, pattern.amplitudes, -1)
                } else {
                    VibrationEffect.createWaveform(pattern.timingsMs, -1)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val usage = if (pattern.cueType == TurnHapticCueType.OFF_ROUTE) {
                        VibrationAttributes.USAGE_ALARM
                    } else {
                        VibrationAttributes.USAGE_NOTIFICATION
                    }
                    val attrs = VibrationAttributes.Builder()
                        .setUsage(usage)
                        .build()
                    vibrator.vibrate(effect, attrs)
                } else {
                    @Suppress("DEPRECATION")
                    val audioAttrs = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(effect, audioAttrs)
                }
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(pattern.timingsMs, -1)
            }
        }
    }
}
