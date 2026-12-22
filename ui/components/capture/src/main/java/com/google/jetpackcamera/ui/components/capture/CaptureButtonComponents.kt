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

import android.os.SystemClock
import android.view.KeyEvent
import androidx.annotation.DrawableRes
import androidx.annotation.VisibleForTesting
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureProgressUiState
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TAG = "CaptureButton"
private const val DEFAULT_CAPTURE_BUTTON_SIZE = 86f

private const val IDLE_STANDARD_LATENT_SCALE = 0.80f
private const val IDLE_IMAGE_CAPTURE_SCALE = 0.86f
private const val IDLE_VIDEO_CAPTURE_SCALE = 0.64f
private const val PRESSED_IMAGE_CAPTURE_SCALE = 0.93f
private const val LOCKED_RECORDING_NUCLEUS_SCALE = 0.51f
private const val ALPHA_DISABLED_NUCLEUS = 0.6f
private const val ALPHA_DISABLED_RING = 0.2f
private const val ALPHA_PRESSED_STANDARD = 0.9f
private const val ALPHA_BLACK_60 = 0.6f

// minimum time the pressed state stays visible after a fast tap is released
private const val PRESS_RELEASE_DELAY_MS = 50L

private val BORDER_WIDTH = 3.dp

// Size of the icon drawn at the center of the capture button, relative to the button size.
private const val CAPTURE_BUTTON_ICON_SCALE = 24f / DEFAULT_CAPTURE_BUTTON_SIZE

// Color of the capture button icon drawn on the white capture button nucleus.
internal val CAPTURE_BUTTON_ICON_ON_LIGHT_COLOR = Color(0xFF625C4E)

// Color of the capture button icon drawn where the nucleus is not white.
internal val CAPTURE_BUTTON_ICON_ON_DARK_COLOR = Color.White
private val LOCKED_CORNER_RADIUS = 8.dp

// width of the progress arc, which fills the band between the button edge and the inner disk
private val PROGRESS_RING_STROKE_WIDTH = 6.dp
private const val PROGRESS_RING_START_ANGLE = -90f
private const val PROGRESS_RING_INDETERMINATE_SWEEP_FRACTION = 0.25f
private const val PROGRESS_RING_ROTATION_DURATION_MS = 1_000
private const val PROGRESS_RING_SPIN_TRANSITION_DURATION_MS = 500
private const val PROGRESS_RING_COMPLETE_DURATION_MS = 300
private val PROGRESS_RING_ROTATION_SPEC = infiniteRepeatable<Float>(
    tween(durationMillis = PROGRESS_RING_ROTATION_DURATION_MS, easing = LinearEasing)
)
private val PROGRESS_RING_SPIN_TRANSITION_SPEC = tween<Float>(
    durationMillis = PROGRESS_RING_SPIN_TRANSITION_DURATION_MS,
    easing = FastOutSlowInEasing
)
private val PROGRESS_RING_COMPLETE_SPEC = tween<Float>(
    durationMillis = PROGRESS_RING_COMPLETE_DURATION_MS,
    easing = FastOutSlowInEasing
)

// scales against the size of the capture button
private const val LOCK_SWITCH_PRESSED_NUCLEUS_SCALE = .5f

// scales against the size of the capture button
private const val LOCK_SWITCH_WIDTH_SCALE = 1.375f

// scales against the size of the pressed nucleus
private const val LOCK_SWITCH_HEIGHT_SCALE = 1.4f

// gap between the dragged nucleus and the outer capture ring, scaled against captureButtonSize
private const val LOCK_SWITCH_RING_CLEARANCE_SCALE = 0.05f

// 1f = left, 0f = right
private const val LOCK_SWITCH_POSITION_ON = 1f
private const val LOCK_SWITCH_POSITION_OFF = 0f
private const val MINIMUM_LOCK_THRESHOLD = .65F

private const val LOCK_SWITCH_ALPHA = .37f
private const val LOCK_ICON_HEIGHT_SCALE = .75f
private val LOCK_ICON_TOUCH_TARGET_SIZE = 48.dp
private val LOCK_ICON_MAX_VISUAL_SIZE = 32.dp

private enum class CaptureSource {
    CAPTURE_BUTTON,
    VOLUME_UP,
    VOLUME_DOWN
}

/**
 * Handler for using certain key events buttons as capture buttons.
 */
@Composable
private fun CaptureKeyHandler(
    onPress: (CaptureSource) -> Unit,
    onRelease: (CaptureSource) -> Unit
) {
    val view = LocalView.current
    val currentOnPress by rememberUpdatedState(onPress)
    val currentOnRelease by rememberUpdatedState(onRelease)

    fun keyCodeToCaptureSource(keyCode: Int): CaptureSource = when (keyCode) {
        KeyEvent.KEYCODE_VOLUME_UP -> CaptureSource.VOLUME_UP
        KeyEvent.KEYCODE_VOLUME_DOWN -> CaptureSource.VOLUME_DOWN
        else -> TODO("Keycode not assigned to CaptureSource")
    }

    DisposableEffect(view) {
        // todo call once per keydown
        var keyActionDown: Int? = null
        val keyEventDispatcher = ViewCompat.OnUnhandledKeyEventListenerCompat { _, event ->
            when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    val captureSource = keyCodeToCaptureSource(event.keyCode)
                    // pressed down
                    if (event.action == KeyEvent.ACTION_DOWN && keyActionDown == null) {
                        keyActionDown = event.keyCode
                        currentOnPress(captureSource)
                    }
                    // released
                    if (event.action == KeyEvent.ACTION_UP && keyActionDown == event.keyCode) {
                        keyActionDown = null
                        currentOnRelease(captureSource)
                    }
                    // consume the event
                    true
                }

                else -> {
                    false
                }
            }
        }

        ViewCompat.addOnUnhandledKeyEventListener(view, keyEventDispatcher)

        onDispose {
            ViewCompat.removeOnUnhandledKeyEventListener(view, keyEventDispatcher)
        }
    }
}

/**
 * A capture button that can be used for both image and video capture, supporting drag-to-lock for hands-free recording.
 *
 * This component handles user interactions such as tap for image capture, long-press for video recording,
 * and a drag-to-lock gesture to enable continuous, "hands-free recording." When a video recording
 * is initiated via a long press, the user can drag their finger towards the lock icon to lock the recording,
 * allowing them to lift their finger and continue recording without interruption. Additionally, users can
 * drag vertically *above* the capture button (where Y coordinates are negative relative to the button's top edge)
 * to zoom in (dragging upwards) or zoom out (dragging downwards).
 *
 * The button supports three distinct capture modes: Hybrid, Image-only, and Video-only, each with its
 * own UI and behavior:
 * - **Hybrid Mode:** A single tap captures an image, and a long press initiates video recording.
 * - **Image-only Mode:** Only single taps are active for image capture. Long press for video recording is disabled.
 * - **Video-only Mode:** A single tap initiates video recording, and a long press also initiates video recording, with the drag-to-lock feature available.
 *
 * @param modifier the modifier for this component
 * @param onImageCapture the callback for an image capture event
 * @param onStartRecording the callback for a start recording event
 * @param onStopRecording the callback for a stop recording event
 * @param onLockVideoRecording The callback for a lock video recording event. The boolean parameter indicates if the recording should be locked.
 * @param onIncrementZoom The callback for a zoom increment event, providing the zoom increment value.
 * @param captureButtonUiState the [CaptureButtonUiState] for this component
 * @param captureButtonSize the size of the capture button
 * @param useLockSwitch whether to show and enable the drag-to-lock switch UI and gesture during
 *   press-and-hold video recording
 * @param interactionSource the [MutableInteractionSource] representing the stream of interactions
 */
