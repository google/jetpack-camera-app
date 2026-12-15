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

import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.model.AspectRatio
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.model.ExternalCaptureMode
import com.google.jetpackcamera.settings.model.CameraAppSettings
import com.google.jetpackcamera.ui.uistate.capture.AspectRatioUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonUiState
import com.google.jetpackcamera.ui.uistate.capture.compound.CaptureUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LoadingCaptureUiStateSkeletonTest {

    @Test
    fun standardSkeleton_sizesViewfinderForDefaultAspectRatio() {
        // While the settings load, the viewfinder takes the default aspect ratio, so that the
        // controls over it don't switch style when the settings arrive.
        assertThat(LOADING_CAPTURE_UI_STATE_SKELETON.viewfinderAspectRatio())
            .isEqualTo(CameraAppSettings().aspectRatio)
    }

    @Test
    fun standardSkeleton_isStandardCaptureMode() {
        assertThat(LOADING_CAPTURE_UI_STATE_SKELETON.externalCaptureMode)
            .isEqualTo(ExternalCaptureMode.Standard)
        assertThat(LOADING_CAPTURE_UI_STATE_SKELETON.captureButtonMode())
            .isEqualTo(CaptureMode.STANDARD)
    }

    @Test
    fun standardSkeleton_equalsSkeletonForStandardLaunch() {
        assertThat(LOADING_CAPTURE_UI_STATE_SKELETON)
            .isEqualTo(loadingCaptureUiStateSkeleton(ExternalCaptureMode.Standard))
    }

    @Test
    fun imageCaptureSkeleton_isImageOnlyWithThreeFourViewfinder() {
        val skeleton = loadingCaptureUiStateSkeleton(ExternalCaptureMode.ImageCapture)

        assertThat(skeleton.externalCaptureMode).isEqualTo(ExternalCaptureMode.ImageCapture)
        assertThat(skeleton.captureButtonMode()).isEqualTo(CaptureMode.IMAGE_ONLY)
        assertThat(skeleton.viewfinderAspectRatio()).isEqualTo(AspectRatio.THREE_FOUR)
    }

    @Test
    fun multipleImageCaptureSkeleton_isImageOnlyWithThreeFourViewfinder() {
        val skeleton = loadingCaptureUiStateSkeleton(ExternalCaptureMode.MultipleImageCapture)

        assertThat(skeleton.captureButtonMode()).isEqualTo(CaptureMode.IMAGE_ONLY)
        assertThat(skeleton.viewfinderAspectRatio()).isEqualTo(AspectRatio.THREE_FOUR)
    }

    @Test
    fun videoCaptureSkeleton_isVideoOnlyWithNineSixteenViewfinder() {
        val skeleton = loadingCaptureUiStateSkeleton(ExternalCaptureMode.VideoCapture)

        assertThat(skeleton.externalCaptureMode).isEqualTo(ExternalCaptureMode.VideoCapture)
        assertThat(skeleton.captureButtonMode()).isEqualTo(CaptureMode.VIDEO_ONLY)
        assertThat(skeleton.viewfinderAspectRatio()).isEqualTo(AspectRatio.NINE_SIXTEEN)
    }

    @Test
    fun skeleton_captureButtonIsDisabled() {
        for (mode in ExternalCaptureMode.entries) {
            assertThat(loadingCaptureUiStateSkeleton(mode).captureButtonUiState.isEnabled)
                .isFalse()
        }
    }

    private fun CaptureUiState.Ready.viewfinderAspectRatio(): AspectRatio =
        (previewDisplayUiState.aspectRatioUiState as AspectRatioUiState.Available)
            .selectedAspectRatio

    private fun CaptureUiState.Ready.captureButtonMode(): CaptureMode =
        (captureButtonUiState as CaptureButtonUiState.Enabled.Idle).captureMode
}
