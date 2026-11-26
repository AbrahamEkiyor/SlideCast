package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SlideCastApplication
import com.example.model.ConnectionState
import com.example.model.DeckPanelMode
import com.example.model.LaserColor
import com.example.model.MediaPlaybackStatus
import com.example.model.PairedDeviceUi
import com.example.model.RemoteCommand
import com.example.model.RemoteSettings
import com.example.model.RemoteUiState
import com.example.model.SlideKeyMap
import com.example.model.TransportMode
import com.example.model.WifiHostProfile
import com.example.model.WifiMediaTelemetry
import com.example.service.PocketRemoteService
import com.example.transport.WindowsReceiverScript
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RemoteViewModel(application: Application) : AndroidViewModel(application) {

    private val sessionManager = (application as SlideCastApplication).sessionManager
    private val settingsRepo = sessionManager.settingsRepository
    val bluetoothController = sessionManager.bluetoothController
    val wifiController = sessionManager.wifiController

    private val activeTransportFlow = sessionManager.activeTransportFlow
    private val slideCounterFlow = sessionManager.slideCounterFlow
    private val pocketModeActiveFlow = sessionManager.pocketModeActiveFlow
    private val localMediaStatusFlow = sessionManager.localMediaStatusFlow
    private val localMutedFlow = sessionManager.localMutedFlow

    private val timerRunningFlow = MutableStateFlow(false)
    private val elapsedSecondsFlow = MutableStateFlow(0L)
    private val feedbackFlow = MutableStateFlow<String?>(null)
    private val deckPanelModeFlow = MutableStateFlow(DeckPanelMode.SLIDES)
    private val laserActiveFlow = MutableStateFlow(false)
    private val laserLockedFlow = MutableStateFlow(false)
    private val laserPosFlow = MutableStateFlow(0.5f to 0.5f)
    private val swipeFeedbackFlow = MutableStateFlow(0)
    private val manualHostInputFlow = MutableStateFlow("")
    private val manualPortInputFlow = MutableStateFlow(WindowsReceiverScript.DEFAULT_PORT.toString())

    private var timerJob: Job? = null
    private var feedbackClearJob: Job? = null
    private var swipeFeedbackClearJob: Job? = null
    private var initializedDefaults = false
    private var lastLaserDispatchMs = 0L

    private data class DeckMeta(
        val panelMode: DeckPanelMode,
        val pocketModeActive: Boolean,
        val laserActive: Boolean,
        val laserLocked: Boolean,
        val laserPos: Pair<Float, Float>,
        val swipeDir: Int,
        val localMedia: MediaPlaybackStatus,
        val localMuted: Boolean,
        val wifiMedia: WifiMediaTelemetry?
    )

    private val deckMetaFlow = combine(
        deckPanelModeFlow,
        pocketModeActiveFlow,
        laserActiveFlow,
        laserLockedFlow,
        laserPosFlow,
        swipeFeedbackFlow,
        localMediaStatusFlow,
        localMutedFlow,
        wifiController.mediaTelemetry
    ) { arr ->
        DeckMeta(
            panelMode = arr[0] as DeckPanelMode,
            pocketModeActive = arr[1] as Boolean,
            laserActive = arr[2] as Boolean,
            laserLocked = arr[3] as Boolean,
            laserPos = @Suppress("UNCHECKED_CAST") (arr[4] as Pair<Float, Float>),
            swipeDir = arr[5] as Int,
            localMedia = arr[6] as MediaPlaybackStatus,
            localMuted = arr[7] as Boolean,
            wifiMedia = arr[8] as WifiMediaTelemetry?
        )
    }

    val uiState: StateFlow<RemoteUiState> = combine(
        activeTransportFlow,
        bluetoothController.connectionState,
        wifiController.connectionState,
        settingsRepo.settingsFlow,
        slideCounterFlow,
        timerRunningFlow,
        elapsedSecondsFlow,
        feedbackFlow,
        deckMetaFlow,
        bluetoothController.isBluetoothEnabled,
        bluetoothController.hasPermissions,
        bluetoothController.isHidRegistered,
        bluetoothController.pairedDevices,
        wifiController.isScanning,
        wifiController.discoveredHosts,
        settingsRepo.savedWifiHostsFlow,
        manualHostInputFlow,
        manualPortInputFlow
    ) { values ->
        val transport = values[0] as TransportMode
        val btConn = values[1] as ConnectionState
        val wifiConn = values[2] as ConnectionState
        val settings = values[3] as RemoteSettings
        val slideCount = values[4] as Int
        val timerRunning = values[5] as Boolean
        val elapsedSeconds = values[6] as Long
        val feedback = values[7] as String?
        val deckMeta = values[8] as DeckMeta
        val btEnabled = values[9] as Boolean
        val hasBtPerm = values[10] as Boolean
        val hidRegistered = values[11] as Boolean
        @Suppress("UNCHECKED_CAST")
        val paired = values[12] as List<PairedDeviceUi>
        val scanningWifi = values[13] as Boolean
        @Suppress("UNCHECKED_CAST")
        val discoveredWifi = values[14] as List<WifiHostProfile>
        @Suppress("UNCHECKED_CAST")
        val savedWifi = values[15] as List<WifiHostProfile>
        val manualHost = values[16] as String
        val manualPort = values[17] as String

        val effectiveConn = when (transport) {
            TransportMode.BLUETOOTH_HID -> btConn
            TransportMode.WIFI_UDP -> wifiConn
        }

        val wifiTelemetry = if (transport == TransportMode.WIFI_UDP) deckMeta.wifiMedia else null

        RemoteUiState(
            activeTransport = transport,
            connectionState = effectiveConn,
            settings = settings,
            slideCounter = slideCount,
            timerRunning = timerRunning,
            elapsedSeconds = elapsedSeconds,
            lastCommandFeedback = feedback,
            deckPanelMode = deckMeta.panelMode,
            isPocketModeActive = deckMeta.pocketModeActive,
            isLaserActive = deckMeta.laserActive,
            isLaserLocked = deckMeta.laserLocked,
            laserNormX = deckMeta.laserPos.first,
            laserNormY = deckMeta.laserPos.second,
            swipeFeedbackDirection = deckMeta.swipeDir,
            mediaStatus = wifiTelemetry?.status ?: deckMeta.localMedia,
            isVolumeMuted = wifiTelemetry?.isMuted ?: deckMeta.localMuted,
            windowsVolumePercent = wifiTelemetry?.volumePercent,
            isBluetoothEnabled = btEnabled,
            isBluetoothHidSupported = bluetoothController.isHidSupported,
            hasBluetoothPermissions = hasBtPerm,
            isHidRegistered = hidRegistered,
            pairedDevices = paired,
            isScanningWifi = scanningWifi,
            discoveredWifiHosts = discoveredWifi,
            savedWifiHosts = savedWifi,
            manualHostInput = manualHost,
            manualPortInput = manualPort
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = RemoteUiState(
            isBluetoothHidSupported = bluetoothController.isHidSupported,
            hasBluetoothPermissions = bluetoothController.checkBluetoothPermissions()
        )
    )

    init {
        viewModelScope.launch {
            settingsRepo.settingsFlow.collect { settings ->
                if (!initializedDefaults) {
                    initializedDefaults = true
                    val initialMode = if (!bluetoothController.isHidSupported && settings.preferredTransport == TransportMode.BLUETOOTH_HID) {
                        TransportMode.WIFI_UDP
                    } else {
                        settings.preferredTransport
                    }
                    activeTransportFlow.value = initialMode
                    if (initialMode == TransportMode.BLUETOOTH_HID) {
                        bluetoothController.refreshState()
                    }
                }
            }
        }
        viewModelScope.launch {
            settingsRepo.lastWifiEndpointFlow.collect { (host, port) ->
                if (manualHostInputFlow.value.isEmpty() && host.isNotEmpty()) {
                    manualHostInputFlow.value = host
                }
                if (port.isNotEmpty()) {
                    manualPortInputFlow.value = port
                }
            }
        }
    }

    fun selectTransport(mode: TransportMode) {
        if (laserActiveFlow.value) {
            turnOffLaser()
        }
        activeTransportFlow.value = mode
        viewModelScope.launch {
            settingsRepo.setPreferredTransport(mode)
        }
        if (mode == TransportMode.BLUETOOTH_HID) {
            bluetoothController.refreshState()
        }
    }

    fun selectDeckPanelMode(mode: DeckPanelMode) {
        if (mode != DeckPanelMode.LASER && laserActiveFlow.value && !laserLockedFlow.value) {
            turnOffLaser()
        }
        deckPanelModeFlow.value = mode
    }

    fun togglePocketMode(enable: Boolean) {
        val app = getApplication<Application>()
        if (enable) {
            PocketRemoteService.start(app)
            showFeedback("Pocket Mode ON · Volume keys work with screen off")
        } else {
            PocketRemoteService.stop(app)
            showFeedback("Pocket Mode OFF")
        }
    }

    fun onBluetoothPermissionsResult() {
        bluetoothController.refreshState()
    }

    fun refreshBluetooth() {
        bluetoothController.refreshState()
    }

    fun connectBluetoothDevice(address: String) {
        bluetoothController.connectToDevice(address)
    }

    fun disconnectBluetooth() {
        bluetoothController.disconnectCurrent()
    }

    fun updateManualHost(host: String) {
        manualHostInputFlow.value = host
    }

    fun updateManualPort(port: String) {
        manualPortInputFlow.value = port.filter { it.isDigit() }.take(5)
    }

    fun scanWifiLan() {
        val port = manualPortInputFlow.value.toIntOrNull() ?: WindowsReceiverScript.DEFAULT_PORT
        wifiController.startLanDiscovery(port)
    }

    fun connectWifiManual() {
        val host = manualHostInputFlow.value.trim()
        val port = manualPortInputFlow.value.toIntOrNull() ?: WindowsReceiverScript.DEFAULT_PORT
        if (host.isEmpty()) {
            showFeedback("Enter Windows PC IP address")
            return
        }
        val profile = WifiHostProfile(name = host, host = host, port = port)
        connectWifiHost(profile)
    }

    fun connectWifiHost(profile: WifiHostProfile) {
        manualHostInputFlow.value = profile.host
        manualPortInputFlow.value = profile.port.toString()
        wifiController.connect(profile.host, profile.port, profile.name)
        viewModelScope.launch {
            settingsRepo.saveWifiHost(profile)
        }
    }

    fun removeSavedWifiHost(host: String) {
        viewModelScope.launch {
            settingsRepo.removeSavedWifiHost(host)
        }
    }

    fun disconnectWifi() {
        turnOffLaser()
        wifiController.disconnect()
    }

    fun onSwipeNavigateSlide(swipedLeftForNext: Boolean) {
        swipeFeedbackFlow.value = if (swipedLeftForNext) -1 else 1
        swipeFeedbackClearJob?.cancel()
        swipeFeedbackClearJob = viewModelScope.launch {
            delay(650L)
            swipeFeedbackFlow.value = 0
        }
        sendCommand(if (swipedLeftForNext) RemoteCommand.NEXT_SLIDE else RemoteCommand.PREV_SLIDE)
    }

    fun sendCommand(command: RemoteCommand): Boolean {
        val state = uiState.value
        val sent = sessionManager.dispatchCommand(command)

        if (!sent) {
            showFeedback("Connect to your Windows laptop first")
            return false
        }

        when (command) {
            RemoteCommand.NEXT_SLIDE -> showFeedback("Next Slide (${state.settings.slideKeyMap.nextLabel})")
            RemoteCommand.PREV_SLIDE -> showFeedback("Previous Slide (${state.settings.slideKeyMap.prevLabel})")
            RemoteCommand.START_PRESENTATION -> {
                if (!timerRunningFlow.value) toggleTimer()
                showFeedback("Started Slideshow (F5)")
            }
            RemoteCommand.START_CURRENT_SLIDE -> {
                if (!timerRunningFlow.value) toggleTimer()
                showFeedback("From Current Slide (Shift+F5)")
            }
            RemoteCommand.EXIT_PRESENTATION -> showFeedback("Exit Slideshow (Esc)")
            RemoteCommand.BLACKOUT -> showFeedback("Screen Blackout (B)")
            RemoteCommand.WHITEOUT -> showFeedback("Screen Whiteout (W)")
            RemoteCommand.LASER_TOGGLE_HID -> showFeedback("Toggled PowerPoint Laser (Ctrl+L)")
            RemoteCommand.MEDIA_PLAY_PAUSE -> {
                val nowPlaying = localMediaStatusFlow.value == MediaPlaybackStatus.PLAYING
                showFeedback(if (nowPlaying) "Media Playing" else "Media Paused")
            }
            RemoteCommand.MEDIA_NEXT -> showFeedback("Next Track")
            RemoteCommand.MEDIA_PREV -> showFeedback("Previous Track")
            RemoteCommand.VOLUME_UP -> showFeedback("Volume +")
            RemoteCommand.VOLUME_DOWN -> showFeedback("Volume -")
            RemoteCommand.VOLUME_MUTE -> {
                showFeedback(if (localMutedFlow.value) "Audio Muted" else "Audio Unmuted")
            }
            RemoteCommand.MOUSE_LEFT_CLICK -> showFeedback("Left Click")
            RemoteCommand.MOUSE_RIGHT_CLICK -> showFeedback("Right Click")
        }
        return true
    }

    fun sendMouseMove(dx: Float, dy: Float) {
        val state = uiState.value
        val sens = state.settings.touchpadSensitivity
        val scaledX = (dx * sens).toInt()
        val scaledY = (dy * sens).toInt()
        if (scaledX == 0 && scaledY == 0) return

        when (state.activeTransport) {
            TransportMode.BLUETOOTH_HID -> bluetoothController.sendMouseMove(scaledX, scaledY)
            TransportMode.WIFI_UDP -> wifiController.sendMouseMove(scaledX, scaledY)
        }
    }

    fun onLaserTouch(normX: Float, normY: Float, deltaX: Float, deltaY: Float) {
        val clampedX = normX.coerceIn(0f, 1f)
        val clampedY = normY.coerceIn(0f, 1f)
        laserPosFlow.value = clampedX to clampedY
        laserActiveFlow.value = true

        val state = uiState.value
        when (state.activeTransport) {
            TransportMode.WIFI_UDP -> {
                val now = System.currentTimeMillis()
                if (now - lastLaserDispatchMs >= 14L) {
                    lastLaserDispatchMs = now
                    wifiController.sendLaserUpdate(
                        active = true,
                        normX = clampedX,
                        normY = clampedY,
                        colorHex = state.settings.laserColor.hex,
                        sizePx = state.settings.laserSizeDp.toInt()
                    )
                }
            }
            TransportMode.BLUETOOTH_HID -> {
                val sens = state.settings.touchpadSensitivity * 1.15f
                val dx = (deltaX * sens).toInt()
                val dy = (deltaY * sens).toInt()
                if (dx != 0 || dy != 0) {
                    bluetoothController.sendMouseMove(dx, dy)
                }
            }
        }
    }

    fun onLaserTouchEnded() {
        if (!laserLockedFlow.value) {
            turnOffLaser()
        }
    }

    fun toggleLaserLock() {
        val nextLocked = !laserLockedFlow.value
        laserLockedFlow.value = nextLocked
        if (nextLocked) {
            laserActiveFlow.value = true
            val state = uiState.value
            if (state.activeTransport == TransportMode.WIFI_UDP) {
                wifiController.sendLaserUpdate(
                    active = true,
                    normX = state.laserNormX,
                    normY = state.laserNormY,
                    colorHex = state.settings.laserColor.hex,
                    sizePx = state.settings.laserSizeDp.toInt()
                )
            }
            showFeedback("Laser Locked On")
        } else {
            turnOffLaser()
            showFeedback("Laser Off")
        }
    }

    private fun turnOffLaser() {
        laserActiveFlow.value = false
        laserLockedFlow.value = false
        if (activeTransportFlow.value == TransportMode.WIFI_UDP) {
            val state = uiState.value
            wifiController.sendLaserUpdate(
                active = false,
                normX = state.laserNormX,
                normY = state.laserNormY,
                colorHex = state.settings.laserColor.hex,
                sizePx = state.settings.laserSizeDp.toInt()
            )
        }
    }

    fun setLaserColor(color: LaserColor) {
        viewModelScope.launch { settingsRepo.setLaserColor(color) }
        if (laserActiveFlow.value && activeTransportFlow.value == TransportMode.WIFI_UDP) {
            val state = uiState.value
            wifiController.sendLaserUpdate(
                active = true,
                normX = state.laserNormX,
                normY = state.laserNormY,
                colorHex = color.hex,
                sizePx = state.settings.laserSizeDp.toInt()
            )
        }
    }

    fun setLaserSize(sizeDp: Float) {
        val clamped = sizeDp.coerceIn(12f, 44f)
        viewModelScope.launch { settingsRepo.setLaserSize(clamped) }
        if (laserActiveFlow.value && activeTransportFlow.value == TransportMode.WIFI_UDP) {
            val state = uiState.value
            wifiController.sendLaserUpdate(
                active = true,
                normX = state.laserNormX,
                normY = state.laserNormY,
                colorHex = state.settings.laserColor.hex,
                sizePx = clamped.toInt()
            )
        }
    }

    fun onHardwareVolumeKey(isVolumeUp: Boolean): Boolean {
        if (!uiState.value.settings.volumeKeysControlSlides) return false
        sendCommand(if (isVolumeUp) RemoteCommand.NEXT_SLIDE else RemoteCommand.PREV_SLIDE)
        return true
    }

    fun toggleTimer() {
        val running = !timerRunningFlow.value
        timerRunningFlow.value = running
        timerJob?.cancel()
        if (running) {
            timerJob = viewModelScope.launch {
                while (true) {
                    delay(1000L)
                    elapsedSecondsFlow.value += 1L
                }
            }
        }
    }

    fun resetTimerAndCounter() {
        timerJob?.cancel()
        timerRunningFlow.value = false
        elapsedSecondsFlow.value = 0L
        slideCounterFlow.value = 1
        showFeedback("Timer & slide counter reset")
    }

    fun adjustSlideCounter(delta: Int) {
        slideCounterFlow.value = (slideCounterFlow.value + delta).coerceAtLeast(1)
    }

    fun setSlideKeyMap(keyMap: SlideKeyMap) {
        viewModelScope.launch { settingsRepo.setSlideKeyMap(keyMap) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setHapticsEnabled(enabled) }
    }

    fun setVolumeKeysControlSlides(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setVolumeKeysControlSlides(enabled) }
    }

    fun setKeepScreenAwake(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setKeepScreenAwake(enabled) }
    }

    fun setLockscreenControlsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setLockscreenControlsEnabled(enabled) }
    }

    fun setTouchpadSensitivity(value: Float) {
        viewModelScope.launch { settingsRepo.setTouchpadSensitivity(value) }
    }

    private fun showFeedback(message: String) {
        feedbackFlow.value = message
        feedbackClearJob?.cancel()
        feedbackClearJob = viewModelScope.launch {
            delay(1600L)
            feedbackFlow.value = null
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }
}
