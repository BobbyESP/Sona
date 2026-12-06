/*
 * Copyright (C) 2026  Gabriel Fontán (BobbyESP)
 */
package com.bobbyesp.sona.feature.call

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.SwapCalls
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bobbyesp.sona.calling.domain.Call
import com.bobbyesp.sona.calling.domain.CallState
import com.bobbyesp.sona.calling.domain.EndReason
import com.bobbyesp.sona.calling.ui.detail
import com.bobbyesp.sona.calling.ui.text
import com.bobbyesp.sona.core.designsystem.blur.BlurSource
import com.bobbyesp.sona.core.designsystem.blur.blurSource
import com.bobbyesp.sona.core.designsystem.blur.frosted
import com.bobbyesp.sona.core.designsystem.blur.rememberBlurSource
import com.bobbyesp.sona.core.designsystem.theme.SonaAccentTheme
import com.bobbyesp.sona.core.designsystem.theme.SonaTheme
import com.bobbyesp.sona.feature.call.video.PreviewBackdrop
import com.bobbyesp.sona.feature.call.video.QualityIndicator
import com.bobbyesp.sona.feature.call.video.RemoteVideoOnly
import com.bobbyesp.sona.feature.call.video.Stage
import com.bobbyesp.sona.feature.call.video.StatisticsPanel
import com.bobbyesp.sona.telecom.api.AudioRouteKind
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import org.koin.compose.viewmodel.koinViewModel

/**
 * The call screen, hosted by the app's call activity over the lock screen. [onClosed] is called
 * when no call is left. In [pictureInPicture] it shows the other side's picture alone.
 */
@Composable
fun CallRoute(
    onClosed: () -> Unit,
    modifier: Modifier = Modifier,
    pictureInPicture: Boolean = false,
) {
    val viewModel: CallViewModel = koinViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.closed) { if (state.closed) onClosed() }
    // Picture-in-Picture counts as shown: the activity is still started.
    LifecycleStartEffect(viewModel) {
        viewModel.onSendIntent(CallIntent.Shown(true))
        onStopOrDispose { viewModel.onSendIntent(CallIntent.Shown(false)) }
    }
    DisplayRotation { viewModel.onSendIntent(CallIntent.Rotation(it)) }
    CallScreen(
        state = state,
        onIntent = viewModel::onSendIntent,
        pictureInPicture = pictureInPicture,
        modifier = modifier,
    )
}

/**
 * What needs Android first: a permission asked at the moment it is needed, or the app's settings.
 * Each ends in an intent.
 */
@Stable
internal class CallActions(
    val answer: () -> Unit,
    val answerWithVideo: () -> Unit,
    val camera: (Boolean) -> Unit,
    val openAppSettings: () -> Unit,
)

@Composable
private fun rememberCallActions(onIntent: (CallIntent) -> Unit): CallActions {
    val context = LocalContext.current
    val send by rememberUpdatedState(onIntent)
    // A refusal still answers: a call heard one way beats one that rings on. After a refused camera
    // too, so the coordinator can say why it is off.
    val answerAsked =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            send(CallIntent.Answer)
        }
    val videoAnswerAsked =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            send(CallIntent.AnswerWithVideo)
        }
    val cameraAsked =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            send(CallIntent.Camera(true))
        }
    return remember(context) {
        CallActions(
            answer = {
                if (context.has(Manifest.permission.RECORD_AUDIO)) send(CallIntent.Answer)
                else answerAsked.launch(callPermissions())
            },
            answerWithVideo = {
                if (
                    context.has(Manifest.permission.RECORD_AUDIO) &&
                        context.has(Manifest.permission.CAMERA)
                )
                    send(CallIntent.AnswerWithVideo)
                else videoAnswerAsked.launch(videoCallPermissions())
            },
            camera = { on ->
                if (!on || context.has(Manifest.permission.CAMERA)) send(CallIntent.Camera(on))
                else cameraAsked.launch(Manifest.permission.CAMERA)
            },
            openAppSettings = {
                context.startActivity(
                    Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null),
                        )
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            },
        )
    }
}

