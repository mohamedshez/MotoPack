package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.RiderSettings
import com.example.ui.theme.HudThemeMode
import com.example.util.DistanceUnit
import com.example.util.SpeedUnit
import com.example.util.TemperatureUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RiderQuickSettingsSheet(
    settings: RiderSettings,
    onSetLargeFontMode: (Boolean) -> Unit,
    onSetSpeedUnit: (SpeedUnit) -> Unit,
    onSetDistanceUnit: (DistanceUnit) -> Unit,
    onSetTemperatureUnit: (TemperatureUnit) -> Unit,
    onSetHudThemeMode: (HudThemeMode) -> Unit,
    onSetHudHaptics: (Boolean) -> Unit,
    onSetSmartBatterySaver: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("quick_settings_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Rider Display & Units",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Done", maxLines = 1, softWrap = false)
                }
            }

            RiderUnitsAndDisplayCard(
                settings = settings,
                onSetLargeFontMode = onSetLargeFontMode,
                onSetSpeedUnit = onSetSpeedUnit,
                onSetDistanceUnit = onSetDistanceUnit,
                onSetTemperatureUnit = onSetTemperatureUnit,
                onSetHudThemeMode = onSetHudThemeMode,
                onSetHudHaptics = onSetHudHaptics,
                onSetSmartBatterySaver = onSetSmartBatterySaver
            )

            Spacer(modifier = Modifier.size(12.dp))
        }
    }
}

@Composable
fun RiderUnitsAndDisplayCard(
    settings: RiderSettings,
    onSetLargeFontMode: (Boolean) -> Unit,
    onSetSpeedUnit: (SpeedUnit) -> Unit,
    onSetDistanceUnit: (DistanceUnit) -> Unit,
    onSetTemperatureUnit: (TemperatureUnit) -> Unit,
    onSetHudThemeMode: (HudThemeMode) -> Unit,
    onSetHudHaptics: ((Boolean) -> Unit)? = null,
    onSetSmartBatterySaver: ((Boolean) -> Unit)? = null
) {
    val context = LocalContext.current

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FormatSize,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "Large Accessible Text",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (settings.largeFontMode) {
                                "Larger font size active for easier reading"
                            } else {
                                "Regular compact typography"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = settings.largeFontMode,
                    onCheckedChange = onSetLargeFontMode,
                    modifier = Modifier.testTag("large_font_toggle_switch")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Speed,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text("Speed Unit", style = MaterialTheme.typography.titleSmall)
                }
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SpeedUnit.entries.forEachIndexed { idx, unit ->
                        SegmentedButton(
                            selected = settings.speedUnit == unit,
                            onClick = { onSetSpeedUnit(unit) },
                            shape = SegmentedButtonDefaults.itemShape(idx, SpeedUnit.entries.size),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("unit_speed_${unit.name.lowercase()}")
                        ) {
                            Text(unit.label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Straighten,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text("Distance & Elevation Unit", style = MaterialTheme.typography.titleSmall)
                }
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val distLabels = mapOf(DistanceUnit.KM to "Kilometers (km)", DistanceUnit.MI to "Miles (mi)")
                    DistanceUnit.entries.forEachIndexed { idx, unit ->
                        SegmentedButton(
                            selected = settings.distanceUnit == unit,
                            onClick = { onSetDistanceUnit(unit) },
                            shape = SegmentedButtonDefaults.itemShape(idx, DistanceUnit.entries.size),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("unit_dist_${unit.name.lowercase()}")
                        ) {
                            Text(
                                text = distLabels[unit] ?: unit.label,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Thermostat,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text("Temperature Unit", style = MaterialTheme.typography.titleSmall)
                }
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val tempLabels = mapOf(TemperatureUnit.C to "Celsius (°C)", TemperatureUnit.F to "Fahrenheit (°F)")
                    TemperatureUnit.entries.forEachIndexed { idx, unit ->
                        SegmentedButton(
                            selected = settings.temperatureUnit == unit,
                            onClick = { onSetTemperatureUnit(unit) },
                            shape = SegmentedButtonDefaults.itemShape(idx, TemperatureUnit.entries.size),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("unit_temp_${unit.name.lowercase()}")
                        ) {
                            Text(
                                text = tempLabels[unit] ?: unit.symbol,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Cockpit Contrast Theme", style = MaterialTheme.typography.titleSmall)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val modes = listOf(
                        HudThemeMode.AUTO to "Auto",
                        HudThemeMode.DAYLIGHT to "Day",
                        HudThemeMode.NIGHT_HUD to "Night",
                        HudThemeMode.AUTO_NIGHT to "Red NV"
                    )
                    modes.forEachIndexed { idx, (mode, label) ->
                        SegmentedButton(
                            selected = settings.hudThemeMode == mode,
                            onClick = { onSetHudThemeMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(idx, modes.size),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            if (onSetHudHaptics != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Turn-by-Turn Haptics", style = MaterialTheme.typography.titleSmall)
                    Switch(checked = settings.hudHapticsEnabled, onCheckedChange = onSetHudHaptics)
                }
            }

            if (onSetSmartBatterySaver != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Smart Battery Saver", style = MaterialTheme.typography.titleSmall)
                    Switch(checked = settings.smartBatterySaverEnabled, onCheckedChange = onSetSmartBatterySaver)
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Samsung & OnePlus Background GPS",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Set Battery Usage to Unrestricted if Samsung Sleeping Apps or OnePlus OxygenOS pauses live GPS.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = {
                        val openedBatteryList = runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }.isSuccess
                        if (!openedBatteryList) {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", context.packageName, null)
                                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("oem_battery_settings_button")
                ) {
                    Icon(Icons.Default.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open Device Battery Settings", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
