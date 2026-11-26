package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.LaserColor
import com.example.model.RemoteSettings
import com.example.model.SlideKeyMap
import com.example.model.TransportMode
import com.example.model.WifiHostProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.slideCastDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "slidecast_preferences"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val PREFERRED_TRANSPORT = stringPreferencesKey("preferred_transport")
        val SLIDE_KEY_MAP = stringPreferencesKey("slide_key_map")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val VOLUME_KEYS_SLIDES = booleanPreferencesKey("volume_keys_slides")
        val KEEP_SCREEN_AWAKE = booleanPreferencesKey("keep_screen_awake")
        val LOCKSCREEN_CONTROLS = booleanPreferencesKey("lockscreen_controls")
        val TOUCHPAD_SENSITIVITY = floatPreferencesKey("touchpad_sensitivity")
        val LASER_COLOR = stringPreferencesKey("laser_color")
        val LASER_SIZE = floatPreferencesKey("laser_size")
        val LAST_WIFI_HOST = stringPreferencesKey("last_wifi_host")
        val LAST_WIFI_PORT = stringPreferencesKey("last_wifi_port")
        val SAVED_WIFI_HOSTS = stringSetPreferencesKey("saved_wifi_hosts")
    }

    val settingsFlow: Flow<RemoteSettings> = context.slideCastDataStore.data.map { prefs ->
        val transport = prefs[Keys.PREFERRED_TRANSPORT]?.let { raw ->
            runCatching { TransportMode.valueOf(raw) }.getOrNull()
        } ?: TransportMode.BLUETOOTH_HID

        val keyMap = prefs[Keys.SLIDE_KEY_MAP]?.let { raw ->
            runCatching { SlideKeyMap.valueOf(raw) }.getOrNull()
        } ?: SlideKeyMap.ARROWS

        val laserColor = prefs[Keys.LASER_COLOR]?.let { raw ->
            runCatching { LaserColor.valueOf(raw) }.getOrNull()
        } ?: LaserColor.RED

        RemoteSettings(
            preferredTransport = transport,
            slideKeyMap = keyMap,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            volumeKeysControlSlides = prefs[Keys.VOLUME_KEYS_SLIDES] ?: true,
            keepScreenAwake = prefs[Keys.KEEP_SCREEN_AWAKE] ?: true,
            lockscreenControlsEnabled = prefs[Keys.LOCKSCREEN_CONTROLS] ?: true,
            touchpadSensitivity = prefs[Keys.TOUCHPAD_SENSITIVITY] ?: 1.4f,
            laserColor = laserColor,
            laserSizeDp = (prefs[Keys.LASER_SIZE] ?: 22f).coerceIn(12f, 44f)
        )
    }

    val lastWifiEndpointFlow: Flow<Pair<String, String>> = context.slideCastDataStore.data.map { prefs ->
        val host = prefs[Keys.LAST_WIFI_HOST] ?: ""
        val port = prefs[Keys.LAST_WIFI_PORT] ?: "58192"
        host to port
    }

    val savedWifiHostsFlow: Flow<List<WifiHostProfile>> = context.slideCastDataStore.data.map { prefs ->
        val rawSet = prefs[Keys.SAVED_WIFI_HOSTS].orEmpty()
        rawSet.mapNotNull { entry ->
            val parts = entry.split("|")
            if (parts.size == 3) {
                val port = parts[2].toIntOrNull() ?: return@mapNotNull null
                WifiHostProfile(
                    name = parts[0],
                    host = parts[1],
                    port = port,
                    isDiscovered = false
                )
            } else {
                null
            }
        }.sortedBy { it.name.lowercase() }
    }

    suspend fun setPreferredTransport(mode: TransportMode) {
        context.slideCastDataStore.edit { it[Keys.PREFERRED_TRANSPORT] = mode.name }
    }

    suspend fun setSlideKeyMap(keyMap: SlideKeyMap) {
        context.slideCastDataStore.edit { it[Keys.SLIDE_KEY_MAP] = keyMap.name }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.slideCastDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setVolumeKeysControlSlides(enabled: Boolean) {
        context.slideCastDataStore.edit { it[Keys.VOLUME_KEYS_SLIDES] = enabled }
    }

    suspend fun setKeepScreenAwake(enabled: Boolean) {
        context.slideCastDataStore.edit { it[Keys.KEEP_SCREEN_AWAKE] = enabled }
    }

    suspend fun setLockscreenControlsEnabled(enabled: Boolean) {
        context.slideCastDataStore.edit { it[Keys.LOCKSCREEN_CONTROLS] = enabled }
    }

    suspend fun setTouchpadSensitivity(value: Float) {
        context.slideCastDataStore.edit { it[Keys.TOUCHPAD_SENSITIVITY] = value }
    }

    suspend fun setLaserColor(color: LaserColor) {
        context.slideCastDataStore.edit { it[Keys.LASER_COLOR] = color.name }
    }

    suspend fun setLaserSize(sizeDp: Float) {
        context.slideCastDataStore.edit { it[Keys.LASER_SIZE] = sizeDp.coerceIn(12f, 44f) }
    }

    suspend fun saveWifiHost(profile: WifiHostProfile) {
        val cleanName = profile.name.replace("|", "-").ifBlank { profile.host }
        val encoded = "$cleanName|${profile.host}|${profile.port}"
        context.slideCastDataStore.edit { prefs ->
            prefs[Keys.LAST_WIFI_HOST] = profile.host
            prefs[Keys.LAST_WIFI_PORT] = profile.port.toString()
            val existing = prefs[Keys.SAVED_WIFI_HOSTS].orEmpty()
                .filterNot { it.contains("|${profile.host}|") }
                .toMutableSet()
            existing.add(encoded)
            prefs[Keys.SAVED_WIFI_HOSTS] = existing
        }
    }

    suspend fun removeSavedWifiHost(host: String) {
        context.slideCastDataStore.edit { prefs ->
            val updated = prefs[Keys.SAVED_WIFI_HOSTS].orEmpty()
                .filterNot { it.contains("|$host|") }
                .toSet()
            prefs[Keys.SAVED_WIFI_HOSTS] = updated
        }
    }
}
