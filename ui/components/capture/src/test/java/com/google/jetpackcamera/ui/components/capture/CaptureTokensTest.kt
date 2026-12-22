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

import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CaptureTokensTest {

    @Test
    fun recordingRed_hasExpectedColorValue() {
        assertThat(CaptureTokens.RecordingRed).isEqualTo(Color(0xFFED0000))
    }

    @Test
    fun slowEffectsFloatSpec_isCriticallyDampedSlowEffectsSpring() {
        assertThat(CaptureTokens.SlowEffectsFloatSpec)
            .isEqualTo(spring<Float>(dampingRatio = 1f, stiffness = 800f))
    }

    @Test
    fun snappyStandardTapSpatialSpec_hasExpectedSpringParameters() {
        assertThat(CaptureTokens.SnappyStandardTapSpatialSpec)
            .isEqualTo(spring<Dp>(dampingRatio = 0.65f, stiffness = 1800f))
    }
}
