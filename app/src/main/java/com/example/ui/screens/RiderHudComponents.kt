package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.ForkLeft
import androidx.compose.material.icons.filled.ForkRight
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Merge
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.RoundaboutRight
import androidx.compose.material.icons.filled.Straight
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.TurnLeft
import androidx.compose.material.icons.filled.TurnRight
import androidx.compose.material.icons.filled.TurnSharpLeft
import androidx.compose.material.icons.filled.TurnSharpRight
import androidx.compose.material.icons.filled.TurnSlightLeft
import androidx.compose.material.icons.filled.TurnSlightRight
import androidx.compose.material.icons.filled.UTurnLeft
import androidx.compose.material.icons.filled.UTurnRight
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.SmartHudUiState
import com.example.data.remote.MotoRouteAndWeatherRepository
import com.example.location.LiveGpsFix
import com.example.location.TurnHapticFeedbackManager
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TelemetryMonoFontFamily
import com.example.ui.viewmodel.HudNavigationUiState
import com.example.ui.viewmodel.HudSmartAdvisory
import com.example.util.RiderUnits
import com.example.util.SpeedUnit
import com.example.util.UnitFormatter
import com.google.android.gms.maps.model.LatLng
import java.util.Locale

fun formatHudDistance(meters: Int): String {
    val safe = meters.coerceAtLeast(0)
    return when {
        safe < 1000 -> "${((safe + 5) / 10) * 10} m"
        safe < 10_000 -> String.format(Locale.US, "%.1f km", safe / 1000.0)
        else -> String.format(Locale.US, "%.0f km", safe / 1000.0)
    }
}

fun maneuverIcon(maneuver: String): ImageVector {
    val m = maneuver.uppercase(Locale.US)
    return when {
        m.contains("SHARP_LEFT") -> Icons.Default.TurnSharpLeft
        m.contains("SHARP_RIGHT") -> Icons.Default.TurnSharpRight
        m.contains("SLIGHT_LEFT") -> Icons.Default.TurnSlightLeft
        m.contains("SLIGHT_RIGHT") -> Icons.Default.TurnSlightRight
        m.contains("UTURN_LEFT") -> Icons.Default.UTurnLeft
        m.contains("UTURN_RIGHT") -> Icons.Default.UTurnRight
        m.contains("ROUNDABOUT") -> Icons.Default.RoundaboutRight
        m.contains("FORK_LEFT") || m.contains("KEEP_LEFT") || m.contains("RAMP_LEFT") -> Icons.Default.ForkLeft
        m.contains("FORK_RIGHT") || m.contains("KEEP_RIGHT") || m.contains("RAMP_RIGHT") -> Icons.Default.ForkRight
        m.contains("MERGE") -> Icons.Default.Merge
        m.contains("LEFT") -> Icons.Default.TurnLeft
        m.contains("RIGHT") -> Icons.Default.TurnRight
        m.contains("ARRIVE") || m.contains("DESTINATION") -> Icons.Default.Flag
        else -> Icons.Default.Straight
    }
}

fun maneuverAccentColor(maneuver: String, scheme: ColorScheme): Color {
    val m = maneuver.uppercase(Locale.US)
    return when {
        m.contains("SHARP") || m.contains("UTURN") -> scheme.error
        m.contains("ARRIVE") -> scheme.secondary
        m.contains("LEFT") || m.contains("RIGHT") || m.contains("ROUNDABOUT") -> scheme.primary
        else -> scheme.tertiary
    }
}

/**
 * Estimates posted road speed limit (km/h) from the active route road type / instruction
 * so the rider always has an at-a-glance circular road sign next to their live speed.
 */