@Composable
internal fun CallScreen(
    state: CallUiState,
    onIntent: (CallIntent) -> Unit,
    modifier: Modifier = Modifier,
    pictureInPicture: Boolean = false,
) {
    val call = state.call ?: return
    val actions = rememberCallActions(onIntent)
    val pictures = state.stage == Stage.Video
    // Never with pictures: the screen is what the user looks at, even held near the face.
    ProximityLock(
        active =
            call.state == CallState.Active &&
                call.route?.kind == AudioRouteKind.Earpiece &&
                !pictures,
    )
    KeepScreenOn(active = !call.isOver)

    SonaAccentTheme(accent = state.account?.color?.let(::Color)) {
        // The activity draws nothing below: without a surface, text and icons are black. Inside the
        // accent theme, to take its colors.
        Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            when {
                !pictureInPicture -> CallLayout(state, onIntent, actions)
                pictures ->
                    RemoteVideoOnly(
                        call,
                        paused = state.videoPaused,
                        modifier = Modifier.fillMaxSize(),
                    )
                else ->
                    Box(contentAlignment = Alignment.Center) {
                        CallerMark(call.title, size = 72.dp, ringing = false)
                    }
            }
        }
    }
}

/** What the middle of the screen shows. */
private enum class Middle {
    Caller,
    Keypad,
    /** The pictures behind, uncovered. */
    Clear,
}

/**
 * The one layout of every call, ringing, up, held, with or without video, over: the top line and
 * the banners above, the stage in the middle, the controls below. Only what is in each place
 * changes, never where the places are.
 *
 * With pictures ([Stage.Video]) they fill the screen behind everything, and the top line and the
 * controls float over them, frosted, fading a few seconds after the last touch. The keypad takes
 * the stage's place. On a screen wider than tall the controls are a rail along the end edge.
 */
