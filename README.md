# SlideCast — Presentation & Media Remote for Windows

SlideCast is an Android remote-control app built with Kotlin and Jetpack Compose that turns your phone into a low-latency wireless presenter, virtual laser pointer, wireless trackpad, and media controller for Windows 10/11 laptops.

It supports two transport modes—**Bluetooth HID** (driverless, zero software required on Windows) and **Wi-Fi UDP** (sub-5ms LAN/Hotspot control paired with a single-file PowerShell receiver script)—and includes **Screen-Off Pocket Mode** so you can advance slides with hardware volume buttons even when your phone is locked in your pocket.

---

## Key Features

- **Dual Low-Latency Transports**
  - **Bluetooth HID (`API 28+`)**: Registers the phone as a native composite Bluetooth keyboard, consumer media controller, and relative mouse (`BluetoothHidDevice`). Works out of the box with Windows 10/11 without installing anything on the PC.
  - **Wi-Fi UDP (`API 24+`)**: Connects over home/office Wi-Fi or your phone's Mobile Hotspot via UDP port `58192`, with live round-trip latency (RTT) pings, saved PC profiles, 1-tap LAN/Hotspot discovery, and a background **Windows System Tray** PowerShell receiver (`SlideCastReceiver.ps1`) with direct UTF-8 `.ps1` file export.
- **Slide Deck Control & Swipe Gestures**
  - Tactile controls for **Next / Previous Slide**, **Start (`F5`)**, **Start from Current (`Shift+F5`)**, **Exit (`Esc`)**, **Blackout (`B`)**, and **Whiteout (`W`)**.
  - **Swipe Gestures**: Swipe left on the deck pad for **Next Slide** and swipe right for **Previous Slide**, complete with drag follow-through, haptic feedback, and directional visual overlays.
  - Built-in **Slide Counter** and **Presentation Stopwatch** in the top console bar.
- **Virtual Laser Pointer**
  - **16:9 Slide-Mapped Touchpad**: Touch and drag to move a real-time virtual laser dot across your presentation screen, with **Hold** or **Lock** modes.
  - **Customizable Appearance**: Choose from 4 laser colors (**Crimson**, **Emerald**, **Cyan**, **Amber**) and adjust dot size (`12dp`–`44dp`).
  - On **Wi-Fi UDP**, `SlideCastReceiver.ps1` renders a click-through, always-on-top transparent overlay across the Windows primary display. On **Bluetooth HID**, toggles PowerPoint's native laser (`Ctrl+L`) and steers via relative HID mouse deltas.
- **Wireless Trackpad**
  - Relative cursor control with dedicated **Left Click** and **Right Click** buttons plus configurable sensitivity (`0.6x`–`2.6x`).
- **Integrated Media & Volume Controls**
  - **Play / Pause**, **Previous / Next Track**, **Mute**, **Vol-**, and **Vol+** controls.
  - Live **Media Playback Status** indicator (animated 3-bar equalizer + `PLAYING`/`PAUSED` badge) and volume/mute badge synced with Windows over Wi-Fi UDP.
- **Screen-Off Pocket Mode & Lockscreen Presentation Mode**
  - Runs a dedicated `mediaPlayback` foreground service (`PocketRemoteService`) with a `MediaSession`, relative `VolumeProvider`, and silent zero-amplitude audio keep-alive loop so Android routes **Volume Up (`Next`) / Volume Down (`Prev`)** presses directly to your laptop even when the screen is turned off.
  - Distinct haptic pulses confirm next/previous slide transitions blindly, alongside lockscreen media notification controls (`Prev` / `Next` / `Stop`) and an optional **Show Over Lockscreen** mode.
- **Customizable Key Bindings**
  - Switch slide navigation keys between **Arrow Keys (`←` / `→`)**, **Page Up / Page Down**, or **Space / Backspace** (persisted via Jetpack DataStore).

---

## Requirements

- **Android Phone**:
  - Android 7.0 (`API 24`) or higher for Wi-Fi UDP.
  - Android 9.0 (`API 28`) or higher for Bluetooth HID.
- **Windows PC**:
  - Windows 10 or Windows 11.
  - PowerShell (built into Windows) if using **Wi-Fi UDP**.

---

## Setup & Connection Guide

### Option 1: Bluetooth HID (No PC Software Required)

1. Open **SlideCast** on your phone and tap the connection status chip at the top to open **Windows Connection**.
2. Select the **Bluetooth HID** tab and grant **Nearby Devices** permissions when prompted.
3. Ensure the badge shows **HID Active**, then tap **Discoverable**.
4. On Windows 10/11, open **Settings → Bluetooth & devices → Add device → Bluetooth** and select your phone.
5. Once paired, tap your PC in **Paired Devices** (or connect from Windows) to link.

> **Troubleshooting Bluetooth Connection:** Windows caches supported Bluetooth HID services *at pairing time*. If your phone was previously paired with the PC before opening SlideCast, Windows may reject the HID connection. Remove the phone on Windows Bluetooth Settings (and unpair on the phone via **BT Settings**), then re-pair from Windows while SlideCast is open and showing **HID Active**.

---

### Option 2: Wi-Fi UDP & Mobile Hotspot (`SlideCastReceiver.ps1`)

