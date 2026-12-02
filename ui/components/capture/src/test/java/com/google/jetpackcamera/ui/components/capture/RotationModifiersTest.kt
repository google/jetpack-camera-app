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

import android.content.res.Configuration
import android.view.Display
import android.view.Surface
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.model.DeviceRotation
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDisplay
import org.robolectric.shadows.ShadowDisplayManager

@RunWith(RobolectricTestRunner::class)
class RotationModifiersTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun rememberGravityRotationState_usesShortestPathAcrossZeroAnd270Boundary() {
        var deviceRotation by mutableStateOf(DeviceRotation.Natural)
        var currentDegrees = 0f

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                val state = rememberGravityRotationState(
                    deviceRotation = deviceRotation,
                    windowRotation = DeviceRotation.Natural
                )
                currentDegrees = state.value
            }
        }

        assertThat(currentDegrees).isEqualTo(0f)

        // Tilting 90° CW (Dev 90°, Win 0°) -> target 270°, shortest path from 0° is -90°
        deviceRotation = DeviceRotation.Rotated90
        composeTestRule.waitForIdle()
        assertThat(currentDegrees).isEqualTo(-90f)

        // Returning to Natural (Dev 0°, Win 0°) -> shortest path from -90° back to 0° is 0°
        deviceRotation = DeviceRotation.Natural
        composeTestRule.waitForIdle()
        assertThat(currentDegrees).isEqualTo(0f)

        // Tilting 90° CCW (Dev 270°, Win 0°) -> target 90°, shortest path from 0° is +90°
        deviceRotation = DeviceRotation.Rotated270
        composeTestRule.waitForIdle()
        assertThat(currentDegrees).isEqualTo(90f)
    }

    @Test
    fun rememberGravityRotationState_animatesQuarterTurnsByDefaultAndSnapsOn180Flip() {
        var deviceRotation by mutableStateOf(DeviceRotation.Natural)
        var animateQuarterTurns by mutableStateOf(true)
        var currentDegrees = 0f

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides false) {
                val state = if (animateQuarterTurns) {
                    rememberGravityRotationState(
                        deviceRotation = deviceRotation,
                        windowRotation = DeviceRotation.Natural
                    )
                } else {
                    rememberGravityRotationState(
                        deviceRotation = deviceRotation,
                        windowRotation = DeviceRotation.Natural,
                        animateQuarterTurns = false
                    )
                }
                currentDegrees = state.value
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.autoAdvance = false
        try {
            // Default (animateQuarterTurns = true): 0° -> 90° animates across frames over 250ms
            deviceRotation = DeviceRotation.Rotated270
            Snapshot.sendApplyNotifications()
            composeTestRule.mainClock.advanceTimeBy(125L)
            assertThat(currentDegrees).isGreaterThan(0f)
            assertThat(currentDegrees).isLessThan(90f)
            composeTestRule.mainClock.advanceTimeBy(250L)
            assertThat(currentDegrees).isEqualTo(90f)

            // 180° flip from 90° CCW (gravity +90°) to 90° CW (gravity -90°/270°) snaps immediately
            deviceRotation = DeviceRotation.Rotated90
            Snapshot.sendApplyNotifications()
            composeTestRule.mainClock.advanceTimeBy(32L)
            assertThat(((currentDegrees % 360f) + 360f) % 360f).isEqualTo(270f)

            // With animateQuarterTurns = false: 90° turn back to 0° snaps immediately
            animateQuarterTurns = false
            Snapshot.sendApplyNotifications()
            composeTestRule.mainClock.advanceTimeByFrame()

            deviceRotation = DeviceRotation.Natural
            Snapshot.sendApplyNotifications()
            composeTestRule.mainClock.advanceTimeByFrame()
            assertThat(((currentDegrees % 360f) + 360f) % 360f).isEqualTo(0f)
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun rotateLayoutToGravity_swapsOuterDimensionsAt90And270Degrees() {
        var outerSize = IntSize.Zero
        var rotationDegrees by mutableStateOf(0)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                Box(
                    modifier = Modifier.onSizeChanged { outerSize = it }
                ) {
                    Box(
                        modifier = Modifier
                            .rotateLayoutToGravity(rotationDegrees)
                            .size(width = 200.dp, height = 60.dp)
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        assertThat(outerSize).isEqualTo(IntSize(200, 60))

        rotationDegrees = 90
        composeTestRule.waitForIdle()
        assertThat(outerSize).isEqualTo(IntSize(60, 200))

        rotationDegrees = 180
        composeTestRule.waitForIdle()
        assertThat(outerSize).isEqualTo(IntSize(200, 60))

        rotationDegrees = 270
        composeTestRule.waitForIdle()
        assertThat(outerSize).isEqualTo(IntSize(60, 200))
    }

    @Test
    fun rememberWindowRotation_updatesSynchronouslyOnConfigChangeAndRetainsDisplayListenerAfter() {
        var config by mutableStateOf(
            Configuration().apply { orientation = Configuration.ORIENTATION_PORTRAIT }
        )
        val observedRotations = mutableListOf<DeviceRotation>()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalConfiguration provides config) {
                observedRotations += rememberWindowRotation()
            }
        }
        composeTestRule.waitForIdle()
        assertThat(observedRotations.last()).isEqualTo(DeviceRotation.Natural)

        // Simulate a 90° rotation accompanied by a configuration change; rememberWindowRotation()
        // must read the new rotation synchronously during the very first composition for newConfig.
        composeTestRule.runOnIdle {
            ShadowDisplayManager.changeDisplay(Display.DEFAULT_DISPLAY, "+land")
            val nextConfig = Configuration(config).apply {
                orientation = Configuration.ORIENTATION_LANDSCAPE
            }
            observedRotations.clear()
            config = nextConfig
        }
        composeTestRule.waitForIdle()
        assertThat(observedRotations).isNotEmpty()
        assertThat(observedRotations.first())
            .isEqualTo(DeviceRotation.fromUiSurfaceRotation(Surface.ROTATION_90))

        // A 90° DisplayListener-only change without a Configuration update must not prematurely
        // update windowRotation ahead of resized layout constraints.
        composeTestRule.runOnIdle {
            ShadowDisplayManager.changeDisplay(Display.DEFAULT_DISPLAY, "+port")
        }
        composeTestRule.waitForIdle()
        assertThat(observedRotations.last())
            .isEqualTo(DeviceRotation.fromUiSurfaceRotation(Surface.ROTATION_90))

        // Once Configuration catches up, windowRotation updates synchronously.
        composeTestRule.runOnIdle {
            config = Configuration(config).apply {
                orientation = Configuration.ORIENTATION_PORTRAIT
            }
        }
        composeTestRule.waitForIdle()
        assertThat(observedRotations.last()).isEqualTo(DeviceRotation.Natural)

        // A config-silent 180° flip (ROTATION_0 -> ROTATION_180) delivered via DisplayListener
        // updates windowRotation immediately.
        val shadowDisplay = shadowOf(ShadowDisplay.getDefaultDisplay())
        try {
            composeTestRule.runOnIdle {
                shadowDisplay.setRotation(Surface.ROTATION_180)
            }
            composeTestRule.waitForIdle()
            assertThat(observedRotations.last()).isEqualTo(DeviceRotation.Rotated180)
        } finally {
            shadowDisplay.setRotation(Surface.ROTATION_0)
        }
    }
}
