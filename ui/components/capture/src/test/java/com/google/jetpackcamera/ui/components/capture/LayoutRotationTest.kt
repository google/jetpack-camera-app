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

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.graphics.Insets as AndroidInsets
import android.graphics.Rect as AndroidRect
import android.view.DisplayCutout
import android.view.View
import android.view.WindowInsets as AndroidWindowInsets
import android.view.WindowManager
import android.view.WindowMetrics
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.core.graphics.Insets as CompatInsets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.google.jetpackcamera.model.AspectRatio
import com.google.jetpackcamera.model.DeviceRotation
import com.google.jetpackcamera.ui.components.capture.layout.CameraLayoutDefaults
import com.google.jetpackcamera.ui.components.capture.layout.CameraLayoutMode
import com.google.jetpackcamera.ui.components.capture.layout.CameraLayoutSolution
import com.google.jetpackcamera.ui.components.capture.layout.CameraRowIds
import com.google.jetpackcamera.ui.components.capture.layout.LocalCameraLayoutMode
import com.google.jetpackcamera.ui.components.capture.layout.LocalCameraLayoutSolution
import com.google.jetpackcamera.ui.uistate.SingleSelectableUiState
import com.google.jetpackcamera.ui.uistate.capture.AspectRatioUiState
import com.google.jetpackcamera.ui.uistate.capture.FocusMeteringUiState
import com.google.jetpackcamera.ui.uistate.capture.compound.PreviewDisplayUiState
import java.lang.reflect.Proxy
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private object LayoutRotationTestTokens {
    const val INDICATOR_TAG = "RotationTestIndicatorRow"
    const val VIEWFINDER_TOP_MARKER_TAG = "RotationTestViewfinderTopMarker"
    const val TOP_START_TAG = "RotationTestTopStart"
    const val VIEWFINDER_TOP_END_TAG = "RotationTestViewfinderTopEnd"

    val CaptureButtonSize = 80.dp
    val ControlSize = 48.dp
    val ZoomBarWidth = 160.dp
    val IndicatorWidth = 120.dp
    val IndicatorHeight = 36.dp
    val ModeToggleWidth = 96.dp
}

/**
 * Robolectric Compose UI tests verifying layout-level counter-rotation scoping across full-screen
 * compact handhelds, portrait & horizontal split-screen panes (`852x420dp`, `800x400dp`,
 * `550x500dp`), un-rotated viewfinder hosting, 7-mode side-rail postures (`FOLDABLE`,
 * `TABLET_PORTRAIT`, `TABLET_LANDSCAPE`, `COMPACT_SHORT`), and [CutoutAwareRow] cutout remapping.
 */
