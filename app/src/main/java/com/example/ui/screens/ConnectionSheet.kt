package com.example.ui.screens

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ConnectionState
import com.example.model.PairedDeviceUi
import com.example.model.RemoteUiState
import com.example.model.TransportMode
import com.example.model.WifiHostProfile

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConnectionSheet(
    state: RemoteUiState,
    requiredBluetoothPermissions: Array<String>,
    onDismiss: () -> Unit,
    onSelectTransport: (TransportMode) -> Unit,
    onBluetoothPermissionResult: () -> Unit,
    onRefreshBluetooth: () -> Unit,
    onConnectBluetooth: (String) -> Unit,
    onDisconnectBluetooth: () -> Unit,
    onManualHostChange: (String) -> Unit,
    onManualPortChange: (String) -> Unit,
    onScanWifiLan: () -> Unit,
    onConnectWifiManual: () -> Unit,
    onConnectWifiProfile: (WifiHostProfile) -> Unit,
    onRemoveSavedWifiHost: (String) -> Unit,
    onDisconnectWifi: () -> Unit,
    onOpenScriptDialog: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onBluetoothPermissionResult()
    }

    val discoverableLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        onRefreshBluetooth()
    }

    val enableBtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        onRefreshBluetooth()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Windows Connection",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Choose low-latency Bluetooth HID or Wi-Fi UDP",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("close_connections_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close connection setup")
                }
            }

            // Segmented Transport Switcher
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                TransportMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = state.activeTransport == mode,
                        onClick = { onSelectTransport(mode) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = TransportMode.entries.size
                        ),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("transport_tab_${mode.name}"),
                        icon = {
                            Icon(
                                imageVector = if (mode == TransportMode.BLUETOOTH_HID) {
                                    Icons.Rounded.Bluetooth
                                } else {
                                    Icons.Rounded.Wifi
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    ) {
                        Text(mode.label, maxLines = 1)
                    }
                }
            }

            // Live Connection Status Card
            ConnectionBanner(
                state = state,
                onDisconnect = {
                    if (state.activeTransport == TransportMode.BLUETOOTH_HID) {
                        onDisconnectBluetooth()
                    } else {
                        onDisconnectWifi()
                    }
                }
            )

            if (state.activeTransport == TransportMode.BLUETOOTH_HID) {
                BluetoothConnectionPanel(
                    state = state,
                    onRequestPermissions = {
                        if (requiredBluetoothPermissions.isNotEmpty()) {
                            permissionLauncher.launch(requiredBluetoothPermissions)
                        } else {
                            onBluetoothPermissionResult()
                        }
                    },
                    onEnableBluetooth = {
                        enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                    },
                    onMakeDiscoverable = {
                        val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                            putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120)
                        }
                        discoverableLauncher.launch(intent)
                    },
                    onRefresh = onRefreshBluetooth,
                    onConnectDevice = onConnectBluetooth,
                    onDisconnectDevice = onDisconnectBluetooth
                )
            } else {
                WifiConnectionPanel(
                    state = state,
                    onManualHostChange = onManualHostChange,
                    onManualPortChange = onManualPortChange,
                    onScanLan = onScanWifiLan,
                    onConnectManual = onConnectWifiManual,
                    onConnectProfile = onConnectWifiProfile,
                    onRemoveSaved = onRemoveSavedWifiHost,
                    onOpenScriptDialog = onOpenScriptDialog
                )
            }
        }
    }
}

@Composable
private fun ConnectionBanner(
    state: RemoteUiState,
    onDisconnect: () -> Unit
) {
    val conn = state.connectionState
    val borderColor = when (conn) {
        is ConnectionState.Connected -> MaterialTheme.colorScheme.secondary
        is ConnectionState.Error -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val bgColor = when (conn) {
        is ConnectionState.Connected -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
        is ConnectionState.Error -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                val title = when (conn) {
                    is ConnectionState.Connected -> "Connected to ${conn.targetName}"
                    is ConnectionState.Connecting -> "Connecting to ${conn.targetName}..."
                    is ConnectionState.Registering -> "Registering HID profile..."
                    is ConnectionState.Ready -> "Ready to Connect"
                    is ConnectionState.Disconnected -> "Disconnected"
                    is ConnectionState.Error -> "Connection Issue"
                }
                val detail = when (conn) {
                    is ConnectionState.Connected -> {
                        val rtt = conn.rttMs?.let { " · ${it}ms RTT" } ?: " · Native HID"
                        "${conn.address}$rtt"
                    }
                    is ConnectionState.Connecting -> "Establishing low-latency link"
                    is ConnectionState.Registering -> "Initializing Bluetooth HID descriptor"
                    is ConnectionState.Ready -> conn.statusNote
                    is ConnectionState.Disconnected -> conn.reason ?: "Not linked to a laptop"
                    is ConnectionState.Error -> conn.message
                }
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (conn is ConnectionState.Connected) {
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onDisconnect,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("disconnect_active_button")
                ) {
                    Text("Disconnect")
                }
            }
        }
    }
}