fun estimateRoadSpeedLimitKmh(
    instruction: String,
    routeName: String,
    hasActiveRoute: Boolean
): Int {
    if (!hasActiveRoute) return 60
    val inst = instruction.lowercase(Locale.US)
    val route = routeName.lowercase(Locale.US)
    val motorwayRegex = Regex("""\b(m\d+|motorway|interstate|highway|expressway|freeway)\b""")
    val trunkRoadRegex = Regex("""\b(a\d+|pass|bypass|dual|ridge|parkway)\b""")
    val urbanStreetRegex = Regex("""\b(roundabout|st\b|street|ln\b|lane|rd\b|road|ave\b|avenue|way\b|drive|city|town)\b""")

    return when {
        motorwayRegex.containsMatchIn(inst) -> 110
        urbanStreetRegex.containsMatchIn(inst) -> 50
        trunkRoadRegex.containsMatchIn(inst) -> 80
        motorwayRegex.containsMatchIn(route) -> 110
        trunkRoadRegex.containsMatchIn(route) -> 80
        urbanStreetRegex.containsMatchIn(route) -> 50
        else -> 60
    }
}

@Composable
fun RiderHudManeuverHeroCard(
    hudNav: HudNavigationUiState,
    hudHapticsEnabled: Boolean = true,
    smartBatterySaverActive: Boolean = false,
    onStepDelta: (Int) -> Unit,
    onResetAutoStep: () -> Unit,
    modifier: Modifier = Modifier,
    units: RiderUnits = RiderUnits()
) {
    val scheme = MaterialTheme.colorScheme
    val accent = maneuverAccentColor(hudNav.currentManeuver, scheme)
    val onAccentTint = when (accent) {
        scheme.primary -> scheme.onPrimary
        scheme.secondary -> scheme.onSecondary
        scheme.tertiary -> scheme.onTertiary
        else -> scheme.onError
    }
    val hapticCue = TurnHapticFeedbackManager.classifyManeuver(hudNav.currentManeuver)
    val animatedProgress by animateFloatAsState(
        targetValue = hudNav.stepProgressFraction.coerceIn(0.05f, 1f),
        label = "hudTurnProgress"
    )

    // Ultra-glanceable floating turn pill: Giant Arrow + Distance + 1-line road cue
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.surface.copy(alpha = 0.92f),
        border = BorderStroke(2.dp, accent),
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("hud_maneuver_card")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = maneuverIcon(hudNav.currentManeuver),
                        contentDescription = hudNav.currentInstruction,
                        tint = onAccentTint,
                        modifier = Modifier.size(40.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = UnitFormatter.formatApproachDistanceMeters(hudNav.distanceToNextTurnMeters, units.distanceUnit),
                            fontFamily = TelemetryMonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 36.sp,
                            lineHeight = 38.sp,
                            color = scheme.onSurface,
                            maxLines = 1,
                            modifier = Modifier.testTag("hud_next_turn_distance")
                        )

                        // Compact glove step controls inline
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            IconButton(
                                onClick = { onStepDelta(-1) },
                                enabled = hudNav.currentStepIndex > 0,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("hud_prev_step_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.NavigateBefore,
                                    contentDescription = "Previous turn step",
                                    tint = scheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = onResetAutoStep,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("hud_gps_auto_step_button")
                            ) {
                                Icon(
                                    Icons.Default.MyLocation,
                                    contentDescription = "Lock to GPS turn",
                                    tint = accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onStepDelta(1) },
                                enabled = hudNav.currentStepIndex < hudNav.totalSteps - 1,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("hud_next_step_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.NavigateNext,
                                    contentDescription = "Next turn step",
                                    tint = scheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Text(
                        text = hudNav.currentInstruction,
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        lineHeight = 20.sp,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("hud_next_turn_instruction")
                    )
                }
            }

            LinearProgressIndicator(
                progress = { animatedProgress },
                color = accent,
                trackColor = scheme.surfaceVariant,
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
            )

            // Single ultra-slim footer row: Next-after-next cue OR subtle haptic cue indicator
            if (!hudNav.thenInstruction.isNullOrBlank() || hudHapticsEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!hudNav.thenInstruction.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = maneuverIcon(hudNav.thenManeuver ?: "STRAIGHT"),
                                contentDescription = "Next turn after this",
                                tint = accent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Then ${hudNav.thenDistanceMeters?.let { UnitFormatter.formatApproachDistanceMeters(it, units.distanceUnit) }.orEmpty()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    if (hudHapticsEnabled) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.testTag("hud_haptic_pattern_label")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Vibration,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = if (smartBatterySaverActive) "${hapticCue.label} • Saver" else hapticCue.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RiderHudFreeRideCard(
    myGpsFix: LiveGpsFix,
    hasPackRiders: Boolean,
    isPlanningRoute: Boolean,
    onQuickPlanPreset: (String, String, LatLng) -> Unit,
    onRouteToPackLeader: () -> Unit,
    onOpenRoutePlanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val cardinal = MotoRouteAndWeatherRepository.compassCardinal(myGpsFix.headingDeg.toDouble())

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.surface.copy(alpha = 0.92f),
        border = BorderStroke(1.5.dp, scheme.primary),
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("hud_free_ride_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(scheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Explore,
                        contentDescription = "Compass heading $cardinal",
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(36.dp)
                    )
                }
                Column {
                    Text(
                        text = "FREE RIDE COCKPIT",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.primary
                    )
                    Text(
                        text = "$cardinal • ${myGpsFix.headingDeg.toInt()}°",
                        fontFamily = TelemetryMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 30.sp,
                        color = scheme.onSurface
                    )
                    Text(
                        text = "Tap a quick route below for turn guidance",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        onQuickPlanPreset(
                            "Snake Pass Twisties",
                            "Snake Pass, Peak District",
                            LatLng(53.4339, -1.8732)
                        )
                    },
                    enabled = !isPlanningRoute,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("hud_quick_route_snake_pass")
                ) {
                    if (isPlanningRoute) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = scheme.onPrimary
                        )
                    } else {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Snake Pass", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        onQuickPlanPreset(
                            "Cat & Fiddle Run",
                            "Cat and Fiddle, Buxton",
                            LatLng(53.2435, -1.9964)
                        )
                    },
                    enabled = !isPlanningRoute,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Cat & Fiddle", fontWeight = FontWeight.Bold)
                }

                if (hasPackRiders) {
                    OutlinedButton(
                        onClick = onRouteToPackLeader,
                        enabled = !isPlanningRoute,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.Group, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Join Pack", fontWeight = FontWeight.Bold)
                    }
                }

                TextButton(
                    onClick = onOpenRoutePlanner,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Custom Route")
                }
            }
        }
    }
}

