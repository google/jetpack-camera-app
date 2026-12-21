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

import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.model.CaptureSubModeDescriptor
import com.google.jetpackcamera.model.CaptureSubModeId
import com.google.jetpackcamera.model.CaptureSubModeIndicator
import com.google.jetpackcamera.settings.model.DEFAULT_CAMERA_APP_SETTINGS
import com.google.jetpackcamera.settings.model.TYPICAL_SYSTEM_CONSTRAINTS
import com.google.jetpackcamera.ui.uistate.capture.CaptureSubModeIndicatorUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CaptureSubModeIndicatorUiStateAdapterTest {

    private val nightModeId = CaptureSubModeId("night_mode")
    private val autoModeId = CaptureSubModeId("auto_mode")
    private val noIndicatorModeId = CaptureSubModeId("no_indicator_mode")

    private val autoIndicator = CaptureSubModeIndicator(
        iconResId = 2002,
        contentDescriptionResId = 3002
    )

    private val systemConstraints = TYPICAL_SYSTEM_CONSTRAINTS.copy(
        captureSubModeDescriptors = mapOf(
            nightModeId to CaptureSubModeDescriptor(
                id = nightModeId,
                parentCaptureMode = CaptureMode.IMAGE_ONLY,
                labelResId = 1001,
                indicator = CaptureSubModeIndicator(
                    iconResId = 2001,
                    contentDescriptionResId = 3001
                )
            ),
            autoModeId to CaptureSubModeDescriptor(
                id = autoModeId,
                parentCaptureMode = CaptureMode.IMAGE_ONLY,
                labelResId = 1002,
                indicator = autoIndicator
            ),
            noIndicatorModeId to CaptureSubModeDescriptor(
                id = noIndicatorModeId,
                parentCaptureMode = CaptureMode.IMAGE_ONLY,
                labelResId = 1003
            )
        )
    )

    @Test
    fun from_whenNoSubModeActive_returnsHidden() {
        val uiState = CaptureSubModeIndicatorUiState.from(
            systemConstraints = systemConstraints,
            cameraAppSettings = DEFAULT_CAMERA_APP_SETTINGS.copy(
                captureMode = CaptureMode.IMAGE_ONLY
            )
        )

        assertThat(uiState).isEqualTo(CaptureSubModeIndicatorUiState.Hidden)
    }

    @Test
    fun from_whenDefaultSubModeHasNoIndicator_returnsHidden() {
        val uiState = CaptureSubModeIndicatorUiState.from(
            systemConstraints = systemConstraints,
            cameraAppSettings = DEFAULT_CAMERA_APP_SETTINGS.copy(
                captureMode = CaptureMode.IMAGE_ONLY,
                captureSubModeId = CaptureSubModeId.DEFAULT,
                activeCaptureSubModeId = noIndicatorModeId
            )
        )

        assertThat(uiState).isEqualTo(CaptureSubModeIndicatorUiState.Hidden)
    }

    @Test
    fun from_whenDefaultSubModeActive_returnsShown() {
        val uiState = CaptureSubModeIndicatorUiState.from(
            systemConstraints = systemConstraints,
            cameraAppSettings = DEFAULT_CAMERA_APP_SETTINGS.copy(
                captureMode = CaptureMode.IMAGE_ONLY,
                captureSubModeId = CaptureSubModeId.DEFAULT,
                activeCaptureSubModeId = autoModeId
            )
        )

        assertThat(uiState).isEqualTo(
            CaptureSubModeIndicatorUiState.Shown(
                iconResId = autoIndicator.iconResId,
                contentDescriptionResId = autoIndicator.contentDescriptionResId
            )
        )
    }

    @Test
    fun from_whenExplicitSubModeSelected_returnsHidden() {
        val uiState = CaptureSubModeIndicatorUiState.from(
            systemConstraints = systemConstraints,
            cameraAppSettings = DEFAULT_CAMERA_APP_SETTINGS.copy(
                captureMode = CaptureMode.IMAGE_ONLY,
                captureSubModeId = nightModeId,
                activeCaptureSubModeId = nightModeId
            )
        )

        assertThat(uiState).isEqualTo(CaptureSubModeIndicatorUiState.Hidden)
    }

    @Test
    fun from_whenExplicitSubModeSelectedWhileDefaultStillActive_returnsHidden() {
        val uiState = CaptureSubModeIndicatorUiState.from(
            systemConstraints = systemConstraints,
            cameraAppSettings = DEFAULT_CAMERA_APP_SETTINGS.copy(
                captureMode = CaptureMode.IMAGE_ONLY,
                captureSubModeId = nightModeId,
                activeCaptureSubModeId = autoModeId
            )
        )

        assertThat(uiState).isEqualTo(CaptureSubModeIndicatorUiState.Hidden)
    }
}