@Composable
internal fun CaptureButton(
    modifier: Modifier = Modifier,
    onImageCapture: () -> Unit,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onLockVideoRecording: (Boolean) -> Unit,
    onIncrementZoom: (Float) -> Unit,
    captureButtonUiState: CaptureButtonUiState,
    captureButtonSize: Float = DEFAULT_CAPTURE_BUTTON_SIZE,
    useLockSwitch: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
) {
    // The handlers below are captured by long-lived scopes (DisposableEffect, launched jobs, and
    // the inner pointerInput(Unit)) that don't restart on recomposition. Reading through
    // rememberUpdatedState keeps them on the latest state/callbacks without resetting gestures.
    val currentUiState = rememberUpdatedState(captureButtonUiState)
    val currentOnImageCapture by rememberUpdatedState(onImageCapture)
    val currentOnStartRecording by rememberUpdatedState(onStartRecording)
    val currentOnStopRecording by rememberUpdatedState(onStopRecording)
    val currentOnLockVideoRecording by rememberUpdatedState(onLockVideoRecording)
    val currentOnIncrementZoom by rememberUpdatedState(onIncrementZoom)
    val currentLongPressTimeout by rememberUpdatedState(
        LocalViewConfiguration.current.longPressTimeoutMillis
    )
    val currentDisableAnimations by rememberUpdatedState(LocalDisableAnimations.current)
    val currentInteractionSource by rememberUpdatedState(interactionSource)

    val firstKeyPressed = remember { mutableStateOf<CaptureSource?>(null) }
    val isLongPressing = remember { mutableStateOf(false) }
    // Set when this press's long-press started a recording. Release and cancel stop based on this,
    // not on UI state, which may still read Idle until Starting arrives from the camera.
    var startRequestedByLongPress by remember { mutableStateOf(false) }
    var longPressJob by remember { mutableStateOf<Job?>(null) }
    var wasRecording by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // To handle press interactions from key events
    var currentPressInteraction by remember { mutableStateOf<PressInteraction.Press?>(null) }

    // Each progress update during a capture is a new state. None of them affect the lock, so they
    // share one key and don't restart the effect.
    val lockEffectKey: Any = if (captureButtonUiState is CaptureButtonUiState.Enabled.Capturing) {
        Unit
    } else {
        captureButtonUiState
    }
    LaunchedEffect(lockEffectKey) {
        when (captureButtonUiState) {
            is CaptureButtonUiState.Enabled.Recording -> {
                wasRecording = true
                if (captureButtonUiState is
                        CaptureButtonUiState.Enabled.Recording.LockedRecording
                ) {
                    currentPressInteraction?.let { interaction ->
                        currentPressInteraction = null
                        currentInteractionSource.tryEmit(PressInteraction.Cancel(interaction))
                    }
                    longPressJob?.cancel()
                    longPressJob = null
                    isLongPressing.value = false
                    startRequestedByLongPress = false
                    firstKeyPressed.value = null
                }
            }

            is CaptureButtonUiState.Enabled.Idle -> {
                // Fallback for standalone CaptureButton callers (CaptureControllerImpl and
                // CaptureScaffold clear lock authoritatively). Only clear on a Recording -> Idle
                // transition so composing or remounting in Idle (e.g. right after a VIDEO_ONLY
                // tap) does not wipe a pending lock.
                if (wasRecording) {
                    wasRecording = false
                    // The recording has ended, so a press that is still held has nothing left
                    // to stop on release.
                    startRequestedByLongPress = false
                    currentOnLockVideoRecording(false)
                }
            }

            CaptureButtonUiState.Unavailable -> {
                // Intentionally leave wasRecording unchanged so Recording -> Unavailable -> Idle
                // still clears lock on Idle, while transient Unavailable frames do not clear lock.
            }

            is CaptureButtonUiState.Enabled.Capturing -> {
                // A photo capture does not start or end a recording, so it leaves wasRecording
                // unchanged as well.
            }
        }
    }
    fun onLongPress() {
        if (!isLongPressing.value) {
            when (val current = currentUiState.value) {
                is CaptureButtonUiState.Enabled.Idle -> if (current.isEnabled) {
                    when (current.captureMode) {
                        CaptureMode.STANDARD,
                        CaptureMode.VIDEO_ONLY -> {
                            isLongPressing.value = true
                            startRequestedByLongPress = true
                            currentOnStartRecording()
                        }

                        CaptureMode.IMAGE_ONLY -> {
                            isLongPressing.value = true
                        }
                    }
                }

                else -> {}
            }
        }
    }

    fun onPress(captureSource: CaptureSource) {
        if (!currentUiState.value.isEnabled) return
        if (firstKeyPressed.value == null) {
            firstKeyPressed.value = captureSource

            // Emit press interaction for key events to trigger UI feedback
            if (captureSource != CaptureSource.CAPTURE_BUTTON) {
                val press = PressInteraction.Press(Offset.Zero)
                currentPressInteraction = press
                val source = currentInteractionSource
                scope.launch {
                    source.emit(press)
                }
            }

            longPressJob = scope.launch {
                delay(currentLongPressTimeout)
                onLongPress()
            }
        }
    }

    fun onKeyUp(captureSource: CaptureSource, isLocked: Boolean = false) {
        // releasing while pressed recording
        if (firstKeyPressed.value == captureSource) {
            // Emit release interaction for key events
            if (captureSource != CaptureSource.CAPTURE_BUTTON) {
                val interactionToRelease = currentPressInteraction
                currentPressInteraction = null
                if (interactionToRelease != null) {
                    val source = currentInteractionSource
                    val skipDelay = currentDisableAnimations
                    scope.launch {
                        if (!skipDelay) {
                            // Ensure visible press state for fast taps
                            delay(PRESS_RELEASE_DELAY_MS)
                        }
                        source.emit(PressInteraction.Release(interactionToRelease))
                    }
                }
            }

            if (isLongPressing.value) {
                // Locking (drag-to-lock) keeps recording; otherwise stop whatever this press
                // started, even if the UI hasn't reached Starting/PressedRecording yet.
                if (!isLocked && startRequestedByLongPress) {
                    currentOnStopRecording()
                }
            }
            // on click
            else {
                when (val current = currentUiState.value) {
                    is CaptureButtonUiState.Enabled.Idle -> if (current.isEnabled) {
                        when (current.captureMode) {
                            CaptureMode.STANDARD,
                            CaptureMode.IMAGE_ONLY -> currentOnImageCapture()

                            CaptureMode.VIDEO_ONLY -> {
                                currentOnLockVideoRecording(true)
                                currentOnStartRecording()
                            }
                        }
                    }

                    CaptureButtonUiState.Enabled.Recording.LockedRecording,
                    // No press is holding this recording (e.g. its release raced ahead of
                    // Starting, or the button was remounted), so a tap must be able to stop it.
                    CaptureButtonUiState.Enabled.Recording.PressedRecording ->
                        currentOnStopRecording()

                    is CaptureButtonUiState.Enabled.Capturing,
                    CaptureButtonUiState.Enabled.Recording.Starting,
                    CaptureButtonUiState.Unavailable -> {
                    }
                }
            }
            longPressJob?.cancel()
            longPressJob = null
            isLongPressing.value = false
            startRequestedByLongPress = false
            firstKeyPressed.value = null
        }
    }

    fun onCancel(captureSource: CaptureSource) {
        if (firstKeyPressed.value == captureSource) {
            // Emit cancel interaction synchronously for key events without a release delay
            if (captureSource != CaptureSource.CAPTURE_BUTTON) {
                val interactionToCancel = currentPressInteraction
                currentPressInteraction = null
                if (interactionToCancel != null) {
                    currentInteractionSource.tryEmit(PressInteraction.Cancel(interactionToCancel))
                }
            }

            // Only stop a recording this press started; intentionally omit the click branch so
            // cancellation or disposal never fires a tap action or stops a locked recording.
            if (isLongPressing.value && startRequestedByLongPress) {
                currentOnStopRecording()
            }

            longPressJob?.cancel()
            longPressJob = null
            isLongPressing.value = false
            startRequestedByLongPress = false
            firstKeyPressed.value = null
        }
    }

    // If removed mid-press (e.g. layout change), cancel rather than release: a held recording
    // is stopped instead of stranded, and a brief tap never fires a click.
    DisposableEffect(Unit) {
        onDispose {
            firstKeyPressed.value?.let { onCancel(it) }
        }
    }

    CaptureKeyHandler(
        onPress = { captureSource -> onPress(captureSource) },
        onRelease = { captureSource -> onKeyUp(captureSource) }
    )
    CaptureButton(
        modifier = modifier,
        onPress = { onPress(CaptureSource.CAPTURE_BUTTON) },
        onRelease = { onKeyUp(CaptureSource.CAPTURE_BUTTON, it) },
        onCancel = { onCancel(CaptureSource.CAPTURE_BUTTON) },
        onStartRecording = { currentOnStartRecording() },
        onLockVideoRecording = { currentOnLockVideoRecording(it) },
        onDragZoom = { currentOnIncrementZoom(it) },
        captureButtonUiState = captureButtonUiState,
        useLockSwitch = useLockSwitch,
        captureButtonSize = captureButtonSize,
        interactionSource = interactionSource
    )
}

/**
 * A composable that returns a debounced boolean state for whether the capture button should be
 * visually disabled.
 *
 * While the button's semantics and pointer input are disabled immediately, the visual change
 * to a disabled appearance is delayed when
 * [CaptureButtonUiState.Enabled.Idle.debounceVisualDisable] is `true`. If the button becomes
 * enabled again within this period, the distracting flicker is avoided. When
 * `debounceVisualDisable` is `false`, the button appears disabled immediately.
 *
 * The delay counts from when the button becomes disabled; later changes to the state that keep it
 * disabled don't restart it. A button in [CaptureButtonUiState.Enabled.Capturing] shows the
 * capture progress instead and is never visually disabled.
 *
 * @param captureButtonUiState The current UI state of the capture button.
 * @param delayMillis The duration to wait before visually disabling the button.
 * @return A [State] holding `true` if the button should be visually disabled, `false` otherwise.
 */
@Composable
internal fun rememberDebouncedVisuallyDisabled(
    captureButtonUiState: CaptureButtonUiState,
    delayMillis: Long = 1000L
): State<Boolean> {
    val canLookDisabled = !captureButtonUiState.isEnabled &&
        captureButtonUiState !is CaptureButtonUiState.Enabled.Capturing
    val shouldDebounce = (captureButtonUiState as? CaptureButtonUiState.Enabled.Idle)
        ?.debounceVisualDisable ?: true
    val isVisuallyDisabled = remember { mutableStateOf(canLookDisabled) }
    // Keyed on the values that the effect reads, so that a state change that keeps them, such as
    // a progress update during a capture, doesn't restart the delay.
    LaunchedEffect(canLookDisabled, shouldDebounce) {
        if (canLookDisabled) {
            if (shouldDebounce) {
                delay(delayMillis)
            }
            isVisuallyDisabled.value = true
        } else {
            isVisuallyDisabled.value = false
        }
    }
    return isVisuallyDisabled
}

/**
 * Returns the animation spec for the fade between the enabled and visually disabled appearance of
 * the capture button: [CaptureTokens.SlowEffectsFloatSpec], so that the change is visible, or
 * [snap] when [disableAnimations] is `true`.
 *
 * @param disableAnimations Whether animations are disabled, as with [LocalDisableAnimations].
 */
