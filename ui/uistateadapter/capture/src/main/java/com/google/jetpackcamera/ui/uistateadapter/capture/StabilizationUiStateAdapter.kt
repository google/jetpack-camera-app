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
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.model.StabilizationMode
import com.google.jetpackcamera.settings.model.CameraAppSettings
import com.google.jetpackcamera.settings.model.CameraConstraints
import com.google.jetpackcamera.settings.model.OptionVisibility
import com.google.jetpackcamera.ui.uistate.capture.StabilizationUiState

/**
 * Creates a [StabilizationUiState] based on the current camera settings and real-time camera state.
 *
 * This function translates the user's intended stabilization setting (`expectedMode`) and the
 * camera's actual, currently active stabilization (`actualMode`) into a UI-specific state.
 * It handles the differences between what the user has selected and what the hardware is
 * currently providing.
 *
 * @param cameraAppSettings The current application settings, which contain the user's desired
 *   [StabilizationMode].
 * @param cameraState The real-time state from the camera, which reports the currently active
 *   [StabilizationMode].
 * @param optionVisibility Optional developer visibility configuration for the stabilization
 *   setting. [OptionVisibility.Hidden] means the setting is locked, so the user cannot select a
 *   mode.
 * @param cameraConstraints The constraints of the current lens, or null if they are not known.
 *   Used to tell whether the current lens can stabilize at the target frame rate.
 *
 * @return A [StabilizationUiState] representing the current stabilization status.
 * - [StabilizationUiState.Off] if the user setting is `OFF`, the camera reports `OFF`, the user
 *   can change the setting, and the user can select a mode that stabilizes on the current lens
 *   at the target frame rate.
 * - [StabilizationUiState.Disabled] if the setting is `OFF` in any other case, or if `AUTO` is
 *   selected but the camera is not actively using `ON` or `OPTICAL` stabilization.
 * - [StabilizationUiState.Auto] if the user setting is `AUTO` and the camera has resolved it
 *   to an active stabilization mode (e.g., `ON` or `OPTICAL`).
 * - [StabilizationUiState.Specific] if the user has selected a specific mode like `ON`,
 *   `OPTICAL`, or `HIGH_QUALITY`. The `active` property will indicate if the camera's
 *   `actualMode` matches the user's `expectedMode`.
 *
 * @throws IllegalStateException if the `cameraState` reports `StabilizationMode.AUTO`, as the
 *   camera implementation should always resolve `AUTO` to a specific, active mode (`ON`,
 *   `OPTICAL`, or `OFF`).
 */
fun StabilizationUiState.Companion.from(
    cameraAppSettings: CameraAppSettings,
    cameraState: CameraState,
    optionVisibility: OptionVisibility<StabilizationMode>? = null,
    cameraConstraints: CameraConstraints? = null
): StabilizationUiState {
    val expectedMode = cameraAppSettings.stabilizationMode
    val actualMode = cameraState.stabilizationMode
    check(actualMode != StabilizationMode.AUTO) {
        "CameraState should never resolve to AUTO stabilization mode"
    }
    return when (expectedMode) {
        StabilizationMode.OFF ->
            if (optionVisibility !is OptionVisibility.Hidden &&
                actualMode == StabilizationMode.OFF &&
                cameraConstraints?.canStabilize(
                    cameraAppSettings.targetFrameRate,
                    cameraAppSettings.captureMode,
                    optionVisibility
                ) != false
            ) {
                StabilizationUiState.Off
            } else {
                StabilizationUiState.Disabled
            }

        StabilizationMode.AUTO -> {
            if (actualMode !in setOf(StabilizationMode.ON, StabilizationMode.OPTICAL)) {
                StabilizationUiState.Disabled
            } else {
                StabilizationUiState.Auto(actualMode)
            }
        }

        StabilizationMode.ON,
        StabilizationMode.HIGH_QUALITY,
        StabilizationMode.OPTICAL ->
            StabilizationUiState.Specific(
                stabilizationMode = expectedMode,
                active = expectedMode == actualMode
            )
    }
}

/**
 * Returns whether the user can select a stabilization mode other than `OFF` that this lens
 * supports at [targetFrameRate] in [captureMode].
 */
private fun CameraConstraints.canStabilize(
    targetFrameRate: Int,
    captureMode: CaptureMode,
    optionVisibility: OptionVisibility<StabilizationMode>?
): Boolean = supportedStabilizationModes.any { mode ->
    mode != StabilizationMode.OFF &&
        mode != StabilizationMode.AUTO &&
        targetFrameRate !in mode.unsupportedFpsSet &&
        optionVisibility.allowsStabilizingWith(mode, captureMode)
}

/**
 * Returns whether this policy lets the user select [mode], directly or through `AUTO`.
 *
 * In [CaptureMode.IMAGE_ONLY], `AUTO` resolves only to `OPTICAL`, never to preview stabilization
 * (`ON`).
 */
private fun OptionVisibility<StabilizationMode>?.allowsStabilizingWith(
    mode: StabilizationMode,
    captureMode: CaptureMode
): Boolean = this !is OptionVisibility.Only ||
    mode in enabledOptions ||
    (StabilizationMode.AUTO in enabledOptions && mode in autoResolvableModes(captureMode))

/** Returns the stabilization modes that `AUTO` can resolve to in [captureMode]. */
private fun autoResolvableModes(captureMode: CaptureMode): Set<StabilizationMode> =
    if (captureMode == CaptureMode.IMAGE_ONLY) {
        setOf(StabilizationMode.OPTICAL)
    } else {
        setOf(StabilizationMode.ON, StabilizationMode.OPTICAL)
    }
