package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.location.HapticIntensity
import com.example.ui.theme.HudThemeMode
import com.example.util.DistanceUnit
import com.example.util.RiderUnits
import com.example.util.SpeedUnit
import com.example.util.TemperatureUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.motoPackDataStore by preferencesDataStore(name = "motopack_prefs")

data class RiderSettings(
    val hudThemeMode: HudThemeMode = HudThemeMode.AUTO,
    val ecoRideMode: Boolean = false,
    val manualOfflineMode: Boolean = false,
    val p2pMeshEnabled: Boolean = false,
    val meshVpnEnabled: Boolean = false,
    val meshRelayHops: Int = 3,
    val separationAlertKm: Double = 2.0,
    val pttAutoPlay: Boolean = true,
    val proactiveWeatherPushEnabled: Boolean = true,
    val hudHapticsEnabled: Boolean = true,
    val hapticIntensity: HapticIntensity = HapticIntensity.MEDIUM,
    val smartBatterySaverEnabled: Boolean = false,
    val largeFontMode: Boolean = false,
    val speedUnit: SpeedUnit = SpeedUnit.KMH,
    val distanceUnit: DistanceUnit = DistanceUnit.KM,
    val temperatureUnit: TemperatureUnit = TemperatureUnit.C
) {
    val units: RiderUnits
        get() = RiderUnits(
            speedUnit = speedUnit,
            distanceUnit = distanceUnit,
            temperatureUnit = temperatureUnit
        )
}

data class GuestSessionState(
    val firstStartedAtMs: Long = 0L,
    val isActiveSession: Boolean = false
) {
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean = false

    fun isCurrentlyAllowedInGuest(nowMs: Long = System.currentTimeMillis()): Boolean = isActiveSession
}

class MotoPackPreferences(private val context: Context) {
    private object Keys {
        val HUD_THEME_MODE = stringPreferencesKey("hud_theme_mode")
        val ECO_RIDE_MODE = booleanPreferencesKey("eco_ride_mode")
        val MANUAL_OFFLINE_MODE = booleanPreferencesKey("manual_offline_mode")
        val P2P_MESH_ENABLED = booleanPreferencesKey("p2p_mesh_enabled")
        val MESH_VPN_ENABLED = booleanPreferencesKey("mesh_vpn_enabled")
        val SEPARATION_ALERT_KM = doublePreferencesKey("separation_alert_km")
        val PTT_AUTO_PLAY = booleanPreferencesKey("ptt_auto_play")
        val PROACTIVE_WEATHER_PUSH_ENABLED = booleanPreferencesKey("proactive_weather_push_enabled")
        val HUD_HAPTICS_ENABLED = booleanPreferencesKey("hud_haptics_enabled")
        val HAPTIC_INTENSITY = stringPreferencesKey("haptic_intensity")
        val SMART_BATTERY_SAVER_ENABLED = booleanPreferencesKey("smart_battery_saver_enabled")
        val LARGE_FONT_MODE = booleanPreferencesKey("large_font_mode")
        val SPEED_UNIT = stringPreferencesKey("speed_unit")
        val DISTANCE_UNIT = stringPreferencesKey("distance_unit")
        val TEMPERATURE_UNIT = stringPreferencesKey("temperature_unit")
        val RECENT_ROUTE_SEARCHES = stringPreferencesKey("recent_route_searches")
        val GUEST_FIRST_STARTED_AT_MS = androidx.datastore.preferences.core.longPreferencesKey("guest_first_started_at_ms")
        val GUEST_ACTIVE_SESSION = booleanPreferencesKey("guest_active_session")
    }

    val settingsFlow: Flow<RiderSettings> = context.motoPackDataStore.data.map { prefs ->
        val mode = prefs[Keys.HUD_THEME_MODE]?.let {
            runCatching { HudThemeMode.valueOf(it) }.getOrNull()
        } ?: HudThemeMode.AUTO
        val speedUnit = prefs[Keys.SPEED_UNIT]?.let {
            runCatching { SpeedUnit.valueOf(it) }.getOrNull()
        } ?: SpeedUnit.KMH
        val distanceUnit = prefs[Keys.DISTANCE_UNIT]?.let {
            runCatching { DistanceUnit.valueOf(it) }.getOrNull()
        } ?: DistanceUnit.KM
        val tempUnit = prefs[Keys.TEMPERATURE_UNIT]?.let {
            runCatching { TemperatureUnit.valueOf(it) }.getOrNull()
        } ?: TemperatureUnit.C
        val hapticIntensity = prefs[Keys.HAPTIC_INTENSITY]?.let {
            runCatching { HapticIntensity.valueOf(it) }.getOrNull()
        } ?: HapticIntensity.MEDIUM
        RiderSettings(
            hudThemeMode = mode,
            ecoRideMode = prefs[Keys.ECO_RIDE_MODE] ?: false,
            manualOfflineMode = prefs[Keys.MANUAL_OFFLINE_MODE] ?: false,
            p2pMeshEnabled = prefs[Keys.P2P_MESH_ENABLED] ?: false,
            meshVpnEnabled = prefs[Keys.MESH_VPN_ENABLED] ?: false,
            separationAlertKm = prefs[Keys.SEPARATION_ALERT_KM] ?: 2.0,
            pttAutoPlay = prefs[Keys.PTT_AUTO_PLAY] ?: true,
            proactiveWeatherPushEnabled = prefs[Keys.PROACTIVE_WEATHER_PUSH_ENABLED] ?: true,
            hudHapticsEnabled = prefs[Keys.HUD_HAPTICS_ENABLED] ?: true,
            hapticIntensity = hapticIntensity,
            smartBatterySaverEnabled = prefs[Keys.SMART_BATTERY_SAVER_ENABLED] ?: false,
            largeFontMode = prefs[Keys.LARGE_FONT_MODE] ?: false,
            speedUnit = speedUnit,
            distanceUnit = distanceUnit,
            temperatureUnit = tempUnit
        )
    }

