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

import com.google.jetpackcamera.core.camera.CameraState
import com.google.jetpackcamera.core.camera.StillCaptureProgress
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureChromeVisibility
import com.google.jetpackcamera.ui.uistate.capture.CaptureModeToggleUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureProgressUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureSubModeUiState
import com.google.jetpackcamera.ui.uistate.capture.FlipLensUiState
import com.google.jetpackcamera.ui.uistate.capture.ImageWellUiState
import com.google.jetpackcamera.ui.uistate.capture.compound.CaptureUiState
import com.google.jetpackcamera.ui.uistateadapter.capture.from
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.transformLatest

/**
 * How long the capture queue must stay full before the capture screen treats the capture as a
 * long one and hides its controls.
 */
internal const val CAPTURE_IN_PROGRESS_DELAY_MILLIS = 1_000L

/** How much of the capture screen is locked while still captures are in flight. */
internal enum class CaptureLock {
    /** Nothing is locked. */
    NONE,

    /**
     * No further capture can start. Controls that would change the camera session are disabled,
     * so that taps on them are not queued behind the captures in flight.
     */
    CONTROLS_DISABLED,

    /**
     * A long capture is in progress. In addition to [CONTROLS_DISABLED], the controls that are not
     * needed during the capture are hidden, and the capture button shows the capture progress.
     */
    IN_PROGRESS
}

/**
 * Returns the [CaptureLock] for [cameraState].
 *
 * The controls are disabled as soon as the capture queue is full. They are hidden only while
 * [isLongCaptureInProgress] is also `true`, so they are shown again as soon as the queue drains.
 *
 * @param cameraState The current camera state.
 * @param isLongCaptureInProgress The latest value of [longCaptureInProgress] for the flow that
 * [cameraState] comes from.
 */
internal fun captureLock(cameraState: CameraState, isLongCaptureInProgress: Boolean): CaptureLock =
    when {
        !cameraState.isCaptureAtCapacity -> CaptureLock.NONE
        isLongCaptureInProgress -> CaptureLock.IN_PROGRESS
        else -> CaptureLock.CONTROLS_DISABLED
    }

/**
 * Returns a [Flow] that is `true` once the capture queue in [cameraState] has stayed full for
 * [inProgressDelayMillis], and `false` otherwise. A queue that drains sooner, such as during a
 * quick burst of photos, never makes it `true`. If the camera estimates that the capture takes at
 * least [inProgressDelayMillis], it turns `true` as soon as the capture starts.
 *
 * The value turns `false` one dispatch after the queue drains, so combine it with the same camera
 * state through [captureLock], which unlocks as soon as the queue drains.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun longCaptureInProgress(
    cameraState: Flow<CameraState>,
    inProgressDelayMillis: Long = CAPTURE_IN_PROGRESS_DELAY_MILLIS
): Flow<Boolean> = cameraState
    .runningFold(CaptureQueuePhase.NOT_FULL) { phase, state ->
        when {
            !state.isCaptureAtCapacity -> CaptureQueuePhase.NOT_FULL
            // Once a long capture is seen, the phase stays until the queue drains, even if the
            // capture's progress is cleared first.
            phase == CaptureQueuePhase.LONG_CAPTURE ||
                state.isLongCapture(inProgressDelayMillis) -> CaptureQueuePhase.LONG_CAPTURE
            else -> CaptureQueuePhase.FULL
        }
    }
    .distinctUntilChanged()
    .transformLatest { phase ->
        when (phase) {
            CaptureQueuePhase.NOT_FULL -> emit(false)
            CaptureQueuePhase.FULL -> {
                emit(false)
                delay(inProgressDelayMillis)
                emit(true)
            }
            CaptureQueuePhase.LONG_CAPTURE -> emit(true)
        }
    }
    .distinctUntilChanged()

/** What [longCaptureInProgress] knows about the capture queue. */
private enum class CaptureQueuePhase {
    /** The queue can accept another capture. */
    NOT_FULL,

    /** The queue is full, and the camera has not estimated that the capture is a long one. */
    FULL,

    /** The queue is full, and the camera estimated that a capture in it is a long one. */
    LONG_CAPTURE
}

/** Whether the camera estimates that the capture in progress takes at least [thresholdMillis]. */
private fun CameraState.isLongCapture(thresholdMillis: Long): Boolean =
    (stillCaptureProgress?.captureLatencyMillis ?: 0L) >= thresholdMillis

/**
 * Returns a copy of this state with the controls that [lock] locks disabled or hidden.
 *
 * While a capture is [CaptureLock.IN_PROGRESS], the capture button shows [stillCaptureProgress].
 *
 * @param lock The current capture lock.
 * @param stillCaptureProgress The progress of the capture in progress, or `null` if the camera
 * has not reported any.
 */
internal fun CaptureUiState.Ready.withCaptureLock(
    lock: CaptureLock,
    stillCaptureProgress: StillCaptureProgress? = null
): CaptureUiState.Ready {
    if (lock == CaptureLock.NONE) return this
    val isInProgress = lock == CaptureLock.IN_PROGRESS
    return copy(
        captureButtonUiState = captureButtonUiState.let {
            if (isInProgress && it is CaptureButtonUiState.Enabled.Idle) {
                CaptureButtonUiState.Enabled.Capturing(
                    progress = CaptureProgressUiState.from(stillCaptureProgress),
                    icon = it.icon
                )
            } else {
                it
            }
        },
        flipLensUiState = flipLensUiState.let {
            if (it is FlipLensUiState.Available) it.copy(isEnabled = false) else it
        },
        captureModeToggleUiState = captureModeToggleUiState.let {
            if (it is CaptureModeToggleUiState.Available) it.copy(isEnabled = false) else it
        },
        captureSubModeUiState = captureSubModeUiState.let {
            if (it is CaptureSubModeUiState.Available) it.copy(isEnabled = false) else it
        },
        imageWellUiState = imageWellUiState.let {
            if (it is ImageWellUiState.Content) it.copy(isEnabled = false) else it
        },
        isQuickSettingsButtonEnabled = false,
        chromeVisibility = if (isInProgress) {
            CaptureChromeVisibility.Hidden
        } else {
            chromeVisibility
        }
    )
}
