package com.example.transport

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.example.model.ConnectionState
import com.example.model.MediaPlaybackStatus
import com.example.model.RemoteCommand
import com.example.model.SlideKeyMap
import com.example.model.WifiHostProfile
import com.example.model.WifiMediaTelemetry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException
import java.util.Locale

class WifiUdpController(context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val nsdManager: NsdManager? = context.getSystemService(NsdManager::class.java)

    private var socket: DatagramSocket? = null
    private var beaconSocket: DatagramSocket? = null
    private var receiveJob: Job? = null
    private var beaconReceiveJob: Job? = null
    private var heartbeatJob: Job? = null
    private var discoveryJob: Job? = null
    private var nsdDiscoveryListener: NsdManager.DiscoveryListener? = null

    private var activeAddress: InetAddress? = null
    private var activePort: Int = WindowsReceiverScript.DEFAULT_PORT
    private var activeName: String = ""
    @Volatile
    private var lastPongReceivedAtMs: Long = 0L

    private val _connectionState = MutableStateFlow<ConnectionState>(
        ConnectionState.Ready("Enter your Windows PC IP or scan LAN / Hotspot")
    )
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _discoveredHosts = MutableStateFlow<List<WifiHostProfile>>(emptyList())
    val discoveredHosts: StateFlow<List<WifiHostProfile>> = _discoveredHosts.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _mediaTelemetry = MutableStateFlow<WifiMediaTelemetry?>(null)
    val mediaTelemetry: StateFlow<WifiMediaTelemetry?> = _mediaTelemetry.asStateFlow()

    init {
        ensureSocketAndReceiver()
        ensureBeaconListener()
    }

    private fun ensureSocketAndReceiver() {
        if (socket != null && socket?.isClosed == false) return
        runCatching {
            val s = DatagramSocket().apply {
                broadcast = true
                soTimeout = 1200
            }
            socket = s
            startReceiveLoop(s)
        }.onFailure { err ->
            _connectionState.value = ConnectionState.Error(
                err.localizedMessage ?: "Failed to open UDP socket"
            )
        }
    }

    private fun ensureBeaconListener() {
        if (beaconSocket != null && beaconSocket?.isClosed == false) return
        runCatching {
            val bs = DatagramSocket(null).apply {
                reuseAddress = true
                broadcast = true
                soTimeout = 1500
                bind(InetSocketAddress(WindowsReceiverScript.BEACON_PORT))
            }
            beaconSocket = bs
            beaconReceiveJob?.cancel()
            beaconReceiveJob = scope.launch {
                val buffer = ByteArray(512)
                while (isActive && !bs.isClosed) {
                    try {
                        val packet = DatagramPacket(buffer, buffer.size)
                        bs.receive(packet)
                        val msg = String(packet.data, 0, packet.length, Charsets.UTF_8).trim()
                        val senderIp = packet.address.hostAddress ?: continue
                        if (msg.startsWith("SLIDECAST_HOST:")) {
                            handleIncomingPacket(msg, senderIp)
                        }
                    } catch (_: SocketTimeoutException) {
                        // Keep loop cancellable
                    } catch (_: Exception) {
                        if (!isActive) break
                    }
                }
            }
        }
    }

    private fun startReceiveLoop(udpSocket: DatagramSocket) {
        receiveJob?.cancel()
        receiveJob = scope.launch {
            val buffer = ByteArray(1024)
            while (isActive && !udpSocket.isClosed) {
                try {
                    val packet = DatagramPacket(buffer, buffer.size)
                    udpSocket.receive(packet)
                    val message = String(packet.data, 0, packet.length, Charsets.UTF_8).trim()
                    val senderIp = packet.address.hostAddress ?: continue
                    handleIncomingPacket(message, senderIp)
                } catch (_: SocketTimeoutException) {
                    // Normal timeout to keep loop cancellable
                } catch (_: Exception) {
                    if (!isActive) break
                }
            }
        }
    }

    private fun handleIncomingPacket(message: String, senderIp: String) {
        when {
            message.startsWith("PONG:") -> {
                val sentNanos = message.removePrefix("PONG:").toLongOrNull() ?: return
                val rttMs = ((System.nanoTime() - sentNanos) / 1_000_000L).toInt().coerceAtLeast(1)
                lastPongReceivedAtMs = System.currentTimeMillis()
                val target = activeAddress?.hostAddress
                if (target == senderIp || activeName.isNotBlank()) {
                    _connectionState.value = ConnectionState.Connected(
                        targetName = activeName.ifBlank { senderIp },
                        address = "$senderIp:$activePort",
                        rttMs = rttMs
                    )
                }
            }
            message.startsWith("STATUS:") -> {
                val parts = message.split(":")
                val status = when (parts.getOrNull(1)) {
                    "PLAYING" -> MediaPlaybackStatus.PLAYING
                    else -> MediaPlaybackStatus.PAUSED
                }
                val vol = parts.getOrNull(2)?.toIntOrNull()?.coerceIn(0, 100)
                val muted = parts.getOrNull(3) == "1"
                _mediaTelemetry.value = WifiMediaTelemetry(
                    status = status,
                    volumePercent = vol,
                    isMuted = muted
                )
            }
            message.startsWith("SLIDECAST_HOST:") -> {
                val parts = message.split(":")
                val pcName = parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: senderIp
                val port = parts.getOrNull(2)?.toIntOrNull() ?: WindowsReceiverScript.DEFAULT_PORT
                addDiscoveredHost(
                    WifiHostProfile(
                        name = pcName,
                        host = senderIp,
                        port = port,
                        isDiscovered = true
                    )
                )
            }
        }
    }

    private fun addDiscoveredHost(profile: WifiHostProfile) {
        val current = _discoveredHosts.value.toMutableList()
        val existingIdx = current.indexOfFirst { it.host == profile.host && it.port == profile.port }
        if (existingIdx >= 0) {
            current[existingIdx] = profile
        } else {
            current.add(profile)
        }
        _discoveredHosts.value = current.sortedBy { it.name.lowercase() }
    }

    private data class InterfaceTarget(
        val localAddress: Inet4Address,
        val broadcastAddress: InetAddress?,
        val prefixLength: Short
    )

    fun startLanDiscovery(port: Int = WindowsReceiverScript.DEFAULT_PORT) {
        ensureSocketAndReceiver()
        ensureBeaconListener()
        _isScanning.value = true

        discoveryJob?.cancel()
        discoveryJob = scope.launch {
            startNsdDiscovery()
            val payload = "DISCOVER".toByteArray(Charsets.UTF_8)
            val interfaceTargets = collectInterfaceTargets()
            val interfaceSockets = mutableListOf<DatagramSocket>()
            val listenerJobs = mutableListOf<Job>()

            // Bind per-interface sockets so Hotspot (ap0/wlan1/swlan0) traffic isn't routed over cellular
            interfaceTargets.forEach { target ->
                runCatching {
                    val ifaceSock = DatagramSocket(0, target.localAddress).apply {
                        broadcast = true
                        soTimeout = 900
                    }
                    interfaceSockets.add(ifaceSock)
                    val job = launch {
                        val buf = ByteArray(512)
                        while (isActive && !ifaceSock.isClosed) {
                            try {
                                val pkt = DatagramPacket(buf, buf.size)
                                ifaceSock.receive(pkt)
                                val msg = String(pkt.data, 0, pkt.length, Charsets.UTF_8).trim()
                                val ip = pkt.address.hostAddress ?: continue
                                handleIncomingPacket(msg, ip)
                            } catch (_: SocketTimeoutException) {
                            } catch (_: Exception) {
                                break
                            }
                        }
                    }
                    listenerJobs.add(job)
                }
            }

            // Send broadcast + unicast /24 sweep on each local Wi-Fi / Hotspot interface
            repeat(2) { round ->
                runCatching {
                    val globalBcast = InetAddress.getByName("255.255.255.255")
                    socket?.send(DatagramPacket(payload, payload.size, globalBcast, port))
                }
                interfaceTargets.forEachIndexed { idx, target ->
                    val sock = interfaceSockets.getOrNull(idx) ?: socket
                    target.broadcastAddress?.let { bcast ->
                        runCatching { sock?.send(DatagramPacket(payload, payload.size, bcast, port)) }
                    }
                    // On /24 local subnets (e.g. Android Hotspot 192.168.x.0/24), sweep unicast IPs
                    // to reach Windows clients even when Hotspot AP isolates broadcast packets
                    if (round == 0 && target.prefixLength.toInt() == 24) {
                        val baseBytes = target.localAddress.address
                        val selfHost = baseBytes[3].toInt() and 0xFF
                        for (hostOctet in 1..254) {
                            if (hostOctet == selfHost) continue
                            val ipBytes = byteArrayOf(baseBytes[0], baseBytes[1], baseBytes[2], hostOctet.toByte())
                            runCatching {
                                val dest = InetAddress.getByAddress(ipBytes)
                                sock?.send(DatagramPacket(payload, payload.size, dest, port))
                            }
                        }
                    }
                }
                delay(900)
            }

            listenerJobs.forEach { it.cancel() }
            interfaceSockets.forEach { runCatching { it.close() } }
            stopNsdDiscovery()
            _isScanning.value = false
        }
    }

    private fun collectInterfaceTargets(): List<InterfaceTarget> {
        val targets = mutableListOf<InterfaceTarget>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val ni = interfaces.nextElement()
                if (ni.isLoopback || !ni.isUp) continue
                for (ifAddr in ni.interfaceAddresses) {
                    val addr = ifAddr.address
                    if (addr is Inet4Address && addr.isSiteLocalAddress) {
                        targets.add(
                            InterfaceTarget(
                                localAddress = addr,
                                broadcastAddress = ifAddr.broadcast,
                                prefixLength = ifAddr.networkPrefixLength
                            )
                        )
                    }
                }
            }
        }
        return targets
    }

    private fun startNsdDiscovery() {
        val mgr = nsdManager ?: return
        stopNsdDiscovery()
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {}
            override fun onServiceFound(service: NsdServiceInfo) {
                runCatching {
                    mgr.resolveService(service, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
                        override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                            val hostAddr = serviceInfo.host?.hostAddress ?: return
                            addDiscoveredHost(
                                WifiHostProfile(
                                    name = serviceInfo.serviceName.ifBlank { hostAddr },
                                    host = hostAddr,
                                    port = serviceInfo.port.takeIf { it > 0 } ?: WindowsReceiverScript.DEFAULT_PORT,
                                    isDiscovered = true
                                )
                            )
                        }
                    })
                }
            }
            override fun onServiceLost(service: NsdServiceInfo) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
        }
        nsdDiscoveryListener = listener
        runCatching {
            mgr.discoverServices("_slidecast._udp.", NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    private fun stopNsdDiscovery() {
        val listener = nsdDiscoveryListener ?: return
        nsdDiscoveryListener = null
        runCatching { nsdManager?.stopServiceDiscovery(listener) }
    }

    fun connect(host: String, port: Int, displayName: String? = null) {
        val trimmedHost = host.trim()
        if (trimmedHost.isEmpty()) {
            _connectionState.value = ConnectionState.Error("Enter a valid Windows PC IP address")
            return
        }
        ensureSocketAndReceiver()
        heartbeatJob?.cancel()
        val targetName = displayName?.takeIf { it.isNotBlank() } ?: trimmedHost
        _connectionState.value = ConnectionState.Connecting(targetName)

        heartbeatJob = scope.launch {
            val resolved = runCatching { InetAddress.getByName(trimmedHost) }.getOrNull()
            if (resolved == null) {
                _connectionState.value = ConnectionState.Error("Cannot resolve host \"$trimmedHost\"")
                return@launch
            }
            activeAddress = resolved
            activePort = port
            activeName = targetName
            lastPongReceivedAtMs = 0L

            sendPingOnce(resolved, port)
            delay(1600)
            if (lastPongReceivedAtMs == 0L) {
                _connectionState.value = ConnectionState.Error(
                    "No reply from $trimmedHost:$port. Ensure SlideCastReceiver.ps1 is running and Windows Firewall allows UDP $port."
                )
            }

            while (isActive) {
                delay(2000)
                sendPingOnce(resolved, port)
                if (lastPongReceivedAtMs > 0L && System.currentTimeMillis() - lastPongReceivedAtMs > 6500L) {
                    _connectionState.value = ConnectionState.Error(
                        "Connection timed out ($trimmedHost:$port)"
                    )
                }
            }
        }
    }

    fun disconnect() {
        heartbeatJob?.cancel()
        activeAddress = null
        activeName = ""
        lastPongReceivedAtMs = 0L
        _mediaTelemetry.value = null
        _connectionState.value = ConnectionState.Ready("Disconnected — enter PC IP or scan LAN / Hotspot")
    }

    private fun sendPingOnce(addr: InetAddress, port: Int) {
        val payload = "PING:${System.nanoTime()}".toByteArray(Charsets.UTF_8)
        runCatching {
            socket?.send(DatagramPacket(payload, payload.size, addr, port))
        }
    }

    fun sendCommand(command: RemoteCommand, keyMap: SlideKeyMap): Boolean {
        val addr = activeAddress ?: return false
        val port = activePort
        val token = when (command) {
            RemoteCommand.NEXT_SLIDE -> when (keyMap) {
                SlideKeyMap.ARROWS -> "CMD:NEXT_ARROW"
                SlideKeyMap.PAGE_UP_DOWN -> "CMD:NEXT_PGDN"
                SlideKeyMap.SPACE_BACKSPACE -> "CMD:NEXT_SPACE"
            }
            RemoteCommand.PREV_SLIDE -> when (keyMap) {
                SlideKeyMap.ARROWS -> "CMD:PREV_ARROW"
                SlideKeyMap.PAGE_UP_DOWN -> "CMD:PREV_PGUP"
                SlideKeyMap.SPACE_BACKSPACE -> "CMD:PREV_BKSP"
            }
            RemoteCommand.START_PRESENTATION -> "CMD:START_F5"
            RemoteCommand.START_CURRENT_SLIDE -> "CMD:START_SHIFT_F5"
            RemoteCommand.EXIT_PRESENTATION -> "CMD:ESC"
            RemoteCommand.BLACKOUT -> "CMD:BLACKOUT"
            RemoteCommand.WHITEOUT -> "CMD:WHITEOUT"
            RemoteCommand.LASER_TOGGLE_HID -> "CMD:LASER_HID"
            RemoteCommand.MEDIA_PLAY_PAUSE -> "CMD:MEDIA_PLAY"
            RemoteCommand.MEDIA_NEXT -> "CMD:MEDIA_NEXT"
            RemoteCommand.MEDIA_PREV -> "CMD:MEDIA_PREV"
            RemoteCommand.VOLUME_UP -> "CMD:VOL_UP"
            RemoteCommand.VOLUME_DOWN -> "CMD:VOL_DOWN"
            RemoteCommand.VOLUME_MUTE -> "CMD:VOL_MUTE"
            RemoteCommand.MOUSE_LEFT_CLICK -> "CMD:MOUSE_LCLICK"
            RemoteCommand.MOUSE_RIGHT_CLICK -> "CMD:MOUSE_RCLICK"
        }
        scope.launch {
            val bytes = token.toByteArray(Charsets.UTF_8)
            runCatching {
                socket?.send(DatagramPacket(bytes, bytes.size, addr, port))
            }
        }
        return true
    }

    fun sendMouseMove(dx: Int, dy: Int) {
        val addr = activeAddress ?: return
        val port = activePort
        if (dx == 0 && dy == 0) return
        scope.launch {
            val bytes = "MOUSE:$dx:$dy".toByteArray(Charsets.UTF_8)
            runCatching {
                socket?.send(DatagramPacket(bytes, bytes.size, addr, port))
            }
        }
    }

    fun sendLaserUpdate(
        active: Boolean,
        normX: Float,
        normY: Float,
        colorHex: String,
        sizePx: Int
    ): Boolean {
        val addr = activeAddress ?: return false
        val port = activePort
        val payload = if (active) {
            String.format(
                Locale.US,
                "LASER:ON:%.4f:%.4f:%s:%d",
                normX.coerceIn(0f, 1f),
                normY.coerceIn(0f, 1f),
                colorHex,
                sizePx.coerceIn(10, 64)
            )
        } else {
            "LASER:OFF"
        }
        scope.launch {
            val bytes = payload.toByteArray(Charsets.UTF_8)
            runCatching {
                socket?.send(DatagramPacket(bytes, bytes.size, addr, port))
            }
        }
        return true
    }

    fun release() {
        heartbeatJob?.cancel()
        discoveryJob?.cancel()
        stopNsdDiscovery()
        receiveJob?.cancel()
        beaconReceiveJob?.cancel()
        runCatching { socket?.close() }
        runCatching { beaconSocket?.close() }
        scope.cancel()
    }
}