1. In SlideCast, open **Windows Connection → Wi-Fi UDP** and tap **Script**.
2. Tap **Save .ps1** to export a clean UTF-8 `SlideCastReceiver.ps1` file directly (or tap **Copy** and paste into Windows **Notepad**—never save from WordPad, Word, or an HTML viewer).
3. Transfer `SlideCastReceiver.ps1` to your Windows laptop and run it in PowerShell:
   ```powershell
   powershell -ExecutionPolicy Bypass -File .\SlideCastReceiver.ps1
   ```
   The script prints your PC's local IP address(es), prevents duplicate listeners with a single-instance guard, and automatically moves to a hidden background process with an orange **SlideCast** icon in the **Windows System Tray**, so you can safely close the PowerShell window without disconnecting. Double-click or click **Show Connection Info** for your PC IP/port, or right-click → **Exit SlideCast Receiver** to stop it anytime *(pass `-Foreground` to keep the console attached)*.
4. Connect both devices to the same Wi-Fi network—or connect your laptop directly to your **phone's Mobile Hotspot**.
5. Tap **Scan LAN** in SlideCast, or enter the laptop's IP address and port (`58192`) manually and tap **Connect & Save PC**.

#### How Mobile Hotspot Auto-Discovery Works
Mobile hotspots and Windows Public network profiles often block standard UDP broadcasts. SlideCast solves this using three parallel discovery mechanisms:
- **Interface-Bound UDP Sweeps**: Binds sockets to active local IPv4 interfaces (e.g., `ap0`/`wlan1`) so traffic is not routed over cellular data, sweeping the `/24` subnet.
- **NSD (`_slidecast._udp.`)**: Standard local network service discovery.
- **Gateway Beacon (UDP `58193`)**: `SlideCastReceiver.ps1` periodically sends a `SLIDECAST_HOST` beacon to its IPv4 Default Gateway (your phone in hotspot mode), allowing the phone to detect the PC passively.

> **Firewall Note:** If scanning or direct IP connection times out, allow inbound UDP port `58192` in Windows Defender Firewall (or switch the network profile to Private).

---

## Using Screen-Off Pocket Mode

1. Connect to your Windows PC via Bluetooth HID or Wi-Fi UDP.
2. Tap the **Pocket** chip in the SlideCast top bar (grant Notification permission if prompted on Android 13+).
3. Turn off or lock your phone screen and place it in your pocket:
   - **Volume Up** → Next Slide (longer vibration pulse)
   - **Volume Down** → Previous Slide (short vibration pulse)
   - **Lockscreen Notification** → `Prev`, `Next`, and `Stop` actions
4. Enable or disable **Show Over Lockscreen** anytime in **Settings**.

---

## Permissions Used

SlideCast follows least-privilege principles and does **not** request location or storage permissions:

| Permission | Purpose |
| --- | --- |
| `BLUETOOTH_CONNECT`, `BLUETOOTH_ADVERTISE` (API 31+) / `BLUETOOTH`, `BLUETOOTH_ADMIN` (≤ API 30) | Register as a Bluetooth HID device and connect to paired PCs |
| `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_MULTICAST_STATE` | Wi-Fi UDP command streaming, mDNS/NSD, and Hotspot/LAN discovery |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `POST_NOTIFICATIONS` | Keep Screen-Off Pocket Mode and lockscreen media controls active |
| `VIBRATE` | Tactile confirmation for swipes, keys, and pocket volume triggers |

---

## Tech Stack & Project Structure

- **Language & UI**: Kotlin, Jetpack Compose, Material Design 3 (`compileSdk 36`, `targetSdk 36`, `minSdk 24`)
- **State & Persistence**: `ViewModel`, `StateFlow`, `RemoteSessionManager`, Jetpack `DataStore` Preferences
- **Testing**: JUnit 4, Kotlin Coroutines Test, Robolectric + Compose UI Test

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # Edge-to-edge host, lockscreen flags, hardware volume intercept
├── SlideCastApplication.kt          # Application-scoped RemoteSessionManager container
├── RemoteSessionManager.kt          # Shared connection, command dispatch, timer & telemetry coordinator
├── model/
│   └── RemoteModels.kt              # Commands, UI state, laser/keymap/connection models
├── data/
│   └── SettingsRepository.kt        # DataStore persistence for preferences & saved Wi-Fi PCs
├── service/
│   └── PocketRemoteService.kt       # Foreground MediaSession + VolumeProvider for screen-off control
├── transport/
│   ├── BluetoothHidController.kt    # BluetoothHidDevice composite descriptor (Keyboard/Consumer/Mouse)
│   ├── WifiUdpController.kt         # UDP client, RTT heartbeat, NSD, subnet sweep & port 58193 beacon
│   └── WindowsReceiverScript.kt     # Embedded SlideCastReceiver.ps1 PowerShell receiver
└── ui/
    ├── RemoteViewModel.kt           # Bridges RemoteSessionManager to Compose UI & PocketRemoteService
    ├── components/
    │   └── TactileKey.kt            # Haptic tactile buttons
    ├── screens/
    │   ├── RemoteConsoleScreen.kt   # Deck swipe pad, virtual laser pad, trackpad & media bar
    │   ├── ConnectionSheet.kt       # Bluetooth HID & Wi-Fi UDP connection setup sheet
    │   ├── SettingsSheet.kt         # Keymaps, volume-key toggle, lockscreen, haptics & sensitivity
    │   └── ReceiverScriptDialog.kt  # Direct UTF-8 .ps1 export, copy & share for SlideCastReceiver.ps1
    └── theme/                       # Material 3 dark console color palette, typography & theme
```

---

## Building & Running Tests

Run local JVM and Robolectric UI tests:

```bash
gradle :app:testDebugUnitTest
```

Build the debug APK (output at `app/build/outputs/apk/debug/app-debug.apk`):

```bash
gradle :app:assembleDebug
```
