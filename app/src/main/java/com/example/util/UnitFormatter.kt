package com.example.util

import java.util.Locale
import kotlin.math.roundToInt

enum class SpeedUnit(val label: String) {
    KMH("km/h"),
    MPH("mph")
}

enum class DistanceUnit(val label: String) {
    KM("km"),
    MI("mi")
}

enum class TemperatureUnit(val symbol: String) {
    C("°C"),
    F("°F")
}

data class RiderUnits(
    val speedUnit: SpeedUnit = SpeedUnit.KMH,
    val distanceUnit: DistanceUnit = DistanceUnit.KM,
    val temperatureUnit: TemperatureUnit = TemperatureUnit.C
)

object UnitFormatter {
    private const val KM_TO_MILES = 0.621371
    private const val METERS_TO_FEET = 3.28084

    fun convertSpeedKmh(speedKmh: Double, unit: SpeedUnit): Int = when (unit) {
        SpeedUnit.KMH -> speedKmh.roundToInt().coerceAtLeast(0)
        SpeedUnit.MPH -> (speedKmh * KM_TO_MILES).roundToInt().coerceAtLeast(0)
    }

    fun convertSpeedLimitKmh(limitKmh: Int, unit: SpeedUnit): Int = when (unit) {
        SpeedUnit.KMH -> limitKmh
        SpeedUnit.MPH -> when {
            limitKmh >= 110 -> 70
            limitKmh >= 80 -> 50
            limitKmh >= 60 -> 40
            limitKmh >= 50 -> 30
            else -> ((limitKmh * KM_TO_MILES) / 5.0).roundToInt() * 5
        }
    }

    fun formatSpeed(speedKmh: Double, unit: SpeedUnit): String =
        "${convertSpeedKmh(speedKmh, unit)} ${unit.label}"

    fun convertDistanceKm(distanceKm: Double, unit: DistanceUnit): Double = when (unit) {
        DistanceUnit.KM -> distanceKm
        DistanceUnit.MI -> distanceKm * KM_TO_MILES
    }

    fun convertDistanceToKm(valueInUnit: Double, unit: DistanceUnit): Double = when (unit) {
        DistanceUnit.KM -> valueInUnit
        DistanceUnit.MI -> valueInUnit / KM_TO_MILES
    }

    fun formatDistanceKm(distanceKm: Double, unit: DistanceUnit, decimals: Int = 1): String {
        val converted = convertDistanceKm(distanceKm, unit)
        val pattern = "%.${decimals}f %s"
        return String.format(Locale.US, pattern, converted, unit.label)
    }

    fun formatApproachDistanceMeters(meters: Int, unit: DistanceUnit): String {
        val safeMeters = meters.coerceAtLeast(0)
        return when (unit) {
            DistanceUnit.KM -> when {
                safeMeters < 1000 -> "${((safeMeters + 5) / 10) * 10} m"
                safeMeters < 10_000 -> String.format(Locale.US, "%.1f km", safeMeters / 1000.0)
                else -> String.format(Locale.US, "%.0f km", safeMeters / 1000.0)
            }
            DistanceUnit.MI -> {
                val feet = safeMeters * METERS_TO_FEET
                val miles = (safeMeters / 1000.0) * KM_TO_MILES
                when {
                    feet < 900 -> "${((feet.roundToInt() + 25) / 50) * 50} ft"
                    miles < 10.0 -> String.format(Locale.US, "%.1f mi", miles)
                    else -> String.format(Locale.US, "%.0f mi", miles)
                }
            }
        }
    }

    fun formatElevationMeters(meters: Double, unit: DistanceUnit): String = when (unit) {
        DistanceUnit.KM -> "${meters.roundToInt()} m"
        DistanceUnit.MI -> "${(meters * METERS_TO_FEET).roundToInt()} ft"
    }

    fun convertTemperatureC(tempC: Double, unit: TemperatureUnit): Int = when (unit) {
        TemperatureUnit.C -> tempC.roundToInt()
        TemperatureUnit.F -> ((tempC * 9.0 / 5.0) + 32.0).roundToInt()
    }

    fun formatTemperature(tempC: Double, unit: TemperatureUnit): String =
        "${convertTemperatureC(tempC, unit)}${unit.symbol}"
}
