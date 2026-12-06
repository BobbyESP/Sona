/*
 * Copyright (C) 2026  Gabriel Fontán (BobbyESP)
 */
package com.bobbyesp.sona.feature.call

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bobbyesp.sona.calling.domain.Call
import com.bobbyesp.sona.calling.domain.CallState
import com.bobbyesp.sona.core.designsystem.blur.BlurSource
import com.bobbyesp.sona.core.designsystem.blur.frosted
import com.bobbyesp.sona.core.designsystem.components.Dialpad
import com.bobbyesp.sona.core.designsystem.theme.SonaTheme
import com.bobbyesp.sona.feature.call.video.Corner
import com.bobbyesp.sona.feature.call.video.VideoStage
import com.bobbyesp.sona.telecom.api.AudioRouteKind

/**
 * The call's controls, the same from dialing to the end: mute, keypad, the audio route, the camera
 * (while video calls are on) and *More*, on a floating toolbar, with hang up below it. A control
 * that does not apply yet is disabled, never taken away, so nothing moves under the finger.
 *
 * Upright, a row at the bottom; on a screen wider than tall, a column along the end edge
 * ([vertical]). The controls shrink to fit the room rather than wrap or scroll. Icons with their
 * words for TalkBack, so nothing is cut at a large font.
 */
@Composable
internal fun ControlDock(
    state: CallUiState,
    onIntent: (CallIntent) -> Unit,
    actions: CallActions,
    vertical: Boolean,
    behind: BlurSource,
    modifier: Modifier = Modifier,
) {
    val call = state.call ?: return
    val live = !call.isOver
    val count = if (state.videoAvailable) 5 else 4
    val buttons: @Composable (Dp) -> Unit = { size ->
        DockToggle(
            icon = if (call.muted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
            label = stringResource(R.string.call_mute),
            checked = call.muted,
            enabled = live,
            size = size,
            onClick = { onIntent(CallIntent.ToggleMute) },
        )
        DockToggle(
            icon = Icons.Rounded.Dialpad,
            label =
                stringResource(
                    if (state.keypadOpen) R.string.call_hide_keypad else R.string.call_keypad,
                ),
            checked = state.keypadOpen,
            enabled = live,
            size = size,
            onClick = { onIntent(CallIntent.ToggleKeypad) },
        )
        RouteControl(call, enabled = live, onIntent = onIntent, size = size)
        if (state.videoAvailable) {
            DockToggle(
                icon = if (call.cameraOn) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                label =
                    stringResource(
                        if (call.cameraOn) R.string.call_camera_off else R.string.call_camera_on,
                    ),
                checked = call.cameraOn,
                enabled = live,
                size = size,
                onClick = { actions.camera(!call.cameraOn) },
            )
        }
        MoreControl(state, onIntent, enabled = live, size = size)
    }
    val toolbar =
        Modifier.frosted(behind, MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
            .padding(ToolbarPadding)

    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        if (vertical) {
            val room = maxHeight - HangUpShort - DockGap - ToolbarPadding * 2
            val size = controlSize(room, count)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(DockGap),
            ) {
                Column(
                    modifier = toolbar,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(ButtonGap),
                ) {
                    buttons(size)
                }
                HangUp(
                    enabled = live,
                    onClick = { onIntent(CallIntent.HangUp) },
                    modifier =
                        Modifier.size(width = size + ToolbarPadding * 2, height = HangUpShort),
                )
            }
        } else {
            val size = controlSize(maxWidth - ToolbarPadding * 2, count)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(DockGap),
            ) {
                Row(modifier = toolbar, horizontalArrangement = Arrangement.spacedBy(ButtonGap)) {
                    buttons(size)
                }
                HangUp(
                    enabled = live,
                    onClick = { onIntent(CallIntent.HangUp) },
                    modifier = Modifier.size(width = HangUpLong, height = HangUpShort),
                )
            }
        }
    }
}

/** Each of [count] buttons' side in [room], gaps taken out, between the smallest and the usual. */
private fun controlSize(room: Dp, count: Int): Dp =
    ((room - ButtonGap * (count - 1)) / count).coerceIn(MinControlSize, ControlSize)

