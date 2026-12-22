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

import android.util.Range
import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.core.camera.CameraState
import com.google.jetpackcamera.model.LensFacing
import com.google.jetpackcamera.settings.model.CameraAppSettings
import com.google.jetpackcamera.settings.model.CameraConstraints
import com.google.jetpackcamera.settings.model.CameraSystemConstraints
import com.google.jetpackcamera.ui.uistate.capture.ZoomControlUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ZoomControlUiStateAdapterTest {

    private val emptyCameraConstraints = CameraConstraints(
        supportedStabilizationModes = emptySet(),
        supportedFixedFrameRates = emptySet(),
        supportedDynamicRanges = emptySet(),
        supportedVideoQualitiesMap = emptyMap(),
        supportedImageFormatsMap = emptyMap(),
        supportedIlluminants = emptySet(),
        supportedFlashModes = emptySet(),
        supportedZoomRange = null,
        unsupportedStabilizationFpsMap = emptyMap(),
        supportedTestPatterns = emptySet()
    )

    private fun systemConstraintsWithZoomRange(lensFacing: LensFacing, zoomRange: Range<Float>?) =
        CameraSystemConstraints(
            perLensConstraints = mapOf(
                lensFacing to emptyCameraConstraints.copy(supportedZoomRange = zoomRange)
            )
        )

    @Test
    fun from_wideAndTelephotoRange_exposesSupportedZoomRangeBeyondPresets() {
        val zoomRange = Range(0.5f, 10f)
        val uiState = ZoomControlUiState.from(
            animateZoomState = null,
            systemConstraints = systemConstraintsWithZoomRange(LensFacing.BACK, zoomRange),
            cameraAppSettings = CameraAppSettings(cameraLensFacing = LensFacing.BACK),
            cameraState = CameraState(zoomRatios = mapOf(LensFacing.BACK to 1.0f))
        )

        assertThat(uiState).isInstanceOf(ZoomControlUiState.Enabled::class.java)
        val enabled = uiState as ZoomControlUiState.Enabled
        assertThat(enabled.zoomLevels).containsExactly(0.5f, 1f, 2f, 5f).inOrder()
        assertThat(enabled.primaryZoomRange).isEqualTo(zoomRange)
    }

    @Test
    fun from_sub2xZoomRange_exposesSinglePresetWithFullSupportedRange() {
        val zoomRange = Range(1f, 1.9f)
        val uiState = ZoomControlUiState.from(
            animateZoomState = null,
            systemConstraints = systemConstraintsWithZoomRange(LensFacing.FRONT, zoomRange),
            cameraAppSettings = CameraAppSettings(cameraLensFacing = LensFacing.FRONT),
            cameraState = CameraState(zoomRatios = mapOf(LensFacing.FRONT to 1.0f))
        )

        assertThat(uiState).isInstanceOf(ZoomControlUiState.Enabled::class.java)
        val enabled = uiState as ZoomControlUiState.Enabled
        assertThat(enabled.zoomLevels).containsExactly(1f).inOrder()
        assertThat(enabled.primaryZoomRange).isEqualTo(zoomRange)
    }

    @Test
    fun from_fixedZoomRange_returnsDisabled() {
        val uiState = ZoomControlUiState.from(
            animateZoomState = null,
            systemConstraints = systemConstraintsWithZoomRange(LensFacing.BACK, Range(1f, 1f)),
            cameraAppSettings = CameraAppSettings(cameraLensFacing = LensFacing.BACK),
            cameraState = CameraState()
        )

        assertThat(uiState).isEqualTo(ZoomControlUiState.Disabled)
    }

    @Test
    fun from_nullSupportedZoomRange_returnsDisabled() {
        val uiState = ZoomControlUiState.from(
            animateZoomState = null,
            systemConstraints = systemConstraintsWithZoomRange(LensFacing.BACK, null),
            cameraAppSettings = CameraAppSettings(cameraLensFacing = LensFacing.BACK),
            cameraState = CameraState()
        )

        assertThat(uiState).isEqualTo(ZoomControlUiState.Disabled)
    }
}
