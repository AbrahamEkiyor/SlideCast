package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaMetadata
import android.media.VolumeProvider
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.RemoteSessionManager
import com.example.SlideCastApplication
import com.example.model.ConnectionState
import com.example.model.RemoteCommand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class PocketRemoteService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaSession: MediaSession? = null
    private var silentAudioTrack: AudioTrack? = null
    private var stateObserverJob: Job? = null
    private var lastVolumeTriggerMs: Long = 0L

    private val sessionManager: RemoteSessionManager
        get() = (application as SlideCastApplication).sessionManager

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        setupMediaSession()
        startSilentKeepAliveAudio()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopPocketMode()
                return START_NOT_STICKY
            }
            ACTION_NEXT_SLIDE -> {
                triggerSlideCommand(RemoteCommand.NEXT_SLIDE)
            }
            ACTION_PREV_SLIDE -> {
                triggerSlideCommand(RemoteCommand.PREV_SLIDE)
            }
        }

        sessionManager.pocketModeActiveFlow.value = true
        val notification = buildNotification()
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            } else {
                0
            }
        )

        observeSlideUpdates()
        return START_STICKY
    }

    private fun observeSlideUpdates() {
        if (stateObserverJob != null) return
        stateObserverJob = serviceScope.launch {
            sessionManager.slideCounterFlow.collect {
                updateNotificationAndMetadata()
            }
        }
    }

    private fun setupMediaSession() {
        val session = MediaSession(this, "SlideCastPocketSession").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onSkipToNext() {
                    triggerSlideCommand(RemoteCommand.NEXT_SLIDE)
                }

                override fun onSkipToPrevious() {
                    triggerSlideCommand(RemoteCommand.PREV_SLIDE)
                }

                override fun onPlay() {
                    triggerSlideCommand(RemoteCommand.NEXT_SLIDE)
                }

                override fun onPause() {
                    triggerSlideCommand(RemoteCommand.PREV_SLIDE)
                }
            })

            val volumeProvider = object : VolumeProvider(VOLUME_CONTROL_RELATIVE, 100, 50) {
                override fun onAdjustVolume(direction: Int) {
                    if (direction == 0) return
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastVolumeTriggerMs < 110L) return
                    lastVolumeTriggerMs = now

                    // Keep centered so repeated clicks never hit 0 or 100 ceiling
                    currentVolume = 50
                    if (direction > 0) {
                        triggerSlideCommand(RemoteCommand.NEXT_SLIDE)
                    } else {
                        triggerSlideCommand(RemoteCommand.PREV_SLIDE)
                    }
                }
            }
            setPlaybackToRemote(volumeProvider)

            val playbackState = PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or
                        PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_NEXT or
                        PlaybackState.ACTION_SKIP_TO_PREVIOUS
                )
                .setState(PlaybackState.STATE_PLAYING, 0L, 1.0f)
                .build()
            setPlaybackState(playbackState)
            isActive = true
        }
        mediaSession = session
        updateNotificationAndMetadata()
    }

    private fun startSilentKeepAliveAudio() {
        // Playing a zero-amplitude static audio loop ensures Android routes screen-off
        // hardware Volume Up/Down presses to our active MediaSession.
        runCatching {
            val sampleRate = 8000
            val frameCount = sampleRate // 1 second silent buffer
            val minBufBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(frameCount * 2)
            val bufferBytes = maxOf(minBufBytes, frameCount * 2)
            val actualFrames = bufferBytes / 2

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            val silentSamples = ShortArray(actualFrames)
            track.write(silentSamples, 0, silentSamples.size)
            track.setLoopPoints(0, actualFrames, -1)
            track.setVolume(0f)
            track.play()
            silentAudioTrack = track
        }
    }

    private fun triggerSlideCommand(command: RemoteCommand) {
        val sent = sessionManager.dispatchCommand(command)
        if (sent && sessionManager.latestSettingsFlow.value.hapticsEnabled) {
            vibratePulse(if (command == RemoteCommand.NEXT_SLIDE) 26L else 16L)
        }
        updateNotificationAndMetadata()
    }

    @Suppress("DEPRECATION")
    private fun vibratePulse(durationMs: Long) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(VibratorManager::class.java)
                vm?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                val vibrator = getSystemService(Vibrator::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(
                        VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                    )
                } else {
                    vibrator?.vibrate(durationMs)
                }
            }
        }
    }

    private fun updateNotificationAndMetadata() {
        val slideNum = sessionManager.slideCounterFlow.value
        val connText = when (val c = currentConnectionState()) {
            is ConnectionState.Connected -> "Connected: ${c.targetName}"
            else -> "Waiting for PC connection"
        }
        mediaSession?.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, "SlideCast Pocket Remote · #$slideNum")
                .putString(MediaMetadata.METADATA_KEY_ARTIST, "Vol+ Next · Vol- Prev ($connText)")
                .build()
        )
        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun currentConnectionState(): ConnectionState {
        return when (sessionManager.activeTransportFlow.value) {
            com.example.model.TransportMode.BLUETOOTH_HID -> sessionManager.bluetoothController.connectionState.value
            com.example.model.TransportMode.WIFI_UDP -> sessionManager.wifiController.connectionState.value
        }
    }

    private fun buildNotification(): Notification {
        val slideNum = sessionManager.slideCounterFlow.value
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, PocketRemoteService::class.java).setAction(ACTION_PREV_SLIDE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val nextIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, PocketRemoteService::class.java).setAction(ACTION_NEXT_SLIDE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            3,
            Intent(this, PocketRemoteService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevAction = Notification.Action.Builder(
            android.R.drawable.ic_media_previous,
            "Prev",
            prevIntent
        ).build()
        val nextAction = Notification.Action.Builder(
            android.R.drawable.ic_media_next,
            "Next",
            nextIntent
        ).build()
        val stopAction = Notification.Action.Builder(
            android.R.drawable.ic_menu_close_clear_cancel,
            "Stop",
            stopIntent
        ).build()

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        val style = Notification.MediaStyle()
            .setShowActionsInCompactView(0, 1, 2)
        mediaSession?.sessionToken?.let { style.setMediaSession(it) }

        return builder
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Pocket Mode Active · Slide #$slideNum")
            .setContentText("Screen-off Vol+ Next · Vol- Prev")
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(prevAction)
            .addAction(nextAction)
            .addAction(stopAction)
            .setStyle(style)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Pocket Remote Mode",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps volume-key slide control active while the screen is locked or off"
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun stopPocketMode() {
        sessionManager.pocketModeActiveFlow.value = false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stateObserverJob?.cancel()
        serviceScope.cancel()
        sessionManager.pocketModeActiveFlow.value = false
        runCatching {
            silentAudioTrack?.stop()
            silentAudioTrack?.release()
        }
        silentAudioTrack = null
        runCatching {
            mediaSession?.isActive = false
            mediaSession?.release()
        }
        mediaSession = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "pocket_remote_channel"
        private const val NOTIFICATION_ID = 4091

        const val ACTION_START = "com.example.action.POCKET_START"
        const val ACTION_STOP = "com.example.action.POCKET_STOP"
        const val ACTION_NEXT_SLIDE = "com.example.action.POCKET_NEXT"
        const val ACTION_PREV_SLIDE = "com.example.action.POCKET_PREV"

        fun start(context: Context) {
            val intent = Intent(context, PocketRemoteService::class.java).setAction(ACTION_START)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, PocketRemoteService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }
    }
}
