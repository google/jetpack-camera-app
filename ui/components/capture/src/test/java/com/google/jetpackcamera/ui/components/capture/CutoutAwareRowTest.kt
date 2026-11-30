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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.google.jetpackcamera.model.DEFAULT_HDR_DYNAMIC_RANGE
import com.google.jetpackcamera.model.DEFAULT_HDR_IMAGE_OUTPUT
import com.google.jetpackcamera.model.DeviceRotation
import com.google.jetpackcamera.model.FlashMode
import com.google.jetpackcamera.model.StabilizationMode
import com.google.jetpackcamera.model.VideoQuality
import com.google.jetpackcamera.ui.components.capture.quicksettings.ui.FlashModeIndicator
import com.google.jetpackcamera.ui.components.capture.quicksettings.ui.HdrIndicator
import com.google.jetpackcamera.ui.uistate.SingleSelectableUiState
import com.google.jetpackcamera.ui.uistate.capture.FlashModeUiState
import com.google.jetpackcamera.ui.uistate.capture.HdrUiState
import com.google.jetpackcamera.ui.uistate.capture.StabilizationUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val ROW_CUTOUT_AWARE_TAG = "row_cutout_aware"
private const val BOX_DYNAMIC_ITEM_0_TAG = "box_dynamic_item_0"
private const val BOX_DYNAMIC_ITEM_1_TAG = "box_dynamic_item_1"
private val DYNAMIC_ITEM_TAGS = listOf(BOX_DYNAMIC_ITEM_0_TAG, BOX_DYNAMIC_ITEM_1_TAG)