@Composable
private fun HangUp(enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilledIconButton(
        onClick = onClick,
        enabled = enabled,
        shapes = IconButtonDefaults.shapes(),
        colors =
            IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
            ),
        modifier = modifier,
    ) {
        Icon(
            Icons.Rounded.CallEnd,
            contentDescription = stringResource(R.string.call_end),
            modifier = Modifier.size(IconButtonDefaults.mediumIconSize),
        )
    }
}

/**
 * Where the audio goes. With two routes (phone and speaker) it is a toggle; with more (a headset,
 * Bluetooth) it opens the list, each by the name the system gives it.
 */
@Composable
private fun RouteControl(call: Call, enabled: Boolean, onIntent: (CallIntent) -> Unit, size: Dp) {
    var open by remember { mutableStateOf(false) }
    val route = call.route
    val speaker = call.routes.firstOrNull { it.kind == AudioRouteKind.Speaker }
    val earpiece = call.routes.firstOrNull { it.kind == AudioRouteKind.Earpiece }
    val label =
        route?.takeIf { call.routes.size > 2 }?.name ?: stringResource(R.string.call_speaker)
    Box {
        DockToggle(
            icon = route?.kind.icon(),
            label = label,
            checked = route?.kind == AudioRouteKind.Speaker,
            enabled = enabled && call.routes.size > 1,
            size = size,
            onClick = {
                if (call.routes.size > 2) open = true
                else
                    (if (route?.kind == AudioRouteKind.Speaker) earpiece else speaker)?.let {
                        onIntent(CallIntent.Route(it))
                    }
            },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            call.routes.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.name) },
                    leadingIcon = { Icon(option.kind.icon(), contentDescription = null) },
                    onClick = {
                        open = false
                        onIntent(CallIntent.Route(option))
                    },
                )
            }
        }
    }
}

private fun AudioRouteKind?.icon(): ImageVector =
    when (this) {
        AudioRouteKind.Speaker -> Icons.AutoMirrored.Rounded.VolumeUp
        AudioRouteKind.Bluetooth -> Icons.Rounded.Bluetooth
        AudioRouteKind.WiredHeadset -> Icons.Rounded.Headphones
        else -> Icons.Rounded.PhoneInTalk
    }

/** What is used less: hold, the other camera, the statistics. */
@Composable
private fun MoreControl(
    state: CallUiState,
    onIntent: (CallIntent) -> Unit,
    enabled: Boolean,
    size: Dp,
) {
    val call = state.call ?: return
    val held = call.state == CallState.OnHold
    Box {
        FilledTonalIconButton(
            onClick = { onIntent(CallIntent.ToggleMore) },
            enabled = enabled,
            shapes = IconButtonDefaults.shapes(),
            modifier = Modifier.size(size),
        ) {
            Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.call_more))
        }
        DropdownMenu(
            expanded = state.moreOpen,
            onDismissRequest = { onIntent(CallIntent.DismissMore) },
        ) {
            DropdownMenuItem(
                text = {
                    Text(stringResource(if (held) R.string.call_resume else R.string.call_hold))
                },
                leadingIcon = {
                    Icon(if (held) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, null)
                },
                enabled = call.state == CallState.Active || held,
                onClick = { onIntent(CallIntent.ToggleHold) },
            )
            if (state.videoAvailable) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.call_switch_camera)) },
                    leadingIcon = { Icon(Icons.Rounded.Cameraswitch, null) },
                    enabled = call.cameraOn && call.video?.sending == true,
                    onClick = {
                        onIntent(CallIntent.DismissMore)
                        onIntent(CallIntent.SwitchCamera)
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.call_statistics)) },
                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.ShowChart, null) },
                onClick = { onIntent(CallIntent.ToggleStatistics) },
            )
        }
    }
}

/** A toggle whose shape squares when on, so its state reads from afar. */
@Composable
private fun DockToggle(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    enabled: Boolean,
    size: Dp,
    onClick: () -> Unit,
) {
    FilledTonalIconToggleButton(
        checked = checked,
        onCheckedChange = { onClick() },
        enabled = enabled,
        shapes = IconButtonDefaults.toggleableShapes(),
        modifier = Modifier.size(size),
    ) {
        Icon(icon, contentDescription = label)
    }
}

/**
 * The keypad in the stage's place: the controls and hang up stay where they were. The keys share
 * the height there is, so nothing scrolls. [showCaller] heads it with who is called (the top line
 * says it during video); over the pictures it is frosted ([behind]).
 */