    val recentRouteSearchesFlow: Flow<List<String>> = context.motoPackDataStore.data.map { prefs ->
        prefs[Keys.RECENT_ROUTE_SEARCHES]
            ?.split("\n")
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            ?: emptyList()
    }

    val guestSessionFlow: Flow<GuestSessionState> = context.motoPackDataStore.data.map { prefs ->
        GuestSessionState(
            firstStartedAtMs = prefs[Keys.GUEST_FIRST_STARTED_AT_MS] ?: 0L,
            isActiveSession = prefs[Keys.GUEST_ACTIVE_SESSION] ?: false
        )
    }

    suspend fun startOrResumeGuestSession(nowMs: Long = System.currentTimeMillis()): Boolean {
        context.motoPackDataStore.edit { prefs ->
            if ((prefs[Keys.GUEST_FIRST_STARTED_AT_MS] ?: 0L) <= 0L) {
                prefs[Keys.GUEST_FIRST_STARTED_AT_MS] = nowMs
            }
            prefs[Keys.GUEST_ACTIVE_SESSION] = true
        }
        return true
    }

    suspend fun exitGuestPreviewToSignIn() {
        context.motoPackDataStore.edit { prefs ->
            prefs[Keys.GUEST_ACTIVE_SESSION] = false
        }
    }

    suspend fun setHudThemeMode(mode: HudThemeMode) {
        context.motoPackDataStore.edit { it[Keys.HUD_THEME_MODE] = mode.name }
    }

    suspend fun setEcoRideMode(enabled: Boolean) {
        context.motoPackDataStore.edit { it[Keys.ECO_RIDE_MODE] = enabled }
    }

    suspend fun setManualOfflineMode(enabled: Boolean) {
        context.motoPackDataStore.edit { it[Keys.MANUAL_OFFLINE_MODE] = enabled }
    }

    suspend fun setP2pMeshEnabled(enabled: Boolean) {
        context.motoPackDataStore.edit { it[Keys.P2P_MESH_ENABLED] = enabled }
    }

    suspend fun setMeshVpnEnabled(enabled: Boolean) {
        context.motoPackDataStore.edit { it[Keys.MESH_VPN_ENABLED] = enabled }
    }

    suspend fun setSeparationAlertKm(km: Double) {
        context.motoPackDataStore.edit { it[Keys.SEPARATION_ALERT_KM] = km.coerceIn(0.5, 25.0) }
    }

    suspend fun setPttAutoPlay(enabled: Boolean) {
        context.motoPackDataStore.edit { it[Keys.PTT_AUTO_PLAY] = enabled }
    }

    suspend fun setProactiveWeatherPushEnabled(enabled: Boolean) {
        context.motoPackDataStore.edit { it[Keys.PROACTIVE_WEATHER_PUSH_ENABLED] = enabled }
    }

    suspend fun setHudHapticsEnabled(enabled: Boolean) {
        context.motoPackDataStore.edit { it[Keys.HUD_HAPTICS_ENABLED] = enabled }
    }

    suspend fun setHapticIntensity(intensity: HapticIntensity) {
        context.motoPackDataStore.edit { it[Keys.HAPTIC_INTENSITY] = intensity.name }
    }

    suspend fun setSmartBatterySaverEnabled(enabled: Boolean) {
        context.motoPackDataStore.edit { it[Keys.SMART_BATTERY_SAVER_ENABLED] = enabled }
    }

    suspend fun setLargeFontMode(enabled: Boolean) {
        context.motoPackDataStore.edit { it[Keys.LARGE_FONT_MODE] = enabled }
    }

    suspend fun setSpeedUnit(unit: SpeedUnit) {
        context.motoPackDataStore.edit { it[Keys.SPEED_UNIT] = unit.name }
    }

    suspend fun setDistanceUnit(unit: DistanceUnit) {
        context.motoPackDataStore.edit { it[Keys.DISTANCE_UNIT] = unit.name }
    }

    suspend fun setTemperatureUnit(unit: TemperatureUnit) {
        context.motoPackDataStore.edit { it[Keys.TEMPERATURE_UNIT] = unit.name }
    }

    suspend fun recordRecentRouteSearch(query: String) {
        val clean = query.trim().replace("\n", " ")
        if (clean.isBlank() || clean.equals("Your Location", ignoreCase = true)) return
        context.motoPackDataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_ROUTE_SEARCHES]
                ?.split("\n")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?: emptyList()
            val updated = (listOf(clean) + current.filterNot { it.equals(clean, ignoreCase = true) }).take(10)
            prefs[Keys.RECENT_ROUTE_SEARCHES] = updated.joinToString("\n")
        }
    }
}
