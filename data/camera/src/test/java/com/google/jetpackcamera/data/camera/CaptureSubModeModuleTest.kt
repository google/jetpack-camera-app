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
package com.google.jetpackcamera.data.camera

import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.model.CaptureSubModeId
import com.google.jetpackcamera.model.CaptureSubModeIndicatorPolicy
import com.google.jetpackcamera.model.CaptureSubModeIndicatorVisibility
import java.util.AbstractMap
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class CaptureSubModeModuleTest {

    private val nightModeId = CaptureSubModeId("night_mode")
    private val topBarOnly = CaptureSubModeIndicatorVisibility(topBar = true, captureButton = false)

    @Test
    fun provideCaptureSubModeIndicatorPolicy_withoutBindings_usesDefaultVisibility() {
        val policy = CaptureSubModeModule.provideCaptureSubModeIndicatorPolicy(
            selectedVisibilityEntries = emptySet(),
            defaultVisibility = emptyMap()
        )

        assertThat(policy).isEqualTo(CaptureSubModeIndicatorPolicy())
    }

    @Test
    fun provideCaptureSubModeIndicatorPolicy_collectsBoundVisibility() {
        val policy = CaptureSubModeModule.provideCaptureSubModeIndicatorPolicy(
            selectedVisibilityEntries = setOf(
                AbstractMap.SimpleImmutableEntry(nightModeId, topBarOnly)
            ),
            defaultVisibility = mapOf(
                CaptureMode.IMAGE_ONLY to CaptureSubModeIndicatorVisibility.HIDDEN
            )
        )

        assertThat(policy.visibilityWhenSelected(nightModeId)).isEqualTo(topBarOnly)
        assertThat(policy.visibilityWhenDefault(CaptureMode.IMAGE_ONLY))
            .isEqualTo(CaptureSubModeIndicatorVisibility.HIDDEN)
    }
}