@RunWith(RobolectricTestRunner::class)
class LayoutRotationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Composable
    private fun RotationLayoutUnderTest(
        deviceRotation: DeviceRotation,
        windowRotation: DeviceRotation,
        modifier: Modifier = Modifier,
        slots: CaptureSlots? = null,
        onViewfinderObserved: (
            mode: CameraLayoutMode,
            vfWindowRotation: DeviceRotation,
            vfCounterRotation: DeviceRotation,
            vfGravityDegrees: Float,
            solution: CameraLayoutSolution?,
            viewfinderSize: IntSize
        ) -> Unit = { _, _, _, _, _, _ -> },
        onChromeObserved: (
            chromeWindowRotation: DeviceRotation,
            chromeCounterRotation: DeviceRotation,
            chromeGravityDegrees: Float,
            solution: CameraLayoutSolution?
        ) -> Unit = { _, _, _, _ -> },
        onRequiresImmersiveChange: (Boolean) -> Unit = {}
    ) {
        MaterialTheme {
            CompositionLocalProvider(
                LocalDensity provides Density(1f),
                LocalDisableAnimations provides true
            ) {
                CaptureScaffoldLayout(
                    modifier = modifier,
                    deviceRotation = deviceRotation,
                    windowRotation = windowRotation,
                    onRequiresImmersiveChange = onRequiresImmersiveChange,
                    slots = slots,
                    viewfinder = { vfModifier ->
                        val mode = LocalCameraLayoutMode.current
                        val vfWinRot = LocalWindowRotation.current
                        val vfCounterRot = LocalCompactCounterRotation.current
                        val vfGravityDeg = LocalGravityRotationState.current.value
                        val solution = LocalCameraLayoutSolution.current
                        Box(
                            modifier = vfModifier
                                .fillMaxSize()
                                .onSizeChanged { vfSize ->
                                    onViewfinderObserved(
                                        mode,
                                        vfWinRot,
                                        vfCounterRot,
                                        vfGravityDeg,
                                        solution,
                                        vfSize
                                    )
                                }
                                .testTag(PREVIEW_DISPLAY)
                        ) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .size(width = 24.dp, height = 6.dp)
                                    .testTag(LayoutRotationTestTokens.VIEWFINDER_TOP_MARKER_TAG)
                            )
                        }
                    },
                    captureButton = { mod ->
                        onChromeObserved(
                            LocalWindowRotation.current,
                            LocalCompactCounterRotation.current,
                            LocalGravityRotationState.current.value,
                            LocalCameraLayoutSolution.current
                        )
                        Box(
                            mod
                                .size(LayoutRotationTestTokens.CaptureButtonSize)
                                .testTag(CAPTURE_BUTTON)
                        )
                    },
                    imageWell = { mod ->
                        Box(
                            mod
                                .size(LayoutRotationTestTokens.ControlSize)
                                .testTag(IMAGE_WELL_TAG)
                        )
                    },
                    flipCameraButton = { mod ->
                        Box(
                            mod
                                .size(LayoutRotationTestTokens.ControlSize)
                                .testTag(FLIP_CAMERA_BUTTON)
                        )
                    },
                    zoomLevelDisplay = { mod ->
                        Box(
                            mod
                                .size(
                                    width = LayoutRotationTestTokens.ZoomBarWidth,
                                    height = LayoutRotationTestTokens.ControlSize
                                )
                                .testTag(ZOOM_BUTTON_ROW_TAG)
                        )
                    },
                    elapsedTimeDisplay = {},
                    quickSettingsButton = { mod ->
                        Box(
                            mod
                                .size(LayoutRotationTestTokens.ControlSize)
                                .testTag(QUICK_SETTINGS_DROP_DOWN)
                        )
                    },
                    indicatorRow = { mod ->
                        Box(
                            mod
                                .size(
                                    width = LayoutRotationTestTokens.IndicatorWidth,
                                    height = LayoutRotationTestTokens.IndicatorHeight
                                )
                                .testTag(LayoutRotationTestTokens.INDICATOR_TAG)
                        )
                    },
                    captureModeToggle = { mod ->
                        Box(
                            mod
                                .size(
                                    width = LayoutRotationTestTokens.ModeToggleWidth,
                                    height = LayoutRotationTestTokens.ControlSize
                                )
                                .testTag(CAPTURE_MODE_TOGGLE_BUTTON)
                        )
                    }
                )
            }
        }
    }

    @Config(qualifiers = "sw360dp-w740dp-h360dp-normal-long-land-mdpi")
    @Test
    fun compactPortraitLayout_landscapePhone_counterRotatesChromeWithUprightViewfinder() {
        var windowRotation by mutableStateOf(DeviceRotation.Rotated90)
        var observedMode: CameraLayoutMode? = null
        var observedVfWinRot: DeviceRotation? = null
        var observedChromeWinRot: DeviceRotation? = null
        var observedChromeCounterRot: DeviceRotation? = null
        var observedChromeGravityDeg: Float? = null
        var observedSolution: CameraLayoutSolution? = null
        var observedViewfinderSize = IntSize.Zero

        composeTestRule.setContent {
            RotationLayoutUnderTest(
                deviceRotation = windowRotation,
                windowRotation = windowRotation,
                onViewfinderObserved = { mode, vfWinRot, _, _, solution, vfSize ->
                    observedMode = mode
                    observedVfWinRot = vfWinRot
                    observedSolution = solution
                    observedViewfinderSize = vfSize
                },
                onChromeObserved = { chromeWinRot, chromeCounterRot, chromeGravDeg, _ ->
                    observedChromeWinRot = chromeWinRot
                    observedChromeCounterRot = chromeCounterRot
                    observedChromeGravityDeg = chromeGravDeg
                }
            )
        }
        composeTestRule.waitForIdle()

        assertThat(observedMode).isEqualTo(CameraLayoutMode.COMPACT)
        assertThat(observedVfWinRot).isEqualTo(DeviceRotation.Rotated90)
        assertThat(observedChromeWinRot).isEqualTo(DeviceRotation.Rotated90)
        assertThat(observedChromeCounterRot).isEqualTo(DeviceRotation.Rotated90)
        assertThat(observedSolution).isNotNull()
        assertThat(observedViewfinderSize).isEqualTo(IntSize(740, 360))
        assertThat(((observedChromeGravityDeg!! % 360f) + 360f) % 360f).isEqualTo(270f)

        // Viewfinder top marker remains at physical top of the 740x360dp window (0° rotation).
        val topMarker90 = composeTestRule
            .onNodeWithTag(LayoutRotationTestTokens.VIEWFINDER_TOP_MARKER_TAG)
            .getBoundsInRoot()
        assertThat(topMarker90.top.value).isEqualTo(0f)

        val captureBand90 = observedSolution!!.rowBands.getValue(CameraRowIds.CAPTURE_ROW)
        val expectedCaptureCenterX90 =
            740f - (captureBand90.top.value + captureBand90.bottom.value) / 2f
        val indicatorRotated90 = composeTestRule
            .onNodeWithTag(LayoutRotationTestTokens.INDICATOR_TAG)
            .fetchSemanticsNode()
            .boundsInRoot
        val captureRotated90 = composeTestRule
            .onNodeWithTag(CAPTURE_BUTTON)
            .fetchSemanticsNode()
            .boundsInRoot
        assertThat(indicatorRotated90.left).isGreaterThan(680f)
        assertThat(captureRotated90.center.x).isWithin(1f).of(expectedCaptureCenterX90)
        assertThat(captureRotated90.center.y).isWithin(1f).of(180f)

        windowRotation = DeviceRotation.Rotated270
        composeTestRule.waitForIdle()

        assertThat(observedMode).isEqualTo(CameraLayoutMode.COMPACT)
        assertThat(observedVfWinRot).isEqualTo(DeviceRotation.Rotated270)
        assertThat(observedChromeWinRot).isEqualTo(DeviceRotation.Rotated270)
        assertThat(observedChromeCounterRot).isEqualTo(DeviceRotation.Rotated270)
        assertThat(observedSolution).isNotNull()
        assertThat(observedViewfinderSize).isEqualTo(IntSize(740, 360))
        assertThat(((observedChromeGravityDeg!! % 360f) + 360f) % 360f).isEqualTo(90f)

        val captureBand270 = observedSolution!!.rowBands.getValue(CameraRowIds.CAPTURE_ROW)
        val expectedCaptureCenterX270 =
            (captureBand270.top.value + captureBand270.bottom.value) / 2f
        val indicatorRotated270 = composeTestRule
            .onNodeWithTag(LayoutRotationTestTokens.INDICATOR_TAG)
            .fetchSemanticsNode()
            .boundsInRoot
        val captureRotated270 = composeTestRule
            .onNodeWithTag(CAPTURE_BUTTON)
            .fetchSemanticsNode()
            .boundsInRoot
        assertThat(indicatorRotated270.right).isLessThan(60f)
        assertThat(captureRotated270.center.x).isWithin(1f).of(expectedCaptureCenterX270)
        assertThat(captureRotated270.center.y).isWithin(1f).of(180f)
    }

    @Config(qualifiers = "sw360dp-w800dp-h800dp-mdpi")
    @Test
    fun compactPortraitLayout_portraitSplitScreenOnRotatedPhone_doesNotCounterRotate() {
        var observedMode: CameraLayoutMode? = null
        var observedVfWinRot: DeviceRotation? = null
        var observedCounterRot: DeviceRotation? = null
        var observedChromeWinRot: DeviceRotation? = null
        var observedGravityDeg: Float? = null
        var observedSolution: CameraLayoutSolution? = null
        var observedViewfinderSize = IntSize.Zero

        composeTestRule.setContent {
            RotationLayoutUnderTest(
                modifier = Modifier.size(width = 380.dp, height = 760.dp),
                deviceRotation = DeviceRotation.Rotated90,
                windowRotation = DeviceRotation.Rotated90,
                onViewfinderObserved = { mode, winRot, counterRot, gravDeg, solution, vfSize ->
                    observedMode = mode
                    observedVfWinRot = winRot
                    observedCounterRot = counterRot
                    observedGravityDeg = gravDeg
                    observedSolution = solution
                    observedViewfinderSize = vfSize
                },
                onChromeObserved = { chromeWinRot, _, _, _ ->
                    observedChromeWinRot = chromeWinRot
                }
            )
        }
        composeTestRule.waitForIdle()

        assertThat(observedMode).isEqualTo(CameraLayoutMode.COMPACT)
        assertThat(observedVfWinRot).isEqualTo(DeviceRotation.Rotated90)
        assertThat(observedChromeWinRot).isEqualTo(DeviceRotation.Rotated90)
        assertThat(observedCounterRot).isEqualTo(DeviceRotation.Natural)
        assertThat(observedGravityDeg).isEqualTo(0f)
        assertThat(observedSolution).isNotNull()
        assertThat(observedViewfinderSize).isEqualTo(IntSize(380, 760))
    }

    @Config(qualifiers = "sw800dp-w1400dp-h1000dp-mdpi")
    @Test
    fun compactHorizontalSplitScreen_keepsViewfinderUnrotatedAcrossSizesAndHostRotations() {
        var paneSize by mutableStateOf(DpSize(852.dp, 420.dp))
        var hostWindowRotation by mutableStateOf(DeviceRotation.Natural)
        var observedMode: CameraLayoutMode? = null
        var observedVfWinRot: DeviceRotation? = null
        var observedVfGravityDeg: Float? = null
        var observedChromeWinRot: DeviceRotation? = null
        var observedChromeCounterRot: DeviceRotation? = null
        var observedChromeGravityDeg: Float? = null
        var observedViewfinderSize = IntSize.Zero

        composeTestRule.setContent {
            RotationLayoutUnderTest(
                modifier = Modifier.size(paneSize),
                deviceRotation = hostWindowRotation,
                windowRotation = hostWindowRotation,
                onViewfinderObserved = { mode, vfWinRot, _, vfGravDeg, _, vfSize ->
                    observedMode = mode
                    observedVfWinRot = vfWinRot
                    observedVfGravityDeg = vfGravDeg
                    observedViewfinderSize = vfSize
                },
                onChromeObserved = { chromeWinRot, chromeCounterRot, chromeGravDeg, _ ->
                    observedChromeWinRot = chromeWinRot
                    observedChromeCounterRot = chromeCounterRot
                    observedChromeGravityDeg = chromeGravDeg
                }
            )
        }

        val paneSizes = listOf(
            DpSize(852.dp, 420.dp) to IntSize(852, 420),
            DpSize(800.dp, 400.dp) to IntSize(800, 400),
            DpSize(550.dp, 500.dp) to IntSize(502, 500)
        )
        val hostRotations = listOf(
            DeviceRotation.Natural,
            DeviceRotation.Rotated90,
            DeviceRotation.Rotated270
        )

        for ((size, expectedVfSize) in paneSizes) {
            for (winRot in hostRotations) {
                paneSize = size
                hostWindowRotation = winRot
                composeTestRule.waitForIdle()

                val label = "pane=$size hostWinRot=$winRot"
                assertWithMessage(label).that(observedMode).isEqualTo(CameraLayoutMode.COMPACT)
                // Viewfinder stays in un-rotated host window frame (0° upright, LocalWindowRotation
                // == windowRotation), while UI chrome counter-rotates into portrait bands.
                assertWithMessage(label).that(observedVfWinRot).isEqualTo(winRot)
                assertWithMessage(label).that(observedChromeWinRot).isEqualTo(winRot)
                assertWithMessage(label).that(observedVfGravityDeg).isEqualTo(0f)
                assertWithMessage(label).that(observedViewfinderSize).isEqualTo(expectedVfSize)
                assertWithMessage(label).that(observedChromeCounterRot?.isLandscape).isTrue()
                assertWithMessage(label)
                    .that(((observedChromeGravityDeg!! % 360f) + 360f) % 360f)
                    .isIn(listOf(90f, 270f))

                val topMarker = composeTestRule
                    .onNodeWithTag(LayoutRotationTestTokens.VIEWFINDER_TOP_MARKER_TAG)
                    .getBoundsInRoot()
                assertWithMessage("$label viewfinder top marker upright at y=0")
                    .that(topMarker.top.value)
                    .isEqualTo(0f)
                assertWithMessage("$label viewfinder top marker horizontal")
                    .that(topMarker.width.value)
                    .isGreaterThan(topMarker.height.value)
            }
        }
    }

    @Config(qualifiers = "sw800dp-w1400dp-h1000dp-mdpi")
    @Test
    fun previewDisplay_inHorizontalCompactSplitScreen_alignsSolvedBandHorizontallyWithChrome() {
        var hostRotation by mutableStateOf(DeviceRotation.Rotated270)
        var observedSolution: CameraLayoutSolution? = null

        composeTestRule.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalDensity provides Density(1f),
                    LocalDisableAnimations provides true
                ) {
                    CaptureScaffoldLayout(
                        modifier = Modifier.size(width = 800.dp, height = 400.dp),
                        deviceRotation = hostRotation,
                        windowRotation = hostRotation,
                        viewfinder = { vfModifier ->
                            observedSolution = LocalCameraLayoutSolution.current
                            PreviewDisplay(
                                modifier = vfModifier,
                                previewDisplayUiState = PreviewDisplayUiState(
                                    lastBlinkTimeStamp = 0L,
                                    aspectRatioUiState = AspectRatioUiState.Available(
                                        selectedAspectRatio = AspectRatio.THREE_FOUR,
                                        availableAspectRatios = listOf(
                                            SingleSelectableUiState.SelectableUi(
                                                AspectRatio.THREE_FOUR
                                            )
                                        )
                                    )
                                ),
                                onTapToFocus = { _, _ -> },
                                onFlipCamera = {},
                                onScaleZoom = {},
                                onRequestWindowColorMode = {},
                                surfaceRequest = null,
                                focusMeteringUiState = FocusMeteringUiState.Unspecified,
                                useLandscapeAspectRatio = true
                            )
                        },
                        indicatorRow = { mod ->
                            Box(
                                mod
                                    .size(120.dp, 36.dp)
                                    .testTag(LayoutRotationTestTokens.INDICATOR_TAG)
                            )
                        },
                        captureButton = { mod ->
                            Box(mod.size(80.dp).testTag(CAPTURE_BUTTON))
                        }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val band270 = checkNotNull(observedSolution).viewfinderBandFor(3f / 4f)!!
        val vfBounds270 = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getBoundsInRoot()
        // Rotated270 (-90° CCW chrome): top bar on left [0, 48], 4:3 frame [48, 48 + 533.33] x 400.
        assertThat(vfBounds270.left.value).isWithin(1f).of(band270.top.value)
        assertThat(vfBounds270.width.value).isWithin(1f).of(band270.height.value)
        assertThat(vfBounds270.height.value).isWithin(1f).of(400f)

        // Rotated90 (+90° CW chrome): top bar on right [752, 800], 4:3 frame flush against x=752.
        hostRotation = DeviceRotation.Rotated90
        composeTestRule.waitForIdle()

        val band90 = checkNotNull(observedSolution).viewfinderBandFor(3f / 4f)!!
        val vfBounds90 = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getBoundsInRoot()
        assertThat(vfBounds90.right.value).isWithin(1f).of(800f - band90.top.value)
        assertThat(vfBounds90.width.value).isWithin(1f).of(band90.height.value)
        assertThat(vfBounds90.height.value).isWithin(1f).of(400f)
    }

    @Config(qualifiers = "sw800dp-w1400dp-h1400dp-mdpi")
    @Test
    fun foldableTabletAndCompactShortLayouts_neverCounterRotate() {
        var containerSize by mutableStateOf(DpSize(1280.dp, 800.dp))
        var windowRotation by mutableStateOf(DeviceRotation.Rotated90)
        var observedMode: CameraLayoutMode? = null
        var observedVfWinRot: DeviceRotation? = null
        var observedVfCounterRot: DeviceRotation? = null
        var observedViewfinderSize = IntSize.Zero

        composeTestRule.setContent {
            RotationLayoutUnderTest(
                modifier = Modifier.size(containerSize),
                deviceRotation = windowRotation,
                windowRotation = windowRotation,
                slots = previewSideRailSlots(includeElapsedTime = true),
                onViewfinderObserved = { mode, vfWinRot, vfCounterRot, _, _, vfSize ->
                    observedMode = mode
                    observedVfWinRot = vfWinRot
                    observedVfCounterRot = vfCounterRot
                    observedViewfinderSize = vfSize
                }
            )
        }

        val testPostures = listOf(
            Triple(DpSize(1280.dp, 800.dp), CameraLayoutMode.TABLET_LANDSCAPE, IntSize(1280, 800)),
            Triple(DpSize(800.dp, 1280.dp), CameraLayoutMode.TABLET_PORTRAIT, IntSize(800, 1280)),
            Triple(DpSize(883.dp, 852.dp), CameraLayoutMode.FOLDABLE, IntSize(883, 852)),
            Triple(DpSize(440.dp, 412.dp), CameraLayoutMode.COMPACT_SHORT, IntSize(440, 412))
        )

        for ((size, expectedMode, expectedVfSize) in testPostures) {
            for (rotation in listOf(DeviceRotation.Rotated90, DeviceRotation.Rotated270)) {
                containerSize = size
                windowRotation = rotation
                composeTestRule.waitForIdle()

                assertThat(observedMode).isEqualTo(expectedMode)
                assertThat(observedVfWinRot).isEqualTo(rotation)
                assertThat(observedVfCounterRot).isEqualTo(DeviceRotation.Natural)
                assertThat(observedViewfinderSize).isEqualTo(expectedVfSize)

                composeTestRule.onNodeWithTag(START_SIDE_RAIL_TAG).assertIsDisplayed()
                composeTestRule.onNodeWithTag(END_SIDE_RAIL_TAG).assertIsDisplayed()

                val startRailBounds = composeTestRule
                    .onNodeWithTag(START_SIDE_RAIL_TAG)
                    .fetchSemanticsNode()
                    .boundsInRoot
                val endRailBounds = composeTestRule
                    .onNodeWithTag(END_SIDE_RAIL_TAG)
                    .fetchSemanticsNode()
                    .boundsInRoot

                assertThat(startRailBounds.left).isLessThan(endRailBounds.left)
                assertThat(startRailBounds.height).isGreaterThan(startRailBounds.width)
                assertThat(endRailBounds.height).isGreaterThan(endRailBounds.width)
            }
        }
    }

    @Test
    fun cutoutAwareRow_remapsCutoutsUnderRotated90AndRotated270() {
        val rotated90Anchor = WindowAnchor(left = 692, top = 0, width = 48, height = 360)
        val rotated90WindowCutout = listOf(AndroidRect(692, 20, 740, 60))

        assertThat(
            resolveLocalCutoutRects(
                cutoutRectsOverride = null,
                windowCutoutRects = rotated90WindowCutout,
                windowAnchor = rotated90Anchor,
                isRtl = false,
                rtlReferenceWidth = 360,
                windowRotation = DeviceRotation.Rotated90
            )
        ).containsExactly(IntRect(left = 20, top = 0, right = 60, bottom = 48))

        assertThat(
            resolveLocalCutoutRects(
                cutoutRectsOverride = null,
                windowCutoutRects = rotated90WindowCutout,
                windowAnchor = rotated90Anchor,
                isRtl = true,
                rtlReferenceWidth = 360,
                windowRotation = DeviceRotation.Rotated90
            )
        ).containsExactly(IntRect(left = 300, top = 0, right = 340, bottom = 48))

        val rotated270Anchor = WindowAnchor(left = 0, top = 0, width = 48, height = 360)
        val rotated270WindowCutout = listOf(AndroidRect(0, 300, 48, 340))

        assertThat(
            resolveLocalCutoutRects(
                cutoutRectsOverride = null,
                windowCutoutRects = rotated270WindowCutout,
                windowAnchor = rotated270Anchor,
                isRtl = false,
                rtlReferenceWidth = 360,
                windowRotation = DeviceRotation.Rotated270
            )
        ).containsExactly(IntRect(left = 20, top = 0, right = 60, bottom = 48))

        assertThat(
            resolveLocalCutoutRects(
                cutoutRectsOverride = null,
                windowCutoutRects = rotated270WindowCutout,
                windowAnchor = rotated270Anchor,
                isRtl = true,
                rtlReferenceWidth = 360,
                windowRotation = DeviceRotation.Rotated270
            )
        ).containsExactly(IntRect(left = 300, top = 0, right = 340, bottom = 48))

        var placedSegments = emptyList<IntRect>()
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(1f),
                LocalWindowRotation provides DeviceRotation.Natural,
                LocalCompactCounterRotation provides DeviceRotation.Rotated90
            ) {
                CutoutAwareRow(
                    pillHorizontalPadding = 8.dp,
                    pillMinHeight = 32.dp,
                    cutoutRectsOverride = listOf(IntRect(20, 0, 60, 48)),
                    onPillSegmentsPlaced = { placedSegments = it }
                ) {
                    Box(Modifier.size(24.dp))
                }
            }
        }
        composeTestRule.waitForIdle()
        assertThat(placedSegments).hasSize(1)
        assertThat(placedSegments.single().left).isAtLeast(68)
    }

    @Config(qualifiers = "sw360dp-w740dp-h360dp-normal-long-land-mdpi")
    @Test
    fun compactPortraitLayout_rotatedLandscapeWindow_preservesNaturalGravityAndCutoutEdge() {
        var deviceRotation by mutableStateOf(DeviceRotation.Natural)
        var observedChromeWinRot: DeviceRotation? = null
        var observedChromeCounterRot: DeviceRotation? = null
        var observedChromeGravityDeg: Float? = null

        composeTestRule.setContent {
            RotationLayoutUnderTest(
                deviceRotation = deviceRotation,
                windowRotation = DeviceRotation.Rotated270,
                onChromeObserved = { chromeWinRot, chromeCounterRot, chromeGravDeg, _ ->
                    observedChromeWinRot = chromeWinRot
                    observedChromeCounterRot = chromeCounterRot
                    observedChromeGravityDeg = chromeGravDeg
                }
            )
        }
        composeTestRule.waitForIdle()

        // Holding physically upright (Natural) inside a Rotated270 landscape window must keep
        // chrome gravity at 0° relative to the counter-rotated portrait frame (upright!) rather
        // than overriding Natural with Rotated270.
        assertThat(observedChromeWinRot).isEqualTo(DeviceRotation.Rotated270)
        assertThat(observedChromeCounterRot).isEqualTo(DeviceRotation.Rotated270)
        assertThat(((observedChromeGravityDeg!! % 360f) + 360f) % 360f).isEqualTo(0f)

        // Tilting upside-down (Rotated180) inside Rotated270 must keep effectiveWindowRotation
        // anchored at Rotated270 (indicator top bar stays on the left cutout edge < 60dp) instead
        // of flipping 180° onto the opposite edge.
        deviceRotation = DeviceRotation.Rotated180
        composeTestRule.waitForIdle()

        assertThat(observedChromeWinRot).isEqualTo(DeviceRotation.Rotated270)
        assertThat(observedChromeCounterRot).isEqualTo(DeviceRotation.Rotated270)
        val indicatorBounds = composeTestRule
            .onNodeWithTag(LayoutRotationTestTokens.INDICATOR_TAG)
            .fetchSemanticsNode()
            .boundsInRoot
        assertThat(indicatorBounds.right).isLessThan(60f)
    }

    @Config(sdk = [28], qualifiers = "sw360dp-w360dp-h740dp-mdpi")
    @Test
    fun rememberCurrentWindowInsets_api28_remembersStableInstanceAcrossRecompositions() {
        var trigger by mutableStateOf(0)
        val observed = mutableListOf<CurrentWindowInsets>()

        composeTestRule.setContent {
            if (trigger >= 0) {
                observed += rememberCurrentWindowInsets(DeviceRotation.Natural)
            }
        }
        composeTestRule.waitForIdle()

        trigger = 1
        composeTestRule.waitForIdle()

        assertThat(observed.size).isAtLeast(2)
        assertThat(observed.first()).isSameInstanceAs(observed.last())
    }

    @Config(sdk = [30], qualifiers = "sw360dp-w360dp-h740dp-mdpi")
    @Test
    fun rememberCurrentWindowInsets_api30_readsMetricsAndFallsBackWhenAllZeroOrUnsupported() {
        val cutoutRect = AndroidRect(160, 0, 200, 24)
        val nonEmptyInsets = AndroidWindowInsets.Builder()
            .setInsets(AndroidWindowInsets.Type.statusBars(), AndroidInsets.of(0, 24, 0, 0))
            .setInsetsIgnoringVisibility(
                AndroidWindowInsets.Type.navigationBars(),
                AndroidInsets.of(0, 0, 0, 48)
            )
            .setInsets(
                AndroidWindowInsets.Type.displayCutout(),
                AndroidInsets.of(0, 24, 0, 0)
            )
            .setDisplayCutout(
                DisplayCutout(AndroidInsets.of(0, 24, 0, 0), null, cutoutRect, null, null)
            )
            .build()
        val emptyInsets = AndroidWindowInsets.Builder().build()
        val bounds = AndroidRect(0, 0, 360, 740)

        var metricsInsets = nonEmptyInsets
        var throwUnsupported = false
        var rootInsets: AndroidWindowInsets? = null
        var windowRotation by mutableStateOf(DeviceRotation.Natural)
        var latest: CurrentWindowInsets? = null
        val density = Density(1f)

        composeTestRule.setContent {
            val baseContext = LocalContext.current
            val fakeContext = contextWithWindowMetrics(baseContext) {
                if (throwUnsupported) throw UnsupportedOperationException("no window")
                WindowMetrics(bounds, metricsInsets)
            }
            val fakeView = object : View(baseContext) {
                override fun getRootWindowInsets(): AndroidWindowInsets? = rootInsets
            }
            CompositionLocalProvider(
                LocalContext provides fakeContext,
                LocalView provides fakeView,
                LocalDensity provides density
            ) {
                latest = rememberCurrentWindowInsets(windowRotation)
            }
        }
        composeTestRule.waitForIdle()

        val initial = checkNotNull(latest)
        assertThat(initial.statusBars.getTop(density)).isEqualTo(24)
        assertThat(initial.navigationBarsIgnoringVisibility.getBottom(density)).isEqualTo(48)
        assertThat(initial.displayCutoutBoundingRects).containsExactly(cutoutRect)

        // All-zero currentWindowMetrics with a non-empty view cutout falls back to reported insets.
        metricsInsets = emptyInsets
        rootInsets = nonEmptyInsets
        windowRotation = DeviceRotation.Rotated90
        composeTestRule.waitForIdle()

        assertThat(checkNotNull(latest).displayCutoutBoundingRects).isNull()

        // UnsupportedOperationException from currentWindowMetrics also falls back cleanly.
        throwUnsupported = true
        rootInsets = null
        windowRotation = DeviceRotation.Rotated270
        composeTestRule.waitForIdle()

        assertThat(checkNotNull(latest).displayCutoutBoundingRects).isNull()
    }

    @Config(sdk = [30], qualifiers = "sw360dp-w360dp-h740dp-mdpi")
    @Test
    fun rememberCurrentWindowInsets_api30_invalidatesCacheOnConfigRotationViewAndDensity() {
        val bounds = AndroidRect(0, 0, 360, 740)
        var readCount = 0
        var trigger by mutableIntStateOf(0)
        var windowRotation by mutableStateOf(DeviceRotation.Natural)
        var density by mutableStateOf(Density(1f))
        var viewGeneration by mutableIntStateOf(0)
        var config by mutableStateOf(
            Configuration().apply {
                orientation = Configuration.ORIENTATION_PORTRAIT
                screenWidthDp = 360
                screenHeightDp = 740
            }
        )
        val observed = mutableListOf<CurrentWindowInsets>()
        var fakeContext: Context? = null
        var firstView: View? = null
        var secondView: View? = null

        composeTestRule.setContent {
            val baseContext = LocalContext.current
            val ctx = fakeContext ?: contextWithWindowMetrics(baseContext) {
                readCount++
                WindowMetrics(bounds, AndroidWindowInsets.Builder().build())
            }.also { fakeContext = it }
            val view = if (viewGeneration == 0) {
                firstView ?: View(baseContext).also { firstView = it }
            } else {
                secondView ?: View(baseContext).also { secondView = it }
            }
            CompositionLocalProvider(
                LocalContext provides ctx,
                LocalView provides view,
                LocalConfiguration provides config,
                LocalDensity provides density
            ) {
                if (trigger >= 0) {
                    observed += rememberCurrentWindowInsets(windowRotation)
                }
            }
        }
        composeTestRule.waitForIdle()
        assertThat(readCount).isEqualTo(1)
        val firstInstance = observed.last()

        // Unchanged inputs hit the cache without re-reading currentWindowMetrics.
        trigger = 1
        composeTestRule.waitForIdle()
        assertThat(readCount).isEqualTo(1)
        assertThat(observed.last()).isSameInstanceAs(firstInstance)

        // Configuration change invalidates the cache.
        config = Configuration(config).apply {
            orientation = Configuration.ORIENTATION_LANDSCAPE
            screenWidthDp = 740
            screenHeightDp = 360
        }
        composeTestRule.waitForIdle()
        assertThat(readCount).isEqualTo(2)

        // Window rotation change invalidates the cache.
        windowRotation = DeviceRotation.Rotated90
        composeTestRule.waitForIdle()
        assertThat(readCount).isEqualTo(3)

        // Density change without a Configuration update invalidates the cache.
        density = Density(2f)
        composeTestRule.waitForIdle()
        assertThat(readCount).isEqualTo(4)

        // View change without a Configuration update invalidates the cache.
        viewGeneration = 1
        composeTestRule.waitForIdle()
        assertThat(readCount).isEqualTo(5)
    }

    @Config(qualifiers = "sw800dp-w1400dp-h1000dp-mdpi")
    @Test
    fun captureScaffold_nonHandheldHorizontalCompact_centersFourThreePreviewVertically() {
        var hostRotation by mutableStateOf(DeviceRotation.Rotated270)
        val uiState = LOADING_CAPTURE_UI_STATE_SKELETON.copy(
            previewDisplayUiState = LOADING_CAPTURE_UI_STATE_SKELETON.previewDisplayUiState.copy(
                aspectRatioUiState = AspectRatioUiState.Available(
                    selectedAspectRatio = AspectRatio.THREE_FOUR,
                    availableAspectRatios = listOf(
                        SingleSelectableUiState.SelectableUi(AspectRatio.THREE_FOUR)
                    )
                )
            )
        )

        composeTestRule.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalDensity provides Density(1f),
                    LocalDisableAnimations provides true
                ) {
                    CaptureScaffold(
                        modifier = Modifier.size(width = 550.dp, height = 500.dp),
                        captureUiState = { uiState },
                        surfaceRequest = null,
                        windowRotation = hostRotation
                    )
                }
            }
        }

        for (rotation in listOf(DeviceRotation.Rotated270, DeviceRotation.Rotated90)) {
            hostRotation = rotation
            composeTestRule.waitForIdle()

            val bounds = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getBoundsInRoot()
            assertWithMessage("rotation=$rotation frame height")
                .that(bounds.height.value)
                .isLessThan(500f)
            assertWithMessage("rotation=$rotation frame top")
                .that(bounds.top.value)
                .isGreaterThan(0f)
            assertWithMessage("rotation=$rotation frame vertical center")
                .that((bounds.top.value + bounds.bottom.value) / 2f)
                .isWithin(1f)
                .of(250f)
        }
    }

    @Config(qualifiers = "sw360dp-w640dp-h360dp-normal-notlong-land-mdpi")
    @Test
    fun compactPortraitLayout_landscapeSixteenByNine_keepsImmersiveAndClearsGestureNavToolbar() {
        var hostRotation by mutableStateOf(DeviceRotation.Rotated270)
        var requiresImmersive: Boolean? = null
        var hostView: View? = null

        composeTestRule.setContent {
            hostView = LocalView.current
            RotationLayoutUnderTest(
                modifier = Modifier.size(width = 640.dp, height = 360.dp),
                deviceRotation = hostRotation,
                windowRotation = hostRotation,
                onRequiresImmersiveChange = { requiresImmersive = it }
            )
        }
        composeTestRule.waitForIdle()

        // 24dp gesture nav bar at OS bottom (portrait.left in Rotated270, portrait.right in
        // Rotated90) on a 16:9 (640x360dp) landscape phone.
        composeTestRule.runOnIdle {
            val nav = CompatInsets.of(0, 0, 0, 24)
            ViewCompat.dispatchApplyWindowInsets(
                checkNotNull(hostView),
                WindowInsetsCompat.Builder()
                    .setInsets(WindowInsetsCompat.Type.navigationBars(), nav)
                    .setInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars(), nav)
                    .setInsetsIgnoringVisibility(WindowInsetsCompat.Type.systemBars(), nav)
                    .build()
            )
        }
        composeTestRule.waitForIdle()

        assertThat(requiresImmersive).isTrue()
        val qs270 = composeTestRule.onNodeWithTag(QUICK_SETTINGS_DROP_DOWN).getBoundsInRoot()
        val toggle270 = composeTestRule
            .onNodeWithTag(CAPTURE_MODE_TOGGLE_BUTTON)
            .getBoundsInRoot()
        // In Rotated270, portrait.left maps to OS bottom (y = 360).
        assertThat(360f - qs270.bottom.value).isWithin(1f).of(24f)
        assertThat((toggle270.top.value + toggle270.bottom.value) / 2f).isWithin(1f).of(180f)

        // In Rotated90, portrait.left maps to OS top (y = 0); symmetric padding stays 24dp.
        hostRotation = DeviceRotation.Rotated90
        composeTestRule.waitForIdle()

        assertThat(requiresImmersive).isTrue()
        val qs90 = composeTestRule.onNodeWithTag(QUICK_SETTINGS_DROP_DOWN).getBoundsInRoot()
        val toggle90 = composeTestRule
            .onNodeWithTag(CAPTURE_MODE_TOGGLE_BUTTON)
            .getBoundsInRoot()
        assertThat(qs90.top.value).isWithin(1f).of(24f)
        assertThat((toggle90.top.value + toggle90.bottom.value) / 2f).isWithin(1f).of(180f)

        // 3-button nav bar on OS right (portrait.bottom in Rotated270) leaves horizontal toolbar
        // padding at the default 16dp.
        hostRotation = DeviceRotation.Rotated270
        composeTestRule.runOnIdle {
            val nav = CompatInsets.of(0, 0, 48, 0)
            ViewCompat.dispatchApplyWindowInsets(
                checkNotNull(hostView),
                WindowInsetsCompat.Builder()
                    .setInsets(WindowInsetsCompat.Type.navigationBars(), nav)
                    .setInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars(), nav)
                    .setInsetsIgnoringVisibility(WindowInsetsCompat.Type.systemBars(), nav)
                    .build()
            )
        }
        composeTestRule.waitForIdle()

        assertThat(requiresImmersive).isTrue()
        val qsThreeButton =
            composeTestRule.onNodeWithTag(QUICK_SETTINGS_DROP_DOWN).getBoundsInRoot()
        assertThat(360f - qsThreeButton.bottom.value).isWithin(1f).of(16f)
    }

    @Config(qualifiers = "sw360dp-w360dp-h740dp-normal-long-port-mdpi")
    @Test
    fun compactPortraitLayout_aspectRatioChange_keepsTopStartAndTopEndAlignedWithViewfinder() {
        var aspectRatio by mutableStateOf(AspectRatio.THREE_FOUR)
        var observedSolution: CameraLayoutSolution? = null
        val spec = CameraLayoutDefaults.spec()

        composeTestRule.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalDensity provides Density(1f),
                    LocalDisableAnimations provides true
                ) {
                    CaptureScaffoldLayout(
                        modifier = Modifier.size(width = 360.dp, height = 740.dp),
                        deviceRotation = DeviceRotation.Natural,
                        windowRotation = DeviceRotation.Natural,
                        viewfinder = { vfModifier ->
                            observedSolution = LocalCameraLayoutSolution.current
                            PreviewDisplay(
                                modifier = vfModifier,
                                previewDisplayUiState = PreviewDisplayUiState(
                                    lastBlinkTimeStamp = 0L,
                                    aspectRatioUiState = AspectRatioUiState.Available(
                                        selectedAspectRatio = aspectRatio,
                                        availableAspectRatios = listOf(
                                            SingleSelectableUiState.SelectableUi(
                                                AspectRatio.THREE_FOUR
                                            ),
                                            SingleSelectableUiState.SelectableUi(
                                                AspectRatio.NINE_SIXTEEN
                                            )
                                        )
                                    )
                                ),
                                onTapToFocus = { _, _ -> },
                                onFlipCamera = {},
                                onScaleZoom = {},
                                onRequestWindowColorMode = {},
                                surfaceRequest = null,
                                focusMeteringUiState = FocusMeteringUiState.Unspecified,
                                useLandscapeAspectRatio = true
                            )
                        },
                        topStartContent = { mod ->
                            Box(mod.size(40.dp).testTag(LayoutRotationTestTokens.TOP_START_TAG))
                        },
                        viewfinderTopEndContent = { mod ->
                            Box(
                                mod
                                    .size(40.dp)
                                    .testTag(LayoutRotationTestTokens.VIEWFINDER_TOP_END_TAG)
                            )
                        },
                        indicatorRow = { mod ->
                            Box(
                                mod
                                    .size(120.dp, 36.dp)
                                    .testTag(LayoutRotationTestTokens.INDICATOR_TAG)
                            )
                        },
                        captureButton = { mod ->
                            Box(mod.size(80.dp).testTag(CAPTURE_BUTTON))
                        }
                    )
                }
            }
        }

        val topBarHeight = CompactPortraitTokens.DefaultMinTouchTarget.value
        val expectedTopEndY: (Float) -> Float = { bandTop ->
            if (bandTop <= topBarHeight + spec.topStartHeight.value) topBarHeight else bandTop
        }

        composeTestRule.waitForIdle()
        val solution = checkNotNull(observedSolution)
        val band34 = checkNotNull(solution.viewfinderBandFor(3f / 4f))
        val band916 = checkNotNull(solution.viewfinderBandFor(9f / 16f))
        assertThat(band34.top.value).isGreaterThan(band916.top.value)

        val topStart34 = composeTestRule
            .onNodeWithTag(LayoutRotationTestTokens.TOP_START_TAG)
            .getBoundsInRoot()
        val topEnd34 = composeTestRule
            .onNodeWithTag(LayoutRotationTestTokens.VIEWFINDER_TOP_END_TAG)
            .getBoundsInRoot()
        assertThat(topStart34.top.value).isWithin(1f).of(topBarHeight)
        assertThat(topEnd34.top.value).isWithin(1f).of(expectedTopEndY(band34.top.value))

        aspectRatio = AspectRatio.NINE_SIXTEEN
        composeTestRule.waitForIdle()

        val topStart916 = composeTestRule
            .onNodeWithTag(LayoutRotationTestTokens.TOP_START_TAG)
            .getBoundsInRoot()
        val topEnd916 = composeTestRule
            .onNodeWithTag(LayoutRotationTestTokens.VIEWFINDER_TOP_END_TAG)
            .getBoundsInRoot()
        assertThat(topStart916.top.value).isWithin(1f).of(topBarHeight)
        assertThat(topEnd916.top.value).isWithin(1f).of(expectedTopEndY(band916.top.value))
    }

    @Config(sdk = [26], qualifiers = "sw800dp-w1400dp-h1400dp-mdpi")
    @Test
    fun captureScaffoldLayout_sideRailPosture_enablesSeamlessRotationAnimation() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        activity.window.attributes = activity.window.attributes.apply {
            rotationAnimation = WindowManager.LayoutParams.ROTATION_ANIMATION_ROTATE
        }

        composeTestRule.setContent {
            CompositionLocalProvider(LocalActivity provides activity) {
                RotationLayoutUnderTest(
                    modifier = Modifier.size(width = 1280.dp, height = 800.dp),
                    deviceRotation = DeviceRotation.Natural,
                    windowRotation = DeviceRotation.Natural,
                    slots = previewSideRailSlots(includeElapsedTime = true)
                )
            }
        }
        composeTestRule.waitForIdle()

        assertThat(activity.window.attributes.rotationAnimation)
            .isEqualTo(WindowManager.LayoutParams.ROTATION_ANIMATION_SEAMLESS)
    }

    private fun contextWithWindowMetrics(
        baseContext: Context,
        provider: () -> WindowMetrics
    ): Context {
        val realWindowManager = checkNotNull(
            baseContext.getSystemService(WindowManager::class.java)
        )
        val proxyWindowManager = Proxy.newProxyInstance(
            WindowManager::class.java.classLoader,
            arrayOf(WindowManager::class.java)
        ) { _, method, args ->
            if (method.name == "getCurrentWindowMetrics") {
                provider()
            } else {
                method.invoke(realWindowManager, *(args ?: emptyArray()))
            }
        }
        return object : ContextWrapper(baseContext) {
            override fun getSystemService(name: String): Any? = if (name == WINDOW_SERVICE) {
                proxyWindowManager
            } else {
                super.getSystemService(name)
            }
        }
    }
}
