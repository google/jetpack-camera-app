/*
 * Copyright (C) 2026 The Android Open Source Project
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

import android.content.Context
import android.view.KeyEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class CaptureButtonGestureTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun remountingInIdleAfterVideoOnlyTap_doesNotWipeLockedState() {
        var mountKey by mutableIntStateOf(0)
        var isLocked = false
        val lockCalls = mutableListOf<Boolean>()
        var startCount = 0

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    key(mountKey) {
                        CaptureButton(
                            captureButtonUiState = CaptureButtonUiState.Enabled.Idle(
                                captureMode = CaptureMode.VIDEO_ONLY,
                                isEnabled = true
                            ),
                            onStartVideoRecording = { startCount++ },
                            onLockVideoRecording = {
                                isLocked = it
                                lockCalls += it
                            }
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        // Tap in VIDEO_ONLY locks and starts recording.
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput { click() }
        composeTestRule.waitForIdle()
        assertThat(startCount).isEqualTo(1)
        assertThat(isLocked).isTrue()
        assertThat(lockCalls).containsExactly(true)

        // Remount while UI state is still Idle (e.g. before VideoRecordingState.Starting arrives).
        composeTestRule.runOnIdle { mountKey++ }
        composeTestRule.waitForIdle()

        assertThat(isLocked).isTrue()
        assertThat(lockCalls).containsExactly(true)
    }

    @Test
    fun recordingToUnavailableToIdle_resetsLockedStateOnlyOnIdle() {
        var uiState: CaptureButtonUiState by mutableStateOf(
            CaptureButtonUiState.Enabled.Recording.LockedRecording
        )
        val lockCalls = mutableListOf<Boolean>()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CaptureButton(
                        captureButtonUiState = uiState,
                        onLockVideoRecording = { lockCalls += it }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        assertThat(lockCalls).isEmpty()

        // Transient Unavailable does not prematurely clear lock.
        composeTestRule.runOnIdle { uiState = CaptureButtonUiState.Unavailable }
        composeTestRule.waitForIdle()
        assertThat(lockCalls).isEmpty()

        // Returning to Idle after Unavailable still clears lock because wasRecording was retained.
        composeTestRule.runOnIdle {
            uiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD)
        }
        composeTestRule.waitForIdle()
        assertThat(lockCalls).containsExactly(false)
    }

    @Test
    fun tapCanceledByDragOutsideBounds_doesNotCaptureStartLockOrStop() {
        var uiState: CaptureButtonUiState by mutableStateOf(
            CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD, isEnabled = true)
        )
        var imageCaptureCount = 0
        var startRecordingCount = 0
        var stopRecordingCount = 0
        val lockCalls = mutableListOf<Boolean>()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CaptureButton(
                        captureButtonUiState = uiState,
                        onCaptureImage = { imageCaptureCount++ },
                        onStartVideoRecording = { startRecordingCount++ },
                        onStopVideoRecording = { stopRecordingCount++ },
                        onLockVideoRecording = { lockCalls += it }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // 1. STANDARD Idle: drag off bounds before longPressTimeoutMillis and release.
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput {
            down(center)
            moveTo(Offset(center.x, bottom + 250f))
            up()
        }
        composeTestRule.mainClock.advanceTimeBy(1_000L)
        composeTestRule.waitForIdle()
        assertThat(imageCaptureCount).isEqualTo(0)
        assertThat(startRecordingCount).isEqualTo(0)
        assertThat(lockCalls).isEmpty()

        // 2. VIDEO_ONLY Idle: drag off bounds must not start or lock recording.
        composeTestRule.runOnIdle {
            uiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.VIDEO_ONLY, isEnabled = true)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput {
            down(center)
            moveTo(Offset(center.x, bottom + 250f))
            up()
        }
        composeTestRule.mainClock.advanceTimeBy(1_000L)
        composeTestRule.waitForIdle()
        assertThat(startRecordingCount).isEqualTo(0)
        assertThat(lockCalls).isEmpty()

        // 3. LockedRecording: drag off bounds must not stop the locked recording.
        composeTestRule.runOnIdle {
            uiState = CaptureButtonUiState.Enabled.Recording.LockedRecording
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput {
            down(center)
            moveTo(Offset(center.x, bottom + 250f))
            up()
        }
        composeTestRule.mainClock.advanceTimeBy(1_000L)
        composeTestRule.waitForIdle()
        assertThat(stopRecordingCount).isEqualTo(0)
    }

    @Test
    fun disposedMidBriefTap_doesNotCaptureStartLockOrStop() {
        val states = listOf(
            CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD, isEnabled = true),
            CaptureButtonUiState.Enabled.Idle(CaptureMode.VIDEO_ONLY, isEnabled = true),
            CaptureButtonUiState.Enabled.Recording.LockedRecording
        )
        var currentState by mutableStateOf<CaptureButtonUiState>(states.first())
        var showButton by mutableStateOf(true)
        var imageCaptureCount = 0
        var startRecordingCount = 0
        var stopRecordingCount = 0
        val lockCalls = mutableListOf<Boolean>()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (showButton) {
                        CaptureButton(
                            captureButtonUiState = currentState,
                            onCaptureImage = { imageCaptureCount++ },
                            onStartVideoRecording = { startRecordingCount++ },
                            onStopVideoRecording = { stopRecordingCount++ },
                            onLockVideoRecording = { lockCalls += it }
                        )
                    }
                }
            }
        }

        for (state in states) {
            composeTestRule.runOnIdle {
                currentState = state
                showButton = true
            }
            composeTestRule.waitForIdle()

            // Press down without lifting, then dispose before longPressTimeoutMillis.
            composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput { down(center) }
            composeTestRule.runOnIdle { showButton = false }
            composeTestRule.waitForIdle()
            composeTestRule.mainClock.advanceTimeBy(1_000L)
            composeTestRule.waitForIdle()
            // Clear synthetic pointer in the test dispatcher before the next iteration.
            composeTestRule.onRoot().performTouchInput { cancel() }
            composeTestRule.waitForIdle()
        }

        assertThat(imageCaptureCount).isEqualTo(0)
        assertThat(startRecordingCount).isEqualTo(0)
        assertThat(stopRecordingCount).isEqualTo(0)
        assertThat(lockCalls).isEmpty()
    }

    @Test
    fun disabledMidPress_doesNotClickStartOrLock() {
        var uiState: CaptureButtonUiState by mutableStateOf(
            CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD, isEnabled = true)
        )
        var imageCaptureCount = 0
        var startRecordingCount = 0
        val lockCalls = mutableListOf<Boolean>()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CaptureButton(
                        captureButtonUiState = uiState,
                        onCaptureImage = { imageCaptureCount++ },
                        onStartVideoRecording = { startRecordingCount++ },
                        onLockVideoRecording = { lockCalls += it }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // STANDARD Idle -> disabled mid-press
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput { down(center) }
        composeTestRule.runOnIdle {
            uiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD, isEnabled = false)
        }
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.advanceTimeBy(1_000L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput { up() }
        composeTestRule.waitForIdle()

        // VIDEO_ONLY Idle -> disabled mid-press
        composeTestRule.runOnIdle {
            uiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.VIDEO_ONLY, isEnabled = true)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput { down(center) }
        composeTestRule.runOnIdle {
            uiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.VIDEO_ONLY, isEnabled = false)
        }
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.advanceTimeBy(1_000L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput { up() }
        composeTestRule.waitForIdle()

        assertThat(imageCaptureCount).isEqualTo(0)
        assertThat(startRecordingCount).isEqualTo(0)
        assertThat(lockCalls).isEmpty()
    }

    @Test
    fun disposedMidPressedRecordingHold_stopsRecording() {
        var uiState: CaptureButtonUiState by mutableStateOf(
            CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD, isEnabled = true)
        )
        var showButton by mutableStateOf(true)
        var startRecordingCount = 0
        var stopRecordingCount = 0

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (showButton) {
                        CaptureButton(
                            captureButtonUiState = uiState,
                            onStartVideoRecording = {
                                startRecordingCount++
                                uiState = CaptureButtonUiState.Enabled.Recording.PressedRecording
                            },
                            onStopVideoRecording = { stopRecordingCount++ }
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100L)
            moveBy(Offset(1f, 0f))
        }
        composeTestRule.waitForIdle()
        assertThat(startRecordingCount).isEqualTo(1)
        assertThat(stopRecordingCount).isEqualTo(0)

        // Dispose while finger is still holding a PressedRecording session.
        composeTestRule.runOnIdle { showButton = false }
        composeTestRule.waitForIdle()
        assertThat(stopRecordingCount).isEqualTo(1)
    }

    @Test
    fun volumeKeyDisposedMidHold_stopsPressedRecording_butDoesNotClickIdleOrStopLocked() {
        var uiState: CaptureButtonUiState by mutableStateOf(
            CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD, isEnabled = true)
        )
        var showButton by mutableStateOf(true)
        var imageCaptureCount = 0
        var startRecordingCount = 0
        var stopRecordingCount = 0
        val interactionSource = MutableInteractionSource()
        val observedInteractions = mutableListOf<PressInteraction>()
        lateinit var hostView: View

        fun dispatchUnhandledVolumeDown() {
            composeTestRule.runOnUiThread {
                // Robolectric's ShadowUiAutomation skips ViewRootImpl's unhandled-key pass;
                // invoke AOSP View.dispatchUnhandledKeyEvent directly to test CaptureKeyHandler.
                ReflectionHelpers.callInstanceMethod<View?>(
                    hostView.rootView,
                    "dispatchUnhandledKeyEvent",
                    ClassParameter.from(
                        KeyEvent::class.java,
                        KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_DOWN)
                    )
                )
            }
        }

        composeTestRule.setContent {
            hostView = LocalView.current
            LaunchedEffect(interactionSource) {
                interactionSource.interactions.collect { interaction ->
                    if (interaction is PressInteraction) {
                        observedInteractions += interaction
                    }
                }
            }
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (showButton) {
                        CaptureButton(
                            modifier = Modifier.testTag(CAPTURE_BUTTON),
                            onImageCapture = { imageCaptureCount++ },
                            onStartRecording = {
                                startRecordingCount++
                                uiState = CaptureButtonUiState.Enabled.Recording.PressedRecording
                            },
                            onStopRecording = { stopRecordingCount++ },
                            onLockVideoRecording = {},
                            onIncrementZoom = {},
                            captureButtonUiState = uiState,
                            interactionSource = interactionSource
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        // 1. Volume key down in Idle, disposed before longPressTimeoutMillis -> no click/start.
        dispatchUnhandledVolumeDown()
        composeTestRule.waitForIdle()
        assertThat(observedInteractions.filterIsInstance<PressInteraction.Press>()).hasSize(1)

        composeTestRule.runOnIdle { showButton = false }
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.advanceTimeBy(1_000L)
        composeTestRule.waitForIdle()
        assertThat(imageCaptureCount).isEqualTo(0)
        assertThat(startRecordingCount).isEqualTo(0)
        assertThat(observedInteractions.filterIsInstance<PressInteraction.Cancel>()).hasSize(1)

        // 2. Volume key down in LockedRecording, disposed -> does NOT stop locked recording.
        composeTestRule.runOnIdle {
            uiState = CaptureButtonUiState.Enabled.Recording.LockedRecording
            showButton = true
        }
        composeTestRule.waitForIdle()
        dispatchUnhandledVolumeDown()
        composeTestRule.waitForIdle()
        composeTestRule.runOnIdle { showButton = false }
        composeTestRule.waitForIdle()
        assertThat(stopRecordingCount).isEqualTo(0)

        // 3. Volume key long-press enters PressedRecording, then disposed -> stops recording.
        composeTestRule.runOnIdle {
            uiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD, isEnabled = true)
            showButton = true
        }
        composeTestRule.waitForIdle()
        dispatchUnhandledVolumeDown()
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.advanceTimeBy(1_000L)
        composeTestRule.waitForIdle()
        assertThat(startRecordingCount).isEqualTo(1)
        assertThat(stopRecordingCount).isEqualTo(0)

        composeTestRule.runOnIdle { showButton = false }
        composeTestRule.waitForIdle()
        assertThat(stopRecordingCount).isEqualTo(1)
    }

    @Test
    fun recomposedWithUpdatedCallbacksAndDiameter_usesLatestClosuresAndGeometry() {
        var uiState: CaptureButtonUiState by mutableStateOf(
            CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD, isEnabled = true)
        )
        var diameter by mutableStateOf(CaptureButtonDefaults.StandardDiameter)
        var generation by mutableIntStateOf(1)
        var v1CaptureCount = 0
        var v2CaptureCount = 0
        var v1StartCount = 0
        var v2StartCount = 0
        val v1LockCalls = mutableListOf<Boolean>()
        val v2LockCalls = mutableListOf<Boolean>()
        val v1ZoomCalls = mutableListOf<Float>()
        val v2ZoomCalls = mutableListOf<Float>()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CaptureButton(
                        captureButtonUiState = uiState,
                        diameter = diameter,
                        onCaptureImage = {
                            if (generation == 1) v1CaptureCount++ else v2CaptureCount++
                        },
                        onStartVideoRecording = {
                            if (generation == 1) v1StartCount++ else v2StartCount++
                            uiState = CaptureButtonUiState.Enabled.Recording.PressedRecording
                        },
                        onLockVideoRecording = {
                            if (generation == 1) v1LockCalls += it else v2LockCalls += it
                        },
                        onIncrementZoom = {
                            if (generation == 1) v1ZoomCalls += it else v2ZoomCalls += it
                        }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Recompose with new callbacks and smaller diameter without disposing pointerInput.
        composeTestRule.runOnIdle {
            generation = 2
            diameter = CaptureButtonDefaults.MiniDiameter
        }
        composeTestRule.waitForIdle()

        // Tap uses updated v2 image capture callback.
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput { click() }
        composeTestRule.waitForIdle()
        assertThat(v1CaptureCount).isEqualTo(0)
        assertThat(v2CaptureCount).isEqualTo(1)

        // Width updated to MiniDiameter * 1.375.
        val updatedWidth = composeTestRule.onNodeWithTag(CAPTURE_BUTTON).getBoundsInRoot().width
        assertThat(updatedWidth.value).isWithin(0.5f).of(56f * 1.375f)

        // Long-press, drag up (zoom) and drag left (lock), then release -> all hit v2 callbacks.
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100L)
            moveBy(Offset(1f, 0f))
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput {
            moveTo(Offset(center.x, -80f))
            val steps = 10
            val deltaX = -300f / steps
            repeat(steps) {
                moveBy(Offset(deltaX, 0f))
            }
            up()
        }
        composeTestRule.waitForIdle()

        assertThat(v1StartCount).isEqualTo(0)
        assertThat(v2StartCount).isEqualTo(1)
        assertThat(v1ZoomCalls).isEmpty()
        assertThat(v2ZoomCalls.filter { it > 0f }).isNotEmpty()
        assertThat(v1LockCalls).isEmpty()
        assertThat(v2LockCalls).containsExactly(true)
    }

    @Test
    fun dragToLockAndRelease_locksRecordingWithoutStopping() {
        var uiState: CaptureButtonUiState by mutableStateOf(
            CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD, isEnabled = true)
        )
        val lockCalls = mutableListOf<Boolean>()
        var stopCount = 0

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CaptureButton(
                        captureButtonUiState = uiState,
                        useLockSwitch = true,
                        onStartVideoRecording = {
                            uiState = CaptureButtonUiState.Enabled.Recording.PressedRecording
                        },
                        onStopVideoRecording = { stopCount++ },
                        onLockVideoRecording = { isLocked ->
                            lockCalls += isLocked
                            if (isLocked) {
                                uiState = CaptureButtonUiState.Enabled.Recording.LockedRecording
                            }
                        }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100L)
            moveBy(Offset(1f, 0f))
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput {
            val steps = 10
            val deltaX = -400f / steps
            repeat(steps) {
                moveBy(Offset(deltaX, 0f))
            }
            up()
        }
        composeTestRule.waitForIdle()

        assertThat(lockCalls).containsExactly(true)
        assertThat(stopCount).isEqualTo(0)
    }

    @Test
    fun useLockSwitchFalse_omitsLockUiAndDragLock_preservesZoomAndHandsFreeActions() {
        var uiState: CaptureButtonUiState by mutableStateOf(
            CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD, isEnabled = true)
        )
        var startCount = 0
        var stopCount = 0
        val lockCalls = mutableListOf<Boolean>()
        val zoomIncrements = mutableListOf<Float>()
        val lockVideoRecordingDesc = ApplicationProvider.getApplicationContext<Context>()
            .getString(R.string.capture_button_lock_video_recording)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CaptureButton(
                        captureButtonUiState = uiState,
                        diameter = CaptureButtonDefaults.StandardDiameter,
                        useLockSwitch = false,
                        onIncrementZoom = { zoomIncrements += it },
                        onStartVideoRecording = {
                            startCount++
                            uiState = CaptureButtonUiState.Enabled.Recording.PressedRecording
                        },
                        onStopVideoRecording = {
                            stopCount++
                            uiState = CaptureButtonUiState.Enabled.Idle(
                                CaptureMode.STANDARD,
                                isEnabled = true
                            )
                        },
                        onLockVideoRecording = { lockCalls += it }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // 1. Long-press, drag upward (zoom) & drag left (should NOT lock), then release -> stops.
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100L)
            moveBy(Offset(1f, 0f))
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithContentDescription(lockVideoRecordingDesc).assertDoesNotExist()
        val width = composeTestRule.onNodeWithTag(CAPTURE_BUTTON).getBoundsInRoot().width
        assertThat(width.value).isWithin(0.5f).of(86f)

        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput {
            moveTo(Offset(center.x, -80f))
            val steps = 10
            val deltaX = -400f / steps
            repeat(steps) {
                moveBy(Offset(deltaX, 0f))
            }
            up()
        }
        composeTestRule.waitForIdle()

        assertThat(startCount).isEqualTo(1)
        assertThat(stopCount).isEqualTo(1)
        assertThat(lockCalls).doesNotContain(true)
        assertThat(zoomIncrements.filter { it > 0f }).isNotEmpty()

        // 2. VIDEO_ONLY tap still locks & starts hands-free recording.
        lockCalls.clear()
        composeTestRule.runOnIdle {
            uiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.VIDEO_ONLY, isEnabled = true)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput { click() }
        composeTestRule.waitForIdle()
        assertThat(lockCalls).contains(true)
        assertThat(startCount).isEqualTo(2)

        // 3. TalkBack OnLongClick in STANDARD mode still locks & starts hands-free recording.
        lockCalls.clear()
        composeTestRule.runOnIdle {
            uiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD, isEnabled = true)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON)
            .performSemanticsAction(SemanticsActions.OnLongClick)
        composeTestRule.waitForIdle()
        assertThat(lockCalls).contains(true)
        assertThat(startCount).isEqualTo(3)
    }

    @Test
    fun useLockSwitchToggledFalseMidDrag_doesNotLockOnRelease() {
        var uiState: CaptureButtonUiState by mutableStateOf(
            CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD, isEnabled = true)
        )
        var useLockSwitch by mutableStateOf(true)
        val lockCalls = mutableListOf<Boolean>()
        var stopCount = 0

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CaptureButton(
                        captureButtonUiState = uiState,
                        useLockSwitch = useLockSwitch,
                        onStartVideoRecording = {
                            uiState = CaptureButtonUiState.Enabled.Recording.PressedRecording
                        },
                        onStopVideoRecording = { stopCount++ },
                        onLockVideoRecording = { lockCalls += it }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100L)
            moveBy(Offset(1f, 0f))
        }
        composeTestRule.waitForIdle()

        // Drag left past lock threshold while useLockSwitch is true.
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput {
            val steps = 10
            val deltaX = -400f / steps
            repeat(steps) {
                moveBy(Offset(deltaX, 0f))
            }
        }
        composeTestRule.waitForIdle()

        // Disable useLockSwitch before finger lifts -> release must not lock, must stop.
        composeTestRule.runOnIdle { useLockSwitch = false }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput { up() }
        composeTestRule.waitForIdle()

        assertThat(lockCalls).doesNotContain(true)
        assertThat(stopCount).isEqualTo(1)
    }

    @Test
    fun touchReleaseJustAfterLongPressTimeout_beforeStartingArrives_stopsRecording() {
        assertReleaseRaceStopsRecording(useVolumeKey = false, useLockSwitch = true)
    }

    @Test
    fun touchReleaseJustAfterLongPressTimeout_withoutLockSwitch_stopsRecording() {
        assertReleaseRaceStopsRecording(useVolumeKey = false, useLockSwitch = false)
    }

    @Test
    fun volumeKeyReleaseJustAfterLongPressTimeout_beforeStartingArrives_stopsRecording() {
        assertReleaseRaceStopsRecording(useVolumeKey = true, useLockSwitch = true)
    }

    @Test
    fun volumeKeyReleaseJustAfterLongPressTimeout_withoutLockSwitch_stopsRecording() {
        assertReleaseRaceStopsRecording(useVolumeKey = true, useLockSwitch = false)
    }

    @Test
    fun disposedJustAfterLongPressTimeout_beforeStartingArrives_stopsRecording() {
        var showButton by mutableStateOf(true)
        var startCount = 0
        var stopCount = 0

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (showButton) {
                        CaptureButton(
                            // UI state intentionally stays Idle: Starting hasn't arrived yet.
                            captureButtonUiState =
                            CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD),
                            onStartVideoRecording = { startCount++ },
                            onStopVideoRecording = { stopCount++ }
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + FRAME_MILLIS)
            moveBy(Offset(1f, 0f))
        }
        composeTestRule.waitForIdle()
        assertThat(startCount).isEqualTo(1)

        composeTestRule.runOnIdle { showButton = false }
        composeTestRule.waitForIdle()
        assertThat(stopCount).isEqualTo(1)
        composeTestRule.onRoot().performTouchInput { cancel() }
    }

    @Test
    fun tapInStrandedPressedRecording_stopsRecording() {
        var stopCount = 0

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CaptureButton(
                        captureButtonUiState =
                        CaptureButtonUiState.Enabled.Recording.PressedRecording,
                        useLockSwitch = false,
                        onStopVideoRecording = { stopCount++ }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput { click() }
        composeTestRule.waitForIdle()
        assertThat(stopCount).isEqualTo(1)

        composeTestRule.onNodeWithTag(CAPTURE_BUTTON)
            .performSemanticsAction(SemanticsActions.OnClick)
        composeTestRule.waitForIdle()
        assertThat(stopCount).isEqualTo(2)
    }

    @Test
    fun imageOnlyLongPressRelease_doesNotStopRecording() {
        var startCount = 0
        var stopCount = 0

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CaptureButton(
                        captureButtonUiState =
                        CaptureButtonUiState.Enabled.Idle(CaptureMode.IMAGE_ONLY),
                        onStartVideoRecording = { startCount++ },
                        onStopVideoRecording = { stopCount++ }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + FRAME_MILLIS)
            moveBy(Offset(1f, 0f))
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput { up() }
        composeTestRule.waitForIdle()

        assertThat(startCount).isEqualTo(0)
        assertThat(stopCount).isEqualTo(0)
    }

    @Test
    fun touchReleaseAfterRecordingEndsWhileHeld_doesNotStopOrCapture() {
        assertRecordingEndsWhileHeldDoesNotStopOrCapture(useVolumeKey = false)
    }

    @Test
    fun volumeKeyReleaseAfterRecordingEndsWhileHeld_doesNotStopOrCapture() {
        assertRecordingEndsWhileHeldDoesNotStopOrCapture(useVolumeKey = true)
    }

    /**
     * Long-presses into [CaptureButtonUiState.Enabled.Recording.PressedRecording], transitions
     * back to [CaptureButtonUiState.Enabled.Idle] while the press is still held (e.g. duration
     * limit or recording error), and verifies releasing neither stops again nor fires a tap.
     */
    private fun assertRecordingEndsWhileHeldDoesNotStopOrCapture(useVolumeKey: Boolean) {
        var uiState: CaptureButtonUiState by mutableStateOf(
            CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD)
        )
        var imageCaptureCount = 0
        var startCount = 0
        var stopCount = 0
        lateinit var hostView: View

        composeTestRule.setContent {
            hostView = LocalView.current
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CaptureButton(
                        captureButtonUiState = uiState,
                        onCaptureImage = { imageCaptureCount++ },
                        onStartVideoRecording = {
                            startCount++
                            uiState = CaptureButtonUiState.Enabled.Recording.PressedRecording
                        },
                        onStopVideoRecording = { stopCount++ }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        if (useVolumeKey) {
            dispatchUnhandledVolumeKey(hostView, KeyEvent.ACTION_DOWN)
            composeTestRule.waitForIdle()
            composeTestRule.mainClock.advanceTimeBy(
                ViewConfiguration.getLongPressTimeout().toLong() + FRAME_MILLIS
            )
            composeTestRule.waitForIdle()
        } else {
            composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput {
                down(center)
                advanceEventTime(viewConfiguration.longPressTimeoutMillis + FRAME_MILLIS)
                moveBy(Offset(1f, 0f))
            }
            composeTestRule.waitForIdle()
        }
        assertThat(startCount).isEqualTo(1)
        assertThat(stopCount).isEqualTo(0)

        // Recording ends on its own while the press is still held.
        composeTestRule.runOnIdle {
            uiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD)
        }
        composeTestRule.waitForIdle()

        if (useVolumeKey) {
            dispatchUnhandledVolumeKey(hostView, KeyEvent.ACTION_UP)
        } else {
            composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput { up() }
        }
        composeTestRule.waitForIdle()

        assertThat(stopCount).isEqualTo(0)
        assertThat(imageCaptureCount).isEqualTo(0)
        assertThat(startCount).isEqualTo(1)

        // Subsequent normal tap still works after the held press is released.
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput { click() }
        composeTestRule.waitForIdle()
        assertThat(imageCaptureCount).isEqualTo(1)
    }

    /**
     * Long-presses past the timeout and releases while the UI state is still Idle, i.e. before
     * Starting has propagated from the camera, then delivers the late PressedRecording state.
     */
    private fun assertReleaseRaceStopsRecording(useVolumeKey: Boolean, useLockSwitch: Boolean) {
        var uiState: CaptureButtonUiState by mutableStateOf(
            CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD)
        )
        var startCount = 0
        var stopCount = 0
        lateinit var hostView: View

        composeTestRule.setContent {
            hostView = LocalView.current
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CaptureButton(
                        captureButtonUiState = uiState,
                        useLockSwitch = useLockSwitch,
                        // Intentionally doesn't update uiState, to model camera latency.
                        onStartVideoRecording = { startCount++ },
                        onStopVideoRecording = { stopCount++ }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        if (useVolumeKey) {
            dispatchUnhandledVolumeKey(hostView, KeyEvent.ACTION_DOWN)
            composeTestRule.waitForIdle()
            composeTestRule.mainClock.advanceTimeBy(
                ViewConfiguration.getLongPressTimeout().toLong() + FRAME_MILLIS
            )
            composeTestRule.waitForIdle()
        } else {
            composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput {
                down(center)
                advanceEventTime(viewConfiguration.longPressTimeoutMillis + FRAME_MILLIS)
                moveBy(Offset(1f, 0f))
            }
            composeTestRule.waitForIdle()
        }
        assertThat(startCount).isEqualTo(1)

        if (useVolumeKey) {
            dispatchUnhandledVolumeKey(hostView, KeyEvent.ACTION_UP)
        } else {
            composeTestRule.onNodeWithTag(CAPTURE_BUTTON).performTouchInput { up() }
        }
        composeTestRule.waitForIdle()
        assertThat(stopCount).isEqualTo(1)

        // The late Starting/PressedRecording state must not re-trigger or swallow the stop.
        composeTestRule.runOnIdle {
            uiState = CaptureButtonUiState.Enabled.Recording.PressedRecording
        }
        composeTestRule.waitForIdle()
        assertThat(stopCount).isEqualTo(1)
    }

    private fun dispatchUnhandledVolumeKey(hostView: View, action: Int) {
        composeTestRule.runOnUiThread {
            // Robolectric's ShadowUiAutomation skips ViewRootImpl's unhandled-key pass;
            // invoke AOSP View.dispatchUnhandledKeyEvent directly to test CaptureKeyHandler.
            ReflectionHelpers.callInstanceMethod<View?>(
                hostView.rootView,
                "dispatchUnhandledKeyEvent",
                ClassParameter.from(
                    KeyEvent::class.java,
                    KeyEvent(action, KeyEvent.KEYCODE_VOLUME_DOWN)
                )
            )
        }
    }

    private companion object {
        const val FRAME_MILLIS = 16L
    }
}
