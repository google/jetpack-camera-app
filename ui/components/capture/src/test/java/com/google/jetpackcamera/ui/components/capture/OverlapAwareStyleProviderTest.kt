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

import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OverlapAwareStyleProviderTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun overlapAware_aboveThreshold_providesBlack60() {
        var detectedStyle: CameraControlBackgroundStyle? = null

        composeTestRule.setContent {
            val density = androidx.compose.ui.platform.LocalDensity.current
            val targetBoundsPx = remember(density) {
                with(density) {
                    Rect(0f, 0f, 100.dp.toPx(), 100.dp.toPx())
                }
            }
            Box(Modifier.size(500.dp)) {
                CompositionLocalProvider(
                    LocalOverlapTargetBounds provides remember(
                        targetBoundsPx
                    ) { mutableStateOf(targetBoundsPx) }
                ) {
                    OverlapAwareStyleProvider(
                        modifier = Modifier
                            .offset(x = 0.dp, y = 10.dp)
                            .size(100.dp)
                    ) {
                        detectedStyle = LocalCameraControlBackgroundStyle.current
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        assertThat(detectedStyle).isEqualTo(CameraControlBackgroundStyle.BLACK_60)
    }

    @Test
    fun overlapAware_belowThreshold_providesWhite20() {
        var detectedStyle: CameraControlBackgroundStyle? = null

        composeTestRule.setContent {
            val density = androidx.compose.ui.platform.LocalDensity.current
            val targetBoundsPx = remember(density) {
                with(density) {
                    Rect(0f, 0f, 100.dp.toPx(), 100.dp.toPx())
                }
            }
            Box(Modifier.size(500.dp)) {
                CompositionLocalProvider(
                    LocalOverlapTargetBounds provides remember(
                        targetBoundsPx
                    ) { mutableStateOf(targetBoundsPx) }
                ) {
                    OverlapAwareStyleProvider(
                        modifier = Modifier
                            .offset(x = 0.dp, y = 60.dp)
                            .size(100.dp)
                    ) {
                        detectedStyle = LocalCameraControlBackgroundStyle.current
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        assertThat(detectedStyle).isEqualTo(CameraControlBackgroundStyle.WHITE_20)
    }

    @Test
    fun overlapAware_none_providesWhite20() {
        var detectedStyle: CameraControlBackgroundStyle? = null

        composeTestRule.setContent {
            val density = androidx.compose.ui.platform.LocalDensity.current
            val targetBoundsPx = remember(density) {
                with(density) {
                    Rect(0f, 0f, 100.dp.toPx(), 100.dp.toPx())
                }
            }
            Box(Modifier.size(500.dp)) {
                CompositionLocalProvider(
                    LocalOverlapTargetBounds provides remember(
                        targetBoundsPx
                    ) { mutableStateOf(targetBoundsPx) }
                ) {
                    OverlapAwareStyleProvider(
                        modifier = Modifier
                            .offset(x = 0.dp, y = 110.dp)
                            .size(100.dp)
                    ) {
                        detectedStyle = LocalCameraControlBackgroundStyle.current
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        assertThat(detectedStyle).isEqualTo(CameraControlBackgroundStyle.WHITE_20)
    }

    @Test
    fun overlapAware_beforeLayout_isUnresolved() {
        val styles = mutableListOf<CameraControlBackgroundStyle>()

        composeTestRule.setContent {
            Box(Modifier.size(500.dp)) {
                OverlapAwareStyleProvider(modifier = Modifier.size(100.dp)) {
                    styles += LocalCameraControlBackgroundStyle.current
                }
            }
        }
        composeTestRule.waitForIdle()

        // The first composition precedes layout, so the position is not known yet.
        assertThat(styles.first()).isEqualTo(CameraControlBackgroundStyle.UNRESOLVED)
        assertThat(styles.last()).isEqualTo(CameraControlBackgroundStyle.WHITE_20)
    }

    @Test
    fun overlapAware_withoutSize_staysUnresolved() {
        var detectedStyle: CameraControlBackgroundStyle? = null
        var scope: PreviewOverlaySlotScope? = null

        composeTestRule.setContent {
            Box(Modifier.size(500.dp)) {
                CompositionLocalProvider(
                    LocalOverlapTargetBounds provides remember {
                        mutableStateOf(Rect(0f, 0f, 10_000f, 10_000f))
                    }
                ) {
                    OverlapAwareStyleProvider(modifier = Modifier.size(0.dp)) {
                        detectedStyle = LocalCameraControlBackgroundStyle.current
                        scope = this
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        assertThat(detectedStyle).isEqualTo(CameraControlBackgroundStyle.UNRESOLVED)
        assertThat(scope?.isOverViewfinder).isFalse()
        assertThat(scope?.cameraControlContainerColor).isEqualTo(Color.Transparent)
    }

    @Test
    fun unresolvedStyle_hasTransparentContainerColors() {
        assertThat(CameraControlBackgroundStyle.UNRESOLVED.containerColor)
            .isEqualTo(Color.Transparent)
        assertThat(CameraControlBackgroundStyle.UNRESOLVED.disabledContainerColor)
            .isEqualTo(Color.Transparent)
    }

    @Test
    fun cameraControlColorSpec_beforeResolvedStyle_snaps() {
        assertThat(cameraControlColorSpec(tween(300), hasShownResolvedStyle = false))
            .isEqualTo(snap<Color>())
    }

    @Test
    fun cameraControlColorSpec_afterResolvedStyle_isGivenSpec() {
        assertThat(cameraControlColorSpec(tween(300), hasShownResolvedStyle = true))
            .isEqualTo(tween<Color>(300))
    }

    @Test
    fun backgroundStyleFor_emptyControlBounds_isUnresolved() {
        assertThat(
            backgroundStyleFor(
                controlBounds = Rect(10f, 10f, 10f, 10f),
                targetBounds = Rect(0f, 0f, 100f, 100f),
                overlapThreshold = 0.5f
            )
        ).isEqualTo(CameraControlBackgroundStyle.UNRESOLVED)
    }

    @Test
    fun backgroundStyleFor_overlapAtThreshold_isBlack60() {
        assertThat(
            backgroundStyleFor(
                controlBounds = Rect(0f, 50f, 100f, 150f),
                targetBounds = Rect(0f, 0f, 100f, 100f),
                overlapThreshold = 0.5f
            )
        ).isEqualTo(CameraControlBackgroundStyle.BLACK_60)
    }

    @Test
    fun backgroundStyleFor_overlapBelowThreshold_isWhite20() {
        assertThat(
            backgroundStyleFor(
                controlBounds = Rect(0f, 60f, 100f, 160f),
                targetBounds = Rect(0f, 0f, 100f, 100f),
                overlapThreshold = 0.5f
            )
        ).isEqualTo(CameraControlBackgroundStyle.WHITE_20)
    }

    @Test
    fun overlapAware_noProvider_defaultsSafelyToWhite20() {
        var detectedStyle: CameraControlBackgroundStyle? = null

        composeTestRule.setContent {
            // We consciously DO NOT wrap this in a CompositionLocalProvider
            // to test the new fallback mechanism.
            Box(Modifier.size(500.dp)) {
                OverlapAwareStyleProvider(
                    modifier = Modifier
                        .offset(x = 0.dp, y = 10.dp)
                        .size(100.dp)
                ) {
                    detectedStyle = LocalCameraControlBackgroundStyle.current
                }
            }
        }
        composeTestRule.waitForIdle()

        // Because the missing provider falls back to Rect.Zero,
        // the 0f intersection correctly results in WHITE_20.
        assertThat(detectedStyle).isEqualTo(CameraControlBackgroundStyle.WHITE_20)
    }

    @Test
    fun overlapAware_aboveThreshold_reportsOverViewfinderToScope() {
        var detectedIsOverViewfinder: Boolean? = null
        var detectedContainerColor: Color? = null

        composeTestRule.setContent {
            val density = androidx.compose.ui.platform.LocalDensity.current
            val targetBoundsPx = remember(density) {
                with(density) {
                    Rect(0f, 0f, 100.dp.toPx(), 100.dp.toPx())
                }
            }
            Box(Modifier.size(500.dp)) {
                CompositionLocalProvider(
                    LocalOverlapTargetBounds provides remember(
                        targetBoundsPx
                    ) { mutableStateOf(targetBoundsPx) }
                ) {
                    OverlapAwareStyleProvider(
                        modifier = Modifier
                            .offset(x = 0.dp, y = 10.dp)
                            .size(100.dp)
                    ) {
                        detectedIsOverViewfinder = isOverViewfinder
                        detectedContainerColor = cameraControlContainerColor
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        assertThat(detectedIsOverViewfinder).isTrue()
        assertThat(detectedContainerColor)
            .isEqualTo(CameraControlBackgroundStyle.BLACK_60.containerColor)
    }

    @Test
    fun overlapAware_belowThreshold_reportsNotOverViewfinderToScope() {
        var detectedIsOverViewfinder: Boolean? = null
        var detectedContainerColor: Color? = null

        composeTestRule.setContent {
            val density = androidx.compose.ui.platform.LocalDensity.current
            val targetBoundsPx = remember(density) {
                with(density) {
                    Rect(0f, 0f, 100.dp.toPx(), 100.dp.toPx())
                }
            }
            Box(Modifier.size(500.dp)) {
                CompositionLocalProvider(
                    LocalOverlapTargetBounds provides remember(
                        targetBoundsPx
                    ) { mutableStateOf(targetBoundsPx) }
                ) {
                    OverlapAwareStyleProvider(
                        modifier = Modifier
                            .offset(x = 0.dp, y = 60.dp)
                            .size(100.dp)
                    ) {
                        detectedIsOverViewfinder = isOverViewfinder
                        detectedContainerColor = cameraControlContainerColor
                    }
                }
            }
        }
        composeTestRule.waitForIdle()
        assertThat(detectedIsOverViewfinder).isFalse()
        assertThat(detectedContainerColor)
            .isEqualTo(CameraControlBackgroundStyle.WHITE_20.containerColor)
    }
}
