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
import com.google.jetpackcamera.settings.model.CameraAppSettings
import com.google.jetpackcamera.settings.model.CameraSystemConstraints
import com.google.jetpackcamera.ui.uistate.capture.CaptureSubModeIndicatorUiState

/**
 * Derives [CaptureSubModeIndicatorUiState] for the top-bar indicator row.
 *
 * Returns [CaptureSubModeIndicatorUiState.Shown] only when a capture sub-mode is active as the
 * parent capture mode's default override (`captureSubModeId == CaptureSubModeId.DEFAULT` and
 * `activeCaptureSubModeId != CaptureSubModeId.DEFAULT`) and its descriptor defines an `indicator`.
 * Explicitly selected sub-modes are shown on the capture button instead.
 */
internal fun CaptureSubModeIndicatorUiState.Companion.from(
    systemConstraints: CameraSystemConstraints,
    cameraAppSettings: CameraAppSettings
): CaptureSubModeIndicatorUiState {
    if (cameraAppSettings.captureSubModeId != CaptureSubModeId.DEFAULT) {
        return CaptureSubModeIndicatorUiState.Hidden
    }
    val activeSubModeId = cameraAppSettings.activeCaptureSubModeId
        .takeIf { it != CaptureSubModeId.DEFAULT }
        ?: return CaptureSubModeIndicatorUiState.Hidden
    val indicator = systemConstraints.captureSubModeDescriptors[activeSubModeId]?.indicator
        ?: return CaptureSubModeIndicatorUiState.Hidden
    return CaptureSubModeIndicatorUiState.Shown(
        iconResId = indicator.iconResId,
        contentDescriptionResId = indicator.contentDescriptionResId
    )
}