@Composable
internal fun KeypadStage(
    state: CallUiState,
    onIntent: (CallIntent) -> Unit,
    showCaller: Boolean,
    behind: BlurSource?,
) {
    val call = state.call ?: return
    val surface =
        if (behind != null)
            Modifier.frosted(
                    behind,
                    MaterialTheme.colorScheme.surfaceContainer,
                    MaterialTheme.shapes.extraLarge,
                )
                .padding(16.dp)
        else Modifier
    Box(
        Modifier.fillMaxSize().padding(vertical = 8.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier.widthIn(max = KeypadMaxWidth).then(surface),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (showCaller) {
                Text(
                    call.title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                when (val words = call.statusWords()) {
                    null -> Timer(call.connectedAt, MaterialTheme.typography.labelLarge)
                    else -> Text(words, style = MaterialTheme.typography.labelLarge)
                }
            }
            Text(
                state.dtmf,
                style = MaterialTheme.typography.headlineMedium,
                fontFamily = SonaTheme.typography.monospace,
                maxLines = 1,
                modifier = Modifier.heightIn(min = 40.dp),
            )
            Dialpad(
                onKey = { onIntent(CallIntent.Dtmf(it)) },
                tones = state.dialpadTones,
                keyAspectRatio = KeyAspectRatio,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

/**
 * The pictures behind everything: the other side's fills the screen, this side's camera is a tile
 * kept clear of the top line and the controls ([rail]: along the end edge).
 */
@Composable
internal fun VideoBackdrop(
    state: CallUiState,
    onIntent: (CallIntent) -> Unit,
    rail: Boolean,
    modifier: Modifier = Modifier,
) {
    val call = state.call ?: return
    var fill by rememberSaveable { mutableStateOf(true) }
    var swapWanted by rememberSaveable { mutableStateOf(false) }
    var corner by rememberSaveable { mutableStateOf(Corner.TopEnd) }
    // Swapped only while there is a camera picture to make big.
    val swapped = swapWanted && call.video?.sending == true
    val safe = WindowInsets.safeDrawing.asPaddingValues()
    val direction = LocalLayoutDirection.current
    val tileInsets =
        PaddingValues(
            start = safe.calculateStartPadding(direction),
            top = safe.calculateTopPadding() + TopReserve,
            end = safe.calculateEndPadding(direction) + if (rail) RailReserve else 0.dp,
            bottom = safe.calculateBottomPadding() + if (rail) 0.dp else BarReserve,
        )
    VideoStage(
        call = call,
        paused = state.videoPaused,
        fill = fill,
        swapped = swapped,
        corner = corner,
        onCorner = { corner = it },
        onSwap = {
            swapWanted = !swapped
            onIntent(CallIntent.DismissMore)
        },
        onTap = { onIntent(CallIntent.TapScreen) },
        onDoubleTap = { fill = !fill },
        tileInsets = tileInsets,
        modifier = modifier,
    )
}

/** The statistics over the call: beside it on a wide window, from the bottom on a phone. */
@Composable
internal fun CallPanel(
    wide: Boolean,
    behind: BlurSource,
    maxHeight: Dp,
    content: @Composable () -> Unit,
) {
    val shape = MaterialTheme.shapes.extraLarge
    val modifier =
        if (wide) Modifier.fillMaxHeight().width(PanelWidth).safeDrawingPadding().padding(12.dp)
        else
            Modifier.fillMaxWidth()
                .heightIn(max = maxHeight)
                .safeDrawingPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp)
    Box(
        modifier.frosted(
            behind,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            shape,
        ),
    ) {
        content()
    }
}

/** A window this wide puts the panels beside the picture. */
internal val WideWidth = 600.dp
private val PanelWidth = 380.dp
/** A phone's panel takes at most this share of the height: the call stays in sight above. */
internal const val PanelHeightShare = 0.62f
internal val BannerMaxWidth = 560.dp
private val KeypadMaxWidth = 420.dp
private const val KeyAspectRatio = 1.9f
private val ControlSize = 56.dp
private val MinControlSize = 40.dp
private val ToolbarPadding = 8.dp
private val ButtonGap = 4.dp
private val DockGap = 12.dp
private val HangUpLong = 120.dp
private val HangUpShort = 64.dp
private val TopReserve = 72.dp
private val BarReserve = 160.dp
private val RailReserve = 88.dp
