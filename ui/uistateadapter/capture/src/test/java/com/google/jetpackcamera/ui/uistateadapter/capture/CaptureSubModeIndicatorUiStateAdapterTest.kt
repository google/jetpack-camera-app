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
import com.google.jetpackcamera.model.CaptureSubModeIndicatorPolicy
import com.google.jetpackcamera.model.CaptureSubModeIndicatorVisibility
import com.google.jetpackcamera.settings.model.DEFAULT_CAMERA_APP_SETTINGS
import com.google.jetpackcamera.settings.model.TYPICAL_SYSTEM_CONSTRAINTS
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonIconUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureSubModeIndicatorUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CaptureSubModeIndicatorUiStateAdapterTest {

    private val nightModeId = CaptureSubModeId("night_mode")
    private val autoModeId = CaptureSubModeId("auto_mode")

    private val nightIndicator = CaptureSubModeIndicator(
        iconResId = 2001,
        contentDescriptionResId = 3001
    )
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
                indicator = nightIndicator
            ),
            autoModeId to CaptureSubModeDescriptor(
                id = autoModeId,
                parentCaptureMode = CaptureMode.IMAGE_ONLY,
                labelResId = 1002,
                indicator = autoIndicator
            )
        )
    )

    private val selectedNightSettings = DEFAULT_CAMERA_APP_SETTINGS.copy(
        captureMode = CaptureMode.IMAGE_ONLY,
        captureSubModeId = nightModeId,
        activeCaptureSubModeId = nightModeId
    )

    private val defaultAutoSettings = DEFAULT_CAMERA_APP_SETTINGS.copy(
        captureMode = CaptureMode.IMAGE_ONLY,
        captureSubModeId = CaptureSubModeId.DEFAULT,
        activeCaptureSubModeId = autoModeId
    )

    @Test
    fun from_whenNoSubModeActive_returnsHidden() {
        val uiState = CaptureSubModeIndicatorUiState.from(
            systemConstraints = systemConstraints,
            cameraAppSettings = DEFAULT_CAMERA_APP_SETTINGS.copy(
                captureMode = CaptureMode.IMAGE_ONLY
            ),
            indicatorPolicy = CaptureSubModeIndicatorPolicy()
        )

        assertThat(uiState).isEqualTo(CaptureSubModeIndicatorUiState.Hidden)
    }

    @Test
    fun from_whenActiveSubModeHasNoIndicator_returnsHidden() {
        val uiState = CaptureSubModeIndicatorUiState.from(
            systemConstraints = systemConstraints.copy(
                captureSubModeDescriptors = mapOf(
                    nightModeId to CaptureSubModeDescriptor(
                        id = nightModeId,
                        parentCaptureMode = CaptureMode.IMAGE_ONLY,
                        labelResId = 1001
                    )
                )
            ),
            cameraAppSettings = selectedNightSettings,
            indicatorPolicy = CaptureSubModeIndicatorPolicy()
        )

        assertThat(uiState).isEqualTo(CaptureSubModeIndicatorUiState.Hidden)
    }

    @Test
    fun from_whenSubModeSelected_usesSelectedVisibilityByDefault() {
        val uiState = CaptureSubModeIndicatorUiState.from(
            systemConstraints = systemConstraints,
            cameraAppSettings = selectedNightSettings,
            indicatorPolicy = CaptureSubModeIndicatorPolicy()
        )

        assertThat(uiState).isEqualTo(
            CaptureSubModeIndicatorUiState.Shown(
                iconResId = nightIndicator.iconResId,
                contentDescriptionResId = nightIndicator.contentDescriptionResId,
                visibility = CaptureSubModeIndicatorVisibility.SELECTED
            )
        )
    }

    @Test
    fun from_whenSubModeSelected_usesOverriddenVisibility() {
        val overridden = CaptureSubModeIndicatorVisibility(topBar = true, captureButton = false)

        val uiState = CaptureSubModeIndicatorUiState.from(
            systemConstraints = systemConstraints,
            cameraAppSettings = selectedNightSettings,
            indicatorPolicy = CaptureSubModeIndicatorPolicy(
                selectedVisibility = mapOf(nightModeId to overridden)
            )
        )

        assertThat(uiState).isEqualTo(
            CaptureSubModeIndicatorUiState.Shown(
                iconResId = nightIndicator.iconResId,
                contentDescriptionResId = nightIndicator.contentDescriptionResId,
                visibility = overridden
            )
        )
    }

    @Test
    fun from_whenDefaultSubModeApplied_usesDefaultOverrideVisibilityByDefault() {
        val uiState = CaptureSubModeIndicatorUiState.from(
            systemConstraints = systemConstraints,
            cameraAppSettings = defaultAutoSettings,
            indicatorPolicy = CaptureSubModeIndicatorPolicy()
        )

        assertThat(uiState).isEqualTo(
            CaptureSubModeIndicatorUiState.Shown(
                iconResId = autoIndicator.iconResId,
                contentDescriptionResId = autoIndicator.contentDescriptionResId,
                visibility = CaptureSubModeIndicatorVisibility.DEFAULT_OVERRIDE
            )
        )
    }

    @Test
    fun from_whenDefaultSubModeApplied_ignoresSelectedVisibility() {
        val uiState = CaptureSubModeIndicatorUiState.from(
            systemConstraints = systemConstraints,
            cameraAppSettings = defaultAutoSettings,
            indicatorPolicy = CaptureSubModeIndicatorPolicy(
                selectedVisibility = mapOf(
                    autoModeId to CaptureSubModeIndicatorVisibility.HIDDEN
                )
            )
        )

        assertThat(uiState).isEqualTo(
            CaptureSubModeIndicatorUiState.Shown(
                iconResId = autoIndicator.iconResId,
                contentDescriptionResId = autoIndicator.contentDescriptionResId,
                visibility = CaptureSubModeIndicatorVisibility.DEFAULT_OVERRIDE
            )
        )
    }

    @Test
    fun from_whenDefaultSubModeIndicatorHidden_returnsHidden() {
        val uiState = CaptureSubModeIndicatorUiState.from(
            systemConstraints = systemConstraints,
            cameraAppSettings = defaultAutoSettings,
            indicatorPolicy = CaptureSubModeIndicatorPolicy(
                defaultVisibility = mapOf(
                    CaptureMode.IMAGE_ONLY to CaptureSubModeIndicatorVisibility.HIDDEN
                )
            )
        )

        assertThat(uiState).isEqualTo(CaptureSubModeIndicatorUiState.Hidden)
    }

    @Test
    fun from_whenSelectedSubModeIndicatorHidden_returnsHidden() {
        val uiState = CaptureSubModeIndicatorUiState.from(
            systemConstraints = systemConstraints,
            cameraAppSettings = selectedNightSettings,
            indicatorPolicy = CaptureSubModeIndicatorPolicy(
                selectedVisibility = mapOf(
                    nightModeId to CaptureSubModeIndicatorVisibility.HIDDEN
                )
            )
        )

        assertThat(uiState).isEqualTo(CaptureSubModeIndicatorUiState.Hidden)
    }

    @Test
    fun toCaptureButtonIcon_whenVisibilityIncludesCaptureButton_returnsIcon() {
        val uiState = CaptureSubModeIndicatorUiState.Shown(
            iconResId = nightIndicator.iconResId,
            contentDescriptionResId = nightIndicator.contentDescriptionResId,
            visibility = CaptureSubModeIndicatorVisibility.SELECTED
        )

        assertThat(uiState.toCaptureButtonIcon()).isEqualTo(
            CaptureButtonIconUiState(
                iconResId = nightIndicator.iconResId,
                descriptionResId = nightIndicator.contentDescriptionResId
            )
        )
    }

    @Test
    fun toCaptureButtonIcon_whenVisibilityExcludesCaptureButton_returnsNull() {
        val uiState = CaptureSubModeIndicatorUiState.Shown(
            iconResId = nightIndicator.iconResId,
            contentDescriptionResId = nightIndicator.contentDescriptionResId,
            visibility = CaptureSubModeIndicatorVisibility.DEFAULT_OVERRIDE
        )

        assertThat(uiState.toCaptureButtonIcon()).isNull()
    }

    @Test
    fun toCaptureButtonIcon_whenHidden_returnsNull() {
        assertThat(CaptureSubModeIndicatorUiState.Hidden.toCaptureButtonIcon()).isNull()
    }
}
