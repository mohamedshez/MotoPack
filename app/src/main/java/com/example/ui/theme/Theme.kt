package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

const val LARGE_FONT_SCALE_MULTIPLIER = 1.24f

enum class HudThemeMode {
    AUTO,
    DAYLIGHT,
    NIGHT_HUD,
    AUTO_NIGHT
}

val NightHudColorScheme = darkColorScheme(
    primary = NightPrimary,
    onPrimary = NightOnPrimary,
    primaryContainer = NightSurfaceVariant,
    onPrimaryContainer = NightPrimary,
    secondary = NightSecondary,
    onSecondary = NightOnSecondary,
    secondaryContainer = NightSurfaceVariant,
    onSecondaryContainer = NightSecondary,
    tertiary = NightTertiary,
    onTertiary = NightOnTertiary,
    background = NightBackground,
    onBackground = NightOnBackground,
    surface = NightSurface,
    onSurface = NightOnSurface,
    surfaceVariant = NightSurfaceVariant,
    onSurfaceVariant = NightOnSurfaceVariant,
    outline = NightOutline,
    error = NightError,
    onError = Color.White
)

val DaylightColorScheme = lightColorScheme(
    primary = DayPrimary,
    onPrimary = DayOnPrimary,
    primaryContainer = DaySurfaceVariant,
    onPrimaryContainer = DayPrimary,
    secondary = DaySecondary,
    onSecondary = DayOnSecondary,
    secondaryContainer = DaySurfaceVariant,
    onSecondaryContainer = DaySecondary,
    tertiary = DayTertiary,
    onTertiary = DayOnTertiary,
    background = DayBackground,
    onBackground = DayOnBackground,
    surface = DaySurface,
    onSurface = DayOnSurface,
    surfaceVariant = DaySurfaceVariant,
    onSurfaceVariant = DayOnSurfaceVariant,
    outline = DayOutline,
    error = DayError,
    onError = Color.White
)

val AutoNightRedColorScheme = darkColorScheme(
    primary = AutoNightPrimary,
    onPrimary = AutoNightOnPrimary,
    primaryContainer = AutoNightSurfaceVariant,
    onPrimaryContainer = AutoNightOnBackground,
    secondary = AutoNightSecondary,
    onSecondary = AutoNightOnSecondary,
    secondaryContainer = AutoNightSurfaceVariant,
    onSecondaryContainer = AutoNightOnSurface,
    tertiary = AutoNightTertiary,
    onTertiary = AutoNightOnTertiary,
    background = AutoNightBackground,
    onBackground = AutoNightOnBackground,
    surface = AutoNightSurface,
    onSurface = AutoNightOnSurface,
    surfaceVariant = AutoNightSurfaceVariant,
    onSurfaceVariant = AutoNightOnSurfaceVariant,
    outline = AutoNightOutline,
    error = AutoNightError,
    onError = AutoNightOnError
)

val MotoPackShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MotoPackTheme(
    hudThemeMode: HudThemeMode = HudThemeMode.AUTO,
    isLowBattery: Boolean = false,
    isBatteryEfficiencyMode: Boolean = false,
    isAmbientLowLight: Boolean = false,
    isRiderHudSurface: Boolean = false,
    largeFontMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val colorScheme = when (hudThemeMode) {
        HudThemeMode.NIGHT_HUD -> NightHudColorScheme
        HudThemeMode.DAYLIGHT -> DaylightColorScheme
        HudThemeMode.AUTO_NIGHT -> {
            if (isAmbientLowLight) {
                AutoNightRedColorScheme
            } else if (!isRiderHudSurface && (systemDark || isLowBattery || isBatteryEfficiencyMode)) {
                NightHudColorScheme
            } else {
                DaylightColorScheme
            }
        }
        HudThemeMode.AUTO -> {
            if (systemDark || isLowBattery || isBatteryEfficiencyMode) {
                NightHudColorScheme
            } else {
                DaylightColorScheme
            }
        }
    }

    val currentDensity = LocalDensity.current
    val effectiveDensity = if (largeFontMode) {
        Density(
            density = currentDensity.density,
            fontScale = (currentDensity.fontScale * LARGE_FONT_SCALE_MULTIPLIER).coerceAtMost(1.8f)
        )
    } else {
        currentDensity
    }

    CompositionLocalProvider(LocalDensity provides effectiveDensity) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MotoPackTypography,
            shapes = MotoPackShapes,
            content = content
        )
    }
}