@VisibleForTesting
internal fun visualDisableFadeSpec(disableAnimations: Boolean): FiniteAnimationSpec<Float> =
    if (disableAnimations) snap() else CaptureTokens.SlowEffectsFloatSpec

/**
 * Animates how far the capture button has faded to its visually disabled appearance, from `0f`
 * (enabled) to `1f` (disabled), with [visualDisableFadeSpec].
 *
 * The capture button animates one fraction and shares it with its ring, nucleus and icon, so that
 * they fade together.
 *
 * @param isVisuallyDisabled Whether the capture button is shown as disabled.
 * @param label The label of the animation, for tooling.
 * @return A [State] holding the current fraction.
 */
@VisibleForTesting
@Composable
internal fun animateVisualDisableFraction(
    isVisuallyDisabled: Boolean,
    label: String = "Capture Button Visual Disable"
): State<Float> = animateFloatAsState(
    targetValue = if (isVisuallyDisabled) 1f else 0f,
    animationSpec = visualDisableFadeSpec(LocalDisableAnimations.current),
    label = label
)

/**
 * A visual disable fraction for a capture button part that is never visually disabled.
 */
private object NotVisuallyDisabled : State<Float> {
    override val value: Float = 0f
}

/**
 * Animates a capture button color that fades between an enabled and a visually disabled color.
 *
 * Changes of [enabledColor] and [disabledColor], such as a press or a change of capture mode,
 * animate with [colorSpec]. [visualDisableFraction] weights the two colors, and they are combined
 * with [crossfadeVisualDisable]. The fraction animates with [visualDisableFadeSpec], which is
 * slower, so that the fade is visible while presses keep their faster feedback.
 *
 * A color that changes while its weight is zero takes its new value at once, so that the fade
 * alone carries the transition. For example, when a visually disabled button starts a capture,
 * the nucleus goes straight to the capturing color, which matches the disabled color, instead of
 * fading from the idle color while the disabled color fades out. A color that is partly shown,
 * such as during a fade, animates with [colorSpec].
 *
 * @param enabledColor The color while the button is enabled.
 * @param disabledColor The color while the button is visually disabled.
 * @param visualDisableFraction How far the button has faded to its visually disabled appearance;
 *   see [animateVisualDisableFraction].
 * @param colorSpec The animation spec for changes of [enabledColor] and [disabledColor].
 * @param label The label of the animations, for tooling.
 * @return A function that returns the current color. Read it in the draw phase where possible, so
 *   that the fade doesn't recompose on every frame.
 */
@Composable
private fun animateVisualDisableColor(
    enabledColor: Color,
    disabledColor: Color,
    visualDisableFraction: State<Float>,
    colorSpec: AnimationSpec<Color>,
    label: String
): () -> Color {
    // Only selects the specs, so reading it must not recompose on every frame of the fade.
    val fraction = Snapshot.withoutReadObservation { visualDisableFraction.value }
    val animatedEnabledColor = animateColorAsState(
        targetValue = enabledColor,
        animationSpec = if (fraction >= 1f) snap() else colorSpec,
        label = label
    )
    val animatedDisabledColor = animateColorAsState(
        targetValue = disabledColor,
        animationSpec = if (fraction <= 0f) snap() else colorSpec,
        label = "$label Disabled"
    )
    return remember(animatedEnabledColor, animatedDisabledColor, visualDisableFraction) {
        {
            crossfadeVisualDisable(
                enabledColor = animatedEnabledColor.value,
                disabledColor = animatedDisabledColor.value,
                visualDisableFraction = visualDisableFraction.value
            )
        }
    }
}

/**
 * Returns the color between [enabledColor] and [disabledColor] at [visualDisableFraction],
 * interpolated with premultiplied alpha in the sRGB color space.
 *
 * Drawn over any background, the result is the linear interpolation between [enabledColor] and
 * [disabledColor] drawn over that background, so the fade never gets lighter, darker or more
 * transparent than both ends:
 * - A transparent color fades in or out without taking on the color at the other end. For
 *   example, transparent white fades to translucent black without passing through gray.
 * - Opacity changes linearly, so fading opaque white to translucent black doesn't dip below the
 *   opacity of either end, and two equal colors stay unchanged throughout.
 *
 * @param enabledColor The color while the capture button is enabled.
 * @param disabledColor The color while the capture button is visually disabled.
 * @param visualDisableFraction How far the button has faded to its visually disabled appearance,
 *   from `0f` (enabled) to `1f` (disabled).
 */
@VisibleForTesting
internal fun crossfadeVisualDisable(
    enabledColor: Color,
    disabledColor: Color,
    visualDisableFraction: Float
): Color {
    val start = enabledColor.convert(ColorSpaces.Srgb)
    val stop = disabledColor.convert(ColorSpaces.Srgb)
    val fraction = visualDisableFraction.coerceIn(0f, 1f)
    fun interpolate(startValue: Float, stopValue: Float): Float =
        startValue + (stopValue - startValue) * fraction
    val alpha = interpolate(start.alpha, stop.alpha)
    if (alpha <= 0f) return Color.Transparent
    fun channel(startValue: Float, stopValue: Float): Float =
        (interpolate(startValue * start.alpha, stopValue * stop.alpha) / alpha).coerceIn(0f, 1f)
    return Color(
        red = channel(start.red, stop.red),
        green = channel(start.green, stop.green),
        blue = channel(start.blue, stop.blue),
        alpha = alpha,
        colorSpace = ColorSpaces.Srgb
    )
}

/**
 * Returns the color of the capture button nucleus while the button is visually disabled.
 *
 * The nucleus of a standard-mode or unavailable button stays hidden, so that the disabled button
 * doesn't show a disc inside its ring. Otherwise the nucleus turns translucent black. Both colors
 * are black, so that a change between them only fades.
 *
 * @param isEnabledNucleusHidden Whether the nucleus stays hidden while the button is disabled:
 *   `true` for a standard-mode nucleus, idle or pressed, and for an unavailable button.
 */
@VisibleForTesting
internal fun disabledNucleusColor(isEnabledNucleusHidden: Boolean): Color =
    Color.Black.copy(alpha = if (isEnabledNucleusHidden) 0f else ALPHA_DISABLED_NUCLEUS)

