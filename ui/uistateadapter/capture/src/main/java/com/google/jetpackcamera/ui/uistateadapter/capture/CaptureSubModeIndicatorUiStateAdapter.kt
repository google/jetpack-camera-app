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
package com.google.jetpackcamera.ui.uistateadapter.capture

import com.google.jetpackcamera.model.CaptureSubModeId
import com.google.jetpackcamera.model.CaptureSubModeIndicatorPolicy
import com.google.jetpackcamera.settings.model.CameraAppSettings
import com.google.jetpackcamera.settings.model.CameraSystemConstraints
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonIconUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureSubModeIndicatorUiState

/**
 * Derives [CaptureSubModeIndicatorUiState] from the capture sub-mode running in the current
 * session.
 *
 * Behavior:
 * 1. Returns [CaptureSubModeIndicatorUiState.Hidden] when no capture sub-mode is active
 *    (`activeCaptureSubModeId == CaptureSubModeId.DEFAULT`) or the active sub-mode's descriptor
 *    has no `indicator`.
 * 2. When the user selected the sub-mode (`captureSubModeId` is not `CaptureSubModeId.DEFAULT`),
 *    uses [CaptureSubModeIndicatorPolicy.visibilityWhenSelected] for that sub-mode.
 * 3. When the sub-mode is applied as the default for the current `captureMode`
 *    (`captureSubModeId == CaptureSubModeId.DEFAULT`), uses
 *    [CaptureSubModeIndicatorPolicy.visibilityWhenDefault] for that mode.
 * 4. Returns [CaptureSubModeIndicatorUiState.Hidden] when the resolved visibility hides the
 *    indicator in every location.
 *
 * @param systemConstraints The camera system constraints, which hold the sub-mode descriptors.
 * @param cameraAppSettings The current settings, which hold the selected and the active sub-mode.
 * @param indicatorPolicy Where the app shows the indicators of its sub-modes.
 */
internal fun CaptureSubModeIndicatorUiState.Companion.from(
    systemConstraints: CameraSystemConstraints,
    cameraAppSettings: CameraAppSettings,
    indicatorPolicy: CaptureSubModeIndicatorPolicy
): CaptureSubModeIndicatorUiState {
    val activeSubModeId = cameraAppSettings.activeCaptureSubModeId
        .takeIf { it != CaptureSubModeId.DEFAULT }
        ?: return CaptureSubModeIndicatorUiState.Hidden
    val indicator = systemConstraints.captureSubModeDescriptors[activeSubModeId]?.indicator
        ?: return CaptureSubModeIndicatorUiState.Hidden

    val visibility = if (cameraAppSettings.captureSubModeId == CaptureSubModeId.DEFAULT) {
        indicatorPolicy.visibilityWhenDefault(cameraAppSettings.captureMode)
    } else {
        indicatorPolicy.visibilityWhenSelected(activeSubModeId)
    }
    if (!visibility.isVisible) {
        return CaptureSubModeIndicatorUiState.Hidden
    }

    return CaptureSubModeIndicatorUiState.Shown(
        iconResId = indicator.iconResId,
        contentDescriptionResId = indicator.contentDescriptionResId,
        visibility = visibility
    )
}

/**
 * Returns the icon that the capture button draws for this indicator, or `null` when no indicator
 * is shown or its visibility does not include the capture button.
 */
internal fun CaptureSubModeIndicatorUiState.toCaptureButtonIcon(): CaptureButtonIconUiState? =
    (this as? CaptureSubModeIndicatorUiState.Shown)
        ?.takeIf { it.visibility.captureButton }
        ?.let {
            CaptureButtonIconUiState(
                iconResId = it.iconResId,
                descriptionResId = it.contentDescriptionResId
            )
        }
