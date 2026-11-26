package com.example.model

enum class TransportMode(val label: String) {
    BLUETOOTH_HID("Bluetooth HID"),
    WIFI_UDP("Wi-Fi UDP")
}

enum class DeckPanelMode(val label: String) {
    SLIDES("Slides"),
    LASER("Laser"),
    TRACKPAD("Trackpad")
}

enum class LaserColor(
    val label: String,
    val hex: String,
    val colorValue: Long
) {
    RED("Crimson", "#FF2E2E", 0xFFFF2E2E),
    GREEN("Emerald", "#10B981", 0xFF10B981),
    CYAN("Cyan", "#06B6D4", 0xFF06B6D4),
    AMBER("Amber", "#F59E0B", 0xFFF59E0B)
}

enum class MediaPlaybackStatus {
    PAUSED,
    PLAYING
}

enum class SlideKeyMap(
    val title: String,
    val subtitle: String,
    val nextLabel: String,
    val prevLabel: String
) {
    ARROWS(
        title = "Arrow Keys (← / →)",
        subtitle = "Best for PowerPoint, Google Slides, PDF, Keynote",
        nextLabel = "→",
        prevLabel = "←"
    ),
    PAGE_UP_DOWN(
        title = "Page Up / Page Down",
        subtitle = "Best for LibreOffice Impress & dedicated clickers",
        nextLabel = "PgDn",
        prevLabel = "PgUp"
    ),
    SPACE_BACKSPACE(
        title = "Space / Backspace",
        subtitle = "Best for browser decks & Notion / Canva",
        nextLabel = "Space",
        prevLabel = "Bksp"
    )
}

enum class RemoteCommand {
    NEXT_SLIDE,
    PREV_SLIDE,
    START_PRESENTATION,
    START_CURRENT_SLIDE,
    EXIT_PRESENTATION,
    BLACKOUT,
    WHITEOUT,
    LASER_TOGGLE_HID,
    MEDIA_PLAY_PAUSE,
    MEDIA_NEXT,
    MEDIA_PREV,
    VOLUME_UP,
    VOLUME_DOWN,
    VOLUME_MUTE,
    MOUSE_LEFT_CLICK,
    MOUSE_RIGHT_CLICK
}

sealed class ConnectionState {
    data class Disconnected(val reason: String? = null) : ConnectionState()
    data object Registering : ConnectionState()
    data class Ready(val statusNote: String) : ConnectionState()
    data class Connecting(val targetName: String) : ConnectionState()
    data class Connected(
        val targetName: String,
        val address: String,
        val rttMs: Int? = null
    ) : ConnectionState()
    data class Error(val message: String) : ConnectionState()
}

data class PairedDeviceUi(
    val name: String,
    val address: String,
    val isConnected: Boolean
)

data class WifiHostProfile(
    val name: String,
    val host: String,
    val port: Int,
    val isDiscovered: Boolean = false
)

data class WifiMediaTelemetry(
    val status: MediaPlaybackStatus,
    val volumePercent: Int?,
    val isMuted: Boolean
)

data class RemoteSettings(
    val preferredTransport: TransportMode = TransportMode.BLUETOOTH_HID,
    val slideKeyMap: SlideKeyMap = SlideKeyMap.ARROWS,
    val hapticsEnabled: Boolean = true,
    val volumeKeysControlSlides: Boolean = true,
    val keepScreenAwake: Boolean = true,
    val lockscreenControlsEnabled: Boolean = true,
    val touchpadSensitivity: Float = 1.4f,
    val laserColor: LaserColor = LaserColor.RED,
    val laserSizeDp: Float = 22f
)

data class RemoteUiState(
    val activeTransport: TransportMode = TransportMode.BLUETOOTH_HID,
    val connectionState: ConnectionState = ConnectionState.Disconnected(),
    val settings: RemoteSettings = RemoteSettings(),
    val slideCounter: Int = 1,
    val timerRunning: Boolean = false,
    val elapsedSeconds: Long = 0L,
    val lastCommandFeedback: String? = null,
    val deckPanelMode: DeckPanelMode = DeckPanelMode.SLIDES,
    val isPocketModeActive: Boolean = false,
    val isLaserActive: Boolean = false,
    val isLaserLocked: Boolean = false,
    val laserNormX: Float = 0.5f,
    val laserNormY: Float = 0.5f,
    val swipeFeedbackDirection: Int = 0,
    val mediaStatus: MediaPlaybackStatus = MediaPlaybackStatus.PAUSED,
    val isVolumeMuted: Boolean = false,
    val windowsVolumePercent: Int? = null,
    val isBluetoothEnabled: Boolean = false,
    val isBluetoothHidSupported: Boolean = true,
    val hasBluetoothPermissions: Boolean = false,
    val isHidRegistered: Boolean = false,
    val pairedDevices: List<PairedDeviceUi> = emptyList(),
    val isScanningWifi: Boolean = false,
    val discoveredWifiHosts: List<WifiHostProfile> = emptyList(),
    val savedWifiHosts: List<WifiHostProfile> = emptyList(),
    val manualHostInput: String = "",
    val manualPortInput: String = "58192"
)