@Composable
private fun CaptureButton(
    modifier: Modifier = Modifier,
    onPress: () -> Unit,
    onRelease: (isLocked: Boolean) -> Unit,
    onCancel: () -> Unit,
    onDragZoom: (Float) -> Unit,
    onLockVideoRecording: (Boolean) -> Unit,
    captureButtonUiState: CaptureButtonUiState,
    onStartRecording: () -> Unit = {},
    useLockSwitch: Boolean = true,
    captureButtonSize: Float = DEFAULT_CAPTURE_BUTTON_SIZE,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
) {
    val initialPressed = LocalInitialPressedState.current
    var isCaptureButtonPressed by remember(initialPressed) {
        mutableStateOf(initialPressed)
    }
    var isTapping by remember {
        mutableStateOf(false)
    }

    var switchPosition by remember {
        mutableFloatStateOf(LOCK_SWITCH_POSITION_OFF)
    }

    // Drop partial drag progress if the lock switch is disabled mid-gesture.
    LaunchedEffect(useLockSwitch) {
        if (!useLockSwitch) {
            switchPosition = LOCK_SWITCH_POSITION_OFF
        }
    }

    // pointerInput(Unit) is never restarted so in-progress gestures survive recomposition; read
    // callbacks, useLockSwitch, and drag geometry through these to avoid stale captures.
    val currentUiState = rememberUpdatedState(captureButtonUiState)
    val currentOnPress by rememberUpdatedState(onPress)
    val currentOnRelease by rememberUpdatedState(onRelease)
    val currentOnCancel by rememberUpdatedState(onCancel)
    val currentOnDragZoom by rememberUpdatedState(onDragZoom)
    val currentOnLockVideoRecording by rememberUpdatedState(onLockVideoRecording)
    val currentOnStartRecording by rememberUpdatedState(onStartRecording)
    val currentUseLockSwitch by rememberUpdatedState(useLockSwitch)
    val switchWidth = (captureButtonSize * LOCK_SWITCH_WIDTH_SCALE)
    val currentSwitchWidth by rememberUpdatedState(switchWidth)

    var relativeCaptureButtonBounds by remember { mutableStateOf<Rect?>(null) }

    val isVisuallyDisabled by rememberDebouncedVisuallyDisabled(
        captureButtonUiState = captureButtonUiState
    )
    // Shared by the ring, nucleus and icon, so that they fade together.
    val visualDisableFraction = animateVisualDisableFraction(isVisuallyDisabled)

    val scope = rememberCoroutineScope()
    val disableAnimations = LocalDisableAnimations.current
    val currentDisableAnimations by rememberUpdatedState(disableAnimations)
    val currentInteractionSource by rememberUpdatedState(interactionSource)
    val isPressedInteraction by interactionSource.collectIsPressedAsState()

    val isStandardIdle = currentUiState.value.let {
        it is CaptureButtonUiState.Enabled.Idle && it.captureMode == CaptureMode.STANDARD
    }

    val animatedBorderWidth = animateDpAsState(
        targetValue = if (isStandardIdle) BORDER_WIDTH else 0.dp,
        animationSpec = if (disableAnimations) snap() else CaptureTokens.FastSpatialSpec,
        label = "Capture Button Ring Border Width"
    )

    val contentColor = LocalContentColor.current
    // The ring shows only in idle standard mode, where the disabled look dims it.
    val ringColor = animateVisualDisableColor(
        enabledColor = if (isStandardIdle) contentColor else Color.Transparent,
        disabledColor = if (isStandardIdle) {
            contentColor.copy(alpha = ALPHA_DISABLED_RING)
        } else {
            Color.Transparent
        },
        visualDisableFraction = visualDisableFraction,
        colorSpec = when {
            disableAnimations -> snap()
            isStandardIdle -> CaptureTokens.FastEffectsSpec
            else -> CaptureTokens.DefaultEffectsSpec
        },
        label = "Capture Button Color"
    )

    fun shouldBeLocked(): Boolean = currentUseLockSwitch && switchPosition > MINIMUM_LOCK_THRESHOLD

    fun setLockSwitchPosition(positionX: Float, offsetX: Float) {
        relativeCaptureButtonBounds?.let {
            if (currentUseLockSwitch) {
                if (positionX > it.center.x) {
                    switchPosition = LOCK_SWITCH_POSITION_OFF
                } else {
                    val newSwitchPosition =
                        switchPosition - (offsetX / currentSwitchWidth)
                    switchPosition =
                        newSwitchPosition.coerceIn(
                            LOCK_SWITCH_POSITION_OFF,
                            LOCK_SWITCH_POSITION_ON
                        )
                }
            }
        }
    }

    fun toggleSwitchPosition() {
        if (shouldBeLocked()) {
            switchPosition = LOCK_SWITCH_POSITION_OFF
        } else if (currentUseLockSwitch) {
            if (!isTapping) {
                currentOnLockVideoRecording(true)
            } else {
                switchPosition = LOCK_SWITCH_POSITION_ON
            }
        }
    }
    val gestureModifier = if (captureButtonUiState.isEnabled) {
        Modifier
            .pointerInput(Unit) {
                detectTapGestures(
                    // onLongPress cannot be null, otherwise it won't detect the release if the
                    // touch is dragged off the component
                    onLongPress = {},
                    onPress = {
                        val source = currentInteractionSource
                        val press = PressInteraction.Press(it)
                        var completedNormally = false
                        isTapping = true
                        isCaptureButtonPressed = true // Manually set pressed state
                        try {
                            source.emit(press)
                            currentOnPress()
                            // false if the pointer leaves bounds before long press; throws if
                            // the gesture is cancelled or disposed. Either routes to onCancel()
                            // below, which has no click branch, so a cancelled tap does nothing.
                            completedNormally = tryAwaitRelease()
                        } finally {
                            isTapping = false
                            isCaptureButtonPressed = false // Manually unset pressed state
                            if (!completedNormally) {
                                switchPosition = LOCK_SWITCH_POSITION_OFF
                                source.tryEmit(PressInteraction.Cancel(press))
                                currentOnCancel()
                            } else {
                                val skipDelay = currentDisableAnimations
                                scope.launch {
                                    if (!skipDelay) {
                                        // Ensure visible press state for fast taps
                                        delay(PRESS_RELEASE_DELAY_MS)
                                    }
                                    source.emit(PressInteraction.Release(press))
                                }
                            }
                        }
                        if (completedNormally) {
                            if (shouldBeLocked()) {
                                currentOnLockVideoRecording(true)
                                switchPosition = LOCK_SWITCH_POSITION_OFF
                                currentOnRelease(true)
                            } else {
                                switchPosition = LOCK_SWITCH_POSITION_OFF
                                currentOnRelease(false)
                            }
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                detectDragGesturesAfterLongPress(
                    onDragStart = {},
                    onDragEnd = {
                        // Runs before tryAwaitRelease() resumes in the tap detector, so lock here
                        // first; otherwise a same-frame disposal could drop the lock.
                        if (shouldBeLocked()) {
                            currentOnLockVideoRecording(true)
                            switchPosition = LOCK_SWITCH_POSITION_OFF
                            currentOnRelease(true)
                        } else {
                            switchPosition = LOCK_SWITCH_POSITION_OFF
                            currentOnRelease(false)
                        }
                    },
                    onDragCancel = {
                        switchPosition = LOCK_SWITCH_POSITION_OFF
                        currentOnCancel()
                    },
                    onDrag = { change, deltaOffset ->
                        if (currentUiState.value ==
                            CaptureButtonUiState.Enabled.Recording.PressedRecording
                        ) {
                            val newPoint = change.position

                            // update position of lock switch
                            setLockSwitchPosition(newPoint.x, deltaOffset.x)

                            // update zoom
                            val previousPoint = change.position - deltaOffset
                            val positiveDistance =
                                if (newPoint.y >= 0 && previousPoint.y >= 0) {
                                    // 0 if both points are within bounds
                                    0f
                                } else if (newPoint.y < 0 && previousPoint.y < 0) {
                                    deltaOffset.y
                                } else if (newPoint.y <= 0) {
                                    newPoint.y
                                } else {
                                    previousPoint.y
                                }

                            if (!positiveDistance.isNaN()) {
                                // todo(kc): should check the tuning of this.
                                val zoom = positiveDistance * -0.01f // Adjust sensitivity
                                currentOnDragZoom(zoom)
                            }
                        }
                    }
                )
            }
    } else {
        Modifier
    }
    val capturePhotoDesc = stringResource(R.string.capture_button_capture_photo)
    val startVideoDesc = stringResource(R.string.capture_button_start_video_recording)
    val recordingVideoDesc = stringResource(R.string.capture_button_recording_video)
    val stopVideoDesc = stringResource(R.string.capture_button_stop_video_recording)
    val unavailableDesc = stringResource(R.string.capture_button_unavailable)
    val captureInProgressDesc = stringResource(R.string.capture_button_capture_in_progress)
    val isCapturing = captureButtonUiState is CaptureButtonUiState.Enabled.Capturing
    // Only the idle and the capturing button carry an icon. The icon stays on the button while it
    // captures, but only the idle button announces it; the capturing button announces that a
    // capture is in progress instead.
    val icon = when (captureButtonUiState) {
        is CaptureButtonUiState.Enabled.Idle -> captureButtonUiState.icon
        is CaptureButtonUiState.Enabled.Capturing -> captureButtonUiState.icon
        else -> null
    }
    val idleIconDescription = icon
        ?.takeIf { !isCapturing }
        ?.let { stringResource(it.descriptionResId) }

    CaptureButtonRing(
        modifier = modifier
            .onSizeChanged {
                relativeCaptureButtonBounds =
                    Rect(0f, 0f, it.width.toFloat(), it.height.toFloat())
            }
            .semantics {
                role = Role.Button
                if (!captureButtonUiState.isEnabled) {
                    disabled()
                } else {
                    onClick {
                        currentOnPress()
                        currentOnRelease(false)
                        true
                    }
                    if (captureButtonUiState is CaptureButtonUiState.Enabled.Idle &&
                        captureButtonUiState.captureMode == CaptureMode.STANDARD
                    ) {
                        onLongClick(label = startVideoDesc) {
                            currentOnLockVideoRecording(true)
                            currentOnStartRecording()
                            true
                        }
                    }
                }
                contentDescription = when (val uiState = captureButtonUiState) {
                    is CaptureButtonUiState.Enabled.Idle -> when (uiState.captureMode) {
                        CaptureMode.STANDARD -> capturePhotoDesc
                        CaptureMode.IMAGE_ONLY -> capturePhotoDesc
                        CaptureMode.VIDEO_ONLY -> startVideoDesc
                    }
                    CaptureButtonUiState.Enabled.Recording.PressedRecording -> recordingVideoDesc
                    CaptureButtonUiState.Enabled.Recording.LockedRecording -> stopVideoDesc
                    CaptureButtonUiState.Unavailable -> unavailableDesc
                    CaptureButtonUiState.Enabled.Recording.Starting -> startVideoDesc
                    is CaptureButtonUiState.Enabled.Capturing -> capturePhotoDesc
                }
                if (captureButtonUiState is CaptureButtonUiState.Enabled.Capturing) {
                    stateDescription = captureInProgressDesc
                }
                if (idleIconDescription != null) {
                    stateDescription = idleIconDescription
                }
            }
            .focusable()
            .then(gestureModifier),
        captureButtonSize = captureButtonSize,
        color = ringColor,
        borderWidth = { animatedBorderWidth.value }
    ) {
        if (useLockSwitch) {
            LockSwitchCaptureButtonNucleus(
                captureButtonUiState = captureButtonUiState,
                captureButtonSize = captureButtonSize,
                switchWidth = switchWidth.dp,
                switchPositionProvider = { switchPosition },
                onToggleSwitchPosition = { toggleSwitchPosition() },
                shouldBeLocked = { shouldBeLocked() },
                visualDisableFraction = visualDisableFraction,
                isTapping = isCaptureButtonPressed || isPressedInteraction
            )
        } else {
            CaptureButtonNucleus(
                captureButtonUiState = captureButtonUiState,
                isTapping = isCaptureButtonPressed || isPressedInteraction,
                captureButtonSize = captureButtonSize,
                visualDisableFraction = visualDisableFraction
            )
        }
        CaptureProgressRing(
            progress = (captureButtonUiState as? CaptureButtonUiState.Enabled.Capturing)?.progress,
            captureButtonSize = captureButtonSize
        )
        // Keep the last icon so it stays drawn while fading out.
        val displayedIconResId = rememberLastNonNull(icon?.iconResId)
        AnimatedVisibility(
            visible = icon != null,
            enter = if (disableAnimations) {
                EnterTransition.None
            } else {
                fadeIn(CaptureTokens.FastEffectsAlphaSpec)
            },
            exit = if (disableAnimations) {
                ExitTransition.None
            } else {
                fadeOut(CaptureTokens.FastEffectsAlphaSpec)
            }
        ) {
            displayedIconResId?.let {
                CaptureButtonIcon(
                    iconResId = it,
                    captureButtonSize = captureButtonSize,
                    visualDisableFraction = visualDisableFraction,
                    isCapturing = isCapturing,
                    isNucleusLight = isCaptureButtonNucleusLight(
                        captureButtonUiState = captureButtonUiState,
                        isPressed = isCaptureButtonPressed || isPressedInteraction
                    )
                )
            }
        }
    }
}

/**
 * Returns whether the enabled capture button draws a white nucleus behind its icon.
 *
 * The nucleus is white while the photo-only button is idle or pressed, while the standard-mode
 * button is pressed, and while the video-only button is idle. Otherwise the icon is drawn over the
 * camera preview (idle standard-mode button), the recording color (pressed video-only button and
 * a recording), or the dark disk of a capture in progress.
 *
 * @param captureButtonUiState The state of the capture button.
 * @param isPressed Whether the capture button is pressed.
 */
internal fun isCaptureButtonNucleusLight(
    captureButtonUiState: CaptureButtonUiState,
    isPressed: Boolean
): Boolean = when (captureButtonUiState) {
    is CaptureButtonUiState.Enabled.Idle -> when (captureButtonUiState.captureMode) {
        CaptureMode.STANDARD -> isPressed
        CaptureMode.IMAGE_ONLY -> true
        CaptureMode.VIDEO_ONLY -> !isPressed
    }

    else -> false
}

/**
 * Returns the tint of the icon drawn at the center of the capture button.
 *
 * The icon is dark only on the white nucleus of an enabled button. It is light everywhere else, so
 * that it stays legible: while a capture is in progress, while the button looks disabled, and
 * while the nucleus behind it is transparent or has the recording color.
 *
 * @param isCapturing Whether a capture is in progress.
 * @param isVisuallyDisabled Whether the capture button is shown as disabled.
 * @param isNucleusLight Whether the enabled capture button draws a white nucleus behind the icon;
 *   see [isCaptureButtonNucleusLight].
 */
internal fun captureButtonIconTint(
    isCapturing: Boolean,
    isVisuallyDisabled: Boolean,
    isNucleusLight: Boolean
): Color = when {
    isCapturing -> CAPTURE_BUTTON_ICON_ON_DARK_COLOR
    isVisuallyDisabled -> CAPTURE_BUTTON_ICON_ON_DARK_COLOR.copy(alpha = ALPHA_DISABLED_NUCLEUS)
    isNucleusLight -> CAPTURE_BUTTON_ICON_ON_LIGHT_COLOR
    else -> CAPTURE_BUTTON_ICON_ON_DARK_COLOR
}

/**
 * Semantics property that exposes the current tint of the capture button icon to tests.
 */
@VisibleForTesting
internal val CaptureButtonIconTintProviderKey =
    SemanticsPropertyKey<() -> Color>("CaptureButtonIconTintProvider")

/**
 * The icon drawn at the center of the capture button while it is idle or capturing.
 *
 * While a capture is in progress, the icon lights up: it fades to white on the dark nucleus, and
 * fades back when the capture ends. Between the enabled and visually disabled tints it fades with
 * [visualDisableFraction], together with the nucleus. See [captureButtonIconTint] for the colors.
 * The color changes instantly when [LocalDisableAnimations] is set.
 *
 * The icon is decorative; its description is announced through the capture button's state
 * description.
 *
 * @param iconResId Drawable resource ID of the icon.
 * @param captureButtonSize Diameter of the capture button in dp.
 * @param visualDisableFraction How far the capture button has faded to its visually disabled
 *   appearance; see [animateVisualDisableFraction].
 * @param isCapturing Whether a capture is in progress.
 * @param isNucleusLight Whether the enabled capture button draws a white nucleus behind the icon.
 */
@Composable
private fun CaptureButtonIcon(
    @DrawableRes iconResId: Int,
    captureButtonSize: Float,
    visualDisableFraction: State<Float>,
    isCapturing: Boolean,
    isNucleusLight: Boolean
) {
    val tint = animateVisualDisableColor(
        enabledColor = captureButtonIconTint(
            isCapturing = isCapturing,
            isVisuallyDisabled = false,
            isNucleusLight = isNucleusLight
        ),
        disabledColor = captureButtonIconTint(
            isCapturing = isCapturing,
            isVisuallyDisabled = true,
            isNucleusLight = isNucleusLight
        ),
        visualDisableFraction = visualDisableFraction,
        colorSpec = if (LocalDisableAnimations.current) {
            snap()
        } else {
            CaptureTokens.FastEffectsSpec
        },
        label = "Capture Button Icon Color"
    )
    val painter = painterResource(iconResId)
    Box(
        modifier = Modifier
            .testTag(CAPTURE_BUTTON_ICON)
            .size((captureButtonSize * CAPTURE_BUTTON_ICON_SCALE).dp)
            .semantics { this[CaptureButtonIconTintProviderKey] = tint }
            // Draws the tint in the draw phase, so that the fade doesn't recompose on every frame.
            .drawBehind {
                with(painter) { draw(size = size, colorFilter = ColorFilter.tint(tint())) }
            }
    )
}

/**
 * CompositionLocal to provide the initial pressed state of the capture button.
 * This is primarily used for previews and screenshot tests to force the pressed state.
 */
internal val LocalInitialPressedState = compositionLocalOf { false }

/**
 * The outer ring and translucent background container of the capture button.
 *
 * @param modifier [Modifier] to be applied to the outer container.
 * @param captureButtonSize Diameter of the capture button ring in dp.
 * @param color Lambda provider for the border stroke color of the outer ring. Read during the draw
 * phase.
 * @param borderWidth Lambda provider for the border stroke width. Read during the draw phase. The
 * border is not composed while the width is 0.dp.
 * @param contents Optional composable content rendered inside the ring (such as the nucleus).
 */
@Composable
internal fun CaptureButtonRing(
    modifier: Modifier = Modifier,
    captureButtonSize: Float,
    color: () -> Color,
    borderWidth: () -> Dp = { BORDER_WIDTH },
    contents: (@Composable () -> Unit)? = null
) {
    val disableAnimations = LocalDisableAnimations.current
    val backgroundStyle = LocalCameraControlBackgroundStyle.current
    val backgroundColor = animateCameraControlColorAsState(
        targetValue = backgroundStyle.containerColor,
        animationSpec = if (disableAnimations) snap() else CaptureTokens.FastEffectsSpec,
        label = "backgroundColor"
    )
    val currentBorderWidth by rememberUpdatedState(borderWidth)
    // Only recompose when the border appears or disappears, not on every animation frame.
    val showBorder by remember { derivedStateOf { currentBorderWidth() > 0.dp } }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(captureButtonSize.dp)
                // Read in the draw phase, so that a style change doesn't recompose every frame.
                .drawBehind { drawCircle(backgroundColor.value) }
        )
        contents?.invoke()
        if (showBorder) {
            Box(
                modifier = Modifier
                    .testTag(CAPTURE_BUTTON_RING_BORDER)
                    .size(captureButtonSize.dp)
                    .drawBehind {
                        val strokeWidth = currentBorderWidth().toPx()
                        // Inset by half the stroke so the outer edge matches the ring bounds.
                        drawCircle(
                            color = color(),
                            radius = (size.minDimension - strokeWidth) / 2f,
                            style = Stroke(width = strokeWidth)
                        )
                    }
            )
        }
    }
}

/**
 * CompositionLocal providing the current [SystemClock.uptimeMillis] time to the capture progress
 * ring. Previews and screenshot tests override it to render
 * [CaptureProgressUiState.Estimated] progress at a fixed point in time.
 */
internal val LocalCaptureProgressClock = staticCompositionLocalOf<() -> Long> {
    SystemClock::uptimeMillis
}

/**
 * The progress ring drawn around the edge of the capture button while a capture is in progress.
 *
 * The ring is a white arc in the outer band of the button that starts at 12 o'clock and runs
 * clockwise. It fades in, and its stroke grows from zero width, when [progress] becomes non-null,
 * and fades out when [progress] becomes `null`. Progress moves smoothly and never moves backwards
 * during a capture. Once the progress is complete, the arc spins until the capture ends. See
 * [CaptureProgressRingState] for the transitions. The ring is decorative and has no semantics.
 *
 * @param progress The progress to show, or `null` to hide the ring.
 * @param captureButtonSize Diameter of the capture button ring in dp.
 * @param modifier [Modifier] to be applied to the ring.
 */
@Composable
private fun CaptureProgressRing(
    progress: CaptureProgressUiState?,
    captureButtonSize: Float,
    modifier: Modifier = Modifier
) {
    val disableAnimations = LocalDisableAnimations.current
    val uptimeMillis = LocalCaptureProgressClock.current
    val scope = rememberCoroutineScope()
    val state = remember { CaptureProgressRingState(progress, uptimeMillis()) }
    LaunchedEffect(progress, disableAnimations) {
        state.update(progress, scope, animate = !disableAnimations, uptimeMillis = uptimeMillis)
    }

    val isDrawn by remember { derivedStateOf { state.alpha.value > 0f } }
    val rotation = if (isDrawn && state.isSpinning && !disableAnimations) {
        rememberInfiniteTransition(label = "Capture Progress Ring Rotation").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = PROGRESS_RING_ROTATION_SPEC,
            label = "Capture Progress Ring Rotation Angle"
        )
    } else {
        null
    }

    // The ring is only part of the composition while it is visible.
    if (!isDrawn) return
    Box(
        modifier = modifier
            .size(captureButtonSize.dp)
            .clearAndSetSemantics {}
            .graphicsLayer { alpha = state.alpha.value }
            .drawWithCache {
                // The stroke has its full width except while the ring grows in, so it is created
                // once here instead of on every frame. The animated values are read in the draw
                // block, so they don't rebuild this cache.
                val fullStrokeWidth = PROGRESS_RING_STROKE_WIDTH.toPx()
                val fullStroke = Stroke(width = fullStrokeWidth, cap = StrokeCap.Round)
                onDrawBehind {
                    val strokeScale = state.strokeScale.value
                    val strokeWidth = fullStrokeWidth * strokeScale
                    val sweepFraction = state.sweep.value.coerceIn(0f, 1f)
                    if (strokeWidth <= 0f || sweepFraction <= 0f) return@onDrawBehind
                    // While spinning, the leading end of the arc keeps rotating and the trailing
                    // end follows it, so a full ring shortens into the spinner without moving
                    // backwards.
                    val startAngle = if (state.isSpinning) {
                        PROGRESS_RING_START_ANGLE + (rotation?.value ?: 0f) +
                            (1f - sweepFraction) * 360f
                    } else {
                        PROGRESS_RING_START_ANGLE
                    }
                    // Inset by half the stroke so the outer edge matches the button bounds.
                    drawArc(
                        color = Color.White,
                        startAngle = startAngle,
                        sweepAngle = sweepFraction * 360f,
                        useCenter = false,
                        topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f),
                        size = Size(size.width - strokeWidth, size.height - strokeWidth),
                        style = if (strokeScale == 1f) {
                            fullStroke
                        } else {
                            Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        }
                    )
                }
            }
    )
}

