package com.example

import android.content.Context
import com.example.data.SettingsRepository
import com.example.model.MediaPlaybackStatus
import com.example.model.RemoteCommand
import com.example.model.RemoteSettings
import com.example.model.TransportMode
import com.example.transport.BluetoothHidController
import com.example.transport.WifiUdpController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class RemoteSessionManager(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val settingsRepository = SettingsRepository(appContext)
    val bluetoothController = BluetoothHidController(appContext)
    val wifiController = WifiUdpController(appContext)

    val activeTransportFlow = MutableStateFlow(TransportMode.BLUETOOTH_HID)
    val slideCounterFlow = MutableStateFlow(1)
    val pocketModeActiveFlow = MutableStateFlow(false)
    val localMediaStatusFlow = MutableStateFlow(MediaPlaybackStatus.PAUSED)
    val localMutedFlow = MutableStateFlow(false)
    val latestSettingsFlow = MutableStateFlow(RemoteSettings())

    init {
        scope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                latestSettingsFlow.value = settings
            }
        }
    }

    fun dispatchCommand(command: RemoteCommand): Boolean {
        val transport = activeTransportFlow.value
        val keyMap = latestSettingsFlow.value.slideKeyMap

        val sent = when (transport) {
            TransportMode.BLUETOOTH_HID -> bluetoothController.sendCommand(command, keyMap)
            TransportMode.WIFI_UDP -> wifiController.sendCommand(command, keyMap)
        }
        if (!sent) return false

        when (command) {
            RemoteCommand.NEXT_SLIDE -> slideCounterFlow.value = slideCounterFlow.value + 1
            RemoteCommand.PREV_SLIDE -> slideCounterFlow.value = (slideCounterFlow.value - 1).coerceAtLeast(1)
            RemoteCommand.START_PRESENTATION -> slideCounterFlow.value = 1
            RemoteCommand.MEDIA_PLAY_PAUSE -> {
                localMediaStatusFlow.value = if (localMediaStatusFlow.value == MediaPlaybackStatus.PLAYING) {
                    MediaPlaybackStatus.PAUSED
                } else {
                    MediaPlaybackStatus.PLAYING
                }
            }
            RemoteCommand.MEDIA_NEXT, RemoteCommand.MEDIA_PREV -> {
                localMediaStatusFlow.value = MediaPlaybackStatus.PLAYING
            }
            RemoteCommand.VOLUME_UP -> localMutedFlow.value = false
            RemoteCommand.VOLUME_MUTE -> localMutedFlow.value = !localMutedFlow.value
            else -> Unit
        }
        return true
    }
}
