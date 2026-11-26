package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Flare
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.core.content.ContextCompat
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ConnectionState
import com.example.model.DeckPanelMode
import com.example.model.LaserColor
import com.example.model.MediaPlaybackStatus
import com.example.model.RemoteCommand
import com.example.model.RemoteUiState
import com.example.model.TransportMode
import com.example.ui.components.ConnectionStatusPill
import com.example.ui.components.TactileKeySurface
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalOrange
import com.example.ui.theme.SignalOrangePressed
import java.util.Locale

@Composable
fun RemoteConsoleScreen(
    state: RemoteUiState,
    onOpenConnections: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectDeckMode: (DeckPanelMode) -> Unit,
    onSendCommand: (RemoteCommand) -> Unit,
    onSwipeNavigateSlide: (Boolean) -> Unit,
    onMouseMove: (Float, Float) -> Unit,
    onLaserTouch: (Float, Float, Float, Float) -> Unit,
    onLaserTouchEnded: () -> Unit,
    onToggleLaserLock: () -> Unit,
    onSelectLaserColor: (LaserColor) -> Unit,
    onLaserSizeChange: (Float) -> Unit,
    onToggleTimer: () -> Unit,
    onResetTimerAndCounter: () -> Unit,
    onAdjustSlideCounter: (Int) -> Unit,
    onToggleVolumeKeys: () -> Unit,
    onTogglePocketMode: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        onTogglePocketMode(true)
    }

    val handlePocketToggle: () -> Unit = {
        if (state.isPocketModeActive) {
            onTogglePocketMode(false)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onTogglePocketMode(true)
        }
    }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 960.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                val isWideLayout = maxWidth >= 600.dp

                Column(modifier = Modifier.fillMaxSize()) {
                    // Header Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(0.36f, fill = false)) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1
                            )
                        }

                        ConnectionStatusPill(
                            transport = state.activeTransport,
                            connectionState = state.connectionState,
                            onClick = onOpenConnections,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("connection_status_pill")
                        )

                        FilledTonalIconButton(
                            onClick = handlePocketToggle,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("pocket_mode_button"),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = if (state.isPocketModeActive) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                contentColor = if (state.isPocketModeActive) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        ) {
                            Icon(
                                imageVector = if (state.isPocketModeActive) {
                                    Icons.Rounded.Lock
                                } else {
                                    Icons.Rounded.LockOpen
                                },
                                contentDescription = if (state.isPocketModeActive) {
                                    "Disable Pocket Mode"
                                } else {
                                    "Enable Screen-Off Pocket Mode"
                                }
                            )
                        }

                        FilledTonalIconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("settings_button"),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Remote Settings"
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Telemetry & Session Bar
                    TelemetryBar(
                        state = state,
                        onToggleTimer = onToggleTimer,
                        onResetTimerAndCounter = onResetTimerAndCounter,
                        onAdjustSlideCounter = onAdjustSlideCounter,
                        onToggleVolumeKeys = onToggleVolumeKeys
                    )

                    AnimatedVisibility(visible = state.isPocketModeActive) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .testTag("pocket_mode_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "POCKET MODE ON · Screen-off Vol+ Next / Vol- Prev",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    onClick = { onTogglePocketMode(false) },
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.testTag("pocket_mode_off_chip")
                                ) {
                                    Text(
                                        text = "OFF",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Mode Switcher: Slides | Laser | Trackpad
                    DeckModeSwitcher(
                        activeMode = state.deckPanelMode,
                        onSelectMode = onSelectDeckMode
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    if (isWideLayout) {
                        // Expanded / Tablet 2-pane Console
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            ) {
                                ActiveDeckContent(
                                    state = state,
                                    onSendCommand = onSendCommand,
                                    onSwipeNavigateSlide = onSwipeNavigateSlide,
                                    onMouseMove = onMouseMove,
                                    onLaserTouch = onLaserTouch,
                                    onLaserTouchEnded = onLaserTouchEnded,
                                    onToggleLaserLock = onToggleLaserLock,
                                    onSelectLaserColor = onSelectLaserColor,
                                    onLaserSizeChange = onLaserSizeChange,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                StageActionsGrid(
                                    state = state,
                                    onSendCommand = onSendCommand,
                                    onSelectDeckMode = onSelectDeckMode
                                )
                                MediaConsoleCard(
                                    state = state,
                                    onSendCommand = onSendCommand
                                )
                            }
                        }
                    } else {
                        // Compact Handheld Portrait Console
                        val isShortViewport = this@BoxWithConstraints.maxHeight < 680.dp
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .then(
                                    if (isShortViewport) {
                                        Modifier.verticalScroll(rememberScrollState())
                                    } else {
                                        Modifier
                                    }
                                ),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (isShortViewport) Modifier.height(250.dp)
                                        else Modifier.weight(1f)
                                    )
                            ) {
                                ActiveDeckContent(
                                    state = state,
                                    onSendCommand = onSendCommand,
                                    onSwipeNavigateSlide = onSwipeNavigateSlide,
                                    onMouseMove = onMouseMove,
                                    onLaserTouch = onLaserTouch,
                                    onLaserTouchEnded = onLaserTouchEnded,
                                    onToggleLaserLock = onToggleLaserLock,
                                    onSelectLaserColor = onSelectLaserColor,
                                    onLaserSizeChange = onLaserSizeChange,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            StageActionsGrid(
                                state = state,
                                onSendCommand = onSendCommand,
                                onSelectDeckMode = onSelectDeckMode
                            )

                            MediaConsoleCard(
                                state = state,
                                onSendCommand = onSendCommand
                            )
                        }
                    }
                }
            }

            // Floating Non-Shifting Command Feedback Banner
            AnimatedVisibility(
                visible = state.lastCommandFeedback != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.95f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shadowElevation = 6.dp
                ) {
                    Text(
                        text = state.lastCommandFeedback.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DeckModeSwitcher(
    activeMode: DeckPanelMode,
    onSelectMode: (DeckPanelMode) -> Unit
) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        DeckPanelMode.entries.forEachIndexed { index, mode ->
            val icon = when (mode) {
                DeckPanelMode.SLIDES -> Icons.Rounded.Slideshow
                DeckPanelMode.LASER -> Icons.Rounded.Flare
                DeckPanelMode.TRACKPAD -> Icons.Rounded.TouchApp
            }
            SegmentedButton(
                selected = activeMode == mode,
                onClick = { onSelectMode(mode) },
                shape = SegmentedButtonDefaults.itemShape(
                    index = index,
                    count = DeckPanelMode.entries.size
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("deck_mode_${mode.name}"),
                icon = {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                }
            ) {
                Text(mode.label, maxLines = 1)
            }
        }
    }
}

@Composable
private fun ActiveDeckContent(
    state: RemoteUiState,
    onSendCommand: (RemoteCommand) -> Unit,
    onSwipeNavigateSlide: (Boolean) -> Unit,
    onMouseMove: (Float, Float) -> Unit,
    onLaserTouch: (Float, Float, Float, Float) -> Unit,
    onLaserTouchEnded: () -> Unit,
    onToggleLaserLock: () -> Unit,
    onSelectLaserColor: (LaserColor) -> Unit,
    onLaserSizeChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = state.deckPanelMode,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "deckPanelMode",
        modifier = modifier
    ) { mode ->
        when (mode) {
            DeckPanelMode.SLIDES -> SlideDeckKeys(
                state = state,
                onSendCommand = onSendCommand,
                onSwipeNavigateSlide = onSwipeNavigateSlide,
                modifier = Modifier.fillMaxSize()
            )
            DeckPanelMode.LASER -> VirtualLaserPanel(
                state = state,
                onLaserTouch = onLaserTouch,
                onLaserTouchEnded = onLaserTouchEnded,
                onToggleLaserLock = onToggleLaserLock,
                onSelectLaserColor = onSelectLaserColor,
                onLaserSizeChange = onLaserSizeChange,
                onToggleHidLaser = { onSendCommand(RemoteCommand.LASER_TOGGLE_HID) },
                modifier = Modifier.fillMaxSize()
            )
            DeckPanelMode.TRACKPAD -> TouchpadCard(
                hapticsEnabled = state.settings.hapticsEnabled,
                onMouseMove = onMouseMove,
                onLeftClick = { onSendCommand(RemoteCommand.MOUSE_LEFT_CLICK) },
                onRightClick = { onSendCommand(RemoteCommand.MOUSE_RIGHT_CLICK) },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun TelemetryBar(
    state: RemoteUiState,
    onToggleTimer: () -> Unit,
    onResetTimerAndCounter: () -> Unit,
    onAdjustSlideCounter: (Int) -> Unit,
    onToggleVolumeKeys: () -> Unit
) {
    val mins = state.elapsedSeconds / 60
    val secs = state.elapsedSeconds % 60
    val timerFormatted = String.format(Locale.US, "%02d:%02d", mins, secs)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onToggleTimer,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("timer_toggle_button")
                ) {
                    Icon(
                        imageVector = if (state.timerRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.timerRunning) "Pause presentation timer" else "Start presentation timer",
                        tint = if (state.timerRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
                Column {
                    Text(
                        text = "TIMER",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 9.sp
                    )
                    Text(
                        text = timerFormatted,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = if (state.timerRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(
                    onClick = onResetTimerAndCounter,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("timer_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Reset timer and slide counter",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        IconButton(
                            onClick = { onAdjustSlideCounter(-1) },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("slide_counter_minus")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "Decrease local slide counter",
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = "#${state.slideCounter.toString().padStart(2, '0')}",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        IconButton(
                            onClick = { onAdjustSlideCounter(1) },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("slide_counter_plus")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Increase local slide counter",
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                Surface(
                    onClick = onToggleVolumeKeys,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("volume_keys_chip"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (state.settings.volumeKeysControlSlides) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    border = BorderStroke(
                        1.dp,
                        if (state.settings.volumeKeysControlSlides) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = if (state.settings.volumeKeysControlSlides) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "VOL",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.settings.volumeKeysControlSlides) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SlideDeckKeys(
    state: RemoteUiState,
    onSendCommand: (RemoteCommand) -> Unit,
    onSwipeNavigateSlide: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val isConnected = state.connectionState is ConnectionState.Connected
    val haptic = LocalHapticFeedback.current
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    val animatedDragX by animateFloatAsState(
        targetValue = dragOffsetX.coerceIn(-120f, 120f),
        animationSpec = spring(),
        label = "swipeOffset"
    )

    Box(
        modifier = modifier
            .pointerInput(state.settings.hapticsEnabled) {
                var totalDrag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        totalDrag += dragAmount
                        dragOffsetX = totalDrag * 0.45f
                    },
                    onDragEnd = {
                        when {
                            totalDrag <= -72f -> {
                                if (state.settings.hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                                onSwipeNavigateSlide(true)
                            }
                            totalDrag >= 72f -> {
                                if (state.settings.hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onSwipeNavigateSlide(false)
                            }
                        }
                        dragOffsetX = 0f
                    },
                    onDragCancel = {
                        dragOffsetX = 0f
                    }
                )
            }
            .testTag("slide_swipe_gesture_area")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationX = animatedDragX },
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Hero NEXT SLIDE button
            TactileKeySurface(
                onClick = { onSendCommand(RemoteCommand.NEXT_SLIDE) },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.75f)
                    .testTag("next_slide_button"),
                shape = RoundedCornerShape(26.dp),
                accentGradient = Brush.verticalGradient(
                    colors = listOf(SignalOrange, SignalOrangePressed)
                ),
                borderColor = Color(0xFFFF8559),
                hapticsEnabled = state.settings.hapticsEnabled,
                isStrongHaptic = true
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Next Slide",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "NEXT SLIDE",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isConnected) {
                            "Key ${state.settings.slideKeyMap.nextLabel} · Ready"
                        } else {
                            "Key ${state.settings.slideKeyMap.nextLabel} · Tap status pill to connect"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.2f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Swipe,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Swipe ← Next · Swipe → Prev",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }
                }
            }

            // PREVIOUS SLIDE button
            TactileKeySurface(
                onClick = { onSendCommand(RemoteCommand.PREV_SLIDE) },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.9f)
                    .testTag("prev_slide_button"),
                shape = RoundedCornerShape(22.dp),
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                borderColor = MaterialTheme.colorScheme.outline,
                hapticsEnabled = state.settings.hapticsEnabled
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 20.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Previous Slide",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "PREVIOUS SLIDE",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Key ${state.settings.slideKeyMap.prevLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Visual Swipe Action Feedback Overlay
        val activeSwipeDir = when {
            state.swipeFeedbackDirection != 0 -> state.swipeFeedbackDirection
            dragOffsetX <= -28f -> -1
            dragOffsetX >= 28f -> 1
            else -> 0
        }
        AnimatedVisibility(
            visible = activeSwipeDir != 0,
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            val isNextSwipe = activeSwipeDir == -1
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.background.copy(alpha = 0.9f),
                border = BorderStroke(
                    1.5.dp,
                    if (isNextSwipe) SignalOrange else MaterialTheme.colorScheme.secondary
                ),
                shadowElevation = 10.dp,
                modifier = Modifier.testTag("swipe_visual_feedback")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!isNextSwipe) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Text(
                        text = if (isNextSwipe) "NEXT SLIDE" else "PREVIOUS SLIDE",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (isNextSwipe) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = SignalOrange,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VirtualLaserPanel(
    state: RemoteUiState,
    onLaserTouch: (Float, Float, Float, Float) -> Unit,
    onLaserTouchEnded: () -> Unit,
    onToggleLaserLock: () -> Unit,
    onSelectLaserColor: (LaserColor) -> Unit,
    onLaserSizeChange: (Float) -> Unit,
    onToggleHidLaser: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeColor = Color(state.settings.laserColor.colorValue)
    var padSize = remember { IntSize(1, 1) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Touchscreen Laser Pad
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(
                    width = if (state.isLaserActive) 2.dp else 1.dp,
                    color = if (state.isLaserActive) activeColor else MaterialTheme.colorScheme.outline,
                    shape = RoundedCornerShape(22.dp)
                )
                .onSizeChanged { padSize = it }
                .pointerInput(state.settings.laserColor, state.settings.laserSizeDp) {
                    detectTapGestures(
                        onPress = { offset ->
                            val nx = (offset.x / padSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val ny = (offset.y / padSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            onLaserTouch(nx, ny, 0f, 0f)
                            tryAwaitRelease()
                            onLaserTouchEnded()
                        }
                    )
                }
                .pointerInput(state.settings.laserColor, state.settings.laserSizeDp) {
                    detectDragGestures(
                        onDragStart = { start ->
                            val nx = (start.x / padSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val ny = (start.y / padSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            onLaserTouch(nx, ny, 0f, 0f)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val nx = (change.position.x / padSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val ny = (change.position.y / padSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            onLaserTouch(nx, ny, dragAmount.x, dragAmount.y)
                        },
                        onDragEnd = { onLaserTouchEnded() },
                        onDragCancel = { onLaserTouchEnded() }
                    )
                }
                .testTag("laser_pointer_pad")
        ) {
            // Slide guide lines + live laser dot preview
            Canvas(modifier = Modifier.fillMaxSize()) {
                val guideColor = Color.White.copy(alpha = 0.06f)
                // Rule of thirds slide guides
                drawLine(guideColor, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), 1.dp.toPx())
                drawLine(guideColor, Offset(size.width * 2f / 3f, 0f), Offset(size.width * 2f / 3f, size.height), 1.dp.toPx())
                drawLine(guideColor, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), 1.dp.toPx())

                val dotX = state.laserNormX * size.width
                val dotY = state.laserNormY * size.height
                val radiusPx = (state.settings.laserSizeDp.dp.toPx() / 2f)

                if (state.isLaserActive) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(activeColor.copy(alpha = 0.65f), Color.Transparent),
                            center = Offset(dotX, dotY),
                            radius = radiusPx * 2.6f
                        ),
                        radius = radiusPx * 2.6f,
                        center = Offset(dotX, dotY)
                    )
                    drawCircle(
                        color = activeColor,
                        radius = radiusPx,
                        center = Offset(dotX, dotY)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.9f),
                        radius = radiusPx * 0.35f,
                        center = Offset(dotX, dotY)
                    )
                } else {
                    drawCircle(
                        color = activeColor.copy(alpha = 0.35f),
                        radius = radiusPx,
                        center = Offset(dotX, dotY)
                    )
                }
            }

            // Top status overlay inside Laser Pad
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.8f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = if (state.activeTransport == TransportMode.WIFI_UDP) {
                            if (state.isLaserActive) "LASER LIVE ON SLIDES" else "TOUCH & DRAG TO POINT"
                        } else {
                            "HID POINTER · USE CTRL+L IN PPT"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.isLaserActive) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (state.activeTransport == TransportMode.BLUETOOTH_HID) {
                        Surface(
                            onClick = onToggleHidLaser,
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 36.dp)
                                .testTag("hid_ctrl_l_button")
                        ) {
                            Text(
                                text = "Ctrl+L",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = onToggleLaserLock,
                        shape = RoundedCornerShape(50),
                        color = if (state.isLaserLocked) {
                            activeColor.copy(alpha = 0.22f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        border = BorderStroke(
                            1.dp,
                            if (state.isLaserLocked) activeColor else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.testTag("laser_lock_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (state.isLaserLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = "Toggle laser lock",
                                tint = if (state.isLaserLocked) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (state.isLaserLocked) "LOCKED" else "HOLD",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.isLaserLocked) activeColor else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Laser Color & Size Adjustment Bar
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LaserColor.entries.forEach { swatch ->
                        val isSelected = state.settings.laserColor == swatch
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(swatch.colorValue))
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) Color.White else Color.Black.copy(alpha = 0.35f),
                                    shape = CircleShape
                                )
                                .clickable { onSelectLaserColor(swatch) }
                                .testTag("laser_color_${swatch.name}")
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "SIZE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 10.sp
                        )
                        Text(
                            text = "${state.settings.laserSizeDp.toInt()}px",
                            style = MaterialTheme.typography.labelSmall,
                            color = activeColor,
                            fontSize = 10.sp
                        )
                    }
                    Slider(
                        value = state.settings.laserSizeDp,
                        onValueChange = onLaserSizeChange,
                        valueRange = 12f..44f,
                        colors = SliderDefaults.colors(
                            thumbColor = activeColor,
                            activeTrackColor = activeColor
                        ),
                        modifier = Modifier
                            .height(28.dp)
                            .testTag("laser_size_slider")
                    )
                }
            }
        }
    }
}

@Composable
private fun TouchpadCard(
    hapticsEnabled: Boolean,
    onMouseMove: (Float, Float) -> Unit,
    onLeftClick: () -> Unit,
    onRightClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(24.dp)
                )
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onMouseMove(dragAmount.x, dragAmount.y)
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { onLeftClick() }
                    )
                }
                .testTag("touchpad_surface"),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Rounded.TouchApp,
                    contentDescription = "Wireless Trackpad",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "WIRELESS TRACKPAD",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Drag to move cursor · Tap to click",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TactileKeySurface(
                onClick = onLeftClick,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("mouse_left_click_button"),
                shape = RoundedCornerShape(14.dp),
                hapticsEnabled = hapticsEnabled
            ) {
                Text(
                    text = "LEFT CLICK",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            TactileKeySurface(
                onClick = onRightClick,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("mouse_right_click_button"),
                shape = RoundedCornerShape(14.dp),
                hapticsEnabled = hapticsEnabled
            ) {
                Text(
                    text = "RIGHT CLICK",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun StageActionsGrid(
    state: RemoteUiState,
    onSendCommand: (RemoteCommand) -> Unit,
    onSelectDeckMode: (DeckPanelMode) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StageActionKey(
                icon = Icons.Rounded.Slideshow,
                label = "Start F5",
                hapticsEnabled = state.settings.hapticsEnabled,
                onClick = { onSendCommand(RemoteCommand.START_PRESENTATION) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("start_f5_button")
            )
            StageActionKey(
                icon = Icons.Rounded.PlayCircle,
                label = "Curr ⇧F5",
                hapticsEnabled = state.settings.hapticsEnabled,
                onClick = { onSendCommand(RemoteCommand.START_CURRENT_SLIDE) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("start_current_button")
            )
            StageActionKey(
                icon = Icons.Rounded.Close,
                label = "Exit Esc",
                hapticsEnabled = state.settings.hapticsEnabled,
                onClick = { onSendCommand(RemoteCommand.EXIT_PRESENTATION) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("exit_esc_button")
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StageActionKey(
                icon = Icons.Rounded.DarkMode,
                label = "Black (B)",
                hapticsEnabled = state.settings.hapticsEnabled,
                onClick = { onSendCommand(RemoteCommand.BLACKOUT) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("blackout_button")
            )
            StageActionKey(
                icon = Icons.Rounded.LightMode,
                label = "White (W)",
                hapticsEnabled = state.settings.hapticsEnabled,
                onClick = { onSendCommand(RemoteCommand.WHITEOUT) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("whiteout_button")
            )
            StageActionKey(
                icon = Icons.Rounded.Flare,
                label = if (state.deckPanelMode == DeckPanelMode.LASER) "Slides" else "Laser",
                isActive = state.deckPanelMode == DeckPanelMode.LASER,
                hapticsEnabled = state.settings.hapticsEnabled,
                onClick = {
                    onSelectDeckMode(
                        if (state.deckPanelMode == DeckPanelMode.LASER) DeckPanelMode.SLIDES
                        else DeckPanelMode.LASER
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("toggle_laser_shortcut_button")
            )
        }
    }
}

@Composable
private fun StageActionKey(
    icon: ImageVector,
    label: String,
    hapticsEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = false
) {
    TactileKeySurface(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(14.dp),
        containerColor = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        borderColor = if (isActive) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        hapticsEnabled = hapticsEnabled
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isActive) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isActive) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MediaConsoleCard(
    state: RemoteUiState,
    onSendCommand: (RemoteCommand) -> Unit
) {
    val isPlaying = state.mediaStatus == MediaPlaybackStatus.PLAYING
    val infiniteTransition = rememberInfiniteTransition(label = "mediaEq")
    val bar1 by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "eq1"
    )
    val bar2 by infiniteTransition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
        label = "eq2"
    )
    val bar3 by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(380), RepeatMode.Reverse),
        label = "eq3"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Media Playback Status Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Equalizer status bars
                    Row(
                        modifier = Modifier.height(14.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val eqColor = if (isPlaying) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        }
                        listOf(
                            if (isPlaying) bar1 else 0.3f,
                            if (isPlaying) bar2 else 0.5f,
                            if (isPlaying) bar3 else 0.25f
                        ).forEach { fraction ->
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .fillMaxHeight(fraction)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(eqColor)
                            )
                        }
                    }

                    Text(
                        text = "MEDIA",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isPlaying) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier.testTag("media_status_badge")
                    ) {
                        Text(
                            text = if (isPlaying) "PLAYING" else "PAUSED",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPlaying) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                // Audio / Mute Status Badge
                val audioText = when {
                    state.isVolumeMuted -> "MUTED"
                    state.windowsVolumePercent != null -> "VOL ${state.windowsVolumePercent}%"
                    else -> "AUDIO READY"
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (state.isVolumeMuted) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier.testTag("audio_status_badge")
                ) {
                    Text(
                        text = audioText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.isVolumeMuted) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }

            // Media Playback Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TactileKeySurface(
                    onClick = { onSendCommand(RemoteCommand.MEDIA_PREV) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("media_prev_button"),
                    shape = RoundedCornerShape(14.dp),
                    hapticsEnabled = state.settings.hapticsEnabled
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous Track",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                TactileKeySurface(
                    onClick = { onSendCommand(RemoteCommand.MEDIA_PLAY_PAUSE) },
                    modifier = Modifier
                        .weight(1.45f)
                        .height(48.dp)
                        .testTag("media_play_pause_button"),
                    shape = RoundedCornerShape(14.dp),
                    containerColor = if (isPlaying) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    borderColor = if (isPlaying) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.outline
                    },
                    hapticsEnabled = state.settings.hapticsEnabled
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause Media" else "Play Media",
                            tint = if (isPlaying) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                        Text(
                            text = if (isPlaying) "PAUSE" else "PLAY",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                TactileKeySurface(
                    onClick = { onSendCommand(RemoteCommand.MEDIA_NEXT) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("media_next_button"),
                    shape = RoundedCornerShape(14.dp),
                    hapticsEnabled = state.settings.hapticsEnabled
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next Track",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Volume Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TactileKeySurface(
                    onClick = { onSendCommand(RemoteCommand.VOLUME_MUTE) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("volume_mute_button"),
                    shape = RoundedCornerShape(14.dp),
                    containerColor = if (state.isVolumeMuted) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    borderColor = if (state.isVolumeMuted) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.outline
                    },
                    hapticsEnabled = state.settings.hapticsEnabled
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = "Mute Volume",
                        tint = if (state.isVolumeMuted) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }

                TactileKeySurface(
                    onClick = { onSendCommand(RemoteCommand.VOLUME_DOWN) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("volume_down_button"),
                    shape = RoundedCornerShape(14.dp),
                    hapticsEnabled = state.settings.hapticsEnabled
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeDown,
                            contentDescription = "Volume Down",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "VOL -",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                TactileKeySurface(
                    onClick = { onSendCommand(RemoteCommand.VOLUME_UP) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("volume_up_button"),
                    shape = RoundedCornerShape(14.dp),
                    hapticsEnabled = state.settings.hapticsEnabled
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Volume Up",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "VOL +",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