@Composable
fun RoadSpeedLimitSign(
    speedLimitKmh: Int,
    isOverspeed: Boolean,
    modifier: Modifier = Modifier,
    speedUnit: SpeedUnit = SpeedUnit.KMH
) {
    val displayedLimit = UnitFormatter.convertSpeedLimitKmh(speedLimitKmh, speedUnit)
    Surface(
        shape = CircleShape,
        color = if (isOverspeed) Color(0xFFFEE2E2) else Color.White,
        border = BorderStroke(4.5.dp, Color(0xFFDC2626)),
        shadowElevation = 4.dp,
        modifier = modifier
            .size(56.dp)
            .semantics(mergeDescendants = true) {}
            .testTag("hud_speed_limit_sign")
    ) {
        Column(
            modifier = Modifier.padding(2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "$displayedLimit",
                fontFamily = TelemetryMonoFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 20.sp,
                lineHeight = 20.sp,
                color = if (isOverspeed) Color(0xFFB91C1C) else Color(0xFF111827),
                maxLines = 1
            )
            Text(
                text = if (speedUnit == SpeedUnit.MPH) "MPH" else "MAX",
                fontWeight = FontWeight.Bold,
                fontSize = 7.sp,
                lineHeight = 8.sp,
                color = Color(0xFF4B5563)
            )
        }
    }
}

