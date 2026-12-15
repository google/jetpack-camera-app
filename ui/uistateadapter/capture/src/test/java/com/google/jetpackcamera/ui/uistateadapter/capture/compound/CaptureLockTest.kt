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
package com.google.jetpackcamera.ui.uistateadapter.capture.compound

import android.net.Uri
import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.core.camera.CameraState
import com.google.jetpackcamera.core.camera.StillCaptureProgress
import com.google.jetpackcamera.core.camera.testing.FakeCameraSystem
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.model.CaptureSubModeId
import com.google.jetpackcamera.model.ExternalCaptureMode
import com.google.jetpackcamera.model.LensFacing
import com.google.jetpackcamera.model.MediaDescriptor
import com.google.jetpackcamera.settings.model.TYPICAL_SYSTEM_CONSTRAINTS
import com.google.jetpackcamera.ui.uistate.SingleSelectableUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonIconUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureChromeVisibility
import com.google.jetpackcamera.ui.uistate.capture.CaptureModeToggleUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureProgressUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureSubModeOption
import com.google.jetpackcamera.ui.uistate.capture.CaptureSubModeUiState
import com.google.jetpackcamera.ui.uistate.capture.FlipLensUiState
import com.google.jetpackcamera.ui.uistate.capture.ImageWellUiState
import com.google.jetpackcamera.ui.uistate.capture.TrackedCaptureUiState
import com.google.jetpackcamera.ui.uistate.capture.compound.CaptureUiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
internal class CaptureLockTest {

    private val cameraState = MutableStateFlow(CameraState(isCameraRunning = true))

    private fun queueFull() = cameraState.value.copy(
        inFlightCapturesCount = 1,
        maxInFlightCaptures = 1
    )

    private fun queueEmpty() = cameraState.value.copy(inFlightCapturesCount = 0)

    @Test
    fun captureLock_whenQueueNotFull_isNone() {
        assertThat(captureLock(queueEmpty(), isLongCaptureInProgress = true))
            .isEqualTo(CaptureLock.NONE)
    }

    @Test
    fun captureLock_whenQueueFull_disablesControlsAndHidesThemOnlyForLongCapture() {
        assertThat(captureLock(queueFull(), isLongCaptureInProgress = false))
            .isEqualTo(CaptureLock.CONTROLS_DISABLED)
        assertThat(captureLock(queueFull(), isLongCaptureInProgress = true))
            .isEqualTo(CaptureLock.IN_PROGRESS)
    }

    @Test
    fun longCaptureInProgress_whenQueueStaysFull_turnsTrueAfterDelay() = runTest {
        val values = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            longCaptureInProgress(cameraState).toList(values)
        }

        cameraState.value = queueFull()
        advanceTimeBy(CAPTURE_IN_PROGRESS_DELAY_MILLIS - 1)
        runCurrent()
        assertThat(values).containsExactly(false)