@Composable
private fun BluetoothConnectionPanel(
    state: RemoteUiState,
    onRequestPermissions: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onRefresh: () -> Unit,
    onConnectDevice: (String) -> Unit,
    onDisconnectDevice: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!state.isBluetoothHidSupported) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Bluetooth HID Device requires Android 9 (API 28) or newer. Please switch to the Wi-Fi UDP tab.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(14.dp)
                )
            }
            return
        }

        if (!state.hasBluetoothPermissions) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Bluetooth Permission Required", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Allow Nearby Devices access so SlideCast can register as a wireless Bluetooth keyboard/media remote for your Windows PC.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onRequestPermissions,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("grant_bluetooth_permission_button")
                    ) {
                        Text("Grant Bluetooth Access")
                    }
                }
            }
            return
        }

        if (!state.isBluetoothEnabled) {
            Button(
                onClick = onEnableBluetooth,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("enable_bluetooth_button")
            ) {
                Icon(Icons.Rounded.Bluetooth, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Turn On Bluetooth")
            }
            return
        }

        // Driverless Pairing Guide & Actions
        val context = LocalContext.current
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Zero-Install Windows Pairing", style = MaterialTheme.typography.titleMedium)
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (state.isHidRegistered) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.tertiaryContainer
                        }
                    ) {
                        Text(
                            text = if (state.isHidRegistered) "HID Active" else "Starting HID...",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.isHidRegistered) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = "1. Keep SlideCast open (so HID Active is shown) and tap Make Discoverable.\n2. On Windows 10/11, open Bluetooth & devices → Add device → Bluetooth and select this phone.\n3. If your PC was paired earlier and won't connect, remove the phone on Windows & in BT Settings, then re-pair while SlideCast is open.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = onMakeDiscoverable,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("make_discoverable_button")
                    ) {
                        Icon(Icons.Rounded.BluetoothSearching, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Discoverable", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("open_bt_settings_button")
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("BT Settings", maxLines = 1)
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("refresh_paired_bt_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh paired devices")
                    }
                }
            }
        }

        Text("PAIRED DEVICES", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        if (state.pairedDevices.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "No paired Bluetooth devices yet. Tap Make Discoverable and pair from your Windows laptop.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            state.pairedDevices.forEach { device ->
                PairedDeviceRow(
                    device = device,
                    onConnect = { onConnectDevice(device.address) },
                    onDisconnect = onDisconnectDevice
                )
            }
        }
    }
}

@Composable
private fun PairedDeviceRow(
    device: PairedDeviceUi,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (device.isConnected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Computer,
                    contentDescription = null,
                    tint = if (device.isConnected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = device.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = device.address,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (device.isConnected) {
                OutlinedButton(
                    onClick = onDisconnect,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Disconnect")
                }
            } else {
                Button(
                    onClick = onConnect,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Connect")
                }
            }
        }
    }
}

@Composable
private fun WifiConnectionPanel(
    state: RemoteUiState,
    onManualHostChange: (String) -> Unit,
    onManualPortChange: (String) -> Unit,
    onScanLan: () -> Unit,
    onConnectManual: () -> Unit,
    onConnectProfile: (WifiHostProfile) -> Unit,
    onRemoveSaved: (String) -> Unit,
    onOpenScriptDialog: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Windows Companion Receiver Script Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Windows Wi-Fi Receiver", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Run our 1-file PowerShell script on Windows 10/11 for <5ms UDP slide & media control.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                FilledTonalButton(
                    onClick = onOpenScriptDialog,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("open_receiver_script_button")
                ) {
                    Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Script")
                }
            }
        }

        // LAN Discovery
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "DISCOVER ON WI-FI",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FilledTonalButton(
                onClick = onScanLan,
                enabled = !state.isScanningWifi,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("scan_wifi_lan_button")
            ) {
                if (state.isScanningWifi) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Scanning...")
                } else {
                    Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Scan LAN")
                }
            }
        }

        if (state.discoveredWifiHosts.isNotEmpty()) {
            state.discoveredWifiHosts.forEach { host ->
                WifiHostRow(
                    profile = host,
                    onConnect = { onConnectProfile(host) },
                    onDelete = null
                )
            }
        }

        // Manual IP + Port Entry
        Text(
            text = "DIRECT IP CONNECTION",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = state.manualHostInput,
                onValueChange = onManualHostChange,
                label = { Text("Laptop IP Address") },
                placeholder = { Text("192.168.1.42") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { onConnectManual() }),
                modifier = Modifier
                    .weight(1.7f)
                    .testTag("wifi_ip_input")
            )
            OutlinedTextField(
                value = state.manualPortInput,
                onValueChange = onManualPortChange,
                label = { Text("Port") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { onConnectManual() }),
                modifier = Modifier
                    .weight(0.9f)
                    .testTag("wifi_port_input")
            )
        }
        Button(
            onClick = onConnectManual,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("connect_wifi_manual_button"),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Connect & Save PC")
        }

        if (state.savedWifiHosts.isNotEmpty()) {
            Text(
                text = "SAVED LAPTOPS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            state.savedWifiHosts.forEach { saved ->
                WifiHostRow(
                    profile = saved,
                    onConnect = { onConnectProfile(saved) },
                    onDelete = { onRemoveSaved(saved.host) }
                )
            }
        }
    }
}

@Composable
private fun WifiHostRow(
    profile: WifiHostProfile,
    onConnect: () -> Unit,
    onDelete: (() -> Unit)?
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(
                            if (profile.isDiscovered) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.primary
                        )
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${profile.host}:${profile.port}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove saved laptop",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Button(
                    onClick = onConnect,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text("Connect")
                }
            }
        }
    }
}