@Composable
fun RiderHudTelemetryGrid(
    myGpsFix: LiveGpsFix,
    hudNav: HudNavigationUiState,
    batteryPercent: Int,
    ecoRideMode: Boolean,
    smartBatterySaverActive: Boolean = ecoRideMode,
    onToggleEcoMode: (Boolean) -> Unit,
    onToggleSmartBatterySaver: (Boolean) -> Unit = onToggleEcoMode,
    modifier: Modifier = Modifier,
    units: RiderUnits = RiderUnits()
) {
    val scheme = MaterialTheme.colorScheme
    val displayedSpeed = UnitFormatter.convertSpeedKmh(myGpsFix.speedKmh, units.speedUnit)
    val speedLimitKmh = estimateRoadSpeedLimitKmh(
        instruction = hudNav.currentInstruction,
        routeName = hudNav.routeName,
        hasActiveRoute = hudNav.hasActiveRoute
    )
    val isOverspeed = myGpsFix.speedKmh > speedLimitKmh

    // Glanceable single-row cockpit bar: Current Speed | Speed Limit Sign | Distance & ETA + Saver
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.surface.copy(alpha = 0.92f),
        border = BorderStroke(1.5.dp, if (isOverspeed) scheme.error else scheme.outline),
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("hud_telemetry_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Live Speed
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "$displayedSpeed",
                    fontFamily = TelemetryMonoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 36.sp,
                    lineHeight = 38.sp,
                    color = if (isOverspeed) scheme.error else scheme.secondary,
                    modifier = Modifier.testTag("hud_speed_value")
                )
                Column(modifier = Modifier.padding(bottom = 3.dp)) {
                    Text(
                        text = units.speedUnit.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant
                    )
                    Text(
                        text = UnitFormatter.formatElevationMeters(myGpsFix.altitudeM, units.distanceUnit),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.tertiary
                    )
                }
            }

            // Center: Circular Speed Limit Road Sign
            RoadSpeedLimitSign(
                speedLimitKmh = speedLimitKmh,
                isOverspeed = isOverspeed,
                speedUnit = units.speedUnit
            )

            // Right: Distance, ETA, and Smart Battery Saver toggle pill
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = if (hudNav.hasActiveRoute) {
                        "${UnitFormatter.formatDistanceKm(hudNav.remainingRouteKm, units.distanceUnit)} • ${hudNav.remainingEtaMin} min"
                    } else {
                        "Free Ride GPS"
                    },
                    fontFamily = TelemetryMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = scheme.onSurface,
                    maxLines = 1
                )

                Surface(
                    onClick = { onToggleSmartBatterySaver(!smartBatterySaverActive) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (smartBatterySaverActive) scheme.secondary.copy(alpha = 0.22f) else scheme.surfaceVariant,
                    modifier = Modifier.testTag("hud_smart_battery_saver_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = "Toggle Smart Battery Saver",
                            tint = if (batteryPercent <= 20) scheme.error else scheme.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (smartBatterySaverActive) {
                                "SAVER • $batteryPercent%"
                            } else {
                                "$batteryPercent%"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

fun hasRoadHazardAhead(
    hudNav: HudNavigationUiState,
    smartHudState: SmartHudUiState
): Boolean {
    val hasAdvisory = hudNav.smartAdvisories.any {
        it.severity.equals("CRITICAL", ignoreCase = true) ||
            it.severity.equals("WARNING", ignoreCase = true) ||
            it.severity.equals("CAUTION", ignoreCase = true)
    }
    val hasDangerAi = when (smartHudState) {
        is SmartHudUiState.Loading, is SmartHudUiState.Error -> true
        is SmartHudUiState.Success -> {
            smartHudState.callout.priority.equals("CRITICAL", ignoreCase = true) ||
                smartHudState.callout.priority.equals("CAUTION", ignoreCase = true)
        }
        is SmartHudUiState.Idle -> false
    }
    return hasAdvisory || hasDangerAi
}

@Composable
fun RiderHudSmartCard(
    hudNav: HudNavigationUiState,
    smartHudState: SmartHudUiState,
    isEffectiveOffline: Boolean,
    onRunSmartScan: () -> Unit,
    onSpeakCallout: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val topAdvisory: HudSmartAdvisory? = hudNav.smartAdvisories.firstOrNull()
    val hazardAhead = hasRoadHazardAhead(hudNav, smartHudState)

    if (!hazardAhead) {
        // Clutter-free single-line status strip when the road ahead is safe/clear
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = scheme.surface.copy(alpha = 0.90f),
            border = BorderStroke(1.dp, scheme.outline),
            shadowElevation = 4.dp,
            modifier = modifier
                .fillMaxWidth()
                .testTag("hud_smart_card")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = "Road hazard monitor",
                    tint = scheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    val infoHeadline = (smartHudState as? SmartHudUiState.Success)?.callout?.headline
                    Text(
                        text = when {
                            !infoHeadline.isNullOrBlank() -> "Road clear • $infoHeadline"
                            !hudNav.nextFuelStopLabel.isNullOrBlank() -> "Road clear • Fuel: ${hudNav.nextFuelStopLabel}"
                            isEffectiveOffline -> "Road clear • Offline guard on"
                            else -> "No hazards detected ahead"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onRunSmartScan,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("hud_ai_scan_button")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Hazard Scan", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        return
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(
            width = 1.5.dp,
            color = when {
                topAdvisory?.severity == "CRITICAL" -> scheme.error
                smartHudState is SmartHudUiState.Success && smartHudState.callout.priority == "CRITICAL" -> scheme.error
                else -> scheme.primary
            }
        ),
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("hud_smart_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = scheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "ROAD HAZARD AHEAD",
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.error
                    )
                }

                Button(
                    onClick = onRunSmartScan,
                    enabled = smartHudState !is SmartHudUiState.Loading,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("hud_ai_scan_button")
                ) {
                    if (smartHudState is SmartHudUiState.Loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = scheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Rescan")
                }
            }

            if (topAdvisory != null) {
                val advAccent = if (topAdvisory.severity == "CRITICAL") scheme.error else scheme.primary
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = advAccent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, advAccent.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = topAdvisory.tag,
                            tint = advAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${topAdvisory.tag} • ${topAdvisory.title}",
                                style = MaterialTheme.typography.titleSmall,
                                color = scheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = topAdvisory.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (!hudNav.nextFuelStopLabel.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalGasStation,
                        contentDescription = null,
                        tint = scheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Next fuel: ${hudNav.nextFuelStopLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.secondary
                    )
                }
            }

            when (smartHudState) {
                is SmartHudUiState.Loading -> {
                    Text(
                        text = "Scanning road ahead for hazards & weather risks…",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.primary
                    )
                }
                is SmartHudUiState.Success -> {
                    val c = smartHudState.callout
                    val badgeColor = when (c.priority) {
                        "CRITICAL" -> scheme.error
                        "CAUTION" -> scheme.primary
                        else -> scheme.secondary
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = scheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val paceContentColor = when (badgeColor) {
                                    scheme.primary -> scheme.onPrimary
                                    scheme.secondary -> scheme.onSecondary
                                    else -> scheme.onError
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = badgeColor
                                ) {
                                    Text(
                                        text = c.paceAction,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = paceContentColor,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                TextButton(
                                    onClick = { onSpeakCallout(c.spokenTip) },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak tip", modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Speak")
                                }
                            }
                            Text(
                                text = c.headline,
                                style = MaterialTheme.typography.titleSmall,
                                color = scheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = c.spokenTip,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant
                            )
                        }
                    }
                }
                is SmartHudUiState.Error -> {
                    Text(
                        text = smartHudState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
                is SmartHudUiState.Idle -> Unit
            }
        }
    }
}
