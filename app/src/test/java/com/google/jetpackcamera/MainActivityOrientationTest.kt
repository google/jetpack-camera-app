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
package com.google.jetpackcamera

import android.content.pm.ActivityInfo
import android.view.Surface
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * Unit tests for [resolveRequestedOrientation] and [isNaturalLandscapeDisplay].
 */
@RunWith(JUnit4::class)
class MainActivityOrientationTest {

    @Test
    fun resolveRequestedOrientation_fullScreenCompactPhone_locksToNoSensor() {
        assertThat(
            resolveRequestedOrientation(
                isInMultiWindowMode = false,
                smallestScreenWidthDp = 411,
                isNaturalLandscape = false
            )
        ).isEqualTo(ActivityInfo.SCREEN_ORIENTATION_NOSENSOR)

        assertThat(
            resolveRequestedOrientation(
                isInMultiWindowMode = false,
                smallestScreenWidthDp = 599,
                isNaturalLandscape = false
            )
        ).isEqualTo(ActivityInfo.SCREEN_ORIENTATION_NOSENSOR)
    }

    @Test
    fun resolveRequestedOrientation_landscapeNaturalCompactDisplay_allowsUnspecifiedOrientation() {
        assertThat(
            resolveRequestedOrientation(
                isInMultiWindowMode = false,
                smallestScreenWidthDp = 533,
                isNaturalLandscape = true
            )
        ).isEqualTo(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)

        assertThat(
            resolveRequestedOrientation(
                isInMultiWindowMode = false,
                smallestScreenWidthDp = 599,
                isNaturalLandscape = true
            )
        ).isEqualTo(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)
    }

    @Test
    fun resolveRequestedOrientation_multiWindowCompact_allowsUnspecifiedOrientation() {
        assertThat(
            resolveRequestedOrientation(
                isInMultiWindowMode = true,
                smallestScreenWidthDp = 411,
                isNaturalLandscape = false
            )
        ).isEqualTo(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)
    }

    @Test
    fun resolveRequestedOrientation_largeScreenOrFoldable_allowsUnspecifiedOrientation() {
        assertThat(
            resolveRequestedOrientation(
                isInMultiWindowMode = false,
                smallestScreenWidthDp = 600,
                isNaturalLandscape = false
            )
        ).isEqualTo(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)

        assertThat(
            resolveRequestedOrientation(
                isInMultiWindowMode = true,
                smallestScreenWidthDp = 673,
                isNaturalLandscape = true
            )
        ).isEqualTo(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)
    }

    @Test
    fun isNaturalLandscapeDisplay_portraitNaturalAcrossAllRotations_returnsFalse() {
        assertThat(isNaturalLandscapeDisplay(Surface.ROTATION_0, 1080, 2400)).isFalse()
        assertThat(isNaturalLandscapeDisplay(Surface.ROTATION_90, 2400, 1080)).isFalse()
        assertThat(isNaturalLandscapeDisplay(Surface.ROTATION_180, 1080, 2400)).isFalse()
        assertThat(isNaturalLandscapeDisplay(Surface.ROTATION_270, 2400, 1080)).isFalse()
    }

    @Test
    fun isNaturalLandscapeDisplay_landscapeNaturalAcrossAllRotations_returnsTrue() {
        assertThat(isNaturalLandscapeDisplay(Surface.ROTATION_0, 2560, 1600)).isTrue()
        assertThat(isNaturalLandscapeDisplay(Surface.ROTATION_90, 1600, 2560)).isTrue()
        assertThat(isNaturalLandscapeDisplay(Surface.ROTATION_180, 2560, 1600)).isTrue()
        assertThat(isNaturalLandscapeDisplay(Surface.ROTATION_270, 1600, 2560)).isTrue()
    }

    @Test
    fun isNaturalLandscapeDisplay_squareDisplay_returnsFalse() {
        assertThat(isNaturalLandscapeDisplay(Surface.ROTATION_0, 1080, 1080)).isFalse()
        assertThat(isNaturalLandscapeDisplay(Surface.ROTATION_90, 1080, 1080)).isFalse()
    }
}
