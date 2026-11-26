package com.example

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.ConnectionState
import com.example.ui.RemoteViewModel
import com.example.ui.screens.ConnectionSheet
import com.example.ui.screens.ReceiverScriptDialog
import com.example.ui.screens.RemoteConsoleScreen
import com.example.ui.screens.SettingsSheet
import com.example.ui.theme.SlideCastTheme

class MainActivity : ComponentActivity() {

    private val viewModel: RemoteViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            var showConnections by rememberSaveable { mutableStateOf(false) }
            var showSettings by rememberSaveable { mutableStateOf(false) }
            var showScriptDialog by rememberSaveable { mutableStateOf(false) }

            LaunchedEffect(uiState.settings.keepScreenAwake) {
                if (uiState.settings.keepScreenAwake) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            val shouldShowOnLockscreen = uiState.settings.lockscreenControlsEnabled &&
                (uiState.isPocketModeActive || uiState.connectionState is ConnectionState.Connected)

            LaunchedEffect(shouldShowOnLockscreen) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    setShowWhenLocked(shouldShowOnLockscreen)
                } else {
                    @Suppress("DEPRECATION")
                    if (shouldShowOnLockscreen) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
                    }
                }
            }

            SlideCastTheme(darkTheme = true) {
                RemoteConsoleScreen(
                    state = uiState,
                    onOpenConnections = {
                        viewModel.refreshBluetooth()
                        showConnections = true
                    },
                    onOpenSettings = { showSettings = true },
                    onSelectDeckMode = { mode -> viewModel.selectDeckPanelMode(mode) },
                    onSendCommand = { cmd -> viewModel.sendCommand(cmd) },
                    onSwipeNavigateSlide = { swipedLeft -> viewModel.onSwipeNavigateSlide(swipedLeft) },
                    onMouseMove = { dx, dy -> viewModel.sendMouseMove(dx, dy) },
                    onLaserTouch = { nx, ny, dx, dy -> viewModel.onLaserTouch(nx, ny, dx, dy) },
                    onLaserTouchEnded = { viewModel.onLaserTouchEnded() },
                    onToggleLaserLock = { viewModel.toggleLaserLock() },
                    onSelectLaserColor = { color -> viewModel.setLaserColor(color) },
                    onLaserSizeChange = { size -> viewModel.setLaserSize(size) },
                    onToggleTimer = { viewModel.toggleTimer() },
                    onResetTimerAndCounter = { viewModel.resetTimerAndCounter() },
                    onAdjustSlideCounter = { delta -> viewModel.adjustSlideCounter(delta) },
                    onToggleVolumeKeys = {
                        viewModel.setVolumeKeysControlSlides(!uiState.settings.volumeKeysControlSlides)
                    },
                    onTogglePocketMode = { enable -> viewModel.togglePocketMode(enable) }
                )

                if (showConnections) {
                    ConnectionSheet(
                        state = uiState,
                        requiredBluetoothPermissions = viewModel.bluetoothController.requiredPermissions(),
                        onDismiss = { showConnections = false },
                        onSelectTransport = { viewModel.selectTransport(it) },
                        onBluetoothPermissionResult = { viewModel.onBluetoothPermissionsResult() },
                        onRefreshBluetooth = { viewModel.refreshBluetooth() },
                        onConnectBluetooth = { address -> viewModel.connectBluetoothDevice(address) },
                        onDisconnectBluetooth = { viewModel.disconnectBluetooth() },
                        onManualHostChange = { viewModel.updateManualHost(it) },
                        onManualPortChange = { viewModel.updateManualPort(it) },
                        onScanWifiLan = { viewModel.scanWifiLan() },
                        onConnectWifiManual = { viewModel.connectWifiManual() },
                        onConnectWifiProfile = { profile -> viewModel.connectWifiHost(profile) },
                        onRemoveSavedWifiHost = { host -> viewModel.removeSavedWifiHost(host) },
                        onDisconnectWifi = { viewModel.disconnectWifi() },
                        onOpenScriptDialog = { showScriptDialog = true }
                    )
                }

                if (showSettings) {
                    SettingsSheet(
                        settings = uiState.settings,
                        onDismiss = { showSettings = false },
                        onSelectKeyMap = { viewModel.setSlideKeyMap(it) },
                        onToggleHaptics = { viewModel.setHapticsEnabled(it) },
                        onToggleVolumeKeys = { viewModel.setVolumeKeysControlSlides(it) },
                        onToggleKeepAwake = { viewModel.setKeepScreenAwake(it) },
                        onToggleLockscreenControls = { viewModel.setLockscreenControlsEnabled(it) },
                        onSensitivityChange = { viewModel.setTouchpadSensitivity(it) }
                    )
                }

                if (showScriptDialog) {
                    ReceiverScriptDialog(
                        onDismiss = { showScriptDialog = false }
                    )
                }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> {
                if (viewModel.onHardwareVolumeKey(isVolumeUp = true)) true
                else super.onKeyDown(keyCode, event)
            }
            KeyEvent.KEYCODE_VOLUME_DOWN -> {
                if (viewModel.onHardwareVolumeKey(isVolumeUp = false)) true
                else super.onKeyDown(keyCode, event)
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN -> {
                if (viewModel.uiState.value.settings.volumeKeysControlSlides) true
                else super.onKeyUp(keyCode, event)
            }
            else -> super.onKeyUp(keyCode, event)
        }
    }
}
