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
package com.google.jetpackcamera.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class CaptureSubModeIndicatorPolicyTest {

    private val nightModeId = CaptureSubModeId("night_mode")
    private val topBarOnly = CaptureSubModeIndicatorVisibility(topBar = true, captureButton = false)

    @Test
    fun visibilityWhenSelected_withoutEntry_isSelected() {
        val policy = CaptureSubModeIndicatorPolicy()

        assertThat(policy.visibilityWhenSelected(nightModeId))
            .isEqualTo(CaptureSubModeIndicatorVisibility.SELECTED)
    }

    @Test
    fun visibilityWhenSelected_withEntry_isEntry() {
        val policy = CaptureSubModeIndicatorPolicy(
            selectedVisibility = mapOf(nightModeId to topBarOnly)
        )

        assertThat(policy.visibilityWhenSelected(nightModeId)).isEqualTo(topBarOnly)
        assertThat(policy.visibilityWhenSelected(CaptureSubModeId("other_mode")))
            .isEqualTo(CaptureSubModeIndicatorVisibility.SELECTED)
    }

    @Test
    fun visibilityWhenDefault_withoutEntry_isDefaultOverride() {
        val policy = CaptureSubModeIndicatorPolicy()

        assertThat(policy.visibilityWhenDefault(CaptureMode.IMAGE_ONLY))
            .isEqualTo(CaptureSubModeIndicatorVisibility.DEFAULT_OVERRIDE)
    }

    @Test
    fun visibilityWhenDefault_withEntry_isEntry() {
        val policy = CaptureSubModeIndicatorPolicy(
            defaultVisibility = mapOf(
                CaptureMode.IMAGE_ONLY to CaptureSubModeIndicatorVisibility.HIDDEN
            )
        )

        assertThat(policy.visibilityWhenDefault(CaptureMode.IMAGE_ONLY))
            .isEqualTo(CaptureSubModeIndicatorVisibility.HIDDEN)
        assertThat(policy.visibilityWhenDefault(CaptureMode.STANDARD))
            .isEqualTo(CaptureSubModeIndicatorVisibility.DEFAULT_OVERRIDE)
    }

    @Test
    fun selectedAndDefaultVisibility_areIndependent() {
        val policy = CaptureSubModeIndicatorPolicy(
            selectedVisibility = mapOf(nightModeId to CaptureSubModeIndicatorVisibility.HIDDEN)
        )

        assertThat(policy.visibilityWhenDefault(CaptureMode.IMAGE_ONLY))
            .isEqualTo(CaptureSubModeIndicatorVisibility.DEFAULT_OVERRIDE)
    }
}
