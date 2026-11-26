package com.example.transport

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.example.model.ConnectionState
import com.example.model.PairedDeviceUi
import com.example.model.RemoteCommand
import com.example.model.SlideKeyMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class BluetoothHidController(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(BluetoothManager::class.java)
    private val bluetoothAdapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val hidExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    private var hidDevice: BluetoothHidDevice? = null
    private var connectedHost: BluetoothDevice? = null
    private var connectingAddress: String? = null
    private var pendingConnectAddress: String? = null
    private var connectTimeoutJob: Job? = null
    private var receiverRegistered = false

    private val _connectionState = MutableStateFlow<ConnectionState>(
        if (isHidSupported) {
            ConnectionState.Disconnected("Not connected")
        } else {
            ConnectionState.Error("Bluetooth HID requires Android 9 (API 28) or higher. Use Wi-Fi UDP.")
        }
    )
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _isBluetoothEnabled = MutableStateFlow(bluetoothAdapter?.isEnabled == true)
    val isBluetoothEnabled: StateFlow<Boolean> = _isBluetoothEnabled.asStateFlow()

    private val _hasPermissions = MutableStateFlow(computeHasBluetoothPermissions())
    val hasPermissions: StateFlow<Boolean> = _hasPermissions.asStateFlow()

    private val _isHidRegistered = MutableStateFlow(false)
    val isHidRegistered: StateFlow<Boolean> = _isHidRegistered.asStateFlow()

    private val _pairedDevices = MutableStateFlow<List<PairedDeviceUi>>(emptyList())
    val pairedDevices: StateFlow<List<PairedDeviceUi>> = _pairedDevices.asStateFlow()

    val isHidSupported: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

    private val bluetoothStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    val enabled = state == BluetoothAdapter.STATE_ON
                    _isBluetoothEnabled.value = enabled
                    if (enabled) {
                        initializeProfile()
                        refreshPairedDevices()
                    } else {
                        connectTimeoutJob?.cancel()
                        connectingAddress = null
                        pendingConnectAddress = null
                        _isHidRegistered.value = false
                        connectedHost = null
                        _pairedDevices.value = emptyList()
                        _connectionState.value = ConnectionState.Disconnected("Bluetooth is turned off")
                    }
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    refreshPairedDevices()
                }
            }
        }
    }

    init {
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        ContextCompat.registerReceiver(
            context,
            bluetoothStateReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
        receiverRegistered = true
    }

    private fun computeHasBluetoothPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun checkBluetoothPermissions(): Boolean {
        val granted = computeHasBluetoothPermissions()
        _hasPermissions.value = granted
        return granted
    }

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_ADVERTISE
            )
        } else {
            emptyArray()
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshState() {
        val hasPerm = checkBluetoothPermissions()
        val enabled = bluetoothAdapter?.isEnabled == true
        _isBluetoothEnabled.value = enabled
        if (hasPerm && enabled) {
            if (hidDevice == null || !_isHidRegistered.value) {
                initializeProfile()
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val activeDevice = hidDevice?.connectedDevices?.firstOrNull()
                if (activeDevice != null && connectedHost == null) {
                    connectedHost = activeDevice
                    val name = activeDevice.name?.takeIf { it.isNotBlank() } ?: activeDevice.address
                    _connectionState.value = ConnectionState.Connected(
                        targetName = name,
                        address = activeDevice.address,
                        rttMs = null
                    )
                }
            }
            refreshPairedDevices()
        } else if (!hasPerm) {
            _connectionState.value = ConnectionState.Disconnected("Bluetooth permission required")
        } else if (!enabled) {
            _connectionState.value = ConnectionState.Disconnected("Bluetooth is turned off")
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshPairedDevices() {
        if (!checkBluetoothPermissions()) {
            _pairedDevices.value = emptyList()
            return
        }
        val adapter = bluetoothAdapter ?: return
        if (!adapter.isEnabled) {
            _pairedDevices.value = emptyList()
            return
        }
        val currentHostAddress = connectedHost?.address
        val devices = adapter.bondedDevices.orEmpty()
            .map { device ->
                PairedDeviceUi(
                    name = device.name?.takeIf { it.isNotBlank() } ?: "Bluetooth Device",
                    address = device.address,
                    isConnected = device.address == currentHostAddress
                )
            }
            .sortedWith(compareByDescending<PairedDeviceUi> { it.isConnected }.thenBy { it.name.lowercase() })
        _pairedDevices.value = devices
    }

    fun initializeProfile() {
        if (!isHidSupported) return
        if (!checkBluetoothPermissions()) return
        val adapter = bluetoothAdapter ?: run {
            _connectionState.value = ConnectionState.Error("No Bluetooth hardware found on this device")
            return
        }
        if (!adapter.isEnabled) {
            _connectionState.value = ConnectionState.Disconnected("Turn on Bluetooth to connect")
            return
        }
        if (hidDevice != null && _isHidRegistered.value) return

        _connectionState.value = ConnectionState.Registering
        val existingProxy = hidDevice
        if (existingProxy != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            registerHidApp(existingProxy)
        } else {
            adapter.getProfileProxy(context, profileListener, BluetoothProfile.HID_DEVICE)
        }
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        @SuppressLint("MissingPermission")
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile != BluetoothProfile.HID_DEVICE || !isHidSupported) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val hid = proxy as? BluetoothHidDevice ?: return
                hidDevice = hid
                registerHidApp(hid)
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                connectTimeoutJob?.cancel()
                connectingAddress = null
                pendingConnectAddress = null
                hidDevice = null
                connectedHost = null
                _isHidRegistered.value = false
                _connectionState.value = ConnectionState.Disconnected("HID service disconnected")
                refreshPairedDevices()
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    @SuppressLint("MissingPermission")
    private fun registerHidApp(hid: BluetoothHidDevice) {
        if (!checkBluetoothPermissions()) return
        val sdp = BluetoothHidDeviceAppSdpSettings(
            "SlideCast Remote",
            "Wireless Presentation & Media Remote",
            "SlideCast",
            BluetoothHidDevice.SUBCLASS1_COMBO,
            HID_REPORT_DESCRIPTOR
        )

        val registeredAccepted = runCatching {
            hid.registerApp(sdp, null, null, hidExecutor, object : BluetoothHidDevice.Callback() {
                override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
                    _isHidRegistered.value = registered
                    if (registered) {
                        val existingHost = pluggedDevice?.takeIf {
                            hid.getConnectionState(it) == BluetoothProfile.STATE_CONNECTED
                        } ?: hid.connectedDevices.firstOrNull()

                        if (existingHost != null) {
                            connectedHost = existingHost
                            connectingAddress = null
                            connectTimeoutJob?.cancel()
                            val name = existingHost.name?.takeIf { it.isNotBlank() } ?: existingHost.address
                            _connectionState.value = ConnectionState.Connected(
                                targetName = name,
                                address = existingHost.address,
                                rttMs = null
                            )
                        } else if (pendingConnectAddress != null) {
                            val addr = pendingConnectAddress!!
                            pendingConnectAddress = null
                            connectToDevice(addr)
                        } else if (connectedHost == null) {
                            _connectionState.value = ConnectionState.Ready(
                                "HID active — pair from Windows or tap your PC below"
                            )
                        }
                        refreshPairedDevices()
                    } else {
                        connectedHost = null
                        connectingAddress = null
                        connectTimeoutJob?.cancel()
                        _connectionState.value = ConnectionState.Disconnected("HID profile unregistered")
                        refreshPairedDevices()
                    }
                }

                override fun onConnectionStateChanged(device: BluetoothDevice, state: Int) {
                    val deviceName = device.name?.takeIf { it.isNotBlank() } ?: device.address
                    when (state) {
                        BluetoothProfile.STATE_CONNECTED -> {
                            connectTimeoutJob?.cancel()
                            connectingAddress = null
                            connectedHost = device
                            _connectionState.value = ConnectionState.Connected(
                                targetName = deviceName,
                                address = device.address,
                                rttMs = null
                            )
                        }
                        BluetoothProfile.STATE_CONNECTING -> {
                            connectingAddress = device.address
                            _connectionState.value = ConnectionState.Connecting(deviceName)
                        }
                        BluetoothProfile.STATE_DISCONNECTED -> {
                            val failedAttempt = connectingAddress == device.address
                            if (failedAttempt) {
                                connectTimeoutJob?.cancel()
                                connectingAddress = null
                            }
                            val wasConnected = connectedHost?.address == device.address
                            if (wasConnected) {
                                connectedHost = null
                            }
                            _connectionState.value = when {
                                failedAttempt -> ConnectionState.Error(
                                    "Windows rejected the HID connection to $deviceName. On Windows, remove this phone from Bluetooth Settings, tap Make Discoverable here, and re-pair from Windows."
                                )
                                _isHidRegistered.value -> ConnectionState.Ready(
                                    "Disconnected from $deviceName — tap Connect or re-pair"
                                )
                                else -> ConnectionState.Disconnected("Disconnected from $deviceName")
                            }
                        }
                    }
                    refreshPairedDevices()
                }
            })
        }.getOrDefault(false)

        if (!registeredAccepted) {
            _isHidRegistered.value = false
            _connectionState.value = ConnectionState.Error(
                "Could not register Bluetooth HID profile. Close other remote apps or toggle Bluetooth off and back on."
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun connectToDevice(address: String) {
        if (!isHidSupported || !checkBluetoothPermissions()) return
        val adapter = bluetoothAdapter ?: return
        val hid = hidDevice
        if (hid == null || !_isHidRegistered.value) {
            pendingConnectAddress = address
            initializeProfile()
            return
        }
        val target = adapter.bondedDevices.orEmpty().firstOrNull { it.address == address }
        if (target == null) {
            _connectionState.value = ConnectionState.Error("Device is no longer paired")
            refreshPairedDevices()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val deviceName = target.name?.takeIf { it.isNotBlank() } ?: target.address
            if (hid.getConnectionState(target) == BluetoothProfile.STATE_CONNECTED) {
                connectedHost = target
                connectingAddress = null
                connectTimeoutJob?.cancel()
                _connectionState.value = ConnectionState.Connected(
                    targetName = deviceName,
                    address = target.address,
                    rttMs = null
                )
                refreshPairedDevices()
                return
            }

            connectingAddress = target.address
            _connectionState.value = ConnectionState.Connecting(deviceName)
            connectTimeoutJob?.cancel()
            connectTimeoutJob = scope.launch {
                delay(8500L)
                if (connectingAddress == target.address && connectedHost?.address != target.address) {
                    connectingAddress = null
                    _connectionState.value = ConnectionState.Error(
                        "Connection to $deviceName timed out. If paired before opening SlideCast, remove this phone from Windows Bluetooth Settings, tap Make Discoverable, and re-pair from Windows."
                    )
                }
            }

            hidExecutor.execute {
                val initiated = runCatching { hid.connect(target) }.getOrDefault(false)
                if (!initiated) {
                    connectTimeoutJob?.cancel()
                    connectingAddress = null
                    _connectionState.value = ConnectionState.Error(
                        "Bluetooth HID refused connection to $deviceName. Remove this phone from Windows Bluetooth Settings and re-pair while SlideCast is open."
                    )
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnectCurrent() {
        if (!isHidSupported || !checkBluetoothPermissions()) return
        val host = connectedHost ?: return
        val hid = hidDevice ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            connectTimeoutJob?.cancel()
            connectingAddress = null
            hidExecutor.execute {
                hid.disconnect(host)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun sendCommand(command: RemoteCommand, keyMap: SlideKeyMap): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        if (!checkBluetoothPermissions()) return false
        val hid = hidDevice ?: return false
        val host = connectedHost ?: return false

        hidExecutor.execute {
            when (command) {
                RemoteCommand.NEXT_SLIDE -> when (keyMap) {
                    SlideKeyMap.ARROWS -> tapKey(hid, host, 0x00, KEY_RIGHT_ARROW)
                    SlideKeyMap.PAGE_UP_DOWN -> tapKey(hid, host, 0x00, KEY_PAGE_DOWN)
                    SlideKeyMap.SPACE_BACKSPACE -> tapKey(hid, host, 0x00, KEY_SPACE)
                }
                RemoteCommand.PREV_SLIDE -> when (keyMap) {
                    SlideKeyMap.ARROWS -> tapKey(hid, host, 0x00, KEY_LEFT_ARROW)
                    SlideKeyMap.PAGE_UP_DOWN -> tapKey(hid, host, 0x00, KEY_PAGE_UP)
                    SlideKeyMap.SPACE_BACKSPACE -> tapKey(hid, host, 0x00, KEY_BACKSPACE)
                }
                RemoteCommand.START_PRESENTATION -> tapKey(hid, host, 0x00, KEY_F5)
                RemoteCommand.START_CURRENT_SLIDE -> tapKey(hid, host, MOD_LEFT_SHIFT, KEY_F5)
                RemoteCommand.EXIT_PRESENTATION -> tapKey(hid, host, 0x00, KEY_ESCAPE)
                RemoteCommand.BLACKOUT -> tapKey(hid, host, 0x00, KEY_B)
                RemoteCommand.WHITEOUT -> tapKey(hid, host, 0x00, KEY_W)
                RemoteCommand.LASER_TOGGLE_HID -> tapKey(hid, host, MOD_LEFT_CTRL, KEY_L)
                RemoteCommand.MEDIA_NEXT -> tapConsumer(hid, host, CONSUMER_NEXT_TRACK)
                RemoteCommand.MEDIA_PREV -> tapConsumer(hid, host, CONSUMER_PREV_TRACK)
                RemoteCommand.MEDIA_PLAY_PAUSE -> tapConsumer(hid, host, CONSUMER_PLAY_PAUSE)
                RemoteCommand.VOLUME_MUTE -> tapConsumer(hid, host, CONSUMER_MUTE)
                RemoteCommand.VOLUME_UP -> tapConsumer(hid, host, CONSUMER_VOL_UP)
                RemoteCommand.VOLUME_DOWN -> tapConsumer(hid, host, CONSUMER_VOL_DOWN)
                RemoteCommand.MOUSE_LEFT_CLICK -> tapMouseButton(hid, host, 0x01)
                RemoteCommand.MOUSE_RIGHT_CLICK -> tapMouseButton(hid, host, 0x02)
            }
        }
        return true
    }

    @SuppressLint("MissingPermission")
    fun sendMouseMove(dx: Int, dy: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        if (!checkBluetoothPermissions()) return
        val hid = hidDevice ?: return
        val host = connectedHost ?: return

        val clampedX = dx.coerceIn(-127, 127).toByte()
        val clampedY = dy.coerceIn(-127, 127).toByte()
        if (clampedX.toInt() == 0 && clampedY.toInt() == 0) return

        hidExecutor.execute {
            hid.sendReport(host, REPORT_ID_MOUSE, byteArrayOf(0x00, clampedX, clampedY))
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    @SuppressLint("MissingPermission")
    private fun tapKey(hid: BluetoothHidDevice, host: BluetoothDevice, modifier: Int, keyCode: Int) {
        val press = byteArrayOf(
            modifier.toByte(),
            0x00,
            keyCode.toByte(),
            0x00,
            0x00,
            0x00,
            0x00,
            0x00
        )
        val release = ByteArray(8)
        hid.sendReport(host, REPORT_ID_KEYBOARD, press)
        Thread.sleep(10)
        hid.sendReport(host, REPORT_ID_KEYBOARD, release)
    }

    @RequiresApi(Build.VERSION_CODES.P)
    @SuppressLint("MissingPermission")
    private fun tapConsumer(hid: BluetoothHidDevice, host: BluetoothDevice, bitMask: Int) {
        hid.sendReport(host, REPORT_ID_CONSUMER, byteArrayOf(bitMask.toByte()))
        Thread.sleep(10)
        hid.sendReport(host, REPORT_ID_CONSUMER, byteArrayOf(0x00))
    }

    @RequiresApi(Build.VERSION_CODES.P)
    @SuppressLint("MissingPermission")
    private fun tapMouseButton(hid: BluetoothHidDevice, host: BluetoothDevice, buttonMask: Int) {
        hid.sendReport(host, REPORT_ID_MOUSE, byteArrayOf(buttonMask.toByte(), 0x00, 0x00))
        Thread.sleep(12)
        hid.sendReport(host, REPORT_ID_MOUSE, byteArrayOf(0x00, 0x00, 0x00))
    }

    @SuppressLint("MissingPermission")
    fun release() {
        connectTimeoutJob?.cancel()
        scope.cancel()
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(bluetoothStateReceiver) }
            receiverRegistered = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val hid = hidDevice
            if (hid != null && checkBluetoothPermissions()) {
                runCatching { hid.unregisterApp() }
                runCatching { bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, hid) }
            }
        }
        hidExecutor.shutdownNow()
    }

    companion object {
        private const val REPORT_ID_KEYBOARD = 1
        private const val REPORT_ID_CONSUMER = 2
        private const val REPORT_ID_MOUSE = 3

        private const val MOD_LEFT_CTRL = 0x01
        private const val MOD_LEFT_SHIFT = 0x02

        private const val KEY_B = 0x05
        private const val KEY_L = 0x0F
        private const val KEY_W = 0x1A
        private const val KEY_ESCAPE = 0x29
        private const val KEY_BACKSPACE = 0x2A
        private const val KEY_SPACE = 0x2C
        private const val KEY_F5 = 0x3E
        private const val KEY_PAGE_UP = 0x4B
        private const val KEY_PAGE_DOWN = 0x4E
        private const val KEY_RIGHT_ARROW = 0x4F
        private const val KEY_LEFT_ARROW = 0x50

        private const val CONSUMER_NEXT_TRACK = 0x01
        private const val CONSUMER_PREV_TRACK = 0x02
        private const val CONSUMER_PLAY_PAUSE = 0x04
        private const val CONSUMER_MUTE = 0x08
        private const val CONSUMER_VOL_UP = 0x10
        private const val CONSUMER_VOL_DOWN = 0x20

        private val HID_REPORT_DESCRIPTOR = byteArrayOf(
            // Report ID 1: Keyboard
            0x05.toByte(), 0x01.toByte(),
            0x09.toByte(), 0x06.toByte(),
            0xA1.toByte(), 0x01.toByte(),
            0x85.toByte(), 0x01.toByte(),
            0x05.toByte(), 0x07.toByte(),
            0x19.toByte(), 0xE0.toByte(),
            0x29.toByte(), 0xE7.toByte(),
            0x15.toByte(), 0x00.toByte(),
            0x25.toByte(), 0x01.toByte(),
            0x75.toByte(), 0x01.toByte(),
            0x95.toByte(), 0x08.toByte(),
            0x81.toByte(), 0x02.toByte(),
            0x95.toByte(), 0x01.toByte(),
            0x75.toByte(), 0x08.toByte(),
            0x81.toByte(), 0x01.toByte(),
            0x95.toByte(), 0x06.toByte(),
            0x75.toByte(), 0x08.toByte(),
            0x15.toByte(), 0x00.toByte(),
            0x25.toByte(), 0x65.toByte(),
            0x05.toByte(), 0x07.toByte(),
            0x19.toByte(), 0x00.toByte(),
            0x29.toByte(), 0x65.toByte(),
            0x81.toByte(), 0x00.toByte(),
            0xC0.toByte(),

            // Report ID 2: Consumer Control
            0x05.toByte(), 0x0C.toByte(),
            0x09.toByte(), 0x01.toByte(),
            0xA1.toByte(), 0x01.toByte(),
            0x85.toByte(), 0x02.toByte(),
            0x15.toByte(), 0x00.toByte(),
            0x25.toByte(), 0x01.toByte(),
            0x75.toByte(), 0x01.toByte(),
            0x95.toByte(), 0x08.toByte(),
            0x09.toByte(), 0xB5.toByte(),
            0x09.toByte(), 0xB6.toByte(),
            0x09.toByte(), 0xCD.toByte(),
            0x09.toByte(), 0xE2.toByte(),
            0x09.toByte(), 0xE9.toByte(),
            0x09.toByte(), 0xEA.toByte(),
            0x09.toByte(), 0xB7.toByte(),
            0x0A.toByte(), 0x23.toByte(), 0x02.toByte(),
            0x81.toByte(), 0x02.toByte(),
            0xC0.toByte(),

            // Report ID 3: Mouse
            0x05.toByte(), 0x01.toByte(),
            0x09.toByte(), 0x02.toByte(),
            0xA1.toByte(), 0x01.toByte(),
            0x85.toByte(), 0x03.toByte(),
            0x09.toByte(), 0x01.toByte(),
            0xA1.toByte(), 0x00.toByte(),
            0x05.toByte(), 0x09.toByte(),
            0x19.toByte(), 0x01.toByte(),
            0x29.toByte(), 0x03.toByte(),
            0x15.toByte(), 0x00.toByte(),
            0x25.toByte(), 0x01.toByte(),
            0x95.toByte(), 0x03.toByte(),
            0x75.toByte(), 0x01.toByte(),
            0x81.toByte(), 0x02.toByte(),
            0x95.toByte(), 0x01.toByte(),
            0x75.toByte(), 0x05.toByte(),
            0x81.toByte(), 0x01.toByte(),
            0x05.toByte(), 0x01.toByte(),
            0x09.toByte(), 0x30.toByte(),
            0x09.toByte(), 0x31.toByte(),
            0x15.toByte(), 0x81.toByte(),
            0x25.toByte(), 0x7F.toByte(),
            0x75.toByte(), 0x08.toByte(),
            0x95.toByte(), 0x02.toByte(),
            0x81.toByte(), 0x06.toByte(),
            0xC0.toByte(),
            0xC0.toByte()
        )
    }
}
