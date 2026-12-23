/*
 * Copyright (C) 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.google.jetpackcamera.ui.components.capture

import android.content.ContentResolver
import android.content.pm.ActivityInfo
import android.icu.text.MessageFormat
import android.os.Build
import android.util.Log
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.annotation.VisibleForTesting
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.DynamicRange as CXDynamicRange
import androidx.camera.core.SurfaceRequest
import androidx.camera.viewfinder.compose.CoordinateTransformer
import androidx.camera.viewfinder.compose.MutableCoordinateTransformer
import androidx.camera.viewfinder.core.ImplementationMode
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutExpo
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.sp
import com.google.jetpackcamera.core.camera.VideoRecordingState
import com.google.jetpackcamera.model.AspectRatio
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.model.DeviceRotation
import com.google.jetpackcamera.model.LensFacing
import com.google.jetpackcamera.model.StabilizationMode
import com.google.jetpackcamera.model.VideoQuality
import com.google.jetpackcamera.ui.components.capture.layout.LocalCameraLayoutSolution
import com.google.jetpackcamera.ui.controller.SnackBarController
import com.google.jetpackcamera.ui.uistate.CustomSnackbarVisuals
import com.google.jetpackcamera.ui.uistate.DisableRationale
import com.google.jetpackcamera.ui.uistate.SingleSelectableUiState
import com.google.jetpackcamera.ui.uistate.SnackbarData
import com.google.jetpackcamera.ui.uistate.capture.AspectRatioUiState
import com.google.jetpackcamera.ui.uistate.capture.AudioUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureModeToggleUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureModeToggleUiState.Unavailable.findSelectableStateFor
import com.google.jetpackcamera.ui.uistate.capture.CaptureModeToggleUiState.Unavailable.isCaptureModeSelectable
import com.google.jetpackcamera.ui.uistate.capture.CaptureSubModeIndicatorUiState
import com.google.jetpackcamera.ui.uistate.capture.ElapsedTimeUiState
import com.google.jetpackcamera.ui.uistate.capture.FlipLensUiState
import com.google.jetpackcamera.ui.uistate.capture.FocusMeteringUiState
import com.google.jetpackcamera.ui.uistate.capture.StabilizationUiState
import com.google.jetpackcamera.ui.uistate.capture.compound.PreviewDisplayUiState
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion

private const val TAG = "CaptureScreenComponents"
private val LOADING_SPINNER_SIZE = 40.dp
private const val LOADING_SPINNER_STATIC_PROGRESS = 0.75f
private val ViewfinderCornerRadius = 16.dp
private val ViewfinderMinTouchTargetSize = 48.dp

@VisibleForTesting
internal val PreviewBlinkAlphaProviderKey =
    SemanticsPropertyKey<() -> Float>("PreviewBlinkAlphaProvider")

private val SnackbarMinHeight = 48.dp
private val SnackbarHorizontalMargin = 16.dp
private val SnackbarVerticalMargin = 8.dp
private val SnackbarStartPadding = 12.dp
private val SnackbarEndPaddingTextOnly = 16.dp
private val SnackbarEndPaddingAction = 8.dp
private val SnackbarVerticalPadding = 12.dp
private val SnackbarIconSize = 24.dp
private val SnackbarIconToTextSpacing = 10.dp
private val SnackbarTextToActionSpacing = 8.dp
private val SnackbarElevation = 6.dp
private val CameraControlIconButtonSize = 40.dp

/**
 * A circular icon button styled for camera overlay controls.
 *
 * The container color automatically adapts to viewfinder overlap via
 * [LocalCameraControlBackgroundStyle].
 *
 * @param onClick callback invoked when this button is clicked.
 * @param modifier the [Modifier] to be applied to this button.
 * @param enabled controls the enabled state of this button.
 * @param content the icon content to display inside the button.
 */
@Composable
fun CameraControlIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val backgroundStyle = LocalCameraControlBackgroundStyle.current
    FilledIconButton(
        onClick = onClick,
        modifier = modifier.size(CameraControlIconButtonSize),
        enabled = enabled,
        shape = CircleShape,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = backgroundStyle.containerColor,
            contentColor = Color.White,
            disabledContainerColor = backgroundStyle.disabledContainerColor,
            disabledContentColor = Color.White.copy(alpha = 0.38f)
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .animateToUpright(),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}

/**
 * A custom [SnackbarHost] that displays snackbars with a rounded shape and a leading status icon.
 *
 * @param snackbarHostState the [SnackbarHostState] for the host.
 * @param modifier the modifier for this component.
 */
@Composable
fun PillSnackbarHost(snackbarHostState: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(
        hostState = snackbarHostState,
        modifier = modifier.testTag(SNACKBAR_NODE_TAG)
    ) { data ->
        PillSnackbar(
            visuals = data.visuals,
            onAction = data::performAction,
            onDismiss = data::dismiss,
            modifier = Modifier.padding(
                horizontal = SnackbarHorizontalMargin,
                vertical = SnackbarVerticalMargin
            )
        )
    }
}