/**
 * Animation state of [CaptureProgressRing] across the captures it shows.
 *
 * Within one capture, the arc never moves backwards:
 * - Unknown progress spins a short arc. When the capture then reports progress, the arc restarts
 *   from the top at that progress.
 * - Known progress fills the arc. If the progress becomes unknown again, the arc stays where it
 *   is.
 * - Once the progress is complete, the arc spins until the capture ends, and further progress is
 *   ignored.
 * - An estimate that has already ended when the capture first shows it never filled the arc, so
 *   it counts as unknown progress, not as complete.
 *
 * The next capture starts from an empty arc, even if the previous ring is still fading out.
 *
 * @param initialProgress The progress shown when the ring is first composed. The ring starts in
 * its final state for this progress, so that previews render without animating.
 * @param nowUptimeMillis The current [SystemClock.uptimeMillis] time.
 */
internal class CaptureProgressRingState(
    initialProgress: CaptureProgressUiState?,
    nowUptimeMillis: Long
) {
    /** Opacity of the ring. */
    val alpha = Animatable(if (initialProgress != null) 1f else 0f)

    /** Stroke width of the ring, as a fraction of [PROGRESS_RING_STROKE_WIDTH]. */
    val strokeScale = Animatable(if (initialProgress != null) 1f else 0f)

    /** Fraction of the ring that the arc covers. */
    val sweep = Animatable(
        if (initialProgress.spinsAt(nowUptimeMillis)) {
            PROGRESS_RING_INDETERMINATE_SWEEP_FRACTION
        } else {
            initialProgress.fractionAt(nowUptimeMillis)
        }
    )

    /** Whether the arc spins, because the progress is unknown or complete. */
    var isSpinning by mutableStateOf(initialProgress.spinsAt(nowUptimeMillis))
        private set

    /** Whether the current capture has reported determinate or estimated progress. */
    private var hasKnownProgress = initialProgress?.asFirstProgressAt(nowUptimeMillis).isKnown()

    /** Whether the progress of the current capture is complete. Later progress is ignored. */
    private var isCompleted = hasKnownProgress && isSpinning

    /** Whether the arc must restart from the top before it shows the next progress. */
    private var restartArc = false

    private var isCapturing = initialProgress != null
    private var visibilityJob: Job? = null
    private var progressJob: Job? = null

    /**
     * Animates the ring to show [progress].
     *
     * @param progress The progress of the capture, or `null` if no capture is in progress.
     * @param scope The scope that runs the animations. They outlive a single [progress] value.
     * @param animate Whether to animate changes, or apply them immediately.
     * @param uptimeMillis Returns the current [SystemClock.uptimeMillis] time.
     */
    fun update(
        progress: CaptureProgressUiState?,
        scope: CoroutineScope,
        animate: Boolean,
        uptimeMillis: () -> Long
    ) {
        if (progress == null) {
            if (isCapturing) hide(scope, animate)
            return
        }
        val isNewCapture = !isCapturing
        if (isNewCapture) {
            // A capture that starts while the previous ring is still fading out fades it back in
            // and keeps the stroke width, but shows only its own progress.
            show(scope, animate, restartStroke = alpha.value == 0f)
            isCompleted = false
            hasKnownProgress = false
            restartArc = true
        }
        val shownProgress = if (hasKnownProgress) {
            progress
        } else {
            progress.asFirstProgressAt(uptimeMillis())
        }
        val isKnown = shownProgress.isKnown()
        if (!isNewCapture) {
            // Leave the animation that is running in place.
            if (isCompleted || (!isKnown && hasKnownProgress)) return
            if (isKnown && !hasKnownProgress) restartArc = true
        }
        hasKnownProgress = hasKnownProgress || isKnown
        progressJob?.cancel()
        progressJob = scope.launch { animateProgress(shownProgress, animate, uptimeMillis) }
    }

    private fun show(scope: CoroutineScope, animate: Boolean, restartStroke: Boolean) {
        isCapturing = true
        visibilityJob?.cancel()
        visibilityJob = scope.launch {
            if (restartStroke) strokeScale.snapTo(0f)
            launch { alpha.animateToOrSnap(1f, CaptureTokens.DefaultEffectsFloatSpec, animate) }
            strokeScale.animateToOrSnap(1f, CaptureTokens.FastSpatialFloatSpec, animate)
        }
    }

    private fun hide(scope: CoroutineScope, animate: Boolean) {
        isCapturing = false
        progressJob?.cancel()
        visibilityJob?.cancel()
        visibilityJob = scope.launch {
            alpha.animateToOrSnap(0f, CaptureTokens.DefaultEffectsFloatSpec, animate)
        }
    }

    private suspend fun animateProgress(
        progress: CaptureProgressUiState,
        animate: Boolean,
        uptimeMillis: () -> Long
    ) {
        if (restartArc) {
            isSpinning = false
            sweep.snapTo(0f)
            // Cleared only after the arc is reset, in case this coroutine is cancelled first.
            restartArc = false
        }
        when (progress) {
            CaptureProgressUiState.Indeterminate -> startSpinning(animate)

            is CaptureProgressUiState.Determinate -> {
                val target = maxOf(progress.fraction, sweep.value)
                if (target < 1f) {
                    sweep.animateToOrSnap(target, CaptureTokens.ProgressFloatSpec, animate)
                } else {
                    isCompleted = true
                    // The progress spring settles slowly near its target, so finish with a tween
                    // to start spinning as soon as the ring fills.
                    sweep.animateToOrSnap(1f, PROGRESS_RING_COMPLETE_SPEC, animate)
                    startSpinning(animate)
                }
            }

            is CaptureProgressUiState.Estimated -> {
                val nowUptimeMillis = uptimeMillis()
                sweep.snapTo(maxOf(progress.fractionAt(nowUptimeMillis), sweep.value))
                // Whole milliseconds until the estimate ends. Deriving this from the fraction
                // instead would round a nearly complete estimate down to no time at all.
                val remainingMillis =
                    (progress.startedAtUptimeMillis + progress.durationMillis - nowUptimeMillis)
                        .coerceIn(0L, Int.MAX_VALUE.toLong())
                        .toInt()
                if (animate && remainingMillis > 0) {
                    sweep.animateTo(1f, tween(remainingMillis, easing = LinearEasing))
                }
                // Without animation, the arc stays at the current time unless the estimate has
                // already ended.
                if (animate || sweep.value >= 1f) {
                    isCompleted = true
                    startSpinning(animate)
                }
            }
        }
    }

    private suspend fun startSpinning(animate: Boolean) {
        isSpinning = true
        // Bring the arc to the spinner's length while it spins: a full ring shortens, so the
        // progress flows into the spinner, and an empty one grows.
        sweep.animateToOrSnap(
            PROGRESS_RING_INDETERMINATE_SWEEP_FRACTION,
            PROGRESS_RING_SPIN_TRANSITION_SPEC,
            animate
        )
    }
}

