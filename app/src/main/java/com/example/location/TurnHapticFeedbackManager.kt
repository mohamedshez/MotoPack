package com.example.location

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.util.Locale

enum class TurnHapticCueType(val label: String) {
    LEFT_TURN("Left (2 pulses)"),
    RIGHT_TURN("Right (1 long pulse)"),
    SHARP_OR_UTURN("Sharp / U-Turn (3 alert pulses)"),
    ROUNDABOUT("Roundabout (3 rising pulses)"),
    ARRIVE("Destination (2 arrival pulses)"),
    STRAIGHT_CHECKPOINT("Continue (1 light tick)")
}

enum class TurnHapticWindow {
    STEP,
    APPROACH,
    FINAL
}

data class TurnHapticPattern(
    val cueType: TurnHapticCueType,
    val window: TurnHapticWindow,
    val timingsMs: LongArray,
    val amplitudes: IntArray,
    val smartBatterySaverApplied: Boolean
) {
    val totalDurationMs: Long
        get() = timingsMs.sum()
}

object TurnHapticFeedbackManager {

    const val APPROACH_THRESHOLD_METERS = 450
    const val FINAL_THRESHOLD_METERS = 120

    fun resolveWindow(distanceMeters: Int): TurnHapticWindow {
        return when {
            distanceMeters <= FINAL_THRESHOLD_METERS -> TurnHapticWindow.FINAL
            distanceMeters <= APPROACH_THRESHOLD_METERS -> TurnHapticWindow.APPROACH
            else -> TurnHapticWindow.STEP
        }
    }

    fun classifyManeuver(maneuver: String): TurnHapticCueType {
        val m = maneuver.uppercase(Locale.US)
        return when {
            m.contains("SHARP") || m.contains("UTURN") -> TurnHapticCueType.SHARP_OR_UTURN
            m.contains("ROUNDABOUT") -> TurnHapticCueType.ROUNDABOUT
            m.contains("ARRIVE") || m.contains("DESTINATION") -> TurnHapticCueType.ARRIVE
            m.contains("LEFT") -> TurnHapticCueType.LEFT_TURN
            m.contains("RIGHT") -> TurnHapticCueType.RIGHT_TURN
            else -> TurnHapticCueType.STRAIGHT_CHECKPOINT
        }
    }

    /**
     * In Smart Battery Saver mode, we preserve all safety-critical FINAL cues and active turn
     * APPROACH cues, while dropping distant STEP ticks and straight-road APPROACH reminders.
     */
    fun shouldTriggerHaptic(
        window: TurnHapticWindow,
        cueType: TurnHapticCueType,
        smartBatterySaver: Boolean
    ): Boolean {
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
        smartBatterySaver: Boolean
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
        }

        val durationScale = when (window) {
            TurnHapticWindow.FINAL -> if (smartBatterySaver) 0.78f else 1.0f
            TurnHapticWindow.APPROACH -> if (smartBatterySaver) 0.65f else 0.85f
            TurnHapticWindow.STEP -> if (smartBatterySaver) 0.55f else 0.7f
        }

        val ampScale = when (window) {
            TurnHapticWindow.FINAL -> if (smartBatterySaver) 0.75f else 1.0f
            TurnHapticWindow.APPROACH -> if (smartBatterySaver) 0.62f else 0.82f
            TurnHapticWindow.STEP -> if (smartBatterySaver) 0.5f else 0.65f
        }

        val scaledTimings = LongArray(rawTimings.size) { index ->
            if (index == 0) 0L else (rawTimings[index] * durationScale).toLong().coerceAtLeast(35L)
        }
        val maxCap = if (smartBatterySaver) 195 else 255
        val scaledAmps = IntArray(rawAmplitudes.size) { index ->
            val v = rawAmplitudes[index]
            if (v <= 0) 0 else (v * ampScale).toInt().coerceIn(70, maxCap)
        }

        return TurnHapticPattern(
            cueType = cueType,
            window = window,
            timingsMs = scaledTimings,
            amplitudes = scaledAmps,
            smartBatterySaverApplied = smartBatterySaver
        )
    }

    fun triggerTurnNavigationHaptic(
        context: Context,
        maneuver: String,
        distanceMeters: Int,
        smartBatterySaver: Boolean,
        windowOverride: TurnHapticWindow? = null
    ): TurnHapticPattern? {
        val window = windowOverride ?: resolveWindow(distanceMeters)
        val cueType = classifyManeuver(maneuver)
        if (!shouldTriggerHaptic(window, cueType, smartBatterySaver)) {
            return null
        }
        val pattern = buildPatternForManeuver(
            maneuver = maneuver,
            window = window,
            smartBatterySaver = smartBatterySaver
        )
        vibratePattern(context, pattern)
        return pattern
    }

    fun triggerHapticPreview(
        context: Context,
        cueType: TurnHapticCueType,
        smartBatterySaver: Boolean
    ): TurnHapticPattern {
        val maneuver = when (cueType) {
            TurnHapticCueType.LEFT_TURN -> "TURN_LEFT"
            TurnHapticCueType.RIGHT_TURN -> "TURN_RIGHT"
            TurnHapticCueType.SHARP_OR_UTURN -> "TURN_SHARP_LEFT"
            TurnHapticCueType.ROUNDABOUT -> "ROUNDABOUT_RIGHT"
            TurnHapticCueType.ARRIVE -> "ARRIVE"
            TurnHapticCueType.STRAIGHT_CHECKPOINT -> "STRAIGHT"
        }
        val pattern = buildPatternForManeuver(
            maneuver = maneuver,
            window = TurnHapticWindow.FINAL,
            smartBatterySaver = smartBatterySaver
        )
        vibratePattern(context, pattern)
        return pattern
    }

    private fun vibratePattern(context: Context, pattern: TurnHapticPattern) {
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
                    val attrs = VibrationAttributes.Builder()
                        .setUsage(VibrationAttributes.USAGE_NOTIFICATION)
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
