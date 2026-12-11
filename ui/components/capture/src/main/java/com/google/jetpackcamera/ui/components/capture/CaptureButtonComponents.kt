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

import android.view.KeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonUiState
import kotlin.math.roundToInt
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
private const val ALPHA_PRESSED_STANDARD = 0.9f
private const val ALPHA_WHITE_20 = 0.2f
private const val ALPHA_BLACK_60 = 0.6f

// minimum time the pressed state stays visible after a fast tap is released
private const val PRESS_RELEASE_DELAY_MS = 50L

private val BORDER_WIDTH = 3.dp
private val LOCKED_CORNER_RADIUS = 8.dp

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

    LaunchedEffect(captureButtonUiState) {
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
 * @param captureButtonUiState The current UI state of the capture button.
 * @param delayMillis The duration to wait before visually disabling the button.
 * @return A [State] holding `true` if the button should be visually disabled, `false` otherwise.
 */
@Composable
internal fun rememberDebouncedVisuallyDisabled(
    captureButtonUiState: CaptureButtonUiState,
    delayMillis: Long = 1000L
): State<Boolean> {
    val isVisuallyDisabled = remember {
        mutableStateOf(!captureButtonUiState.isEnabled)
    }
    LaunchedEffect(captureButtonUiState) {
        if (!captureButtonUiState.isEnabled) {
            val shouldDebounce = (captureButtonUiState as? CaptureButtonUiState.Enabled.Idle)
                ?.debounceVisualDisable ?: true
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

    val animatedColor = animateColorAsState(
        targetValue = when {
            !isStandardIdle -> Color.Transparent
            isVisuallyDisabled -> LocalContentColor.current.copy(alpha = 0.2f)
            else -> LocalContentColor.current
        },
        animationSpec = when {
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
                }
            }
            .focusable()
            .then(gestureModifier),
        captureButtonSize = captureButtonSize,
        color = { animatedColor.value },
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
                isVisuallyDisabled = isVisuallyDisabled,
                isTapping = isCaptureButtonPressed || isPressedInteraction
            )
        } else {
            CaptureButtonNucleus(
                captureButtonUiState = captureButtonUiState,
                isTapping = isCaptureButtonPressed || isPressedInteraction,
                captureButtonSize = captureButtonSize,
                isVisuallyDisabled = isVisuallyDisabled
            )
        }
    }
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
    val targetBackgroundColor = when (backgroundStyle) {
        CameraControlBackgroundStyle.WHITE_20 -> Color.White.copy(alpha = ALPHA_WHITE_20)
        CameraControlBackgroundStyle.BLACK_60 -> Color.Black.copy(alpha = ALPHA_BLACK_60)
    }
    val backgroundColor by animateColorAsState(
        targetValue = targetBackgroundColor,
        animationSpec = if (disableAnimations) {
            snap()
        } else {
            CaptureTokens.FastEffectsSpec
        },
        label = "backgroundColor"
    )
    val currentBorderWidth by rememberUpdatedState(borderWidth)
    // Only recompose when the border appears or disappears, not on every animation frame.
    val showBorder by remember { derivedStateOf { currentBorderWidth() > 0.dp } }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(captureButtonSize.dp)
                .background(backgroundColor, CircleShape)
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
    isVisuallyDisabled: Boolean = false,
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
            isVisuallyDisabled = isVisuallyDisabled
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
    RecordingLocked
}

/**
 * The animated center of the capture button. It serves as a visual indicator of the current capture and recording states.
 *
 * @param captureButtonSize diameter of the capture button ring that this is scaled to
 * @param isTapping true if the capture button is physically pressed on
 * @param idleImageCaptureScale the scale factor for the idle size of the image-only nucleus, also used for the pressed size of the standard-mode nucleus. Must be between 0 and 1.
 * @param idleVideoCaptureScale the scale factor for the idle size of the video-only nucleus. Must be between 0 and 1.
 * @param pressedVideoCaptureScale the scale factor for the pressed size of the video-only nucleus. Must be between 0 and 1.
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
    isVisuallyDisabled: Boolean = false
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

    val targetNucleusColor = if (isVisuallyDisabled) {
        Color.Black.copy(alpha = ALPHA_DISABLED_NUCLEUS)
    } else {
        when (nucleusSizeState) {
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
        }
    }

    val animatedColor by animateColorAsState(
        targetValue = targetNucleusColor,
        animationSpec = if (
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
                .clip(RoundedCornerShape(cornerRadius))
                .background(animatedColor)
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