private suspend fun Animatable<Float, AnimationVector1D>.animateToOrSnap(
    targetValue: Float,
    animationSpec: AnimationSpec<Float>,
    animate: Boolean
) {
    if (animate) animateTo(targetValue, animationSpec) else snapTo(targetValue)
}

/** Returns the fraction of this progress that is complete at [nowUptimeMillis]. */
private fun CaptureProgressUiState?.fractionAt(nowUptimeMillis: Long): Float = when (this) {
    is CaptureProgressUiState.Determinate -> fraction
    is CaptureProgressUiState.Estimated ->
        ((nowUptimeMillis - startedAtUptimeMillis).toFloat() / durationMillis).coerceIn(0f, 1f)
    CaptureProgressUiState.Indeterminate, null -> 0f
}

/** Whether the ring spins for this progress at [nowUptimeMillis]. */
private fun CaptureProgressUiState?.spinsAt(nowUptimeMillis: Long): Boolean =
    this is CaptureProgressUiState.Indeterminate ||
        (this != null && fractionAt(nowUptimeMillis) >= 1f)

/**
 * Returns how the ring shows this progress when it is the first known progress of a capture at
 * [nowUptimeMillis]. An estimate that has already ended is shown as
 * [CaptureProgressUiState.Indeterminate]: the ring never showed it filling, so it starts as a
 * spinner and still shows progress that the capture reports later.
 */