@Composable
private fun CallLayout(state: CallUiState, onIntent: (CallIntent) -> Unit, actions: CallActions) {
    val call = state.call ?: return
    val context = LocalContext.current
    val ringing = call.state == CallState.Incoming
    val offersVideo = ringing && call.videoOffered && state.videoAvailable
    val pictures = state.stage == Stage.Video
    // This side's camera behind an incoming video call, only with the permission already granted.
    val preview = offersVideo && context.has(Manifest.permission.CAMERA)
    val keypad = state.keypadOpen && !call.isOver && !ringing
    val controlsShown = !pictures || state.controlsVisible || keypad
    val behind = rememberBlurSource()
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    BackHandler(enabled = keypad) { onIntent(CallIntent.ToggleKeypad) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val rail = maxWidth > maxHeight
        val wide = maxWidth >= WideWidth
        Crossfade(
            targetState =
                when {
                    pictures -> Backdrop.Pictures
                    preview -> Backdrop.Preview
                    else -> Backdrop.None
                },
            animationSpec = effects,
            modifier = Modifier.fillMaxSize().blurSource(behind),
            label = "CallBackdrop",
        ) { backdrop ->
            when (backdrop) {
                Backdrop.Pictures ->
                    VideoBackdrop(state, onIntent, rail = rail, modifier = Modifier.fillMaxSize())
                Backdrop.Preview ->
                    Box(Modifier.fillMaxSize()) {
                        PreviewBackdrop(call, Modifier.fillMaxSize())
                        Box(
                            Modifier.fillMaxSize()
                                .background(
                                    MaterialTheme.colorScheme.surface.copy(alpha = BackdropVeil),
                                ),
                        )
                    }
                Backdrop.None -> Box(Modifier.fillMaxSize())
            }
        }

        val top: @Composable () -> Unit = {
            TopArea(state, onIntent, actions, pictures, controlsShown, behind)
        }
        val middle: @Composable (Modifier) -> Unit = { slot ->
            AnimatedContent(
                targetState =
                    when {
                        keypad -> Middle.Keypad
                        pictures -> Middle.Clear
                        else -> Middle.Caller
                    },
                transitionSpec = {
                    (fadeIn(effects) + scaleIn(spatial, MiddleEnterScale)) togetherWith
                        fadeOut(effects)
                },
                contentAlignment = Alignment.Center,
                modifier = slot,
                label = "CallMiddle",
            ) { shown ->
                when (shown) {
                    Middle.Caller -> CallerStage(call)
                    Middle.Keypad ->
                        KeypadStage(
                            state,
                            onIntent,
                            showCaller = !pictures,
                            behind = behind.takeIf { pictures },
                        )
                    Middle.Clear -> Box(Modifier.fillMaxSize())
                }
            }
        }
        val dock: @Composable (Modifier) -> Unit = { slot ->
            AnimatedVisibility(
                visible = controlsShown,
                modifier = slot,
                enter =
                    fadeIn(effects) +
                        if (rail) slideInHorizontally { it / 2 } else slideInVertically { it / 2 },
                exit =
                    fadeOut(effects) +
                        if (rail) slideOutHorizontally { it / 2 }
                        else slideOutVertically { it / 2 },
            ) {
                AnimatedContent(
                    targetState = ringing,
                    transitionSpec = { fadeIn(effects) togetherWith fadeOut(effects) },
                    contentAlignment = Alignment.Center,
                    label = "CallDock",
                ) { isRinging ->
                    if (isRinging) {
                        IncomingActions(
                            otherInProgress = state.other != null,
                            offersVideo = offersVideo,
                            vertical = rail,
                            onAnswer = actions.answer,
                            onAnswerWithVideo = actions.answerWithVideo,
                            onDecline = { onIntent(CallIntent.Decline) },
                        )
                    } else {
                        ControlDock(
                            state,
                            onIntent,
                            actions,
                            vertical = rail,
                            behind = behind,
                            modifier =
                                if (rail) Modifier.fillMaxHeight() else Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        val content = Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)
        if (rail) {
            Row(content, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(
                    Modifier.weight(1f).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    top()
                    middle(Modifier.weight(1f).fillMaxWidth())
                }
                dock(Modifier.fillMaxHeight())
            }
        } else {
            Column(content, horizontalAlignment = Alignment.CenterHorizontally) {
                top()
                middle(Modifier.weight(1f).fillMaxWidth())
                dock(Modifier.fillMaxWidth())
            }
        }

        AnimatedVisibility(
            visible = state.statisticsOpen,
            modifier = Modifier.align(if (wide) Alignment.CenterEnd else Alignment.BottomCenter),
            enter =
                fadeIn(effects) +
                    if (wide) slideInHorizontally { it } else slideInVertically { it },
            exit =
                fadeOut(effects) +
                    if (wide) slideOutHorizontally { it } else slideOutVertically { it },
        ) {
            CallPanel(wide = wide, behind = behind, maxHeight = maxHeight * PanelHeightShare) {
                StatisticsPanel(
                    statistics = state.statistics,
                    history = state.history,
                    quality = state.quality,
                    measured = state.statistics != null || state.quality != null,
                    onClose = { onIntent(CallIntent.ToggleStatistics) },
                )
            }
        }
    }
}

private enum class Backdrop {
    None,
    Preview,
    Pictures,
}

/**
 * Above the stage: the account and the connection's quality; with pictures, a frosted top line that
 * also names the other side (the stage no longer does), fading with the controls. Then the call
 * held in the background, and one banner.
 */
@Composable
private fun TopArea(
    state: CallUiState,
    onIntent: (CallIntent) -> Unit,
    actions: CallActions,
    pictures: Boolean,
    controlsShown: Boolean,
    behind: BlurSource,
) {
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    Column(
        modifier = Modifier.widthIn(max = BannerMaxWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnimatedVisibility(
            visible = controlsShown,
            enter = fadeIn(effects),
            exit = fadeOut(effects),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (pictures) TopLine(state, behind, onIntent) else Header(state, onIntent)
                state.other?.let { other ->
                    OtherCall(other.title, onSwap = { onIntent(CallIntent.Swap) })
                }
            }
        }
        CallBanners(state, onIntent, actions, behind = behind.takeIf { pictures })
    }
}

/** The call held while this one is shown: a tap swaps them. */
@Composable
private fun OtherCall(title: String, onSwap: () -> Unit) {
    Surface(
        onClick = onSwap,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                Icons.Rounded.SwapCalls,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Text(
                stringResource(R.string.call_other_on_hold, title),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Header(state: CallUiState, onIntent: (CallIntent) -> Unit) {
    val call = state.call
    val measured =
        call != null &&
            (call.state == CallState.Active ||
                call.state == CallState.OnHold ||
                call.state == CallState.HeldByRemote)
    FlowRow(
        verticalArrangement = Arrangement.Center,
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        itemVerticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.heightIn(min = 48.dp),
    ) {
        state.account?.let { account ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(Color(account.color)))
                Text(account.label, style = MaterialTheme.typography.labelLarge)
                call?.media?.encryption?.let {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = it,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
        if (measured) {
            QualityIndicator(
                quality = state.quality,
                onClick = { onIntent(CallIntent.ToggleStatistics) },
            )
        }
    }
}

/** The top line over the pictures: who, for how long, encrypted, on which account, how well. */
@Composable
private fun TopLine(state: CallUiState, behind: BlurSource, onIntent: (CallIntent) -> Unit) {
    val call = state.call ?: return
    val colors = MaterialTheme.colorScheme
    Row(
        modifier =
            Modifier.frosted(behind, colors.surfaceContainer, MaterialTheme.shapes.extraLarge)
                .padding(start = 20.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f, fill = false).padding(vertical = 6.dp)) {
            Text(
                call.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                when (val words = call.statusWords()) {
                    null -> Timer(call.connectedAt, MaterialTheme.typography.labelLarge)
                    else ->
                        Text(
                            words,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                }
                call.media?.encryption?.let {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = it,
                        modifier = Modifier.size(14.dp),
                    )
                }
                state.account?.let {
                    Text(
                        it.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        QualityIndicator(
            quality = state.quality,
            onClick = { onIntent(CallIntent.ToggleStatistics) },
            container = Color.Transparent,
        )
    }
}

/**
 * One banner at a time, the most pressing first: camera blocked, weak connection, the other side's
 * video.
 *
 * Frosted over [behind] when given; solid otherwise.
 */
@Composable
internal fun CallBanners(
    state: CallUiState,
    onIntent: (CallIntent) -> Unit,
    actions: CallActions,
    behind: BlurSource?,
) {
    val call = state.call ?: return
    val blocked = call.cameraBlocked.takeIf { !call.isOver }
    val banner =
        when {
            blocked != null -> Banner.CameraBlocked
            state.weakConnection -> Banner.Weak
            state.remoteTurnedOnVideo -> Banner.RemoteVideo
            else -> null
        }
    val fade = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    AnimatedContent(
        targetState = banner,
        transitionSpec = { fadeIn(fade) togetherWith fadeOut(fade) },
        label = "CallBanner",
    ) { shown ->
        when (shown) {
            null -> Unit
            Banner.CameraBlocked ->
                BannerCard(
                    icon = Icons.Rounded.VideocamOff,
                    text = blocked?.text().orEmpty(),
                    detail = blocked?.detail,
                    action = stringResource(R.string.call_open_settings),
                    onAction = actions.openAppSettings,
                    onDismiss = null,
                    behind = behind,
                )
            Banner.Weak ->
                BannerCard(
                    icon = Icons.Rounded.NetworkCheck,
                    text = stringResource(R.string.call_weak_connection),
                    detail = null,
                    action = stringResource(R.string.call_turn_off_video),
                    onAction = { onIntent(CallIntent.TurnOffVideo) },
                    onDismiss = { onIntent(CallIntent.DismissBanner) },
                    behind = behind,
                )
            Banner.RemoteVideo ->
                BannerCard(
                    icon = Icons.Rounded.Videocam,
                    text = stringResource(R.string.call_remote_turned_on_video, call.title),
                    detail = null,
                    action = stringResource(R.string.call_camera_on),
                    onAction = { actions.camera(true) },
                    onDismiss = { onIntent(CallIntent.DismissBanner) },
                    behind = behind,
                )
        }
    }
}

private enum class Banner {
    CameraBlocked,
    Weak,
    RemoteVideo,
}

@Composable
private fun BannerCard(
    icon: ImageVector,
    text: String,
    detail: String?,
    action: String,
    onAction: () -> Unit,
    onDismiss: (() -> Unit)?,
    behind: BlurSource?,
) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    val surface =
        if (behind != null) Modifier.frosted(behind, colors.surfaceContainerHigh, shape)
        else Modifier.clip(shape).background(colors.secondaryContainer)
    val content = if (behind != null) colors.onSurface else colors.onSecondaryContainer
    CompositionLocalProvider(LocalContentColor provides content) {
        Row(
            modifier =
                Modifier.padding(top = 8.dp)
                    .then(surface)
                    .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, contentDescription = null)
            Column(Modifier.weight(1f, fill = false)) {
                Text(text, style = MaterialTheme.typography.bodyMedium)
                detail?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = SonaTheme.typography.monospace,
                        color = if (behind != null) colors.onSurfaceVariant else content,
                    )
                }
            }
            TextButton(onClick = onAction) { Text(action) }
            onDismiss?.let {
                IconButton(onClick = it) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.call_dismiss),
                    )
                }
            }
        }
    }
}

/**
 * The other side: their mark on a Material shape that turns while it rings, name and status. Sized
 * to the room there is, so a short window or a large font shrinks it rather than scrolls it.
 */
@Composable
private fun CallerStage(call: Call) {
    val ringing = call.state == CallState.Incoming || call.state == CallState.RingingRemote
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val roomy = maxHeight >= RoomyHeight
        val wanted = if (call.state == CallState.Active || call.isOver) 128.dp else 168.dp
        val size by
            animateDpAsState(
                targetValue = minOf(wanted, maxHeight * MarkHeightShare),
                animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                label = "CallerSize",
            )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CallerMark(call.title, size = size, ringing = ringing, ended = call.isOver)
            Spacer(Modifier.size(if (roomy) 24.dp else 12.dp))
            Text(
                call.title,
                style =
                    if (roomy) MaterialTheme.typography.displaySmall
                    else MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (roomy) {
                Text(
                    call.remote.uri,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = SonaTheme.typography.monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.size(if (roomy) 12.dp else 4.dp))
            Status(call)
        }
    }
}

/**
 * The first letter of [title] on a Material shape, animated while [ringing]. The animation is read
 * while drawing, so a frame never recomposes.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CallerMark(title: String, size: Dp, ringing: Boolean, ended: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val transition = rememberInfiniteTransition(label = "CallerShape")
    val rotation =
        transition.animateFloat(
            0f,
            360f,
            infiniteRepeatable(tween(12_000, easing = LinearEasing)),
            label = "Rotation",
        )
    val breath =
        transition.animateFloat(
            0.94f,
            1.04f,
            infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "Breath",
        )
    Box(contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(size)
                .graphicsLayer {
                    if (ringing) {
                        rotationZ = rotation.value
                        scaleX = breath.value
                        scaleY = breath.value
                    }
                }
                .clip(MaterialShapes.Cookie9Sided.toShape())
                .background(if (ended) colors.surfaceContainerHighest else colors.primaryContainer),
        )
        Text(
            title.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "#",
            style =
                if (size < 96.dp) MaterialTheme.typography.headlineMedium
                else MaterialTheme.typography.displayMedium,
            color = colors.onPrimaryContainer,
        )
    }
}

/** What is happening, in words; `null` while the call is up (the timer says it). */
@Composable
internal fun Call.statusWords(): String? =
    when (val state = state) {
        CallState.Dialing -> stringResource(R.string.call_calling)
        CallState.RingingRemote -> stringResource(R.string.call_ringing)
        CallState.Incoming ->
            stringResource(
                if (videoOffered) R.string.call_incoming_video else R.string.call_incoming,
            )
        CallState.OnHold -> stringResource(R.string.call_on_hold)
        CallState.HeldByRemote -> stringResource(R.string.call_held_by, title)
        CallState.Active -> null
        is CallState.Ended -> state.reason.sentence(remote.user ?: title)
    }

/** What is happening, in words: spoken by TalkBack as it changes (the timer is not). */
@Composable
private fun Status(call: Call) {
    val colors = MaterialTheme.colorScheme
    val ended = call.state as? CallState.Ended
    val text = call.statusWords()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (text != null) {
            Text(
                text,
                style = MaterialTheme.typography.titleMedium,
                color =
                    if (ended != null && ended.reason.isFailure) colors.error else colors.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        } else {
            Timer(call.connectedAt)
        }
        ended?.reason?.status?.let {
            Text(
                it.toString(),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = SonaTheme.typography.monospace,
                color = colors.onSurfaceVariant,
            )
        }
        call.media
            ?.takeIf { call.state == CallState.Active }
            ?.let {
                Text(
                    it.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            }
    }
}

@Composable
internal fun Timer(connectedAt: Long?, style: TextStyle = MaterialTheme.typography.titleLarge) {
    val elapsed by
        produceState(0L, connectedAt) {
            while (connectedAt != null) {
                value = (System.currentTimeMillis() - connectedAt) / 1000
                delay(1000.milliseconds)
            }
        }
    Text(
        "%d:%02d".format(elapsed / 60, elapsed % 60),
        style = style,
        fontFamily = SonaTheme.typography.monospace,
    )
}

/**
 * Answer and decline; for a call that offers video, *Answer with video* beside *Answer audio only*
 * (the other side is still seen, this side's camera stays off).
 */
@Composable
private fun IncomingActions(
    otherInProgress: Boolean,
    offersVideo: Boolean,
    onAnswer: () -> Unit,
    onAnswerWithVideo: () -> Unit,
    onDecline: () -> Unit,
    vertical: Boolean = false,
) {
    val size =
        if (offersVideo || vertical) IconButtonDefaults.largeContainerSize()
        else IconButtonDefaults.extraLargeContainerSize()
    val buttons: @Composable () -> Unit = {
        BigAction(
            icon = Icons.Rounded.CallEnd,
            label = stringResource(R.string.call_decline),
            container = MaterialTheme.colorScheme.errorContainer,
            content = MaterialTheme.colorScheme.onErrorContainer,
            size = size,
            onClick = onDecline,
        )
        if (offersVideo) {
            BigAction(
                icon = Icons.Rounded.Call,
                label = stringResource(R.string.call_answer_audio_only),
                container = MaterialTheme.colorScheme.secondaryContainer,
                content = MaterialTheme.colorScheme.onSecondaryContainer,
                size = size,
                onClick = onAnswer,
            )
            BigAction(
                icon = Icons.Rounded.Videocam,
                label = stringResource(R.string.call_answer_video),
                container = MaterialTheme.colorScheme.primary,
                content = MaterialTheme.colorScheme.onPrimary,
                size = size,
                onClick = onAnswerWithVideo,
            )
        } else {
            BigAction(
                icon = Icons.Rounded.Call,
                label =
                    stringResource(
                        if (otherInProgress) R.string.call_hold_and_answer
                        else R.string.call_answer,
                    ),
                container = MaterialTheme.colorScheme.primary,
                content = MaterialTheme.colorScheme.onPrimary,
                size = size,
                onClick = onAnswer,
            )
        }
    }
    if (vertical) {
        Column(
            modifier = Modifier.fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            buttons()
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Top,
        ) {
            buttons()
        }
    }
}

@Composable
private fun BigAction(
    icon: ImageVector,
    label: String,
    container: Color,
    content: Color,
    size: androidx.compose.ui.unit.DpSize,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.widthIn(max = size.width + 24.dp),
    ) {
        FilledIconButton(
            onClick = onClick,
            shapes = IconButtonDefaults.shapes(),
            colors =
                IconButtonDefaults.filledIconButtonColors(
                    containerColor = container,
                    contentColor = content,
                ),
            modifier = Modifier.size(size),
        ) {
            Icon(
                icon,
                contentDescription = label,
                modifier = Modifier.size(IconButtonDefaults.largeIconSize),
            )
        }
        Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/**
 * Turns the screen off when held to the ear, during an active call on the earpiece: never on the
 * speaker or a headset, where the screen is what the user looks at.
 */
@SuppressLint("WakelockTimeout")
@Composable
private fun ProximityLock(active: Boolean) {
    val context = LocalContext.current
    DisposableEffect(active) {
        val power = context.getSystemService(PowerManager::class.java)
        val lock =
            if (
                active &&
                    power.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)
            )
                power
                    .newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "sona:proximity")
                    .apply { acquire() }
            else null
        onDispose { lock?.takeIf { it.isHeld }?.release() }
    }
}

/**
 * Keeps the screen on while a call is shown: its controls stay one touch away, and the phone does
 * not lock under a call on the speaker. At the ear the proximity sensor still turns it off. Found
 * on a phone, which slept and locked thirty seconds into a call.
 */
@Composable
private fun KeepScreenOn(active: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, active) {
        view.keepScreenOn = active
        onDispose { view.keepScreenOn = false }
    }
}

/**
 * Reports the display's rotation in degrees. It takes a [DisplayManager] listener: a half turn (90
 * to 270) changes no configuration.
 */
@Composable
private fun DisplayRotation(onRotation: (Int) -> Unit) {
    val view = LocalView.current
    val report by rememberUpdatedState(onRotation)
    DisposableEffect(view) {
        val displays = view.context.getSystemService(DisplayManager::class.java)
        fun current() {
            val display = view.display ?: return
            report(display.rotation * QUARTER_TURN)
        }
        val listener =
            object : DisplayManager.DisplayListener {
                override fun onDisplayAdded(displayId: Int) = Unit

                override fun onDisplayRemoved(displayId: Int) = Unit

                override fun onDisplayChanged(displayId: Int) {
                    if (displayId == view.display?.displayId) current()
                }
            }
        displays.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        current()
        onDispose { displays.unregisterDisplayListener(listener) }
    }
}

private const val QUARTER_TURN = 90

/** Opacity of the surface over the preview behind an incoming video call. */
private const val BackdropVeil = 0.6f

/** The middle's new content grows in from this scale. */
private const val MiddleEnterScale = 0.92f

/** Below this height the caller's mark, name and status are drawn smaller. */
private val RoomyHeight = 360.dp

/** The caller's mark takes at most this share of the stage's height. */
private const val MarkHeightShare = 0.4f

/** An ended call's reason in a sentence; [who] is the other side's extension or name. */
@Composable
private fun EndReason.sentence(who: String): String =
    when (this) {
        is EndReason.HungUp -> stringResource(R.string.end_hung_up)
        EndReason.Missed -> stringResource(R.string.end_missed)
        EndReason.Cancelled -> stringResource(R.string.end_cancelled)
        EndReason.EndedAtOnce -> stringResource(R.string.end_at_once, who)
        is EndReason.Busy -> stringResource(R.string.end_busy, who)
        is EndReason.Declined -> stringResource(R.string.end_declined, who)
        is EndReason.Unavailable -> stringResource(R.string.end_unavailable, who)
        is EndReason.NotFound -> stringResource(R.string.end_not_found, who)
        is EndReason.NoAnswer -> stringResource(R.string.end_no_answer)
        is EndReason.Unauthorized -> stringResource(R.string.end_unauthorized)
        is EndReason.NoCommonMedia -> stringResource(R.string.end_no_common_media)
        is EndReason.ServerUnavailable -> stringResource(R.string.end_server_unavailable)
        is EndReason.MediaLost -> stringResource(R.string.end_media_lost)
        is EndReason.Failed -> stringResource(R.string.end_failed)
    }

private val EndReason.isFailure: Boolean
    get() = this !is EndReason.HungUp && this != EndReason.Cancelled && this != EndReason.Missed

private fun Context.has(permission: String): Boolean =
    checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

/** What a call needs: the microphone, and on Android 13+ notifications to ring and show it. */
fun callPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
    else arrayOf(Manifest.permission.RECORD_AUDIO)

internal fun videoCallPermissions(): Array<String> = callPermissions() + Manifest.permission.CAMERA
