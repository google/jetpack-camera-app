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
import com.google.jetpackcamera.settings.model.CameraAppSettings
import com.google.jetpackcamera.ui.uistate.capture.AspectRatioUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LoadingCaptureUiStateSkeletonTest {

    @Test
    fun skeleton_sizesViewfinderForDefaultAspectRatio() {
        // While the settings load, the viewfinder takes the default aspect ratio, so that the
        // controls over it don't switch style when the settings arrive.
        val aspectRatioUiState =
            LOADING_CAPTURE_UI_STATE_SKELETON.previewDisplayUiState.aspectRatioUiState

        assertThat(aspectRatioUiState).isInstanceOf(AspectRatioUiState.Available::class.java)
        assertThat((aspectRatioUiState as AspectRatioUiState.Available).selectedAspectRatio)
            .isEqualTo(CameraAppSettings().aspectRatio)
    }
}