private fun CaptureProgressUiState.asFirstProgressAt(
    nowUptimeMillis: Long
): CaptureProgressUiState =
    if (this is CaptureProgressUiState.Estimated && fractionAt(nowUptimeMillis) >= 1f) {
        CaptureProgressUiState.Indeterminate
    } else {
        this
    }

/** Whether this is progress with a known fraction, rather than unknown or no progress. */
private fun CaptureProgressUiState?.isKnown(): Boolean =
    this is CaptureProgressUiState.Determinate || this is CaptureProgressUiState.Estimated

/**
 * A nucleus for the capture button can be dragged to lock the pressed video recording.
 */
@Composable
private fun LockSwitchCaptureButtonNucleus(
    modifier: Modifier = Modifier,
    captureButtonUiState: CaptureButtonUiState,
    captureButtonSize: Float,
    switchWidth: Dp,
    switchPositionProvider: () -> Float,
    onToggleSwitchPosition: () -> Unit,
    shouldBeLocked: () -> Boolean,
    visualDisableFraction: State<Float> = NotVisuallyDisabled,
    isTapping: Boolean
) {
    val captureButtonDiameter = captureButtonSize.dp
    val pressedNucleusSize = (captureButtonSize * LOCK_SWITCH_PRESSED_NUCLEUS_SCALE).dp
    val switchHeight = pressedNucleusSize * LOCK_SWITCH_HEIGHT_SCALE
    val ringClearance = (captureButtonSize * LOCK_SWITCH_RING_CLEARANCE_SCALE).dp
    // Distance from ring center to outside the outer ring with clearance so the dragged nucleus
    // sits cleanly apart from the ring.
    val lockTravel = (captureButtonDiameter + pressedNucleusSize) / 2 + ringClearance
    // Capsule width placing both semicircular endcap centers at the resting (0f) and locked (1f)
    // nucleus centers so padding around the nucleus is uniform on all sides.
    val trackWidth = lockTravel + switchHeight
    val disableAnimations = LocalDisableAnimations.current
    val lockVideoRecordingDesc = stringResource(R.string.capture_button_lock_video_recording)

    Box(
        modifier = modifier
            .width(switchWidth),
        contentAlignment = Alignment.Center

    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .offset(x = -lockTravel / 2)
                .requiredSize(width = trackWidth, height = switchHeight)
        ) {
            // grey cylinder offset to the left and fades in when pressed recording
            val isVisible =
                captureButtonUiState == CaptureButtonUiState.Enabled.Recording.PressedRecording
            AnimatedVisibility(
                visible = isVisible,
                enter = if (disableAnimations) EnterTransition.None else fadeIn(),
                exit = ExitTransition.None
            ) {
                // grey cylinder
                Canvas(
                    modifier = Modifier
                        .size(trackWidth, switchHeight)
                        .alpha(LOCK_SWITCH_ALPHA)
                ) {
                    drawRoundRect(
                        color = Color.Black,
                        cornerRadius = CornerRadius((switchHeight / 2).toPx())
                    )
                }
            }
        }

        // small moveable Circle remains centered.
        // is behind lock icon but in front of the switch background

        CaptureButtonNucleus(
            modifier = Modifier.offset {
                IntOffset(
                    x = (-lockTravel.toPx() * switchPositionProvider()).roundToInt(),
                    y = 0
                )
            },
            captureButtonSize = captureButtonSize,
            captureButtonUiState = captureButtonUiState,
            pressedVideoCaptureScale = LOCK_SWITCH_PRESSED_NUCLEUS_SCALE,
            isTapping = isTapping,
            visualDisableFraction = visualDisableFraction
        )

        // lock icon, aligned with the fully-dragged nucleus center
        AnimatedVisibility(
            visible = captureButtonUiState ==
                CaptureButtonUiState.Enabled.Recording.PressedRecording,
            enter = if (disableAnimations) EnterTransition.None else fadeIn(),
            exit = ExitTransition.None
        ) {
            Box(
                modifier = Modifier
                    .offset(x = -lockTravel)
                    .size(LOCK_ICON_TOUCH_TARGET_SIZE)
                    .semantics {
                        contentDescription = lockVideoRecordingDesc
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = onToggleSwitchPosition
                    )
            ) {
                Icon(
                    modifier = Modifier
                        .size(
                            (switchHeight * LOCK_ICON_HEIGHT_SCALE)
                                .coerceAtMost(LOCK_ICON_MAX_VISUAL_SIZE)
                        )
                        .align(Alignment.Center),
                    tint = Color.White,
                    painter = if (shouldBeLocked()) {
                        painterResource(R.drawable.ic_lock)
                    } else {
                        painterResource(R.drawable.ic_lock_open)
                    },
                    contentDescription = null
                )
            }
        }
    }
}

private enum class NucleusSizeState {
    Unavailable,
    IdleStandard,
    PressedStandard,
    IdleImageOnly,
    IdleVideoOnly,
    PressedImage,
    RecordingPressed,
    RecordingLocked,
    Capturing
}

/**
 * The animated center of the capture button. It serves as a visual indicator of the current capture and recording states.
 *
 * @param captureButtonSize diameter of the capture button ring that this is scaled to
 * @param isTapping true if the capture button is physically pressed on
 * @param idleImageCaptureScale the scale factor for the idle size of the image-only nucleus, also used for the pressed size of the standard-mode nucleus. Must be between 0 and 1.
 * @param idleVideoCaptureScale the scale factor for the idle size of the video-only nucleus. Must be between 0 and 1.
 * @param pressedVideoCaptureScale the scale factor for the pressed size of the video-only nucleus. Must be between 0 and 1.
 * @param visualDisableFraction how far the capture button has faded to its visually disabled
 *   appearance; see [animateVisualDisableFraction].
 */
@Composable
internal fun CaptureButtonNucleus(
    modifier: Modifier = Modifier,
    captureButtonUiState: CaptureButtonUiState,
    isTapping: Boolean,
    captureButtonSize: Float,
    recordingColor: Color = CaptureTokens.RecordingRed,
    imageCaptureModeColor: Color = Color.White,
    idleImageCaptureScale: Float = IDLE_IMAGE_CAPTURE_SCALE,
    idleVideoCaptureScale: Float = IDLE_VIDEO_CAPTURE_SCALE,
    pressedVideoCaptureScale: Float = IDLE_IMAGE_CAPTURE_SCALE,
    visualDisableFraction: State<Float> = NotVisuallyDisabled
) {
    require(idleImageCaptureScale in 0f..1f) {
        "value must be between 0 and 1 to remain within the bounds of the capture button"
    }
    require(idleVideoCaptureScale in 0f..1f) {
        "value must be between 0 and 1 to remain within the bounds of the capture button"
    }
    require(pressedVideoCaptureScale in 0f..1f) {
        "value must be between 0 and 1 to remain within the bounds of the capture button"
    }

    val currentUiState = rememberUpdatedState(captureButtonUiState)
    val disableAnimations = LocalDisableAnimations.current

    val nucleusSizeState = when (val uiState = currentUiState.value) {
        CaptureButtonUiState.Enabled.Recording.LockedRecording -> NucleusSizeState.RecordingLocked
        CaptureButtonUiState.Enabled.Recording.Starting,
        CaptureButtonUiState.Enabled.Recording.PressedRecording -> NucleusSizeState.RecordingPressed
        CaptureButtonUiState.Unavailable -> NucleusSizeState.Unavailable
        is CaptureButtonUiState.Enabled.Capturing -> NucleusSizeState.Capturing
        is CaptureButtonUiState.Enabled.Idle -> when (uiState.captureMode) {
            CaptureMode.STANDARD ->
                if (isTapping) {
                    NucleusSizeState.PressedStandard
                } else {
                    NucleusSizeState.IdleStandard
                }
            CaptureMode.IMAGE_ONLY ->
                if (isTapping) {
                    NucleusSizeState.PressedImage
                } else {
                    NucleusSizeState.IdleImageOnly
                }
            CaptureMode.VIDEO_ONLY -> NucleusSizeState.IdleVideoOnly
        }
    }

    val sizeTransition = updateTransition(
        targetState = nucleusSizeState,
        label = "Nucleus Size Transition"
    )

    val rawCenterShapeSize by sizeTransition.animateDp(
        transitionSpec = {
            val isStandardTap =
                NucleusSizeState.IdleStandard isTransitioningTo NucleusSizeState.PressedStandard ||
                    NucleusSizeState.PressedStandard isTransitioningTo NucleusSizeState.IdleStandard
            when {
                disableAnimations -> snap()
                isStandardTap -> CaptureTokens.SnappyStandardTapSpatialSpec
                else -> CaptureTokens.FastSpatialSpec
            }
        },
        label = "Nucleus Size"
    ) { state ->
        when (state) {
            // inner circle becomes a square when locked
            NucleusSizeState.RecordingLocked ->
                (captureButtonSize * LOCKED_RECORDING_NUCLEUS_SCALE).dp
            NucleusSizeState.RecordingPressed ->
                (captureButtonSize * pressedVideoCaptureScale).dp
            NucleusSizeState.Unavailable -> 0.dp
            NucleusSizeState.IdleStandard ->
                (captureButtonSize * IDLE_STANDARD_LATENT_SCALE).dp
            // large white circle will be visible on IMAGE_ONLY and when STANDARD is pressed
            NucleusSizeState.PressedStandard,
            NucleusSizeState.IdleImageOnly ->
                (captureButtonSize * idleImageCaptureScale).dp
            // small red circle will be visible on VIDEO_ONLY
            NucleusSizeState.IdleVideoOnly ->
                (captureButtonSize * idleVideoCaptureScale).dp
            NucleusSizeState.PressedImage ->
                (captureButtonSize * PRESSED_IMAGE_CAPTURE_SCALE).dp
            // dark disk inside the progress ring, inset by the ring
            NucleusSizeState.Capturing -> captureButtonSize.dp - PROGRESS_RING_STROKE_WIDTH * 2
        }
    }
    val centerShapeSize = rawCenterShapeSize.coerceAtLeast(0.dp)

    val rawCornerRadius by animateDpAsState(
        targetValue = if (nucleusSizeState == NucleusSizeState.RecordingLocked) {
            LOCKED_CORNER_RADIUS
        } else {
            ((captureButtonSize * PRESSED_IMAGE_CAPTURE_SCALE) / 2f).dp
        },
        animationSpec = if (disableAnimations) snap() else CaptureTokens.FastSpatialSpec,
        label = "Nucleus Corner Radius"
    )
    val cornerRadius = rawCornerRadius.coerceIn(0.dp, (centerShapeSize / 2).coerceAtLeast(0.dp))

    val targetEnabledNucleusColor = when (nucleusSizeState) {
        NucleusSizeState.IdleStandard,
        NucleusSizeState.Unavailable -> imageCaptureModeColor.copy(alpha = 0f)
        NucleusSizeState.PressedStandard ->
            imageCaptureModeColor.copy(alpha = ALPHA_PRESSED_STANDARD)
        NucleusSizeState.IdleImageOnly,
        NucleusSizeState.PressedImage -> imageCaptureModeColor
        NucleusSizeState.IdleVideoOnly ->
            if (isTapping) recordingColor else imageCaptureModeColor
        NucleusSizeState.RecordingPressed,
        NucleusSizeState.RecordingLocked -> recordingColor
        NucleusSizeState.Capturing -> Color.Black.copy(alpha = ALPHA_BLACK_60)
    }
    val nucleusColor = animateVisualDisableColor(
        enabledColor = targetEnabledNucleusColor,
        // A capture keeps its color, because the capturing and disabled colors are the same.
        disabledColor = disabledNucleusColor(
            isEnabledNucleusHidden = nucleusSizeState == NucleusSizeState.IdleStandard ||
                nucleusSizeState == NucleusSizeState.PressedStandard ||
                nucleusSizeState == NucleusSizeState.Unavailable
        ),
        visualDisableFraction = visualDisableFraction,
        colorSpec = if (
            disableAnimations || nucleusSizeState == NucleusSizeState.PressedStandard
        ) {
            snap()
        } else {
            CaptureTokens.FastEffectsSpec
        },
        label = "Nucleus Color"
    )

    // this box contains and centers everything
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        // this box is the inner circle
        Box(
            modifier = Modifier
                .size(centerShapeSize)
                .drawBehind {
                    drawRoundRect(
                        color = nucleusColor(),
                        cornerRadius = CornerRadius(cornerRadius.toPx())
                    )
                }
        )
    }
}

