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
package com.google.jetpackcamera.core.common

import android.app.Activity
import android.content.ContextWrapper
import android.content.res.Configuration
import android.view.Surface
import androidx.core.content.ContextCompat
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class ContextExtTest {

    @Test
    fun findActivity_returnsActivityThroughNestedContextWrappers() {
        val activity = Robolectric.buildActivity(Activity::class.java).get()

        assertThat(activity.findActivity()).isSameInstanceAs(activity)
        assertThat(ContextWrapper(ContextWrapper(activity)).findActivity())
            .isSameInstanceAs(activity)
    }

    @Test
    fun findActivity_returnsNullWhenNotBackedByActivity() {
        val application = RuntimeEnvironment.getApplication()

        assertThat(application.findActivity()).isNull()
        assertThat(ContextWrapper(application).findActivity()).isNull()
        assertThat(ContextWrapper(null).findActivity()).isNull()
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

    @Config(qualifiers = "w400dp-h800dp-mdpi")
    @Test
    fun contextIsNaturalLandscapeDisplay_portraitDisplay_returnsFalse() {
        val activity = Robolectric.buildActivity(Activity::class.java).get()

        assertThat(activity.isNaturalLandscapeDisplay()).isFalse()
    }

    @Config(qualifiers = "w800dp-h400dp-mdpi")
    @Test
    fun contextIsNaturalLandscapeDisplay_landscapeDisplay_returnsTrue() {
        val activity = Robolectric.buildActivity(Activity::class.java).get()
        // Robolectric derives ROTATION_90 from landscape qualifiers; pin ROTATION_0 to model a
        // naturally landscape display at its natural orientation.
        shadowOf(ContextCompat.getDisplayOrDefault(activity)).setRotation(Surface.ROTATION_0)

        assertThat(activity.isNaturalLandscapeDisplay()).isTrue()
    }

    @Config(sdk = [28])
    @Test
    fun contextIsNaturalLandscapeDisplay_zeroDisplayMetrics_fallsBackToConfiguration() {
        val activity = Robolectric.buildActivity(Activity::class.java).get()
        activity.resources.displayMetrics.widthPixels = 0
        activity.resources.displayMetrics.heightPixels = 0
        val landscapeConfig = Configuration(activity.resources.configuration).apply {
            screenWidthDp = 1280
            screenHeightDp = 800
        }

        assertThat(activity.isNaturalLandscapeDisplay(configuration = landscapeConfig)).isTrue()
    }
}