/**
 * Tests for [CutoutAwareRow] verifying layout positioning around display cutouts
 * and horizontal animation stability.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
class CutoutAwareRowTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun noCutout_placesItemsInStandardHorizontalSequence() {
        composeTestRule.setContent {
            CutoutAwareRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                horizontalSpacing = 8.dp,
                cutoutClearance = 8.dp,
                cutoutRectsOverride = emptyList()
            ) {
                Box(Modifier.size(24.dp).testTag("item0"))
                Box(Modifier.size(24.dp).testTag("item1"))
                Box(Modifier.size(24.dp).testTag("item2"))
            }
        }

        assertThat(composeTestRule.onNodeWithTag("item0").getUnclippedBoundsInRoot().left)
            .isEqualTo(0.dp)
        assertThat(composeTestRule.onNodeWithTag("item1").getUnclippedBoundsInRoot().left)
            .isEqualTo(32.dp)
        assertThat(composeTestRule.onNodeWithTag("item2").getUnclippedBoundsInRoot().left)
            .isEqualTo(64.dp)
    }

    @Test
    fun leftCornerCutout_shiftsAllItemsPastCutout() {
        // Cutout occupies [0, 50] with 8dp clearance -> keep-out range [0, 58].
        composeTestRule.setContent {
            CutoutAwareRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                horizontalSpacing = 8.dp,
                cutoutClearance = 8.dp,
                cutoutRectsOverride = listOf(IntRect(0, 0, 50, 48))
            ) {
                Box(Modifier.size(24.dp).testTag("item0"))
                Box(Modifier.size(24.dp).testTag("item1"))
            }
        }

        assertThat(composeTestRule.onNodeWithTag("item0").getUnclippedBoundsInRoot().left)
            .isEqualTo(58.dp)
        assertThat(composeTestRule.onNodeWithTag("item1").getUnclippedBoundsInRoot().left)
            .isEqualTo(90.dp)
    }

    @Test
    fun centerCutout_flowsItemsAroundCutout() {
        // Cutout occupies [60, 100] with 8dp clearance -> keep-out range [52, 108].
        // item0 (24dp) sits at [0, 24] (left of cutout).
        // item1 (24dp) would land at [32, 56], overlapping [52, 108], so it jumps to 108dp.
        // item2 (24dp) follows item1 on the right at 140dp.
        composeTestRule.setContent {
            CutoutAwareRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                horizontalSpacing = 8.dp,
                cutoutClearance = 8.dp,
                cutoutRectsOverride = listOf(IntRect(60, 0, 100, 48))
            ) {
                Box(Modifier.size(24.dp).testTag("item0"))
                Box(Modifier.size(24.dp).testTag("item1"))
                Box(Modifier.size(24.dp).testTag("item2"))
            }
        }

        assertThat(composeTestRule.onNodeWithTag("item0").getUnclippedBoundsInRoot().left)
            .isEqualTo(0.dp)
        assertThat(composeTestRule.onNodeWithTag("item1").getUnclippedBoundsInRoot().left)
            .isEqualTo(108.dp)
        assertThat(composeTestRule.onNodeWithTag("item2").getUnclippedBoundsInRoot().left)
            .isEqualTo(140.dp)
    }

    @Test
    fun animatedVisibility_enteringAndExitingItem_neverJumpsAcrossCutoutMidAnimation() {
        // Cutout occupies [44, 90] with 8dp clearance -> keep-out range [36, 98].
        // item0 (24dp) sits at [0, 24], leaving cursor at 32dp.
        // Notice 32dp < 36dp: when item1's animated width is 1..4dp, [32, 32 + width] would fit
        // to the LEFT of 36dp if not for LookaheadScope locking it to its target side (98dp).
        var item1Visible by mutableStateOf(false)
        composeTestRule.mainClock.autoAdvance = false

        composeTestRule.setContent {
            CutoutAwareRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                horizontalSpacing = 8.dp,
                cutoutClearance = 8.dp,
                cutoutRectsOverride = listOf(IntRect(44, 0, 90, 48))
            ) {
                Box(Modifier.size(24.dp).testTag("item0"))
                AnimatedVisibility(
                    visible = item1Visible,
                    enter = expandHorizontally(tween(200, easing = LinearEasing)),
                    exit = shrinkHorizontally(tween(200, easing = LinearEasing))
                ) {
                    Box(Modifier.size(24.dp).testTag("item1"))
                }
            }
        }

        composeTestRule.mainClock.advanceTimeByFrame()

        // Trigger enter animation (0dp -> 24dp).
        item1Visible = true
        composeTestRule.mainClock.advanceTimeByFrame()

        var observedEnteringFrames = 0
        for (step in 1..15) {
            composeTestRule.mainClock.advanceTimeBy(16)
            val nodes = composeTestRule.onAllNodes(
                androidx.compose.ui.test.hasTestTag("item1")
            ).fetchSemanticsNodes()
            if (nodes.isNotEmpty()) {
                val unclipped = composeTestRule.onNodeWithTag("item1").getUnclippedBoundsInRoot()
                val clipped = composeTestRule.onNodeWithTag("item1").getBoundsInRoot()
                if (clipped.width > 0.dp) {
                    observedEnteringFrames++
                    assertWithMessage(
                        "Enter step=$step unclipped=$unclipped clipped=$clipped"
                    ).that(clipped.left).isEqualTo(98.dp)
                }
            }
        }
        assertThat(observedEnteringFrames).isGreaterThan(3)

        // Trigger exit animation (24dp -> 0dp).
        item1Visible = false
        composeTestRule.mainClock.advanceTimeByFrame()

        var observedExitingFrames = 0
        for (step in 1..15) {
            composeTestRule.mainClock.advanceTimeBy(16)
            val nodes = composeTestRule.onAllNodes(
                androidx.compose.ui.test.hasTestTag("item1")
            ).fetchSemanticsNodes()
            if (nodes.isNotEmpty()) {
                val bounds = composeTestRule.onNodeWithTag("item1").getBoundsInRoot()
                if (bounds.width > 0.dp) {
                    observedExitingFrames++
                    assertThat(bounds.left).isEqualTo(98.dp)
                }
            }
        }
        assertThat(observedExitingFrames).isGreaterThan(3)
    }

    @Test
    fun cutoutAwareRow_rtlLayoutDirection_shiftsItemsLeftOfRightSideCutout() {
        // Right-side cutout spanning [290, 330] in a 360dp-wide row with 8dp clearance ->
        // physical keep-out interval is [282, 338].
        // In RTL (starting from x = 360 going left):
        // - Item 0 (width 30dp) at the right edge [330, 360] overlaps [282, 338], so it must
        //   jump to the left of the keep-out zone and land at [252, 282].
        // - Item 1 (width 30dp) follows 8dp to the left at [214, 244].
        val rightSideCutout = IntRect(left = 290, top = 0, right = 330, bottom = 48)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                CutoutAwareRow(
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    horizontalSpacing = 8.dp,
                    cutoutClearance = 8.dp,
                    cutoutRectsOverride = listOf(rightSideCutout)
                ) {
                    Box(modifier = Modifier.size(30.dp, 24.dp).testTag("rtl0"))
                    Box(modifier = Modifier.size(30.dp, 24.dp).testTag("rtl1"))
                }
            }
        }

        val rtl0Bounds = composeTestRule.onNodeWithTag("rtl0").getUnclippedBoundsInRoot()
        val rtl1Bounds = composeTestRule.onNodeWithTag("rtl1").getUnclippedBoundsInRoot()

        assertThat(rtl0Bounds.left).isEqualTo(252.dp)
        assertThat(rtl0Bounds.right).isEqualTo(282.dp)
        assertThat(rtl1Bounds.left).isEqualTo(214.dp)
        assertThat(rtl1Bounds.right).isEqualTo(244.dp)
    }

    @Test
    fun cutoutAwareRow_nullOverride_laysOutChildrenInLtrAndRtl() {
        var layoutDirection by mutableStateOf(LayoutDirection.Ltr)
        var hostView: android.view.View? = null
        composeTestRule.setContent {
            hostView = androidx.compose.ui.platform.LocalView.current
            CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                CutoutAwareRow(
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    horizontalSpacing = 8.dp,
                    cutoutClearance = 8.dp,
                    cutoutRectsOverride = null
                ) {
                    Box(modifier = Modifier.size(30.dp, 24.dp).testTag("live0"))
                    Box(modifier = Modifier.size(30.dp, 24.dp).testTag("live1"))
                }
            }
        }

        val cutout = androidx.core.view.DisplayCutoutCompat(
            android.graphics.Rect(0, 48, 0, 0),
            listOf(android.graphics.Rect(10, 0, 50, 48))
        )
        val insets = androidx.core.view.WindowInsetsCompat.Builder()
            .setDisplayCutout(cutout)
            .build()
        composeTestRule.runOnUiThread {
            androidx.core.view.ViewCompat.dispatchApplyWindowInsets(checkNotNull(hostView), insets)
        }
        composeTestRule.waitForIdle()

        assertThat(composeTestRule.onNodeWithTag("live0").getUnclippedBoundsInRoot().left)
            .isAtLeast(0.dp)

        layoutDirection = LayoutDirection.Rtl
        composeTestRule.waitForIdle()

        assertThat(composeTestRule.onNodeWithTag("live0").getUnclippedBoundsInRoot().right)
            .isAtMost(360.dp)

        val windowRects = listOf(android.graphics.Rect(20, 4, 60, 44))
        val anchor = WindowAnchor(left = 10, top = 4, width = 360)
        assertThat(
            resolveLocalCutoutRects(
                cutoutRectsOverride = null,
                windowCutoutRects = windowRects,
                windowAnchor = anchor,
                isRtl = false,
                rtlReferenceWidth = 360
            )
        ).containsExactly(IntRect(left = 10, top = 0, right = 50, bottom = 40))

        assertThat(
            resolveLocalCutoutRects(
                cutoutRectsOverride = null,
                windowCutoutRects = windowRects,
                windowAnchor = anchor,
                isRtl = true,
                rtlReferenceWidth = 360
            )
        ).containsExactly(IntRect(left = 310, top = 0, right = 350, bottom = 40))

        // Rotated rows, like natural ones, report no cutouts until the first placement resolves
        // a window anchor, so offset rows are never treated as sitting at the window origin.
        val landscapeLeftCutout = listOf(android.graphics.Rect(0, 300, 48, 340))
        for (rotation in listOf(DeviceRotation.Rotated90, DeviceRotation.Rotated270)) {
            assertThat(
                resolveLocalCutoutRects(
                    cutoutRectsOverride = null,
                    windowCutoutRects = landscapeLeftCutout,
                    windowAnchor = null,
                    isRtl = false,
                    rtlReferenceWidth = 360,
                    windowRotation = rotation
                )
            ).isEmpty()
        }
    }

    @Test
    fun cutoutAwareRow_shrinkingChildCount_evictsStaleLockedMinX() {
        var itemCount by mutableIntStateOf(2)
        var cutouts by mutableStateOf(listOf(IntRect(44, 0, 90, 48)))

        composeTestRule.setContent {
            CutoutAwareRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                horizontalSpacing = 8.dp,
                cutoutClearance = 8.dp,
                cutoutRectsOverride = cutouts
            ) {
                for (i in 0 until itemCount) {
                    Box(Modifier.size(24.dp).testTag(DYNAMIC_ITEM_TAGS[i]))
                }
            }
        }

        // With cutout at [44, 90] + 8dp clearance -> [36, 98], second item is locked at 98dp.
        assertThat(
            composeTestRule.onNodeWithTag(BOX_DYNAMIC_ITEM_1_TAG).getUnclippedBoundsInRoot().left
        ).isEqualTo(98.dp)

        // Remove second item from composition so lockedMinX prunes indices >= 1, then clear
        // cutouts.
        itemCount = 1
        composeTestRule.waitForIdle()
        cutouts = emptyList()
        itemCount = 2
        composeTestRule.waitForIdle()

        assertThat(
            composeTestRule.onNodeWithTag(BOX_DYNAMIC_ITEM_1_TAG).getUnclippedBoundsInRoot().left
        ).isEqualTo(32.dp)
    }

    @Test
    fun cutoutAwareRow_exposesIsTraversalGroupSemantics() {
        composeTestRule.setContent {
            CutoutAwareRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag(ROW_CUTOUT_AWARE_TAG),
                cutoutRectsOverride = emptyList()
            ) {
                Box(Modifier.size(24.dp))
            }
        }

        composeTestRule.onNodeWithTag(ROW_CUTOUT_AWARE_TAG).assert(
            SemanticsMatcher.expectValue(SemanticsProperties.IsTraversalGroup, true)
        )
    }

    @Test
    fun indicatorPill_noActiveIndicators_drawsNoPillSegments() {
        var pillSegments: List<IntRect> = listOf(IntRect(0, 0, 10, 10))
        composeTestRule.setContent {
            IndicatorPill(
                modifier = Modifier.fillMaxWidth().height(48.dp),
                cutoutRectsOverride = emptyList(),
                onPillSegmentsPlaced = { pillSegments = it }
            ) {
                FlashModeIndicator(
                    flashModeUiState = FlashModeUiState.Available(
                        selectedFlashMode = FlashMode.OFF,
                        availableFlashModes = listOf(
                            SingleSelectableUiState.SelectableUi(FlashMode.OFF)
                        ),
                        isLowLightBoostActive = false
                    ),
                    modifier = Modifier.testTag("flash")
                )
                HdrIndicator(
                    hdrUiState = HdrUiState.Unavailable,
                    modifier = Modifier.testTag("hdr")
                )
                VideoQualityIcon(
                    videoQuality = VideoQuality.UNSPECIFIED,
                    modifier = Modifier.testTag("vq")
                )
                StabilizationIcon(
                    stabilizationUiState = StabilizationUiState.Specific(
                        stabilizationMode = StabilizationMode.ON,
                        active = false
                    ),
                    modifier = Modifier.testTag("stab")
                )
            }
        }

        assertThat(pillSegments).isEmpty()
        composeTestRule.onNodeWithTag("flash").assertDoesNotExist()
        composeTestRule.onNodeWithTag("hdr").assertDoesNotExist()
        composeTestRule.onNodeWithTag("vq").assertDoesNotExist()
        composeTestRule.onNodeWithTag("stab").assertDoesNotExist()
    }

    @Test
    fun indicatorPill_twoActiveIndicators_sharesSingle84dpPill() {
        var pillSegments: List<IntRect> = emptyList()
        composeTestRule.setContent {
            IndicatorPill(
                modifier = Modifier.fillMaxWidth().height(48.dp),
                cutoutRectsOverride = emptyList(),
                onPillSegmentsPlaced = { pillSegments = it }
            ) {
                FlashModeIndicator(
                    flashModeUiState = FlashModeUiState.Available(
                        selectedFlashMode = FlashMode.ON,
                        availableFlashModes = listOf(
                            SingleSelectableUiState.SelectableUi(FlashMode.ON)
                        ),
                        isLowLightBoostActive = false
                    ),
                    modifier = Modifier.testTag("flash")
                )
                HdrIndicator(
                    hdrUiState = HdrUiState.Available(
                        selectedDynamicRange = DEFAULT_HDR_DYNAMIC_RANGE,
                        selectedImageFormat = DEFAULT_HDR_IMAGE_OUTPUT,
                        isSupported = true
                    ),
                    modifier = Modifier.testTag("hdr")
                )
            }
        }

        assertThat(
            pillSegments
        ).containsExactly(IntRect(left = 0, top = 4, right = 84, bottom = 44))
        val flashBounds = composeTestRule.onNodeWithTag("flash").getUnclippedBoundsInRoot()
        val hdrBounds = composeTestRule.onNodeWithTag("hdr").getUnclippedBoundsInRoot()
        assertThat(flashBounds.left).isEqualTo(6.dp)
        assertThat(flashBounds.right).isEqualTo(42.dp)
        assertThat(hdrBounds.left).isEqualTo(42.dp)
        assertThat(hdrBounds.right).isEqualTo(78.dp)
    }

    @Test
    fun indicatorPill_cutoutBetweenIndicators_splitsIntoTwoSeparatePills() {
        // Cutout occupies [60, 100] with 8dp clearance -> keep-out range [52, 108].
        // First indicator pill [0, 48] fits on the left of the cutout.
        // Second and third indicators split into a second pill [108, 192] on the right.
        var pillSegments: List<IntRect> = emptyList()
        composeTestRule.setContent {
            IndicatorPill(
                modifier = Modifier.fillMaxWidth().height(48.dp),
                cutoutRectsOverride = listOf(IntRect(60, 0, 100, 48)),
                onPillSegmentsPlaced = { pillSegments = it }
            ) {
                FlashModeIndicator(
                    flashModeUiState = FlashModeUiState.Available(
                        selectedFlashMode = FlashMode.ON,
                        availableFlashModes = listOf(
                            SingleSelectableUiState.SelectableUi(FlashMode.ON)
                        ),
                        isLowLightBoostActive = false
                    ),
                    modifier = Modifier.testTag("flash")
                )
                VideoQualityIcon(
                    videoQuality = VideoQuality.FHD,
                    modifier = Modifier.testTag("vq")
                )
                StabilizationIcon(
                    stabilizationUiState = StabilizationUiState.Specific(
                        stabilizationMode = StabilizationMode.ON,
                        active = true
                    ),
                    modifier = Modifier.testTag("stab")
                )
            }
        }

        assertThat(pillSegments).containsExactly(
            IntRect(left = 0, top = 4, right = 48, bottom = 44),
            IntRect(left = 108, top = 4, right = 192, bottom = 44)
        ).inOrder()
        assertThat(composeTestRule.onNodeWithTag("flash").getUnclippedBoundsInRoot().left)
            .isEqualTo(6.dp)
        assertThat(composeTestRule.onNodeWithTag("vq").getUnclippedBoundsInRoot().left)
            .isEqualTo(114.dp)
        assertThat(composeTestRule.onNodeWithTag("stab").getUnclippedBoundsInRoot().left)
            .isEqualTo(150.dp)
    }

    @Test
    fun windowAnchorFromPreviousFlip_projectsToCurrentRotation() {
        // An asymmetric row at (100, 10)-(900, 150) in the portrait frame of a 1080x2404 window.
        val windowWidth = 2404
        val windowHeight = 1080
        val anchorInRotated90 = WindowAnchor(
            left = 2254,
            top = 100,
            width = 140,
            height = 800,
            windowRotation = DeviceRotation.Rotated90,
            windowWidth = windowWidth,
            windowHeight = windowHeight
        )
        val expectedInRotated270 = WindowAnchor(
            left = 10,
            top = 180,
            width = 140,
            height = 800,
            windowRotation = DeviceRotation.Rotated270,
            windowWidth = windowWidth,
            windowHeight = windowHeight
        )

        assertThat(
            anchorInRotated90.projectTo(DeviceRotation.Rotated270, windowWidth, windowHeight)
        ).isEqualTo(expectedInRotated270)
    }

    @Test
    fun windowAnchorForCurrentRotation_isUnchanged() {
        val anchor = WindowAnchor(
            left = 100,
            top = 10,
            width = 800,
            height = 0,
            windowRotation = DeviceRotation.Natural,
            windowWidth = 1080,
            windowHeight = 2404
        )

        assertThat(anchor.projectTo(DeviceRotation.Natural, 1080, 2404)).isEqualTo(anchor)
    }

    @Test
    fun cutoutAfterFlip_asymmetricRow_resolvesToSameLocalRectInLtrAndRtl() {
        // Asymmetric row at portrait (100, 10)-(900, 150) and cutout at portrait (250, 20)-(330, 100)
        // inside a 1080x2404 portrait / 2404x1080 landscape window.
        val windowWidth = 2404
        val windowHeight = 1080
        val rotated90Anchor = WindowAnchor(
            left = 2254,
            top = 100,
            width = 140,
            height = 800,
            windowRotation = DeviceRotation.Rotated90,
            windowWidth = windowWidth,
            windowHeight = windowHeight
        )
        val cutoutInRotated90 = android.graphics.Rect(2304, 250, 2384, 330)
        val cutoutInRotated270 = android.graphics.Rect(20, 750, 100, 830)

        for (isRtl in listOf(false, true)) {
            val expected = if (isRtl) {
                IntRect(left = 570, top = 10, right = 650, bottom = 90)
            } else {
                IntRect(left = 150, top = 10, right = 230, bottom = 90)
            }
            val before = resolveLocalCutoutRects(
                cutoutRectsOverride = null,
                windowCutoutRects = listOf(cutoutInRotated90),
                windowAnchor = rotated90Anchor,
                isRtl = isRtl,
                rtlReferenceWidth = 0,
                windowRotation = DeviceRotation.Rotated90
            )
            val after = resolveLocalCutoutRects(
                cutoutRectsOverride = null,
                windowCutoutRects = listOf(cutoutInRotated270),
                windowAnchor = rotated90Anchor.projectTo(
                    DeviceRotation.Rotated270,
                    windowWidth,
                    windowHeight
                ),
                isRtl = isRtl,
                rtlReferenceWidth = 0,
                windowRotation = DeviceRotation.Rotated270
            )
            assertThat(before).containsExactly(expected)
            assertThat(after).isEqualTo(before)
        }
    }

    @Test
    fun cutoutAfterNaturalToLandscapeRotation_projectsZeroHeightNaturalAnchorInLtrAndRtl() {
        // Natural anchor omits height (height = 0) so vertical height animations do not invalidate
        // cutout resolution; projecting it to Rotated90/Rotated270 must still align cutouts.
        val naturalAnchor = WindowAnchor(
            left = 100,
            top = 10,
            width = 800,
            height = 0,
            windowRotation = DeviceRotation.Natural,
            windowWidth = 1080,
            windowHeight = 2404
        )
        val cutoutInRotated90 = android.graphics.Rect(2304, 250, 2384, 330)
        val cutoutInRotated270 = android.graphics.Rect(20, 750, 100, 830)

        for (isRtl in listOf(false, true)) {
            val expected = if (isRtl) {
                IntRect(left = 570, top = 10, right = 650, bottom = 90)
            } else {
                IntRect(left = 150, top = 10, right = 230, bottom = 90)
            }
            val inRotated90 = resolveLocalCutoutRects(
                cutoutRectsOverride = null,
                windowCutoutRects = listOf(cutoutInRotated90),
                windowAnchor = naturalAnchor.projectTo(DeviceRotation.Rotated90, 2404, 1080),
                isRtl = isRtl,
                rtlReferenceWidth = 0,
                windowRotation = DeviceRotation.Rotated90
            )
            val inRotated270 = resolveLocalCutoutRects(
                cutoutRectsOverride = null,
                windowCutoutRects = listOf(cutoutInRotated270),
                windowAnchor = naturalAnchor.projectTo(DeviceRotation.Rotated270, 2404, 1080),
                isRtl = isRtl,
                rtlReferenceWidth = 0,
                windowRotation = DeviceRotation.Rotated270
            )
            assertThat(inRotated90).containsExactly(expected)
            assertThat(inRotated270).containsExactly(expected)
        }
    }
}