@Composable
internal fun PillSnackbar(
    visuals: SnackbarVisuals,
    onAction: () -> Unit = {},
    onDismiss: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isError = (visuals as? CustomSnackbarVisuals)?.isError ?: false
    val containerColor = if (isError) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.inverseSurface
    }
    val contentColor = if (isError) {
        MaterialTheme.colorScheme.onError
    } else {
        MaterialTheme.colorScheme.inverseOnSurface
    }
    val endPadding = when {
        visuals.withDismissAction -> 0.dp
        visuals.actionLabel != null -> SnackbarEndPaddingAction
        else -> SnackbarEndPaddingTextOnly
    }

    Surface(
        modifier = modifier.heightIn(min = SnackbarMinHeight),
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        shadowElevation = SnackbarElevation
    ) {
        Row(
            modifier = Modifier.padding(start = SnackbarStartPadding, end = endPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(
                        top = SnackbarVerticalPadding,
                        bottom = SnackbarVerticalPadding,
                        end = if (visuals.actionLabel != null) SnackbarTextToActionSpacing else 0.dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SnackbarIconToTextSpacing)
            ) {
                Icon(
                    painter = painterResource(
                        if (isError) R.drawable.ic_error_filled else R.drawable.ic_info_filled
                    ),
                    contentDescription = null,
                    modifier = Modifier.size(SnackbarIconSize)
                )
                Text(
                    text = visuals.message,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            visuals.actionLabel?.let { label ->
                TextButton(
                    onClick = onAction,
                    colors = ButtonDefaults.textButtonColors(contentColor = contentColor)
                ) {
                    Text(text = label)
                }
            }
            if (visuals.withDismissAction) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(
                            R.string.snackbar_dismiss_content_description
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewPillSnackbar(
    message: String,
    isError: Boolean = true,
    withDismissAction: Boolean = false,
    actionLabel: String? = null,
    modifier: Modifier = Modifier
) {
    MaterialTheme(colorScheme = darkColorScheme()) {
        PillSnackbar(
            visuals = CustomSnackbarVisuals(
                message = message,
                actionLabel = actionLabel,
                withDismissAction = withDismissAction,
                duration = SnackbarDuration.Short,
                isError = isError
            ),
            modifier = modifier.padding(
                horizontal = SnackbarHorizontalMargin,
                vertical = SnackbarVerticalMargin
            )
        )
    }
}

@Preview
@Composable
internal fun PillSnackbarErrorMessageOnlyPreview() {
    PreviewPillSnackbar(
        message = "Image capture failed",
        isError = true,
        withDismissAction = false
    )
}

@Preview
@Composable
internal fun PillSnackbarErrorWithDismissPreview() {
    PreviewPillSnackbar(
        message = "Image capture failed",
        isError = true,
        withDismissAction = true
    )
}

@Preview
@Composable
internal fun PillSnackbarErrorWithActionPreview() {
    PreviewPillSnackbar(
        message = "Image capture failed",
        isError = true,
        withDismissAction = false,
        actionLabel = "Retry"
    )
}

@Preview
@Composable
internal fun PillSnackbarInfoWithDismissPreview() {
    PreviewPillSnackbar(
        message = "Image saved",
        isError = false,
        withDismissAction = true
    )
}

@Preview(widthDp = 412)
@Composable
internal fun PillSnackbarLongMessagePreview() {
    PreviewPillSnackbar(
        message = "An error occurred when running low light boost and the message is very long " +
            "so it wraps across two lines before truncating with an ellipsis.",
        isError = true,
        withDismissAction = true
    )
}

@Preview(locale = "ar")
@Composable
internal fun PillSnackbarRtlPreview() {
    PreviewPillSnackbar(
        message = "Image capture failed",
        isError = true,
        withDismissAction = true
    )
}

@Preview(fontScale = 2f, widthDp = 412)
@Composable
internal fun PillSnackbarLargeFontPreview() {
    PreviewPillSnackbar(
        message = "Image capture failed",
        isError = true,
        withDismissAction = true
    )
}
private const val BLINK_TIME = 100L
private val TAP_TO_FOCUS_INDICATOR_SIZE = 56.dp
private const val FOCUS_INDICATOR_FAILURE_DELAY = 500L
private val FOCUS_INDICATOR_BORDER_WIDTH = 2.dp

private const val FOCUS_PULSE_DURATION_MILLIS = 400
private const val FOCUS_ANIMATION_DURATION_MILLIS = 300
private const val FOCUS_PULSE_MIN_ALPHA = 0.75f
private const val FOCUS_LOCKED_ALPHA = 0.5f
private const val FOCUS_FAILURE_ALPHA = 1.0f
private const val FOCUS_LOCKED_SCALE = 0.8f
private const val FOCUS_BURST_SCALE = 1.5f

/**
 * A composable that displays the elapsed time of a video recording formatted as minutes and seconds.
 * This text is only visible during an active recording.
 *
 * @param modifier the modifier for this component.
 * @param elapsedTimeUiStateProvider the provider for [ElapsedTimeUiState] for this component.
 */
@Composable
fun ElapsedTimeText(
    modifier: Modifier = Modifier,
    elapsedTimeUiStateProvider: () -> ElapsedTimeUiState
) {
    val state = elapsedTimeUiStateProvider()
    if (state is ElapsedTimeUiState.Enabled) {
        val elapsedSeconds = state.elapsedTimeNanos.nanoseconds.inWholeSeconds
        val minutes = elapsedSeconds / 60
        val seconds = elapsedSeconds % 60
        val formatRes = if (state.isPaused) {
            R.string.elapsed_time_format_paused
        } else {
            R.string.elapsed_time_format
        }
        val format = stringResource(formatRes)
        val formattedTime = remember(elapsedSeconds, format) {
            format.format(minutes, seconds)
        }
        val minutesInt = minutes.toInt()
        val secondsInt = seconds.toInt()
        val minutesText = MessageFormat.format(
            stringResource(R.string.elapsed_time_accessibility_minutes),
            mapOf("count" to minutesInt)
        )
        val secondsText = MessageFormat.format(
            stringResource(R.string.elapsed_time_accessibility_seconds),
            mapOf("count" to secondsInt)
        )
        val accessibilityRes = if (state.isPaused) {
            R.string.elapsed_time_accessibility_paused
        } else {
            R.string.elapsed_time_accessibility_recording
        }
        val accessibilityText = stringResource(accessibilityRes, minutesText, secondsText)
        Box(
            modifier = modifier
                .testTag(ELAPSED_TIME_TAG)
                .semantics(mergeDescendants = true) {
                    contentDescription = accessibilityText
                }
                .defaultMinSize(minWidth = 72.dp, minHeight = 32.dp)
                .background(color = CaptureTokens.RecordingRed, shape = CircleShape)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = formattedTime,
                textAlign = TextAlign.Center,
                color = Color.White,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    letterSpacing = 0.sp
                )
            )
        }
    }
}

/**
 * A toggle button that allows the user to pause and resume video recording.
 *
 * The button's icon changes to reflect the current recording state: a pause icon is shown when
 * recording is active, and a play icon is shown when the recording is paused. This component is only
 * visible when a video recording is in progress.
 *
 * @param modifier the modifier for this component.
 * @param onSetPause the callback invoked when the button is tapped.
 * @param size the size of the button.
 * @param currentRecordingStateProvider the provider for the current recording state.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PauseResumeToggleButton(
    modifier: Modifier = Modifier,
    onSetPause: (Boolean) -> Unit,
    size: Dp = ButtonDefaults.MediumContainerHeight,
    currentRecordingStateProvider: () -> VideoRecordingState
) {
    val currentRecordingState = currentRecordingStateProvider()
    if (currentRecordingState is VideoRecordingState.Active) {
        FilledIconToggleButton(
            checked = currentRecordingState is VideoRecordingState.Active.Recording,
            onCheckedChange = {
                onSetPause(
                    currentRecordingState !is VideoRecordingState.Active.Paused
                )
            },
            modifier = modifier.size(size)
        ) {
            Icon(
                modifier = Modifier
                    .size(ButtonDefaults.MediumIconSize)
                    .animateToUpright(),
                painter = when (currentRecordingState) {
                    is VideoRecordingState.Active.Recording -> painterResource(R.drawable.ic_pause)
                    is VideoRecordingState.Active.Paused -> painterResource(
                        R.drawable.ic_play_arrow
                    )
                },
                contentDescription = stringResource(id = R.string.pause_resume_button_description)
            )
        }
    }
}

/**
 * A toggle button that allows the user to mute and unmute the microphone during video recording.
 *
 * When audio is enabled, the button displays a pulsing animation that visualizes the captured
 * audio amplitude, providing real-time feedback. The icon switches between a microphone and a
 * microphone-off symbol to indicate the current state.
 *
 * @param modifier the modifier for this component.
 * @param buttonSize the size of the button.
 * @param audioUiState the [AudioUiState] that determines the button's appearance and enabled status.
 * @param onToggleAudio the callback invoked when the button is tapped.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AmplitudeToggleButton(
    modifier: Modifier = Modifier,
    buttonSize: Dp = ButtonDefaults.MediumContainerHeight,
    audioUiState: AudioUiState,
    onToggleAudio: () -> Unit
) {
    val currentUiState = rememberUpdatedState(audioUiState)
    val microphoneMutedDescription = stringResource(R.string.microphone_muted)
    val microphoneOnDescription = stringResource(R.string.microphone_on)

    // Tweak the multiplier to amplitude to adjust the visualizer sensitivity
    val disableAnimations = LocalDisableAnimations.current
    val animatedAudioAlpha by animateFloatAsState(
        targetValue = if (disableAnimations) {
            1f
        } else {
            EaseOutExpo.transform((currentUiState.value.amplitude.toFloat()).coerceIn(0f, 1f))
        },
        animationSpec = if (disableAnimations) snap() else tween(),
        label = "AudioAnimation"
    )
    Box(contentAlignment = Alignment.Center) {
        FilledIconToggleButton(
            modifier = modifier
                .size(buttonSize)
                .testTag(AUDIO_INPUT_TOGGLE)
                .semantics {
                    stateDescription = if (audioUiState is AudioUiState.Enabled.On) {
                        microphoneOnDescription
                    } else {
                        microphoneMutedDescription
                    }
                    audioState = when (audioUiState) {
                        is AudioUiState.Disabled,
                        AudioUiState.Enabled.Mute -> AudioInputState.OFF
                        is AudioUiState.Enabled.On -> {
                            if (audioUiState.isAudioStreamActive || audioUiState.amplitude > 0.0) {
                                AudioInputState.INCOMING
                            } else {
                                AudioInputState.READY
                            }
                        }
                    }
                }
                .drawBehind {
                    if (audioUiState is AudioUiState.Enabled.On) {
                        drawCircle(
                            color = Color.White,
                            radius = size.width * .55f,
                            alpha = animatedAudioAlpha // Animate alpha for a pulsing effect
                        )
                    }
                },
            checked = audioUiState is AudioUiState.Enabled.On,
            onCheckedChange = { onToggleAudio() },
            // todo shapes
            enabled = audioUiState is AudioUiState.Enabled
        ) {
            Icon(
                modifier = Modifier
                    .size(ButtonDefaults.MediumIconSize)
                    .animateToUpright(),
                painter = if (currentUiState.value is AudioUiState.Enabled.On) {
                    painterResource(R.drawable.ic_mic)
                } else {
                    painterResource(R.drawable.ic_mic_off)
                },
                contentDescription = stringResource(id = R.string.audio_visualizer_icon_description)
            )
        }
    }
}

/**
 * A toggle switch that allows the user to switch between image and video capture modes.
 *
 * This component visually represents the selected mode with distinct icons for photo and video.
 * It is only enabled when both capture modes are available to the camera and
 * [CaptureModeToggleUiState.Available.isEnabled] is `true`. The track color is
 * determined by [LocalCameraControlBackgroundStyle], so that the toggle remains legible when drawn
 * over the viewfinder.
 *
 * In [Orientation.Vertical], Photo sits at the top and Video sits at the bottom with a downward
 * drag to switch to video, and this top-to-bottom order is not inverted in RTL.
 *
 * @param uiState the [CaptureModeToggleUiState.Available] for this component.
 * @param onChangeCaptureMode the callback for changing the capture mode.
 * @param onToggleWhenDisabled optional callback invoked with the [DisableRationale] when the user
 *   activates the toggle while disabled; when `null` or when no rationale exists, the disabled
 *   toggle is inert and non-focusable.
 * @param modifier the modifier for this component.
 * @param orientation the primary axis of the toggle track and drag gesture.
 * @param controlSize the track size variant; any size other than [ControlSize.Standard] uses the
 *   mini track (`92x48.dp` or `48x92.dp`).
 * @param iconRotationDegrees provider for clockwise rotation in degrees applied around each
 *   icon's center in the draw phase. Defaults to reading [LocalGravityRotationState].
 */
// TODO: Confirm final vertical ordering with UX.
@Composable
fun CaptureModeToggleButton(
    uiState: CaptureModeToggleUiState.Available,
    onChangeCaptureMode: (CaptureMode) -> Unit,
    onToggleWhenDisabled: ((DisableRationale) -> Unit)? = null,
    modifier: Modifier = Modifier,
    orientation: Orientation = Orientation.Horizontal,
    controlSize: ControlSize = ControlSize.Standard,
    iconRotationDegrees: () -> Float = rememberGravityRotationProvider()
) {
    // Captures image (start/top), else captures video (end/bottom).
    val toggleState = remember(uiState.selectedCaptureMode) {
        when (uiState.selectedCaptureMode) {
            CaptureMode.IMAGE_ONLY, CaptureMode.STANDARD -> false
            CaptureMode.VIDEO_ONLY -> true
        }
    }

    val enabled =
        uiState.isEnabled &&
            uiState.isCaptureModeSelectable(CaptureMode.VIDEO_ONLY) &&
            uiState.isCaptureModeSelectable(
                CaptureMode.IMAGE_ONLY
            ) && uiState.selectedCaptureMode != CaptureMode.STANDARD

    val currentOnToggleWhenDisabled by rememberUpdatedState(onToggleWhenDisabled)
    // A toggle that is disabled as a whole has no per-mode rationale to explain.
    val disabledReason: DisableRationale? = if (!enabled && uiState.isEnabled) {
        (
            uiState.findSelectableStateFor(CaptureMode.VIDEO_ONLY) as?
                SingleSelectableUiState.Disabled<CaptureMode>
            )?.disabledReason
            ?: (
                uiState.findSelectableStateFor(CaptureMode.IMAGE_ONLY) as?
                    SingleSelectableUiState.Disabled<CaptureMode>
                )?.disabledReason
    } else {
        null
    }
    val hasDisabledRationaleAction =
        !enabled && disabledReason != null && onToggleWhenDisabled != null
    val onClickLabel = when {
        enabled && !toggleState ->
            stringResource(id = R.string.capture_mode_action_switch_to_video)
        enabled && toggleState ->
            stringResource(id = R.string.capture_mode_action_switch_to_photo)
        hasDisabledRationaleAction ->
            stringResource(id = R.string.capture_mode_action_explain_unavailable)
        else -> null
    }

    ToggleSwitch(
        modifier = modifier.testTag(CAPTURE_MODE_TOGGLE_BUTTON),
        // The track keeps its color when disabled; ToggleSwitch dims the thumb and icons instead.
        trackColor = LocalCameraControlBackgroundStyle.current.containerColor,
        checked = toggleState,
        onCheckedChange = { isChecked ->
            val newCaptureMode = if (isChecked) CaptureMode.VIDEO_ONLY else CaptureMode.IMAGE_ONLY
            onChangeCaptureMode(newCaptureMode)
        },
        onToggleWhenDisabled = if (hasDisabledRationaleAction) {
            { currentOnToggleWhenDisabled?.invoke(disabledReason) }
        } else {
            null
        },
        enabled = enabled,
        orientation = orientation,
        controlSize = controlSize,
        iconRotationDegrees = iconRotationDegrees,
        startIcon = if (uiState.selectedCaptureMode ==
            CaptureMode.IMAGE_ONLY
        ) {
            R.drawable.ic_camera_alt_filled
        } else {
            R.drawable.ic_camera_alt_outline
        },
        endIcon = if (uiState.selectedCaptureMode ==
            CaptureMode.VIDEO_ONLY
        ) {
            R.drawable.ic_videocam_filled
        } else {
            R.drawable.ic_videocam_outline
        },
        contentDescription = stringResource(id = R.string.capture_mode_toggle_content_description),
        onClickLabel = onClickLabel,
        startIconDescription = if (enabled) {
            stringResource(id = R.string.capture_mode_image_capture_content_description)
        } else {
            stringResource(id = R.string.capture_mode_image_capture_content_description_disabled)
        },
        endIconDescription = if (enabled) {
            stringResource(id = R.string.capture_mode_video_recording_content_description)
        } else {
            stringResource(id = R.string.capture_mode_video_recording_content_description_disabled)
        }
    )
}

/**
 * A composable that displays a snackbar message to the user, with an optional action button
 * and a mandatory close button for dismissal.
 *
 * @param modifier the modifier for this component.
 * @param snackbarToShow the [SnackbarData] to show.
 * @param snackbarHostState the [SnackbarHostState] for this component.
 * @param snackBarController the [SnackBarController] for this component.
 */
@Composable
fun TestableSnackbar(
    modifier: Modifier = Modifier,
    snackbarToShow: SnackbarData,
    snackbarHostState: SnackbarHostState,
    snackBarController: SnackBarController
) {
    Box(
        // box seems to need to have some size to be detected by UiAutomator
        modifier = modifier
            .size(20.dp)
    ) {
        val message = stringResource(id = snackbarToShow.stringResource)
        val actionLabel = snackbarToShow.actionLabelRes?.let { stringResource(id = it) }
        LaunchedEffect(snackbarToShow) {
            Log.d(TAG, "Snackbar Displayed with message: $message")
            try {
                // Convert SnackbarData into SnackbarVisuals so SnackbarHost can receive it
                val visuals = CustomSnackbarVisuals(
                    message = message,
                    actionLabel = actionLabel,
                    withDismissAction = snackbarToShow.withDismissAction,
                    duration = snackbarToShow.duration,
                    isError = snackbarToShow.isError
                )

                val result = snackbarHostState.showSnackbar(visuals)

                when (result) {
                    SnackbarResult.ActionPerformed,
                    SnackbarResult.Dismissed -> snackBarController.onSnackBarResult(
                        snackbarToShow.cookie
                    )
                }
            } catch (e: Exception) {
                // This is equivalent to dismissing the snackbar
                snackBarController.onSnackBarResult(snackbarToShow.cookie)
            }
        }
    }
}

@Composable
private fun DetectWindowColorModeChanges(
    surfaceRequest: SurfaceRequest,
    implementationMode: ImplementationMode,
    onRequestWindowColorMode: (Int) -> Unit
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val currentSurfaceRequest: SurfaceRequest by rememberUpdatedState(surfaceRequest)
        val currentImplementationMode: ImplementationMode by rememberUpdatedState(
            implementationMode
        )
        val currentOnRequestWindowColorMode: (Int) -> Unit by rememberUpdatedState(
            onRequestWindowColorMode
        )

        LaunchedEffect(Unit) {
            val colorModeSnapshotFlow =
                snapshotFlow {
                    Pair(
                        currentSurfaceRequest.dynamicRange,
                        currentImplementationMode
                    )
                }
                    .map { (dynamicRange, implMode) ->
                        val isSourceHdr = dynamicRange.encoding != CXDynamicRange.ENCODING_SDR
                        val destSupportsHdr = implMode == ImplementationMode.EXTERNAL
                        if (isSourceHdr && destSupportsHdr) {
                            ActivityInfo.COLOR_MODE_HDR
                        } else {
                            ActivityInfo.COLOR_MODE_DEFAULT
                        }
                    }.distinctUntilChanged()

            val callbackSnapshotFlow = snapshotFlow { currentOnRequestWindowColorMode }

            // Combine both flows so that we call the callback every time it changes or the
            // window color mode changes.
            // We'll also reset to default when this LaunchedEffect is disposed
            combine(colorModeSnapshotFlow, callbackSnapshotFlow) { colorMode, callback ->
                Pair(colorMode, callback)
            }.onCompletion {
                currentOnRequestWindowColorMode(ActivityInfo.COLOR_MODE_DEFAULT)
            }.collect { (colorMode, callback) ->
                callback(colorMode)
            }
        }
    }
}

/**
 * Synchronizes [reportedIsPreviewLandscape] with the live [currentWindowRotation] on the exact
 * composition frame a window rotation occurs, avoiding a frame mismatch while the camera session
 * asynchronously updates its reported orientation for the new rotation.
 *
 * When [reportedWindowRotation] is `null`, returns [reportedIsPreviewLandscape] unchanged.
 */
@VisibleForTesting
internal fun resolveEffectiveIsPreviewLandscape(
    reportedIsPreviewLandscape: Boolean?,
    reportedWindowRotation: DeviceRotation?,
    currentWindowRotation: DeviceRotation
): Boolean? {
    if (reportedIsPreviewLandscape == null || reportedWindowRotation == null) {
        return reportedIsPreviewLandscape
    }
    return if (reportedWindowRotation.isLandscape != currentWindowRotation.isLandscape) {
        !reportedIsPreviewLandscape
    } else {
        reportedIsPreviewLandscape
    }
}

/**
 * Calculates the fitted viewfinder dimensions inside the available container bounds while
 * preserving the target [aspectRatio] without cropping.
 *
 * When [isPreviewLandscape] is non-null, it directly selects the landscape (`true`) or portrait
 * (`false`) orientation of [aspectRatio] so the viewfinder container matches the active camera
 * preview stream orientation. Otherwise, when [useLandscapeAspectRatio] is `true` and [maxWidth]
 * strictly exceeds [maxHeight], the landscape orientation of [aspectRatio] (e.g., 4:3 instead of
 * 3:4) is used so wide containers frame horizontal camera output naturally; else the portrait
 * [AspectRatio.toFloat] ratio is preserved.
 *
 * @param maxWidth the maximum available container width.
 * @param maxHeight the maximum available container height.
 * @param aspectRatio the target [AspectRatio] for the preview.
 * @param useLandscapeAspectRatio whether to orient [aspectRatio] horizontally when [maxWidth]
 * exceeds [maxHeight] and [isPreviewLandscape] is `null`.
 * @param isPreviewLandscape explicit orientation of the active camera preview stream (`true` for
 * landscape, `false` for portrait), or `null` before the camera session reports it.
 * @return the fitted [DpSize], or [DpSize.Zero] if either bound is non-positive.
 */
@VisibleForTesting
internal fun calculateViewfinderSize(
    maxWidth: Dp,
    maxHeight: Dp,
    aspectRatio: AspectRatio,
    useLandscapeAspectRatio: Boolean,
    isPreviewLandscape: Boolean? = null
): DpSize {
    if (maxWidth <= 0.dp || maxHeight <= 0.dp) {
        return DpSize.Zero
    }
    val maxAspectRatio: Float = maxWidth / maxHeight
    val aspectRatioFloat: Float = when (isPreviewLandscape) {
        true -> aspectRatio.toLandscapeFloat()
        false -> aspectRatio.toFloat()
        null -> if (useLandscapeAspectRatio && maxWidth > maxHeight) {
            aspectRatio.toLandscapeFloat()
        } else {
            aspectRatio.toFloat()
        }
    }
    val shouldUseMaxWidth = maxAspectRatio <= aspectRatioFloat
    val width = if (shouldUseMaxWidth) maxWidth else maxHeight * aspectRatioFloat
    val height = if (!shouldUseMaxWidth) maxHeight else maxWidth / aspectRatioFloat
    return DpSize(width, height)
}

/**
 * A composable that displays the camera preview and handles user input gestures.
 *
 * This component is the core of the camera's UI, showing the live feed from the camera.
 * It supports several gestures:
 * - **Single Tap:** Triggers a tap-to-focus event at the tapped location.
 * - **Double Tap:** Flips the camera between front and back lenses.
 * - **Pinch Gesture:** Scales the camera's zoom level.
 *
 * Assistive technologies and hardware keyboards can also focus the center of the viewfinder via
 * its click semantics action or activation keys (`Enter`, `Space`, `DirectionCenter`).
 *
 * @param previewDisplayUiState the [PreviewDisplayUiState] for this component.
 * @param onTapToFocus the callback for tapping to focus.
 * @param onFlipCamera the callback for flipping the camera.
 * @param onScaleZoom the callback for scaling the zoom.
 * @param onRequestWindowColorMode the callback for requesting a window color mode.
 * @param surfaceRequest the [SurfaceRequest] for the preview.
 * @param focusMeteringUiState the [FocusMeteringUiState] for this component.
 * @param modifier the modifier for this component.
 * @param contentAlignment the alignment of the fitted viewfinder within the available bounds.
 * @param useLandscapeAspectRatio whether to orient the target [AspectRatio] horizontally
 * (e.g., 4:3 instead of 3:4) when the available container width exceeds its height.
 * @param showGrid whether to draw the composition grid selected in
 * [PreviewDisplayUiState.gridType]. The grid is drawn only once the preview surface is available.
 */
@Composable
fun PreviewDisplay(
    previewDisplayUiState: PreviewDisplayUiState,
    onTapToFocus: (x: Float, y: Float) -> Unit,
    onFlipCamera: () -> Unit,
    onScaleZoom: (Float) -> Unit,
    onRequestWindowColorMode: (Int) -> Unit,
    surfaceRequest: SurfaceRequest?,
    focusMeteringUiState: FocusMeteringUiState,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopCenter,
    useLandscapeAspectRatio: Boolean = true,
    showGrid: Boolean = true
) {
    val aspectRatio =
        (previewDisplayUiState.aspectRatioUiState as? AspectRatioUiState.Available)
            ?.selectedAspectRatio ?: AspectRatio.THREE_FOUR

    val currentOnTapToFocus by rememberUpdatedState(onTapToFocus)
    val currentOnFlipCamera by rememberUpdatedState(onFlipCamera)
    val currentOnScaleZoom by rememberUpdatedState(onScaleZoom)

    val transformableState = rememberTransformableState(
        onTransformation = { _, pinchZoomChange, _, _ ->
            currentOnScaleZoom(pinchZoomChange)
        }
    )

    val layoutSolution = LocalCameraLayoutSolution.current
    val compactCounterRotation = LocalCompactCounterRotation.current
    val windowRotation = LocalWindowRotation.current
    var imageVisible by remember { mutableStateOf(true) }
    val targetBoundsState = LocalOverlapTargetBounds.current

    val disableAnimations = LocalDisableAnimations.current
    val currentDisableAnimations by rememberUpdatedState(disableAnimations)
    val imageAlphaState = animateFloatAsState(
        targetValue = if (imageVisible || disableAnimations) 1f else 0f,
        animationSpec = if (disableAnimations) {
            snap()
        } else {
            tween(
                durationMillis = (BLINK_TIME / 2).toInt(),
                easing = LinearEasing
            )
        },
        label = "PreviewBlinkAlpha"
    )
    val blinkAlphaProvider = remember { { imageAlphaState.value } }
    val viewfinderShape = remember { RoundedCornerShape(ViewfinderCornerRadius) }

    LaunchedEffect(disableAnimations) {
        if (disableAnimations) {
            imageVisible = true
        }
    }

    LaunchedEffect(previewDisplayUiState.lastBlinkTimeStamp) {
        if (previewDisplayUiState.lastBlinkTimeStamp != 0L && !currentDisableAnimations) {
            imageVisible = false
            try {
                delay(BLINK_TIME)
            } finally {
                imageVisible = true
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = contentAlignment
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(
                modifier = Modifier
                    // Reports the top edge of the visible frame to CaptureScaffoldLayout, which
                    // anchors viewfinder-relative content to it.
                    .layout { measurable, constraints ->
                        val maxWidth = constraints.maxWidth.toDp()
                        val maxHeight = constraints.maxHeight.toDp()
                        val isPreviewLandscape = resolveEffectiveIsPreviewLandscape(
                            reportedIsPreviewLandscape = previewDisplayUiState.isPreviewLandscape,
                            reportedWindowRotation = previewDisplayUiState.previewWindowRotation,
                            currentWindowRotation = windowRotation
                        )
                        val isPortraitBounds = maxHeight >= maxWidth
                        val solvedBand = layoutSolution?.viewfinderBandFor(aspectRatio.toFloat())
                        if (solvedBand != null && isPortraitBounds && isPreviewLandscape != true) {
                            val topOffsetPx = solvedBand.top.roundToPx()
                                .coerceIn(0, constraints.maxHeight)
                            val widthPx = maxWidth.roundToPx().coerceIn(0, constraints.maxWidth)
                            val heightPx = solvedBand.height.roundToPx()
                                .coerceIn(0, (constraints.maxHeight - topOffsetPx).coerceAtLeast(0))
                            val placeable = measurable.measure(Constraints.fixed(widthPx, heightPx))
                            val totalHeight =
                                (topOffsetPx + placeable.height).coerceAtMost(constraints.maxHeight)
                            layout(
                                width = placeable.width,
                                height = totalHeight,
                                alignmentLines = mapOf(ViewfinderTopLine to topOffsetPx)
                            ) {
                                placeable.place(0, topOffsetPx)
                            }
                        } else if (
                            solvedBand != null && !isPortraitBounds && isPreviewLandscape != false
                        ) {
                            val portraitTopOffsetPx = solvedBand.top.roundToPx()
                                .coerceIn(0, constraints.maxWidth)
                            val widthPx = solvedBand.height.roundToPx()
                                .coerceIn(
                                    0,
                                    (constraints.maxWidth - portraitTopOffsetPx).coerceAtLeast(0)
                                )
                            val heightPx = maxHeight.roundToPx().coerceIn(0, constraints.maxHeight)
                            val placeable = measurable.measure(Constraints.fixed(widthPx, heightPx))
                            val leftOffsetPx = if (
                                compactCounterRotation == DeviceRotation.Rotated90
                            ) {
                                (constraints.maxWidth - portraitTopOffsetPx - placeable.width)
                                    .coerceAtLeast(0)
                            } else {
                                portraitTopOffsetPx
                            }
                            val verticalOffsetPx = (constraints.maxHeight - placeable.height) / 2
                            layout(
                                width = constraints.maxWidth,
                                height = constraints.maxHeight,
                                alignmentLines = mapOf(ViewfinderTopLine to portraitTopOffsetPx)
                            ) {
                                placeable.place(leftOffsetPx, verticalOffsetPx)
                            }
                        } else {
                            val size = calculateViewfinderSize(
                                maxWidth = maxWidth,
                                maxHeight = maxHeight,
                                aspectRatio = aspectRatio,
                                useLandscapeAspectRatio = useLandscapeAspectRatio,
                                isPreviewLandscape = isPreviewLandscape
                            )
                            val widthPx = size.width.roundToPx().coerceIn(0, constraints.maxWidth)
                            val heightPx = size.height.roundToPx()
                                .coerceIn(0, constraints.maxHeight)
                            val placeable = measurable.measure(Constraints.fixed(widthPx, heightPx))
                            layout(
                                width = placeable.width,
                                height = placeable.height,
                                alignmentLines = ViewfinderTopZeroLines
                            ) {
                                placeable.place(0, 0)
                            }
                        }
                    }
                    .testTag(PREVIEW_DISPLAY)
                    .semantics {
                        this[PreviewBlinkAlphaProviderKey] = blinkAlphaProvider
                    }
                    .onGloballyPositioned { coordinates ->
                        val bounds = coordinates.boundsInWindow()
                        if (targetBoundsState.value != bounds) {
                            targetBoundsState.value = bounds
                        }
                    }
                    .transformable(state = transformableState)
                    .graphicsLayer {
                        alpha = imageAlphaState.value
                        shape = viewfinderShape
                        clip = true
                    }
            ) {
                if (surfaceRequest != null) {
                    val implementationMode = when {
                        Build.VERSION.SDK_INT > 24 -> ImplementationMode.EXTERNAL
                        else -> ImplementationMode.EMBEDDED
                    }

                    DetectWindowColorModeChanges(
                        surfaceRequest = surfaceRequest,
                        implementationMode = implementationMode,
                        onRequestWindowColorMode = onRequestWindowColorMode
                    )

                    val coordinateTransformer = remember { MutableCoordinateTransformer() }
                    var viewfinderSize by remember { mutableStateOf(IntSize.Zero) }
                    val minTouchTargetPx = with(LocalDensity.current) {
                        ViewfinderMinTouchTargetSize.roundToPx()
                    }
                    val hasInteractiveBounds = viewfinderSize.width >= minTouchTargetPx &&
                        viewfinderSize.height >= minTouchTargetPx
                    val viewfinderDescription =
                        stringResource(R.string.camera_viewfinder_content_description)
                    val focusActionLabel =
                        stringResource(R.string.preview_tap_to_focus_action_label)
                    val focusAtViewfinderOffset: (Offset) -> Unit = { offset ->
                        with(coordinateTransformer) {
                            val surfaceCoords = offset.transform()
                            Log.d(
                                TAG,
                                "onTapToFocus: input{$offset} -> surface{$surfaceCoords}"
                            )
                            currentOnTapToFocus(surfaceCoords.x, surfaceCoords.y)
                        }
                    }
                    val triggerCenterFocus: () -> Boolean = {
                        if (viewfinderSize.width > 0 && viewfinderSize.height > 0) {
                            focusAtViewfinderOffset(
                                Offset(
                                    viewfinderSize.width / 2f,
                                    viewfinderSize.height / 2f
                                )
                            )
                            true
                        } else {
                            false
                        }
                    }
                    CameraXViewfinder(
                        modifier = Modifier
                            .fillMaxSize()
                            .onSizeChanged { viewfinderSize = it }
                            .semantics {
                                contentDescription = viewfinderDescription
                                if (hasInteractiveBounds) {
                                    onClick(label = focusActionLabel) { triggerCenterFocus() }
                                }
                            }
                            .onKeyEvent { event ->
                                val isActivationKey = event.key == Key.Enter ||
                                    event.key == Key.NumPadEnter ||
                                    event.key == Key.DirectionCenter ||
                                    event.key == Key.Spacebar
                                if (hasInteractiveBounds && isActivationKey) {
                                    when (event.type) {
                                        KeyEventType.KeyUp -> triggerCenterFocus()
                                        KeyEventType.KeyDown -> true
                                        else -> false
                                    }
                                } else {
                                    false
                                }
                            }
                            .focusable(enabled = hasInteractiveBounds)
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onDoubleTap = { offset ->
                                        // double tap to flip camera
                                        Log.d(TAG, "onDoubleTap $offset")
                                        currentOnFlipCamera()
                                    },
                                    onTap = { offset ->
                                        focusAtViewfinderOffset(offset)
                                    }
                                )
                            },
                        surfaceRequest = surfaceRequest,
                        implementationMode = implementationMode,
                        coordinateTransformer = coordinateTransformer
                    )
                    GridOverlay(
                        gridType = visibleGridType(previewDisplayUiState.gridType, showGrid),
                        modifier = Modifier.matchParentSize()
                    )
                    FocusMeteringIndicator(
                        focusMeteringUiState = focusMeteringUiState,
                        coordinateTransformer = coordinateTransformer
                    )
                } else {
                    val loadingDescription = stringResource(R.string.camera_not_ready)
                    val indicatorModifier = Modifier
                        .align(Alignment.Center)
                        .size(LOADING_SPINNER_SIZE)
                        .clearAndSetSemantics {
                            contentDescription = loadingDescription
                            progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                        }
                    if (disableAnimations) {
                        CircularProgressIndicator(
                            progress = { LOADING_SPINNER_STATIC_PROGRESS },
                            modifier = indicatorModifier,
                            color = Color.White,
                            trackColor = Color.Transparent
                        )
                    } else {
                        CircularProgressIndicator(
                            modifier = indicatorModifier,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewDisplaySample(
    aspectRatio: AspectRatio = AspectRatio.THREE_FOUR,
    contentAlignment: Alignment = Alignment.TopCenter,
    useLandscapeAspectRatio: Boolean = false
) {
    MaterialTheme(colorScheme = darkColorScheme()) {
        PreviewDisplay(
            previewDisplayUiState = PreviewDisplayUiState(
                aspectRatioUiState = AspectRatioUiState.Available(
                    selectedAspectRatio = aspectRatio,
                    availableAspectRatios = listOf(
                        SingleSelectableUiState.SelectableUi(aspectRatio)
                    )
                )
            ),
            onTapToFocus = { _, _ -> },
            onFlipCamera = {},
            onScaleZoom = {},
            onRequestWindowColorMode = {},
            surfaceRequest = null,
            focusMeteringUiState = FocusMeteringUiState.Unspecified,
            contentAlignment = contentAlignment,
            useLandscapeAspectRatio = useLandscapeAspectRatio
        )
    }
}

@Preview(name = "Tablet 1280x800 Centered 4:3 Pillarbox", widthDp = 1280, heightDp = 800)
@Composable
private fun PreviewDisplayTabletPillarboxPreview() {
    PreviewDisplaySample(
        aspectRatio = AspectRatio.THREE_FOUR,
        contentAlignment = Alignment.Center,
        useLandscapeAspectRatio = true
    )
}

@Preview(name = "Phone 412x915 Top-Aligned 3:4", widthDp = 412, heightDp = 915)
@Composable
private fun PreviewDisplayPhoneTopAlignedPreview() {
    PreviewDisplaySample(
        aspectRatio = AspectRatio.THREE_FOUR,
        contentAlignment = Alignment.TopCenter,
        useLandscapeAspectRatio = false
    )
}

@Preview(name = "PreviewDisplay RTL", locale = "ar", widthDp = 412, heightDp = 915)
@Composable
private fun PreviewDisplayRtlPreview() {
    PreviewDisplaySample(
        aspectRatio = AspectRatio.THREE_FOUR,
        contentAlignment = Alignment.TopCenter,
        useLandscapeAspectRatio = false
    )
}

/**
 * A wrapper composable for the primary capture button.
 *
 * This component serves as the main user interaction point for capturing photos and recording videos.
 * It adapts its behavior based on the current [CaptureMode]:
 * - In **Hybrid mode**, a tap takes a picture, and a long press starts a video recording.
 * - In **Image-only mode**, it only responds to taps for image capture.
 * - In **Video-only mode**, a tap starts a video recording that can be locked for hands-free operation.
 *
 * It also handles gestures for zooming and locking the video recording.
 *
 * @param modifier the modifier for this component.
 * @param captureButtonUiState the [CaptureButtonUiState] that dictates the button's behavior.
 * @param onIncrementZoom callback to adjust the camera's zoom level.
 * @param onCaptureImage callback to trigger image capture.
 * @param onStartVideoRecording callback to start video recording.
 * @param onStopVideoRecording callback to stop video recording.
 * @param onLockVideoRecording callback to lock the video recording for hands-free operation.
 * @param diameter the diameter of the capture button ring; see [CaptureButtonDefaults] for the
 *   standard, medium, and mini sizes.
 * @param useLockSwitch whether to show and enable the drag-to-lock switch UI and gesture during
 *   press-and-hold video recording. When `false`, the button renders only the capture ring and
 *   nucleus without the drag-to-lock track; [CaptureMode.VIDEO_ONLY] tap-to-record and
 *   accessibility long-click actions continue to use hands-free locked recording so recording can
 *   still be stopped with a tap.
 */
@Composable
fun CaptureButton(
    modifier: Modifier = Modifier,
    captureButtonUiState: CaptureButtonUiState,
    onIncrementZoom: (Float) -> Unit = {},
    onCaptureImage: (ContentResolver) -> Unit = {},
    onStartVideoRecording: () -> Unit = {},
    onStopVideoRecording: () -> Unit = {},
    onLockVideoRecording: (Boolean) -> Unit = {},
    diameter: Dp = CaptureButtonDefaults.diameterFor(LocalControlSize.current),
    useLockSwitch: Boolean = true
) {
    val context = LocalContext.current
    // Gestures can outlive a recomposition; check the latest state, not the one at press time.
    val currentUiState by rememberUpdatedState(captureButtonUiState)

    CaptureButton(
        modifier = modifier.testTag(CAPTURE_BUTTON),
        onIncrementZoom = onIncrementZoom,
        onImageCapture = {
            if (currentUiState is CaptureButtonUiState.Enabled &&
                currentUiState.isEnabled
            ) {
                onCaptureImage(context.contentResolver)
            }
        },
        onStartRecording = {
            if (currentUiState is CaptureButtonUiState.Enabled &&
                currentUiState.isEnabled
            ) {
                onStartVideoRecording()
            }
        },
        onStopRecording = {
            onStopVideoRecording()
        },
        captureButtonUiState = captureButtonUiState,
        captureButtonSize = diameter.value,
        useLockSwitch = useLockSwitch,
        onLockVideoRecording = onLockVideoRecording
    )
}

/**
 * Default dimensions for [CaptureButton].
 */
object CaptureButtonDefaults {
    /** Diameter of the standard capture button ring. */
    val StandardDiameter: Dp = 86.dp

    /**
     * Diameter of the medium capture button ring, used for intermediate containers such as
     * foldable side rails.
     */
    val MediumDiameter: Dp = 74.dp

    // Uses the 56dp mini shutter diameter token for tight containers.

    /** Diameter of the mini capture button ring, used for tight containers. */
    val MiniDiameter: Dp = 56.dp

    /**
     * Returns the capture button ring diameter for [controlSize]: [MiniDiameter] for
     * [ControlSize.Mini], [MediumDiameter] for [ControlSize.Medium], and [StandardDiameter]
     * otherwise.
     */
    fun diameterFor(controlSize: ControlSize): Dp = when (controlSize) {
        ControlSize.Mini -> MiniDiameter
        ControlSize.Medium -> MediumDiameter
        else -> StandardDiameter
    }
}

/**
 * A composable that displays an icon indicating the current video stabilization mode.
 *
 * The icon is visible when a stabilization mode is actively being applied, or when the user has
 * turned stabilization off.
 *
 * @param stabilizationUiState the [StabilizationUiState] for this component.
 * @param modifier the modifier for this component.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StabilizationIcon(stabilizationUiState: StabilizationUiState, modifier: Modifier = Modifier) {
    val visibleResources = stabilizationUiState
        .takeUnless { it is StabilizationUiState.Enabled && !it.active }
        ?.indicatorResources()
    val displayedResources = rememberLastNonNull(visibleResources)
    IndicatorPillIcon(
        visible = visibleResources != null,
        modifier = modifier
    ) {
        if (displayedResources != null) {
            Icon(
                modifier = Modifier
                    .size(IconButtonDefaults.smallIconSize)
                    .animateToUpright()
                    .testTag(STABILIZATION_TAG),
                painter = painterResource(displayedResources.iconRes),
                contentDescription = stringResource(displayedResources.descriptionRes)
            )
        }
    }
}

/** The icon and content description of the stabilization indicator. */
private data class StabilizationIndicatorResources(
    @DrawableRes val iconRes: Int,
    @StringRes val descriptionRes: Int
)

/** Returns the indicator resources for this state, or null if no indicator is shown. */
private fun StabilizationUiState.indicatorResources(): StabilizationIndicatorResources? =
    when (this) {
        StabilizationUiState.Disabled -> null

        StabilizationUiState.Off -> StabilizationIndicatorResources(
            R.drawable.ic_video_stable_off,
            R.string.stabilization_icon_description_off
        )

        is StabilizationUiState.Auto -> when (stabilizationMode) {
            StabilizationMode.ON -> StabilizationIndicatorResources(
                R.drawable.video_stable_auto_filled_icon,
                R.string.stabilization_icon_description_auto_preview_and_video
            )

            StabilizationMode.OPTICAL -> StabilizationIndicatorResources(
                R.drawable.video_stable_ois_auto_filled_icon,
                R.string.stabilization_icon_description_auto_optical
            )

            else -> null
        }

        is StabilizationUiState.Specific -> when (stabilizationMode) {
            StabilizationMode.ON -> StabilizationIndicatorResources(
                R.drawable.ic_video_stable,
                R.string.stabilization_icon_description_preview_and_video
            )

            StabilizationMode.HIGH_QUALITY -> StabilizationIndicatorResources(
                R.drawable.video_stable_hq_filled_icon,
                R.string.stabilization_icon_description_video_only
            )

            StabilizationMode.OPTICAL -> StabilizationIndicatorResources(
                R.drawable.video_stable_ois_filled_icon,
                R.string.stabilization_icon_description_optical
            )

            else -> null
        }
    }

/**
 * A composable that displays the indicator icon of the active default capture sub-mode in the
 * indicator row.
 *
 * @param captureSubModeIndicatorUiState the [CaptureSubModeIndicatorUiState] for this component.
 * @param modifier the modifier for this component.
 */
@Composable
fun CaptureSubModeIndicatorIcon(
    captureSubModeIndicatorUiState: CaptureSubModeIndicatorUiState,
    modifier: Modifier = Modifier
) {
    val activeState = captureSubModeIndicatorUiState as? CaptureSubModeIndicatorUiState.Shown
    val displayedState = rememberLastNonNull(activeState)
    IndicatorPillIcon(
        visible = activeState != null,
        modifier = modifier.testTag(CAPTURE_SUB_MODE_INDICATOR)
    ) {
        if (displayedState != null) {
            Icon(
                modifier = Modifier
                    .size(IconButtonDefaults.smallIconSize)
                    .animateToUpright(),
                painter = painterResource(displayedState.iconResId),
                contentDescription = stringResource(displayedState.contentDescriptionResId)
            )
        }
    }
}

/**
 * A composable that displays an icon indicating the current video quality setting.
 *
 * The icon dynamically changes to represent the selected resolution, such as SD, HD, FHD, or UHD.
 * It is not displayed if the video quality is unspecified.
 *
 * @param videoQuality the [VideoQuality] for this component.
 * @param modifier the modifier for this component.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VideoQualityIcon(videoQuality: VideoQuality, modifier: Modifier = Modifier) {
    val activeQuality = videoQuality.takeIf { it != VideoQuality.UNSPECIFIED }
    val displayedQuality = rememberLastNonNull(activeQuality)
    IndicatorPillIcon(
        visible = activeQuality != null,
        modifier = modifier
    ) {
        if (displayedQuality != null) {
            Icon(
                modifier = Modifier
                    .size(IconButtonDefaults.smallIconSize)
                    .animateToUpright(),
                painter = when (displayedQuality) {
                    VideoQuality.SD ->
                        painterResource(R.drawable.video_resolution_sd_icon)

                    VideoQuality.HD ->
                        painterResource(R.drawable.video_resolution_hd_icon)

                    VideoQuality.FHD ->
                        painterResource(R.drawable.video_resolution_fhd_icon)

                    VideoQuality.UHD ->
                        painterResource(R.drawable.video_resolution_uhd_icon)

                    VideoQuality.UNSPECIFIED ->
                        throw IllegalStateException("Illegal video quality state")
                },
                contentDescription = when (displayedQuality) {
                    VideoQuality.SD ->
                        stringResource(R.string.video_quality_description_sd)

                    VideoQuality.HD ->
                        stringResource(R.string.video_quality_description_hd)

                    VideoQuality.FHD ->
                        stringResource(R.string.video_quality_description_fhd)

                    VideoQuality.UHD ->
                        stringResource(R.string.video_quality_description_uhd)

                    VideoQuality.UNSPECIFIED -> null
                }
            )
        }
    }
}

private object IndicatorPillTokens {
    val ContainerHeight = 40.dp
    val ContainerHorizontalPadding = 6.dp
    val IconHorizontalPadding = 6.dp
    val IconVerticalPadding = 8.dp
}

private object VerticalIndicatorPillTokens {
    val ContainerWidth = 48.dp
    val ContainerVerticalPadding = 6.dp
    val IconHorizontalPadding = 6.dp
    val IconVerticalPadding = 12.dp
}

/**
 * CompositionLocal specifying the container layout and animation axis for [IndicatorPillIcon]
 * ([Orientation.Horizontal] or [Orientation.Vertical]). Governs stack direction and
 * expand/shrink transitions only, independent of icon glyph rotation.
 */
internal val LocalIndicatorPillOrientation = staticCompositionLocalOf { Orientation.Horizontal }

/**
 * A cutout-aware pill container that groups active camera status indicators into connected rounded
 * pills along [orientation] and splits cleanly around any intersecting display cutout.
 *
 * Draws no pill segments and collapses when no indicators are active.
 *
 * @param modifier the [Modifier] to be applied to this pill container.
 * @param orientation layout axis along which active indicators stack and animate.
 * @param content the status indicator children.
 */
@Composable
fun IndicatorPill(
    modifier: Modifier = Modifier,
    orientation: Orientation = Orientation.Horizontal,
    content: @Composable () -> Unit
) {
    IndicatorPill(
        cutoutRectsOverride = null,
        modifier = modifier,
        orientation = orientation,
        onPillSegmentsPlaced = null,
        content = content
    )
}

/**
 * Internal overload of [IndicatorPill] exposing [cutoutRectsOverride] and [onPillSegmentsPlaced]
 * hooks for deterministic cutout testing and previews.
 */
@Composable
internal fun IndicatorPill(
    cutoutRectsOverride: List<IntRect>?,
    modifier: Modifier = Modifier,
    orientation: Orientation = Orientation.Horizontal,
    onPillSegmentsPlaced: ((List<IntRect>) -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val isVertical = orientation == Orientation.Vertical
    val pillPadding = if (isVertical) {
        VerticalIndicatorPillTokens.ContainerVerticalPadding
    } else {
        IndicatorPillTokens.ContainerHorizontalPadding
    }
    val pillMinCrossSize = if (isVertical) {
        VerticalIndicatorPillTokens.ContainerWidth
    } else {
        IndicatorPillTokens.ContainerHeight
    }
    val resolvedModifier = if (isVertical) {
        modifier.defaultMinSize(minWidth = VerticalIndicatorPillTokens.ContainerWidth)
    } else {
        modifier
    }

    CompositionLocalProvider(
        LocalContentColor provides Color.White,
        LocalIndicatorPillOrientation provides orientation
    ) {
        CutoutAwareLinearLayout(
            orientation = orientation,
            modifier = resolvedModifier,
            spacing = 0.dp,
            pillPadding = pillPadding,
            pillMinCrossSize = pillMinCrossSize,
            pillBackgroundColor = CameraControlBackgroundStyle.BLACK_60.containerColor,
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.CenterHorizontally,
            cutoutRectsOverride = cutoutRectsOverride,
            onPillSegmentsPlaced = onPillSegmentsPlaced,
            content = content
        )
    }
}

/**
 * Wraps an individual status indicator icon with orientation-aware expand/shrink and fade
 * animations and standard indicator pill item padding.
 *
 * Reads [LocalIndicatorPillOrientation] to animate and pad along the active pill's layout axis.
 * Snaps immediately without animation when [LocalDisableAnimations] is enabled, and clears
 * descendant semantics immediately when [visible] becomes `false` so exiting icons do not expose
 * stale descriptions or low-opacity contrast frames during shrink/fade-out transitions.
 */
@Composable
internal fun IndicatorPillIcon(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val disableAnimations = LocalDisableAnimations.current
    val isVertical = LocalIndicatorPillOrientation.current == Orientation.Vertical
    val horizontalPadding = if (isVertical) {
        VerticalIndicatorPillTokens.IconHorizontalPadding
    } else {
        IndicatorPillTokens.IconHorizontalPadding
    }
    val verticalPadding = if (isVertical) {
        VerticalIndicatorPillTokens.IconVerticalPadding
    } else {
        IndicatorPillTokens.IconVerticalPadding
    }
    val currentVisible by rememberUpdatedState(visible)
    AnimatedVisibility(
        visible = visible,
        enter = when {
            disableAnimations -> EnterTransition.None
            isVertical -> expandVertically() + fadeIn()
            else -> expandHorizontally() + fadeIn()
        },
        exit = when {
            disableAnimations -> ExitTransition.None
            isVertical -> shrinkVertically() + fadeOut()
            else -> shrinkHorizontally() + fadeOut()
        }
    ) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Box(
                modifier = modifier.padding(
                    horizontal = horizontalPadding,
                    vertical = verticalPadding
                ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = if (!currentVisible) {
                        Modifier.clearAndSetSemantics {}
                    } else {
                        Modifier
                    },
                    contentAlignment = Alignment.Center
                ) {
                    content()
                }
            }
        }
    }
}

@Composable
internal fun <T : Any> rememberLastNonNull(value: T?): T? {
    val holder = remember {
        object {
            var last: T? = value
        }
    }
    if (value != null) {
        holder.last = value
    }
    return holder.last
}

/**
 * A button that allows the user to flip between the front and rear cameras.
 *
 * This button is only visible and enabled if the device has more than one camera lens available.
 * It is also disabled while [FlipLensUiState.Available.isEnabled] is `false`.
 *
 * @param enabled the enabled condition for this component.
 * @param flipLensUiState the [FlipLensUiState] for this component.
 * @param onClick the callback for when the button is clicked.
 * @param modifier the modifier for this component.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FlipCameraButton(
    flipLensUiState: FlipLensUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    if (flipLensUiState is FlipLensUiState.Available) {
        var rotation by remember { mutableFloatStateOf(0f) }
        val animatedRotation = remember { Animatable(0f) }
        var initialLaunch by remember { mutableStateOf(false) }
        val disableAnimations = LocalDisableAnimations.current

        // spin animate whenever lensfacing changes
        LaunchedEffect(flipLensUiState.selectedLensFacing) {
            if (initialLaunch) {
                // full 360
                rotation -= 180f
                if (disableAnimations) {
                    animatedRotation.snapTo(rotation)
                } else {
                    animatedRotation.animateTo(
                        targetValue = rotation,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessVeryLow
                        )
                    )
                }
            }
            // don't rotate on the initial launch
            else {
                initialLaunch = true
            }
        }
        val backgroundStyle = LocalCameraControlBackgroundStyle.current
        FilledIconButton(
            modifier = modifier.size(56.dp),
            onClick = onClick,
            enabled = enabled && flipLensUiState.isEnabled,
            shape = RoundedCornerShape(12.dp),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = backgroundStyle.containerColor,
                contentColor = Color.White,
                disabledContainerColor = backgroundStyle.containerColor,
                disabledContentColor = Color.White.copy(alpha = 0.38f)
            )
        ) {
            val contentDescription = when (flipLensUiState.selectedLensFacing) {
                LensFacing.FRONT -> stringResource(
                    R.string.quick_settings_front_camera_description
                )
                LensFacing.BACK -> stringResource(
                    R.string.quick_settings_back_camera_description
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_flip_camera_android),
                contentDescription = contentDescription,
                modifier = Modifier
                    .size(IconButtonDefaults.largeIconSize)
                    .animateToUpright()
                    .rotate(animatedRotation.value)
            )
        }
    }
}

/**
 * A composable that displays an indicator on the viewfinder when the user taps to focus.
 *
 * @param focusMeteringUiState The state of the focus metering operation.
 * @param coordinateTransformer The coordinate transformer to use to map the surface coordinates
 * to screen coordinates. This should come from [CameraXViewfinder].
 */
@VisibleForTesting
@Composable
internal fun FocusMeteringIndicator(
    focusMeteringUiState: FocusMeteringUiState,
    coordinateTransformer: CoordinateTransformer
) {
    val lastSpecifiedState = remember { arrayOfNulls<FocusMeteringUiState.Specified>(1) }
    SideEffect {
        if (focusMeteringUiState is FocusMeteringUiState.Specified) {
            lastSpecifiedState[0] = focusMeteringUiState
        }
    }

    val activeState =
        (focusMeteringUiState as? FocusMeteringUiState.Specified)
            ?: lastSpecifiedState[0]
            ?: return

    val disableAnimations = LocalDisableAnimations.current
    val pulseAlphaProvider: () -> Float = if (disableAnimations) {
        { 1f }
    } else {
        val transition = rememberInfiniteTransition(label = "FocusPulse")
        val alphaState = transition.animateFloat(
            initialValue = 1f,
            targetValue = FOCUS_PULSE_MIN_ALPHA,
            animationSpec = infiniteRepeatable(
                animation = tween(FOCUS_PULSE_DURATION_MILLIS),
                repeatMode = RepeatMode.Reverse
            ),
            label = "FocusPulseAlpha"
        )
        val provider: () -> Float = { alphaState.value }
        provider
    }

    val currentStatus = (focusMeteringUiState as? FocusMeteringUiState.Specified)?.status
    var showFailureIndicator by remember { mutableStateOf(false) }
    LaunchedEffect(currentStatus) {
        if (currentStatus == FocusMeteringUiState.Status.FAILURE) {
            showFailureIndicator = true
            delay(FOCUS_INDICATOR_FAILURE_DELAY)
            showFailureIndicator = false
        } else {
            showFailureIndicator = false
        }
    }

    // Accessibility: resolve focus status strings for semantics and TalkBack
    val focusScanningDescription = stringResource(R.string.focus_scanning)
    val focusLockedDescription = stringResource(R.string.focus_locked)
    val focusFailedDescription = stringResource(R.string.focus_failed)
    val focusReleasedDescription = stringResource(R.string.focus_released)

    val focusStatusDescription = when (currentStatus) {
        FocusMeteringUiState.Status.RUNNING -> focusScanningDescription
        FocusMeteringUiState.Status.SUCCESS -> focusLockedDescription
        FocusMeteringUiState.Status.FAILURE -> focusFailedDescription
        FocusMeteringUiState.Status.CANCELLED -> focusReleasedDescription
        null -> ""
    }

    // Accessibility: announce focus state transitions to TalkBack
    val view = LocalView.current
    LaunchedEffect(currentStatus) {
        when (currentStatus) {
            FocusMeteringUiState.Status.RUNNING ->
                view.announceForAccessibility(focusScanningDescription)
            FocusMeteringUiState.Status.SUCCESS ->
                view.announceForAccessibility(focusLockedDescription)
            FocusMeteringUiState.Status.FAILURE ->
                view.announceForAccessibility(focusFailedDescription)
            FocusMeteringUiState.Status.CANCELLED ->
                view.announceForAccessibility(focusReleasedDescription)
            null -> {}
        }
    }

    val isVisible = currentStatus == FocusMeteringUiState.Status.RUNNING ||
        currentStatus == FocusMeteringUiState.Status.SUCCESS ||
        showFailureIndicator

    val animatedScale by animateFloatAsState(
        targetValue = if (currentStatus == FocusMeteringUiState.Status.SUCCESS) {
            FOCUS_LOCKED_SCALE
        } else {
            1.0f
        },
        animationSpec =
        if (disableAnimations) {
            snap()
        } else {
            tween(FOCUS_ANIMATION_DURATION_MILLIS, easing = FastOutSlowInEasing)
        },
        label = "FocusIndicatorScale"
    )

    val reticleAlphaProvider = {
        when (currentStatus) {
            FocusMeteringUiState.Status.RUNNING -> pulseAlphaProvider()
            FocusMeteringUiState.Status.SUCCESS -> FOCUS_LOCKED_ALPHA
            FocusMeteringUiState.Status.FAILURE -> FOCUS_FAILURE_ALPHA
            FocusMeteringUiState.Status.CANCELLED, null -> {
                when (lastSpecifiedState[0]?.status) {
                    FocusMeteringUiState.Status.SUCCESS -> FOCUS_LOCKED_ALPHA
                    FocusMeteringUiState.Status.FAILURE -> FOCUS_FAILURE_ALPHA
                    FocusMeteringUiState.Status.RUNNING -> pulseAlphaProvider()
                    else -> FOCUS_LOCKED_ALPHA
                }
            }
        }
    }

    // Reused to map the focus point during placement without allocating on every layout pass.
    val surfaceToScreenMatrix = remember { Matrix() }

    AnimatedVisibility(
        visible = isVisible,
        enter = if (disableAnimations) {
            EnterTransition.None
        } else {
            fadeIn() + scaleIn(
                initialScale = FOCUS_BURST_SCALE
            )
        },
        exit = if (disableAnimations) {
            ExitTransition.None
        } else {
            fadeOut(tween(FOCUS_ANIMATION_DURATION_MILLIS, easing = FastOutSlowInEasing)) +
                scaleOut(
                    targetScale = FOCUS_BURST_SCALE,
                    animationSpec = tween(
                        FOCUS_ANIMATION_DURATION_MILLIS,
                        easing = FastOutSlowInEasing
                    )
                )
        },
        modifier = Modifier
            .offset {
                // The viewfinder updates the transform when it is placed, which happens after
                // composition in the same frame. Map the surface coordinates back to screen
                // coordinates during placement, so the indicator uses the transform of the frame
                // it is placed in, e.g. right after a rotation.
                surfaceToScreenMatrix.run {
                    setFrom(coordinateTransformer.transformMatrix)
                    invert()
                    map(activeState.surfaceCoordinates)
                }.round()
            }
            .offset(-TAP_TO_FOCUS_INDICATOR_SIZE / 2, -TAP_TO_FOCUS_INDICATOR_SIZE / 2)
    ) {
        Box(
            modifier = Modifier.size(TAP_TO_FOCUS_INDICATOR_SIZE),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .testTag(FOCUS_METERING_INDICATOR_TAG)
                    .semantics {
                        if (focusStatusDescription.isNotEmpty()) {
                            contentDescription = focusStatusDescription
                        }
                    }
                    .graphicsLayer {
                        alpha = reticleAlphaProvider()
                    }
                    .border(
                        FOCUS_INDICATOR_BORDER_WIDTH,
                        Color.White,
                        CircleShape
                    )
                    .size(TAP_TO_FOCUS_INDICATOR_SIZE * animatedScale)
            )
        }
    }
}

@Preview(name = "Elapsed Time", showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun ElapsedTimeTextPreview() {
    // Assuming you have a JcaTheme in the google/jetpack-camera-app repository,
    // you would typically wrap this in your custom theme.
    MaterialTheme {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Scenario 1: Initial recording state (0:00)
            ElapsedTimeText(
                elapsedTimeUiStateProvider = {
                    ElapsedTimeUiState.Enabled(0L)
                }
            )

            // Scenario 2: Standard recording state
            ElapsedTimeText(
                elapsedTimeUiStateProvider = {
                    ElapsedTimeUiState.Enabled(30.seconds.inWholeNanoseconds)
                }
            )

            // Scenario 3: Over a minute (1:05)
            ElapsedTimeText(
                elapsedTimeUiStateProvider = {
                    ElapsedTimeUiState.Enabled(65.seconds.inWholeNanoseconds)
                }
            )

            // Scenario 4: Over 10 minutes (10:05)
            ElapsedTimeText(
                elapsedTimeUiStateProvider = {
                    ElapsedTimeUiState.Enabled(605.seconds.inWholeNanoseconds)
                }
            )

            // Scenario 5: Paused recording state
            ElapsedTimeText(
                elapsedTimeUiStateProvider = {
                    ElapsedTimeUiState.Enabled(
                        elapsedTimeNanos = 30.seconds.inWholeNanoseconds,
                        isPaused = true
                    )
                }
            )

            // Scenario 6: Unavailable state (renders nothing, verifying the if-condition)
            ElapsedTimeText(
                elapsedTimeUiStateProvider = {
                    ElapsedTimeUiState.Unavailable
                }
            )
        }
    }
}

@Preview(name = "Flip Camera Button Previews")
@Composable
private fun FlipCameraButtonPreview() {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Black Background (WHITE_20)
        Box(
            modifier = Modifier
                .background(Color.Black)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            FlipCameraButton(
                enabled = true,
                flipLensUiState = FlipLensUiState.Available(
                    selectedLensFacing = LensFacing.BACK,
                    availableLensFacings = listOf(
                        SingleSelectableUiState.SelectableUi(LensFacing.BACK),
                        SingleSelectableUiState.SelectableUi(LensFacing.FRONT)
                    )
                ),
                onClick = {}
            )
        }

        // Dark Gray Background (BLACK_60)
        Box(
            modifier = Modifier
                .background(Color.DarkGray)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            CompositionLocalProvider(
                LocalCameraControlBackgroundStyle provides CameraControlBackgroundStyle.BLACK_60
            ) {
                FlipCameraButton(
                    enabled = true,
                    flipLensUiState = FlipLensUiState.Available(
                        selectedLensFacing = LensFacing.BACK,
                        availableLensFacings = listOf(
                            SingleSelectableUiState.SelectableUi(LensFacing.BACK),
                            SingleSelectableUiState.SelectableUi(LensFacing.FRONT)
                        )
                    ),
                    onClick = {}
                )
            }
        }

        // Light Gray Background (BLACK_60)
        Box(
            modifier = Modifier
                .background(Color.LightGray)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            CompositionLocalProvider(
                LocalCameraControlBackgroundStyle provides CameraControlBackgroundStyle.BLACK_60
            ) {
                FlipCameraButton(
                    enabled = true,
                    flipLensUiState = FlipLensUiState.Available(
                        selectedLensFacing = LensFacing.BACK,
                        availableLensFacings = listOf(
                            SingleSelectableUiState.SelectableUi(LensFacing.BACK),
                            SingleSelectableUiState.SelectableUi(LensFacing.FRONT)
                        )
                    ),
                    onClick = {}
                )
            }
        }

        // Disabled - Dark Background (WHITE_20)
        Box(
            modifier = Modifier
                .background(Color.Black)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            CompositionLocalProvider(
                LocalCameraControlBackgroundStyle provides CameraControlBackgroundStyle.WHITE_20
            ) {
                FlipCameraButton(
                    enabled = false,
                    flipLensUiState = FlipLensUiState.Available(
                        selectedLensFacing = LensFacing.BACK,
                        availableLensFacings = listOf(
                            SingleSelectableUiState.SelectableUi(LensFacing.BACK),
                            SingleSelectableUiState.SelectableUi(LensFacing.FRONT)
                        )
                    ),
                    onClick = {}
                )
            }
        }

        // Disabled - Light Background (BLACK_60)
        Box(
            modifier = Modifier
                .background(Color.LightGray)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            CompositionLocalProvider(
                LocalCameraControlBackgroundStyle provides CameraControlBackgroundStyle.BLACK_60
            ) {
                FlipCameraButton(
                    enabled = false,
                    flipLensUiState = FlipLensUiState.Available(
                        selectedLensFacing = LensFacing.BACK,
                        availableLensFacings = listOf(
                            SingleSelectableUiState.SelectableUi(LensFacing.BACK),
                            SingleSelectableUiState.SelectableUi(LensFacing.FRONT)
                        )
                    ),
                    onClick = {}
                )
            }
        }
    }
}

/**
 * Shows a [CaptureModeToggleButton] over a gray gradient, using the
 * [LocalCameraControlBackgroundStyle] provided by the caller.
 *
 * @param selectedCaptureMode the selected mode; must be [CaptureMode.IMAGE_ONLY] or
 * [CaptureMode.VIDEO_ONLY].
 * @param enabled whether video capture is selectable. When `false`, the toggle is shown disabled.
 * @param orientation the primary axis of the toggle track and drag gesture.
 * @param controlSize the track size variant.
 * @param iconRotationDegrees provider for clockwise rotation in degrees applied around each
 *   icon's center in the draw phase.
 * @param darkTheme whether to wrap the preview in a dark Material 3 color scheme.
 */
@Composable
internal fun PreviewCaptureModeToggleButton(
    selectedCaptureMode: CaptureMode,
    enabled: Boolean = true,
    orientation: Orientation = Orientation.Horizontal,
    controlSize: ControlSize = ControlSize.Standard,
    iconRotationDegrees: () -> Float = { 0f },
    darkTheme: Boolean = true
) {
    val disabledRationale = object : DisableRationale {
        override val reasonTextResId: Int =
            R.string.capture_mode_video_recording_content_description_disabled
    }
    val uiState = CaptureModeToggleUiState.Available(
        selectedCaptureMode = selectedCaptureMode,
        imageOnlyUiState = SingleSelectableUiState.SelectableUi(CaptureMode.IMAGE_ONLY),
        videoOnlyUiState = if (enabled) {
            SingleSelectableUiState.SelectableUi(CaptureMode.VIDEO_ONLY)
        } else {
            SingleSelectableUiState.Disabled(CaptureMode.VIDEO_ONLY, disabledRationale)
        }
    )
    val colorScheme = if (darkTheme) darkColorScheme() else lightColorScheme()
    MaterialTheme(colorScheme = colorScheme) {
        Box(
            modifier = Modifier
                .background(Brush.verticalGradient(colors = listOf(Color.Gray, Color.DarkGray)))
                .padding(16.dp)
        ) {
            CaptureModeToggleButton(
                uiState = uiState,
                onChangeCaptureMode = {},
                onToggleWhenDisabled = {},
                orientation = orientation,
                controlSize = controlSize,
                iconRotationDegrees = iconRotationDegrees
            )
        }
    }
}

/**
 * Preview of the [CaptureModeToggleButton] with image capture selected.
 */
@Preview(name = "Horizontal LTR - Image Selected (Dark)")
@Composable
internal fun CaptureModeToggleImageSelectedPreview() {
    PreviewCaptureModeToggleButton(selectedCaptureMode = CaptureMode.IMAGE_ONLY)
}

/**
 * Preview of the [CaptureModeToggleButton] with video capture selected.
 */
@Preview(name = "Horizontal LTR - Video Selected (Dark)")
@Composable
internal fun CaptureModeToggleVideoSelectedPreview() {
    PreviewCaptureModeToggleButton(selectedCaptureMode = CaptureMode.VIDEO_ONLY)
}

/**
 * Preview of the [CaptureModeToggleButton] when video capture is unavailable. The track keeps its
 * container color while the thumb and icons are dimmed.
 */
@Preview(name = "Horizontal LTR - Disabled")
@Composable
internal fun CaptureModeToggleDisabledPreview() {
    PreviewCaptureModeToggleButton(selectedCaptureMode = CaptureMode.IMAGE_ONLY, enabled = false)
}

@Preview(name = "Horizontal LTR - Image Selected (Light)")
@Composable
private fun CaptureModeToggleLightPreview() {
    PreviewCaptureModeToggleButton(
        selectedCaptureMode = CaptureMode.IMAGE_ONLY,
        darkTheme = false
    )
}

@Preview(name = "Horizontal RTL - Image Selected", locale = "ar")
@Composable
private fun CaptureModeToggleRtlPreview() {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        PreviewCaptureModeToggleButton(selectedCaptureMode = CaptureMode.IMAGE_ONLY)
    }
}

@Preview(name = "Vertical Standard (64x116)")
@Composable
private fun CaptureModeToggleVerticalStandardPreview() {
    PreviewCaptureModeToggleButton(
        selectedCaptureMode = CaptureMode.IMAGE_ONLY,
        orientation = Orientation.Vertical
    )
}

@Preview(name = "Vertical Mini (48x92)")
@Composable
private fun CaptureModeToggleVerticalMiniPreview() {
    PreviewCaptureModeToggleButton(
        selectedCaptureMode = CaptureMode.VIDEO_ONLY,
        orientation = Orientation.Vertical,
        controlSize = ControlSize.Mini
    )
}

@Preview(name = "Rotated Icons (90 deg)")
@Composable
private fun CaptureModeToggleIconRotation90Preview() {
    PreviewCaptureModeToggleButton(
        selectedCaptureMode = CaptureMode.IMAGE_ONLY,
        iconRotationDegrees = { 90f }
    )
}
