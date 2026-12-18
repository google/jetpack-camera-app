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
package com.google.jetpackcamera.ui.uistateadapter.capture

import com.google.jetpackcamera.core.camera.CameraState
import com.google.jetpackcamera.core.camera.VideoRecordingState
import com.google.jetpackcamera.model.CaptureSubModeId
import com.google.jetpackcamera.model.CaptureSubModeVariantId
import com.google.jetpackcamera.settings.model.CameraAppSettings
import com.google.jetpackcamera.settings.model.CameraSystemConstraints
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonIconUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonUiState

/**
 * Creates a [CaptureButtonUiState] based on the current camera settings and state.
 *
 * This function determines the UI state for the capture button based on the capture mode, video
 * recording status, and whether the recording has been locked. Active and starting video recordings
 * retain their recording UI state even if [CameraState.isCameraRunning] is momentarily `false`
 * (for example, during a persistent-recording lens flip or camera session rebind).
 *
 * @param cameraAppSettings The current application settings, used to determine the capture mode.
 * @param cameraState The current state of the camera, used to check video recording status.
 * @param lockedState A boolean indicating whether the video recording is currently in a locked state.
 * @param icon The icon to draw on the idle capture button, or `null` for none.
 *
 * @return A [CaptureButtonUiState] representing the current state of the capture button.
 *         - [CaptureButtonUiState.Enabled.Idle] if not recording.
 *         - [CaptureButtonUiState.Enabled.Recording.Starting] if a video recording is starting.
 *         - [CaptureButtonUiState.Enabled.Recording.PressedRecording] if recording is active but not locked.
 *         - [CaptureButtonUiState.Enabled.Recording.LockedRecording] if recording is active and locked.
 */
fun CaptureButtonUiState.Companion.from(
    cameraAppSettings: CameraAppSettings,
    cameraState: CameraState,
    lockedState: Boolean,
    icon: CaptureButtonIconUiState? = null
): CaptureButtonUiState = when (cameraState.videoRecordingState) {
    // if not currently recording, check capturemode to determine idle capture button UI
    is VideoRecordingState.Inactive ->
        CaptureButtonUiState.Enabled.Idle(
            captureMode = cameraAppSettings.captureMode,
            isEnabled = cameraState.canStartCapture,
            // Brief camera restarts dim after a delay; hitting capture capacity dims immediately.
            debounceVisualDisable = !cameraState.isCameraRunning ||
                !cameraState.isCaptureAtCapacity,
            icon = icon
        )

    // display different capture button UI depending on if recording is pressed or locked
    is VideoRecordingState.Active.Recording, is VideoRecordingState.Active.Paused ->
        if (lockedState) {
            CaptureButtonUiState.Enabled.Recording.LockedRecording
        } else {
            CaptureButtonUiState.Enabled.Recording.PressedRecording
        }

    is VideoRecordingState.Starting ->
        CaptureButtonUiState.Enabled.Recording.Starting
}

/**
 * Derives the [CaptureButtonIconUiState] for the active capture sub-mode, or `null` when no icon
 * should be drawn on the capture button.
 *
 * When the active sub-mode is either explicitly selected
 * (`activeCaptureSubModeId == captureSubModeId`) or applied as a parent capture mode's default
 * override (`captureSubModeId == CaptureSubModeId.DEFAULT`) and [activeVariant] maps to an entry
 * in its descriptor's `indicator.variants`, returns that variant's icon. Otherwise, returns the
 * sub-mode's own `indicator` only when explicitly selected. Sub-modes applied as a default override
 * without an active variant icon stay in the top bar instead.
 *
 * @param systemConstraints The camera system constraints, which hold the sub-mode descriptors.
 * @param cameraAppSettings The current settings, which hold the selected and the active sub-mode.
 * @param activeVariant The variant currently reported by the active sub-mode, or `null` if none.
 */
internal fun CaptureButtonIconUiState.Companion.from(
    systemConstraints: CameraSystemConstraints,
    cameraAppSettings: CameraAppSettings,
    activeVariant: CaptureSubModeVariantId? = null
): CaptureButtonIconUiState? {
    val activeSubModeId = cameraAppSettings.activeCaptureSubModeId
        .takeIf { it != CaptureSubModeId.DEFAULT }
        ?: return null
    val isExplicitlySelected = activeSubModeId == cameraAppSettings.captureSubModeId
    val isDefaultOverride = cameraAppSettings.captureSubModeId == CaptureSubModeId.DEFAULT
    if (!isExplicitlySelected && !isDefaultOverride) {
        return null
    }
    val indicator = systemConstraints.captureSubModeDescriptors[activeSubModeId]?.indicator
        ?: return null
    val variantIndicator = activeVariant?.let(indicator.variants::get)
    val resolvedIndicator = variantIndicator ?: indicator.takeIf { isExplicitlySelected }
        ?: return null
    return CaptureButtonIconUiState(
        iconResId = resolvedIndicator.iconResId,
        descriptionResId = resolvedIndicator.contentDescriptionResId
    )
}