@Composable
internal fun PreviewCaptureButton(
    captureButtonUiState: CaptureButtonUiState,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.CenterEnd,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
) {
    MaterialTheme(colorScheme = darkColorScheme()) {
        CompositionLocalProvider(
            LocalContentColor provides Color.White
        ) {
            Box(
                modifier = modifier
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Gray, Color.DarkGray)
                        )
                    ),
                contentAlignment = contentAlignment
            ) {
                CaptureButton(
                    modifier = Modifier,
                    onImageCapture = {},
                    onStartRecording = {},
                    onStopRecording = {},
                    onLockVideoRecording = {},
                    onIncrementZoom = {},
                    captureButtonUiState = captureButtonUiState,
                    interactionSource = interactionSource
                )
            }
        }
    }
}

@Preview
@Composable
internal fun CaptureButtonUnavailablePreview() {
    PreviewCaptureButton(
        captureButtonUiState = CaptureButtonUiState.Unavailable
    )
}

@Preview
@Composable
internal fun IdleStandardCaptureButtonPreview() {
    PreviewCaptureButton(
        captureButtonUiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD)
    )
}

@Preview
@Composable
internal fun IdleImageCaptureButtonPreview() {
    PreviewCaptureButton(
        captureButtonUiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.IMAGE_ONLY)
    )
}

@Preview
@Composable
internal fun IdleVideoOnlyCaptureButtonPreview() {
    PreviewCaptureButton(
        captureButtonUiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.VIDEO_ONLY)
    )
}

@Preview
@Composable
internal fun IdleStandardCaptureButtonDisabledPreview() {
    PreviewCaptureButton(
        captureButtonUiState = CaptureButtonUiState.Enabled.Idle(
            CaptureMode.STANDARD,
            isEnabled = false
        )
    )
}

@Preview
@Composable
internal fun IdleImageCaptureButtonDisabledPreview() {
    PreviewCaptureButton(
        captureButtonUiState = CaptureButtonUiState.Enabled.Idle(
            CaptureMode.IMAGE_ONLY,
            isEnabled = false
        )
    )
}

@Preview
@Composable
internal fun IdleVideoOnlyCaptureButtonDisabledPreview() {
    PreviewCaptureButton(
        captureButtonUiState = CaptureButtonUiState.Enabled.Idle(
            CaptureMode.VIDEO_ONLY,
            isEnabled = false
        )
    )
}

@Preview
@Composable
internal fun PressedImageCaptureButtonPreview() {
    CompositionLocalProvider(LocalInitialPressedState provides true) {
        PreviewCaptureButton(
            captureButtonUiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.IMAGE_ONLY)
        )
    }
}

@Preview
@Composable
internal fun CapturingIndeterminateCaptureButtonPreview() {
    PreviewCaptureButton(
        captureButtonUiState = CaptureButtonUiState.Enabled.Capturing(
            CaptureProgressUiState.Indeterminate
        )
    )
}

@Preview
@Composable
internal fun CapturingDeterminateCaptureButtonPreview() {
    PreviewCaptureButton(
        captureButtonUiState = CaptureButtonUiState.Enabled.Capturing(
            CaptureProgressUiState.Determinate(fraction = 0.5f)
        )
    )
}

@Preview
@Composable
internal fun CapturingEstimatedCaptureButtonPreview() {
    // Renders the estimated progress a third of the way through the capture.
    CompositionLocalProvider(LocalCaptureProgressClock provides { 1_000L }) {
        PreviewCaptureButton(
            captureButtonUiState = CaptureButtonUiState.Enabled.Capturing(
                CaptureProgressUiState.Estimated(
                    startedAtUptimeMillis = 0L,
                    durationMillis = 3_000L
                )
            )
        )
    }
}

@Preview
@Composable
internal fun LockSwitchUnlockedPressedRecordingPreview() {
    // box is here to account for the offset lock switch
    PreviewCaptureButton(
        captureButtonUiState = CaptureButtonUiState.Enabled.Recording.PressedRecording,
        modifier = Modifier.width(172.dp),
        contentAlignment = Alignment.CenterEnd
    )
}

@Preview
@Composable
internal fun LockedRecordingPreview() {
    PreviewCaptureButton(
        captureButtonUiState = CaptureButtonUiState.Enabled.Recording.LockedRecording
    )
}

@Preview
@Composable
internal fun LockSwitchLockedAtThresholdPressedRecordingPreview() {
    // box is here to account for the offset lock switch
    Box(
        modifier = Modifier
            .width(172.dp)
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.Gray, Color.DarkGray)
                )
            ),
        contentAlignment = Alignment.CenterEnd
    ) {
        CaptureButtonRing(
            captureButtonSize = DEFAULT_CAPTURE_BUTTON_SIZE,
            color = { Color.Transparent }
        ) {
            LockSwitchCaptureButtonNucleus(
                captureButtonSize = DEFAULT_CAPTURE_BUTTON_SIZE,
                captureButtonUiState = CaptureButtonUiState.Enabled.Recording.PressedRecording,
                switchWidth = (DEFAULT_CAPTURE_BUTTON_SIZE * LOCK_SWITCH_WIDTH_SCALE).dp,
                switchPositionProvider = { MINIMUM_LOCK_THRESHOLD },
                onToggleSwitchPosition = {},
                shouldBeLocked = { true },
                isTapping = false
            )
        }
    }
}

@Preview
@Composable
internal fun LockSwitchLockedPressedRecordingPreview() {
    // box is here to account for the offset lock switch
    Box(
        modifier = Modifier
            .width(172.dp)
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.Gray, Color.DarkGray)
                )
            ),
        contentAlignment = Alignment.CenterEnd
    ) {
        CaptureButtonRing(
            captureButtonSize = DEFAULT_CAPTURE_BUTTON_SIZE,
            color = { Color.Transparent }
        ) {
            LockSwitchCaptureButtonNucleus(
                captureButtonSize = DEFAULT_CAPTURE_BUTTON_SIZE,
                captureButtonUiState = CaptureButtonUiState.Enabled.Recording.PressedRecording,
                switchWidth = (DEFAULT_CAPTURE_BUTTON_SIZE * LOCK_SWITCH_WIDTH_SCALE).dp,
                switchPositionProvider = { 1f },
                onToggleSwitchPosition = {},
                shouldBeLocked = { true },
                isTapping = false
            )
        }
    }
}
