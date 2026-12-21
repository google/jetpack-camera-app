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
package com.google.jetpackcamera.core.camera

import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.core.camera.CameraSystem.Companion.applyDiffs
import com.google.jetpackcamera.core.camera.testing.FakeCameraSystem
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.model.CaptureSubModeId
import com.google.jetpackcamera.settings.model.CameraAppSettings
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class CameraSystemApplyDiffsTest {

    private val autoSubModeId = CaptureSubModeId("auto")
    private val videoSubModeId = CaptureSubModeId("video_default")

    @Test
    fun applyDiffs_setsAndUpdatesDefaultCaptureSubModeSelections() = runTest {
        val old = CameraAppSettings(
            defaultCaptureSubModeSelections = mapOf(CaptureMode.IMAGE_ONLY to autoSubModeId)
        )
        val new = CameraAppSettings(
            defaultCaptureSubModeSelections = mapOf(
                CaptureMode.IMAGE_ONLY to CaptureSubModeId.DEFAULT,
                CaptureMode.VIDEO_ONLY to videoSubModeId
            )
        )
        val cameraSystem = FakeCameraSystem(old)

        old.applyDiffs(new, cameraSystem)

        assertThat(cameraSystem.getCurrentSettings().value?.defaultCaptureSubModeSelections)
            .containsExactly(
                CaptureMode.IMAGE_ONLY,
                CaptureSubModeId.DEFAULT,
                CaptureMode.VIDEO_ONLY,
                videoSubModeId
            )
    }

    @Test
    fun applyDiffs_whenSelectionRemoved_clearsIt() = runTest {
        val old = CameraAppSettings(
            defaultCaptureSubModeSelections = mapOf(
                CaptureMode.IMAGE_ONLY to CaptureSubModeId.DEFAULT,
                CaptureMode.VIDEO_ONLY to videoSubModeId
            )
        )
        val new = CameraAppSettings(
            defaultCaptureSubModeSelections = mapOf(CaptureMode.VIDEO_ONLY to videoSubModeId)
        )
        val cameraSystem = FakeCameraSystem(old)

        old.applyDiffs(new, cameraSystem)

        assertThat(cameraSystem.getCurrentSettings().value?.defaultCaptureSubModeSelections)
            .containsExactly(CaptureMode.VIDEO_ONLY, videoSubModeId)
    }
}
