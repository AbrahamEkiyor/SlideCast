package com.example.transport

object WindowsReceiverScript {
    const val DEFAULT_PORT = 58192
    const val BEACON_PORT = 58193

    val powershellScript: String = """
        # SlideCast Windows Wi-Fi UDP Receiver (Slides, Media, Laser Overlay & Mouse)
        # Save as SlideCastReceiver.ps1 and run in PowerShell on Windows 10/11
        param([int]${'$'}Port = $DEFAULT_PORT, [int]${'$'}BeaconPort = $BEACON_PORT)

        Add-Type -AssemblyName System.Windows.Forms
        Add-Type -AssemblyName System.Drawing

        Add-Type -TypeDefinition @'
        using System;
        using System.Runtime.InteropServices;
        public class SlideInput {
            [DllImport("user32.dll")]
            public static extern void keybd_event(byte bVk, byte bScan, uint dwFlags, UIntPtr dwExtraInfo);
            [DllImport("user32.dll")]
            public static extern void mouse_event(uint dwFlags, int dx, int dy, uint dwData, UIntPtr dwExtraInfo);
            public const uint KEYUP = 0x0002;
            public const uint EXTENDED = 0x0001;
            public const uint MOUSE_MOVE = 0x0001;
            public const uint MOUSE_LEFTDOWN = 0x0002;
            public const uint MOUSE_LEFTUP = 0x0004;
            public const uint MOUSE_RIGHTDOWN = 0x0008;
            public const uint MOUSE_RIGHTUP = 0x0010;
            public static void Tap(byte vk, bool ext = false) {
                uint f = ext ? EXTENDED : 0u;
                keybd_event(vk, 0, f, UIntPtr.Zero);
                keybd_event(vk, 0, f | KEYUP, UIntPtr.Zero);
            }
            public static void Combo(byte modVk, byte keyVk) {
                keybd_event(modVk, 0, 0, UIntPtr.Zero);
                keybd_event(keyVk, 0, 0, UIntPtr.Zero);
                keybd_event(keyVk, 0, KEYUP, UIntPtr.Zero);
                keybd_event(modVk, 0, KEYUP, UIntPtr.Zero);
            }
        }
        '@

        # Shared laser state updated by UDP loop, drawn by STA overlay thread
        ${'$'}laserState = [hashtable]::Synchronized(@{
            Active = ${'$'}false
            NormX  = 0.5
            NormY  = 0.5
            Color  = "#FF2E2E"
            Size   = 24
        })

        ${'$'}overlayRunspace = [runspacefactory]::CreateRunspace()
        ${'$'}overlayRunspace.ApartmentState = "STA"
        ${'$'}overlayRunspace.ThreadOptions = "ReuseThread"
        ${'$'}overlayRunspace.Open()
        ${'$'}overlayRunspace.SessionStateProxy.SetVariable("laserState", ${'$'}laserState)
        ${'$'}psOverlay = [powershell]::Create()
        ${'$'}psOverlay.Runspace = ${'$'}overlayRunspace
        [void]${'$'}psOverlay.AddScript({
            Add-Type -AssemblyName System.Windows.Forms
            Add-Type -AssemblyName System.Drawing

            Add-Type -TypeDefinition @'
            using System;
            using System.Windows.Forms;
            public class LaserOverlayForm : Form {
                protected override CreateParams CreateParams {
                    get {
                        CreateParams cp = base.CreateParams;
                        cp.ExStyle |= 0x00000020; // WS_EX_TRANSPARENT (click-through)
                        cp.ExStyle |= 0x00000080; // WS_EX_TOOLWINDOW
                        cp.ExStyle |= 0x08000000; // WS_EX_NOACTIVATE
                        return cp;
                    }
                }
                protected override bool ShowWithoutActivation { get { return true; } }
            }
        '@ -ReferencedAssemblies System.Windows.Forms

            ${'$'}bounds = [System.Windows.Forms.Screen]::PrimaryScreen.Bounds
            ${'$'}form = New-Object LaserOverlayForm
            ${'$'}form.FormBorderStyle = [System.Windows.Forms.FormBorderStyle]::None
            ${'$'}form.StartPosition = [System.Windows.Forms.FormStartPosition]::Manual
            ${'$'}form.Bounds = ${'$'}bounds
            ${'$'}form.TopMost = ${'$'}true
            ${'$'}form.BackColor = [System.Drawing.Color]::Magenta
            ${'$'}form.TransparencyKey = [System.Drawing.Color]::Magenta
            ${'$'}form.ShowInTaskbar = ${'$'}false
            ${'$'}form.DoubleBuffered = ${'$'}true

            ${'$'}form.Add_Paint({
                param(${'$'}sender, ${'$'}e)
                if (-not ${'$'}laserState.Active) { return }
                ${'$'}g = ${'$'}e.Graphics
                ${'$'}g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
                ${'$'}cx = [int](${'$'}laserState.NormX * ${'$'}bounds.Width)
                ${'$'}cy = [int](${'$'}laserState.NormY * ${'$'}bounds.Height)
                ${'$'}d = [Math]::Max(8, [int]${'$'}laserState.Size)
                ${'$'}c = [System.Drawing.ColorTranslator]::FromHtml(${'$'}laserState.Color)
                ${'$'}haloColor = [System.Drawing.Color]::FromArgb(95, ${'$'}c)
                ${'$'}haloBrush = New-Object System.Drawing.SolidBrush(${'$'}haloColor)
                ${'$'}coreBrush = New-Object System.Drawing.SolidBrush(${'$'}c)
                ${'$'}centerBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::White)
                ${'$'}haloD = [int](${'$'}d * 1.9)
                ${'$'}g.FillEllipse(${'$'}haloBrush, ${'$'}cx - (${'$'}haloD / 2), ${'$'}cy - (${'$'}haloD / 2), ${'$'}haloD, ${'$'}haloD)
                ${'$'}g.FillEllipse(${'$'}coreBrush, ${'$'}cx - (${'$'}d / 2), ${'$'}cy - (${'$'}d / 2), ${'$'}d, ${'$'}d)
                ${'$'}innerD = [Math]::Max(4, [int](${'$'}d * 0.35))
                ${'$'}g.FillEllipse(${'$'}centerBrush, ${'$'}cx - (${'$'}innerD / 2), ${'$'}cy - (${'$'}innerD / 2), ${'$'}innerD, ${'$'}innerD)
                ${'$'}haloBrush.Dispose(); ${'$'}coreBrush.Dispose(); ${'$'}centerBrush.Dispose()
            })

            ${'$'}timer = New-Object System.Windows.Forms.Timer
            ${'$'}timer.Interval = 16
            ${'$'}timer.Add_Tick({
                if (${'$'}laserState.Active) {
                    if (-not ${'$'}form.Visible) { ${'$'}form.Show() }
                    ${'$'}form.Invalidate()
                } else {
                    if (${'$'}form.Visible) { ${'$'}form.Hide() }
                }
            })
            ${'$'}timer.Start()
            [System.Windows.Forms.Application]::Run()
        })
        [void]${'$'}psOverlay.BeginInvoke()

        ${'$'}mediaPlaying = ${'$'}false
        ${'$'}volLevel = 50
        ${'$'}isMuted = ${'$'}false

        ${'$'}udp = New-Object System.Net.Sockets.UdpClient(${'$'}Port)
        ${'$'}udp.EnableBroadcast = ${'$'}true
        ${'$'}udp.Client.ReceiveTimeout = 1500
        ${'$'}ep = New-Object System.Net.IPEndPoint([System.Net.IPAddress]::Any, 0)
        ${'$'}ips = (Get-NetIPAddress -AddressFamily IPv4 | Where-Object { ${'$'}_.IPAddress -notlike '127.*' -and ${'$'}_.IPAddress -notlike '169.254.*' }).IPAddress -join ', '
        Write-Host "SlideCast Receiver listening on UDP port ${'$'}Port" -ForegroundColor Green
        Write-Host "PC Name: ${'$'}env:COMPUTERNAME | IP(s): ${'$'}ips" -ForegroundColor Cyan

        function Send-MediaStatus(${'$'}targetEp) {
            ${'$'}st = if (${'$'}mediaPlaying) { "PLAYING" } else { "PAUSED" }
            ${'$'}m = if (${'$'}isMuted) { "1" } else { "0" }
            ${'$'}buf = [System.Text.Encoding]::UTF8.GetBytes("STATUS:${'$'}st:${'$'}volLevel:${'$'}m")
            [void]${'$'}udp.Send(${'$'}buf, ${'$'}buf.Length, ${'$'}targetEp)
        }

        function Send-HostBeacon() {
            ${'$'}msg = [System.Text.Encoding]::UTF8.GetBytes("SLIDECAST_HOST:${'$'}env:COMPUTERNAME:${'$'}Port")
            ${'$'}gws = (Get-NetIPConfiguration | ForEach-Object { ${'$'}_.IPv4DefaultGateway.NextHop } | Where-Object { ${'$'}_ })
            foreach (${'$'}gw in ${'$'}gws) {
                try { [void]${'$'}udp.Send(${'$'}msg, ${'$'}msg.Length, ${'$'}gw, ${'$'}BeaconPort) } catch {}
            }
            try { [void]${'$'}udp.Send(${'$'}msg, ${'$'}msg.Length, "255.255.255.255", ${'$'}BeaconPort) } catch {}
        }

        ${'$'}lastBeacon = [DateTime]::MinValue
        try {
        while (${'$'}true) {
            try {
                if (([DateTime]::UtcNow - ${'$'}lastBeacon).TotalSeconds -ge 2) {
                    ${'$'}lastBeacon = [DateTime]::UtcNow
                    Send-HostBeacon
                }
                ${'$'}bytes = ${'$'}udp.Receive([ref]${'$'}ep)
                ${'$'}msg = [System.Text.Encoding]::UTF8.GetString(${'$'}bytes).Trim()
                if (${'$'}msg -eq "DISCOVER") {
                    ${'$'}reply = [System.Text.Encoding]::UTF8.GetBytes("SLIDECAST_HOST:${'$'}env:COMPUTERNAME:${'$'}Port")
                    [void]${'$'}udp.Send(${'$'}reply, ${'$'}reply.Length, ${'$'}ep)
                }
                elseif (${'$'}msg.StartsWith("PING:")) {
                    ${'$'}reply = [System.Text.Encoding]::UTF8.GetBytes("PONG:" + ${'$'}msg.Substring(5))
                    [void]${'$'}udp.Send(${'$'}reply, ${'$'}reply.Length, ${'$'}ep)
                    Send-MediaStatus ${'$'}ep
                }
                elseif (${'$'}msg -eq "LASER:OFF") {
                    ${'$'}laserState.Active = ${'$'}false
                }
                elseif (${'$'}msg.StartsWith("LASER:ON:")) {
                    ${'$'}p = ${'$'}msg.Split(':')
                    ${'$'}laserState.NormX = [double]::Parse(${'$'}p[2], [System.Globalization.CultureInfo]::InvariantCulture)
                    ${'$'}laserState.NormY = [double]::Parse(${'$'}p[3], [System.Globalization.CultureInfo]::InvariantCulture)
                    ${'$'}laserState.Color = ${'$'}p[4]
                    ${'$'}laserState.Size  = [int]${'$'}p[5]
                    ${'$'}laserState.Active = ${'$'}true
                }
                elseif (${'$'}msg.StartsWith("MOUSE:")) {
                    ${'$'}p = ${'$'}msg.Split(':')
                    [SlideInput]::mouse_event([SlideInput]::MOUSE_MOVE, [int]${'$'}p[1], [int]${'$'}p[2], 0, [UIntPtr]::Zero)
                }
                else {
                    switch (${'$'}msg) {
                        "CMD:NEXT_ARROW"     { [SlideInput]::Tap(0x27, ${'$'}true) }
                        "CMD:PREV_ARROW"     { [SlideInput]::Tap(0x25, ${'$'}true) }
                        "CMD:NEXT_PGDN"      { [SlideInput]::Tap(0x22, ${'$'}true) }
                        "CMD:PREV_PGUP"      { [SlideInput]::Tap(0x21, ${'$'}true) }
                        "CMD:NEXT_SPACE"     { [SlideInput]::Tap(0x20, ${'$'}false) }
                        "CMD:PREV_BKSP"      { [SlideInput]::Tap(0x08, ${'$'}false) }
                        "CMD:START_F5"       { [SlideInput]::Tap(0x74, ${'$'}false) }
                        "CMD:START_SHIFT_F5" { [SlideInput]::Combo(0x10, 0x74) }
                        "CMD:ESC"            { [SlideInput]::Tap(0x1B, ${'$'}false) }
                        "CMD:BLACKOUT"       { [SlideInput]::Tap(0x42, ${'$'}false) }
                        "CMD:WHITEOUT"       { [SlideInput]::Tap(0x57, ${'$'}false) }
                        "CMD:LASER_HID"      { [SlideInput]::Combo(0x11, 0x4C) }
                        "CMD:MEDIA_PLAY"     {
                            [SlideInput]::Tap(0xB3, ${'$'}true)
                            ${'$'}mediaPlaying = -not ${'$'}mediaPlaying
                            Send-MediaStatus ${'$'}ep
                        }
                        "CMD:MEDIA_NEXT"     { [SlideInput]::Tap(0xB0, ${'$'}true); ${'$'}mediaPlaying = ${'$'}true; Send-MediaStatus ${'$'}ep }
                        "CMD:MEDIA_PREV"     { [SlideInput]::Tap(0xB1, ${'$'}true); ${'$'}mediaPlaying = ${'$'}true; Send-MediaStatus ${'$'}ep }
                        "CMD:VOL_UP"         { [SlideInput]::Tap(0xAF, ${'$'}true); ${'$'}volLevel = [Math]::Min(100, ${'$'}volLevel + 2); ${'$'}isMuted = ${'$'}false; Send-MediaStatus ${'$'}ep }
                        "CMD:VOL_DOWN"       { [SlideInput]::Tap(0xAE, ${'$'}true); ${'$'}volLevel = [Math]::Max(0, ${'$'}volLevel - 2); Send-MediaStatus ${'$'}ep }
                        "CMD:VOL_MUTE"       { [SlideInput]::Tap(0xAD, ${'$'}true); ${'$'}isMuted = -not ${'$'}isMuted; Send-MediaStatus ${'$'}ep }
                        "CMD:MOUSE_LCLICK"   {
                            [SlideInput]::mouse_event([SlideInput]::MOUSE_LEFTDOWN, 0, 0, 0, [UIntPtr]::Zero)
                            [SlideInput]::mouse_event([SlideInput]::MOUSE_LEFTUP, 0, 0, 0, [UIntPtr]::Zero)
                        }
                        "CMD:MOUSE_RCLICK"   {
                            [SlideInput]::mouse_event([SlideInput]::MOUSE_RIGHTDOWN, 0, 0, 0, [UIntPtr]::Zero)
                            [SlideInput]::mouse_event([SlideInput]::MOUSE_RIGHTUP, 0, 0, 0, [UIntPtr]::Zero)
                        }
                    }
                }
            } catch {}
        }
        } finally {
            try { ${'$'}udp.Close() } catch {}
            try { ${'$'}psOverlay.Dispose() } catch {}
            try { ${'$'}overlayRunspace.Close() } catch {}
        }
    """.trimIndent()
}