        advanceTimeBy(1)
        runCurrent()
        cameraState.value = queueEmpty()
        runCurrent()
        assertThat(values).containsExactly(false, true, false).inOrder()
    }

    @Test
    fun longCaptureInProgress_whenQueueDrainsBeforeDelay_staysFalse() = runTest {
        val values = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            longCaptureInProgress(cameraState).toList(values)
        }

        cameraState.value = queueFull()
        advanceTimeBy(CAPTURE_IN_PROGRESS_DELAY_MILLIS / 2)
        runCurrent()
        cameraState.value = queueEmpty()
        advanceTimeBy(CAPTURE_IN_PROGRESS_DELAY_MILLIS * 2)
        runCurrent()

        assertThat(values).containsExactly(false)
    }

    @Test
    fun longCaptureInProgress_whenUnrelatedStateChanges_doesNotRestartDelay() = runTest {
        val values = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            longCaptureInProgress(cameraState).toList(values)
        }

        cameraState.value = queueFull()
        advanceTimeBy(CAPTURE_IN_PROGRESS_DELAY_MILLIS / 2)
        cameraState.value = cameraState.value.copy(isTorchEnabled = true)
        advanceTimeBy(CAPTURE_IN_PROGRESS_DELAY_MILLIS / 2)
        runCurrent()

        assertThat(values.last()).isTrue()
    }

    @Test
    fun longCaptureInProgress_whenLongCaptureStarts_turnsTrueWithoutWaitingForDelay() = runTest {
        val values = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            longCaptureInProgress(cameraState).toList(values)
        }

        cameraState.value = queueFull()
        runCurrent()
        cameraState.value = cameraState.value.copy(
            stillCaptureProgress = StillCaptureProgress(
                startedAtUptimeMillis = 0L,
                captureLatencyMillis = CAPTURE_IN_PROGRESS_DELAY_MILLIS
            )
        )
        runCurrent()

        assertThat(values).containsExactly(false, true).inOrder()
    }

    @Test
    fun longCaptureInProgress_whenEstimatedCaptureIsShorterThanDelay_waitsForDelay() = runTest {
        val values = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            longCaptureInProgress(cameraState).toList(values)
        }

        cameraState.value = queueFull().copy(
            stillCaptureProgress = StillCaptureProgress(
                startedAtUptimeMillis = 0L,
                captureLatencyMillis = CAPTURE_IN_PROGRESS_DELAY_MILLIS - 1
            )
        )
        runCurrent()
        assertThat(values.last()).isFalse()

        advanceTimeBy(CAPTURE_IN_PROGRESS_DELAY_MILLIS)
        runCurrent()
        assertThat(values.last()).isTrue()
    }

    @Test
    fun longCaptureInProgress_whenProgressClearsWhileQueueStaysFull_staysTrue() = runTest {
        val values = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            longCaptureInProgress(cameraState).toList(values)
        }

        cameraState.value = queueFull().copy(
            stillCaptureProgress = StillCaptureProgress(
                startedAtUptimeMillis = 0L,
                captureLatencyMillis = CAPTURE_IN_PROGRESS_DELAY_MILLIS * 3
            )
        )
        runCurrent()
        cameraState.value = cameraState.value.copy(stillCaptureProgress = null)
        advanceTimeBy(CAPTURE_IN_PROGRESS_DELAY_MILLIS * 2)
        runCurrent()

        assertThat(values).containsExactly(false, true).inOrder()
    }

    @Test
    fun longCaptureInProgress_withColdFlow_collectsItOnce() = runTest {
        var collectionCount = 0
        val states = flow {
            collectionCount++
            emit(queueFull())
            delay(CAPTURE_IN_PROGRESS_DELAY_MILLIS * 2)
            emit(queueEmpty())
        }

        val values = longCaptureInProgress(states).toList()

        assertThat(values).containsExactly(false, true, false).inOrder()
        assertThat(collectionCount).isEqualTo(1)
    }

    @Test
    fun withCaptureLock_none_returnsSameState() {
        val state = unlockedState()

        assertThat(state.withCaptureLock(CaptureLock.NONE)).isSameInstanceAs(state)
    }

    @Test
    fun withCaptureLock_controlsDisabled_disablesControlsAndKeepsThemVisible() {
        val locked = unlockedState().withCaptureLock(CaptureLock.CONTROLS_DISABLED)

        assertThat((locked.flipLensUiState as FlipLensUiState.Available).isEnabled).isFalse()
        assertThat(
            (locked.captureModeToggleUiState as CaptureModeToggleUiState.Available).isEnabled
        ).isFalse()
        assertThat((locked.captureSubModeUiState as CaptureSubModeUiState.Available).isEnabled)
            .isFalse()
        assertThat((locked.imageWellUiState as ImageWellUiState.Content).isEnabled).isFalse()
        assertThat(locked.isQuickSettingsButtonEnabled).isFalse()
        assertThat(locked.chromeVisibility).isEqualTo(CaptureChromeVisibility())
    }

    @Test
    fun withCaptureLock_inProgress_disablesControlsAndHidesChrome() {
        val locked = unlockedState().withCaptureLock(CaptureLock.IN_PROGRESS)

        assertThat((locked.flipLensUiState as FlipLensUiState.Available).isEnabled).isFalse()
        assertThat(locked.isQuickSettingsButtonEnabled).isFalse()
        assertThat(locked.chromeVisibility).isEqualTo(CaptureChromeVisibility.Hidden)
    }

    @Test
    fun withCaptureLock_controlsDisabled_keepsIdleCaptureButton() {
        val state = unlockedState()

        val locked = state.withCaptureLock(
            CaptureLock.CONTROLS_DISABLED,
            StillCaptureProgress(startedAtUptimeMillis = 0L, captureLatencyMillis = 3_000L)
        )

        assertThat(locked.captureButtonUiState).isEqualTo(state.captureButtonUiState)
    }

    @Test
    fun withCaptureLock_inProgress_showsCaptureProgressOnCaptureButton() {
        val locked = unlockedState().withCaptureLock(
            CaptureLock.IN_PROGRESS,
            StillCaptureProgress(startedAtUptimeMillis = 5L, captureLatencyMillis = 3_000L)
        )

        assertThat(locked.captureButtonUiState).isEqualTo(
            CaptureButtonUiState.Enabled.Capturing(
                CaptureProgressUiState.Estimated(
                    startedAtUptimeMillis = 5L,
                    durationMillis = 3_000L
                )
            )
        )
    }

    @Test
    fun withCaptureLock_inProgress_keepsCaptureButtonIcon() {
        val icon = CaptureButtonIconUiState(iconResId = 1001, descriptionResId = 1002)
        val idle = unlockedState().captureButtonUiState as CaptureButtonUiState.Enabled.Idle

        val locked = unlockedState()
            .copy(captureButtonUiState = idle.copy(icon = icon))
            .withCaptureLock(CaptureLock.IN_PROGRESS)

        assertThat(locked.captureButtonUiState).isEqualTo(
            CaptureButtonUiState.Enabled.Capturing(
                progress = CaptureProgressUiState.Indeterminate,
                icon = icon
            )
        )
    }

    @Test
    fun withCaptureLock_inProgressWithoutProgress_showsIndeterminateProgress() {
        val locked = unlockedState().withCaptureLock(CaptureLock.IN_PROGRESS)

        assertThat(locked.captureButtonUiState).isEqualTo(
            CaptureButtonUiState.Enabled.Capturing(CaptureProgressUiState.Indeterminate)
        )
    }

    @Test
    fun withCaptureLock_inProgress_leavesUnavailableCaptureButtonUnchanged() {
        val locked = unlockedState()
            .copy(captureButtonUiState = CaptureButtonUiState.Unavailable)
            .withCaptureLock(CaptureLock.IN_PROGRESS)

        assertThat(locked.captureButtonUiState).isEqualTo(CaptureButtonUiState.Unavailable)
    }

    @Test
    fun withCaptureLock_leavesUnavailableControlsUnchanged() {
        val state = CaptureUiState.Ready()

        val locked = state.withCaptureLock(CaptureLock.CONTROLS_DISABLED)

        assertThat(locked.flipLensUiState).isEqualTo(FlipLensUiState.Unavailable)
        assertThat(locked.captureModeToggleUiState)
            .isEqualTo(CaptureModeToggleUiState.Unavailable)
        assertThat(locked.captureSubModeUiState).isEqualTo(CaptureSubModeUiState.Unavailable)
        assertThat(locked.imageWellUiState).isEqualTo(ImageWellUiState.Unavailable)
    }

    @Test
    fun captureUiState_whenCaptureQueueFillsAndDrains_locksControlsWithCaptureButton() = runTest {
        val cameraSystem = FakeCameraSystem().apply {
            setSystemConstraints(TYPICAL_SYSTEM_CONSTRAINTS)
            setCurrentCameraState(CameraState(isCameraRunning = true))
        }
        val uiStates = mutableListOf<CaptureUiState.Ready>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            captureUiState(
                currentSettings = cameraSystem.getCurrentSettings(),
                systemConstraints = cameraSystem.getSystemConstraints(),
                currentCameraState = cameraSystem.getCurrentCameraState(),
                trackedCaptureUiState = MutableStateFlow(TrackedCaptureUiState()),
                externalCaptureMode = ExternalCaptureMode.Standard
            ).collect { if (it is CaptureUiState.Ready) uiStates += it }
        }
        runCurrent()

        cameraSystem.setCurrentCameraState(
            CameraState(isCameraRunning = true, inFlightCapturesCount = 1, maxInFlightCaptures = 1)
        )
        runCurrent()
        cameraSystem.setCurrentCameraState(CameraState(isCameraRunning = true))
        runCurrent()

        // Every state locks the other controls exactly when the capture button is disabled, so no
        // state shows the capture button and the other controls out of step.
        assertThat(uiStates.map { it.isQuickSettingsButtonEnabled }).containsAtLeast(true, false)
        uiStates.forEach { state ->
            assertThat(state.isQuickSettingsButtonEnabled)
                .isEqualTo(state.captureButtonUiState.isEnabled)
        }
        assertThat(uiStates.last().isQuickSettingsButtonEnabled).isTrue()
    }

    @Test
    fun captureUiState_whenLongCaptureStarts_showsCaptureProgressAndHidesChrome() = runTest {
        val cameraSystem = FakeCameraSystem().apply {
            setSystemConstraints(TYPICAL_SYSTEM_CONSTRAINTS)
        }
        val uiStates = captureUiState(
            currentSettings = cameraSystem.getCurrentSettings(),
            systemConstraints = cameraSystem.getSystemConstraints(),
            currentCameraState = cameraSystem.getCurrentCameraState(),
            trackedCaptureUiState = MutableStateFlow(TrackedCaptureUiState()),
            externalCaptureMode = ExternalCaptureMode.Standard
        )
        val progress = StillCaptureProgress(
            startedAtUptimeMillis = 100L,
            captureLatencyMillis = 3_000L,
            processProgressPercent = 25
        )

        cameraSystem.setCurrentCameraState(
            CameraState(
                isCameraRunning = true,
                inFlightCapturesCount = 1,
                maxInFlightCaptures = 1,
                stillCaptureProgress = progress
            )
        )

        val inProgress = uiStates.first {
            it is CaptureUiState.Ready &&
                it.captureButtonUiState is CaptureButtonUiState.Enabled.Capturing
        } as CaptureUiState.Ready
        assertThat(inProgress.captureButtonUiState).isEqualTo(
            CaptureButtonUiState.Enabled.Capturing(CaptureProgressUiState.Determinate(0.25f))
        )
        assertThat(inProgress.chromeVisibility).isEqualTo(CaptureChromeVisibility.Hidden)
    }

    private fun unlockedState() = CaptureUiState.Ready(
        captureButtonUiState = CaptureButtonUiState.Enabled.Idle(
            captureMode = CaptureMode.STANDARD,
            isEnabled = false,
            debounceVisualDisable = false
        ),
        flipLensUiState = FlipLensUiState.Available(
            selectedLensFacing = LensFacing.BACK,
            availableLensFacings = listOf(
                SingleSelectableUiState.SelectableUi(LensFacing.FRONT),
                SingleSelectableUiState.SelectableUi(LensFacing.BACK)
            )
        ),
        captureModeToggleUiState = CaptureModeToggleUiState.Available(
            selectedCaptureMode = CaptureMode.IMAGE_ONLY,
            imageOnlyUiState = SingleSelectableUiState.SelectableUi(CaptureMode.IMAGE_ONLY),
            videoOnlyUiState = SingleSelectableUiState.SelectableUi(CaptureMode.VIDEO_ONLY)
        ),
        captureSubModeUiState = CaptureSubModeUiState.Available(
            selectedSubMode = CaptureSubModeId.DEFAULT,
            availableSubModes = listOf(
                SingleSelectableUiState.SelectableUi(
                    CaptureSubModeOption(id = CaptureSubModeId.DEFAULT, labelResId = 0)
                )
            )
        ),
        imageWellUiState = ImageWellUiState.Content(
            mediaDescriptor = MediaDescriptor.Content.Image(uri = Uri.EMPTY, thumbnail = null)
        )
    )
}
