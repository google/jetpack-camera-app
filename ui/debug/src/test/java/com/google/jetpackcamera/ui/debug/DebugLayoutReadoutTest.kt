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
package com.google.jetpackcamera.ui.debug

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.model.DeviceRotation
import com.google.jetpackcamera.model.TestPattern
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Robolectric Compose unit tests for [DebugLayoutReadout], [DebugWindowOrientation], layout mode
 * and active layout reporting, [DebugTextBar] modifier scoping, and [DebugOverlay] integration.
 */
@RunWith(RobolectricTestRunner::class)
class DebugLayoutReadoutTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun debugLayoutReadout_whenExplicitStateProvided_displaysAllTaggedRowsAndActiveLayout() {
        composeTestRule.setContent {
            MaterialTheme {
                DebugLayoutReadout(
                    state = DebugLayoutReadoutState(
                        widthDp = 673,
                        heightDp = 841,
                        cameraLayoutMode = "FOLDABLE",
                        activeLayoutName = "FoldableLayout",
                        deviceRotation = DeviceRotation.Rotated270,
                        windowRotation = DeviceRotation.Natural
                    )
                )
            }
        }

        composeTestRule.onNodeWithText("Layout: ").assertIsDisplayed()
        composeTestRule.onNodeWithText("Window Orientation: ").assertIsDisplayed()
        composeTestRule.onNodeWithText("Layout Mode: ").assertIsDisplayed()
        composeTestRule.onNodeWithText("Active Layout: ").assertIsDisplayed()
        composeTestRule.onNodeWithText("Device Rotation: ").assertIsDisplayed()
        composeTestRule.onNodeWithText("Window Rotation: ").assertIsDisplayed()
        composeTestRule.onNodeWithText("Expected Layout Rotation: ").assertIsDisplayed()
        composeTestRule.onNodeWithText("Icon Rotation: ").assertIsDisplayed()

        composeTestRule.onNodeWithTag(DEBUG_LAYOUT_READOUT_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(DEBUG_WINDOW_SIZE_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(DEBUG_WINDOW_ORIENTATION_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(DEBUG_LAYOUT_MODE_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(DEBUG_ACTIVE_LAYOUT_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(DEBUG_DEVICE_ROTATION_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(DEBUG_WINDOW_ROTATION_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(DEBUG_EXPECTED_LAYOUT_ROTATION_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(DEBUG_ICON_ROTATION_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(DEBUG_ICON_ROTATION_INDICATOR_TAG).assertIsDisplayed()

        assertThat(readNodeText(DEBUG_WINDOW_SIZE_TAG)).isEqualTo("673x841dp")
        assertThat(readNodeText(DEBUG_WINDOW_ORIENTATION_TAG)).isEqualTo("PORTRAIT")
        assertThat(readNodeText(DEBUG_LAYOUT_MODE_TAG)).isEqualTo("FOLDABLE")
        assertThat(readNodeText(DEBUG_ACTIVE_LAYOUT_TAG)).isEqualTo("FoldableLayout")
        assertThat(readNodeText(DEBUG_DEVICE_ROTATION_TAG)).isEqualTo("270°")
        assertThat(readNodeText(DEBUG_WINDOW_ROTATION_TAG)).isEqualTo("0°")
        assertThat(readNodeText(DEBUG_EXPECTED_LAYOUT_ROTATION_TAG)).isEqualTo("0°")
        assertThat(readNodeText(DEBUG_ICON_ROTATION_TAG)).isEqualTo("90°")
        assertThat(readNodeStateDescription(DEBUG_ICON_ROTATION_INDICATOR_TAG)).isEqualTo("90°")
    }

    @Test
    fun debugLayoutReadout_whenDefaultsUsed_derivesOrientationAndOmitsLayoutRows() {
        composeTestRule.setContent {
            MaterialTheme {
                DebugLayoutReadout(
                    state = DebugLayoutReadoutState(
                        widthDp = 412,
                        heightDp = 915
                    )
                )
            }
        }

        assertThat(readNodeText(DEBUG_WINDOW_SIZE_TAG)).isEqualTo("412x915dp")
        assertThat(readNodeText(DEBUG_WINDOW_ORIENTATION_TAG)).isEqualTo("PORTRAIT")
        composeTestRule.onNodeWithTag(DEBUG_LAYOUT_MODE_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(DEBUG_ACTIVE_LAYOUT_TAG).assertDoesNotExist()
        assertThat(readNodeText(DEBUG_DEVICE_ROTATION_TAG)).isEqualTo("0°")
        assertThat(readNodeText(DEBUG_WINDOW_ROTATION_TAG)).isEqualTo("0°")
        assertThat(readNodeText(DEBUG_EXPECTED_LAYOUT_ROTATION_TAG)).isEqualTo("0°")
        assertThat(readNodeText(DEBUG_ICON_ROTATION_TAG)).isEqualTo("0°")
    }

    @Test
    fun debugLayoutReadout_appliesModifierOnlyToOuterContainer_notChildTextNodes() {
        composeTestRule.setContent {
            MaterialTheme {
                DebugLayoutReadout(
                    state = DebugLayoutReadoutState(widthDp = 412, heightDp = 915),
                    modifier = Modifier.testTag("custom_row_tag")
                )
            }
        }

        assertThat(
            composeTestRule.onAllNodesWithTag("custom_row_tag").fetchSemanticsNodes().size
        ).isEqualTo(1)
        assertThat(
            composeTestRule
                .onAllNodesWithTag("custom_row_tag", useUnmergedTree = true)
                .fetchSemanticsNodes()
                .size
        ).isEqualTo(1)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun debugOverlay_whenLayoutReadoutStateIsNull_derivesLiveWindowDimensions() {
        composeTestRule.setContent {
            MaterialTheme {
                DebugOverlay(
                    onChangeZoomRatio = {},
                    debugUiState = DebugUiState.Enabled.Closed(
                        currentPhysicalCameraId = "0",
                        currentLogicalCameraId = "0",
                        currentPrimaryZoomRatio = 1f,
                        debugHidingComponents = false
                    ),
                    debugController = FakeDebugController()
                )
            }
        }

        composeTestRule.onNodeWithTag(DEBUG_LAYOUT_READOUT_TAG).assertIsDisplayed()
        assertThat(readNodeText(DEBUG_WINDOW_SIZE_TAG)).isEqualTo("360x800dp")
        assertThat(readNodeText(DEBUG_WINDOW_ORIENTATION_TAG)).isEqualTo("PORTRAIT")
        composeTestRule.onNodeWithTag(DEBUG_LAYOUT_MODE_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(DEBUG_ACTIVE_LAYOUT_TAG).assertDoesNotExist()
        assertThat(readNodeText(DEBUG_EXPECTED_LAYOUT_ROTATION_TAG)).isEqualTo("0°")
    }

    @Test
    fun debugOverlay_whenExplicitTabletPortraitStateProvided_displaysTabletPortraitReadout() {
        composeTestRule.setContent {
            MaterialTheme {
                DebugOverlay(
                    onChangeZoomRatio = {},
                    debugUiState = DebugUiState.Enabled.Closed(
                        currentPhysicalCameraId = "0",
                        currentLogicalCameraId = "0",
                        currentPrimaryZoomRatio = 1f,
                        debugHidingComponents = false
                    ),
                    debugController = FakeDebugController(),
                    layoutReadoutState = DebugLayoutReadoutState(
                        widthDp = 800,
                        heightDp = 1280,
                        cameraLayoutMode = "TABLET_PORTRAIT",
                        activeLayoutName = "TabletPortraitLayout",
                        deviceRotation = DeviceRotation.Rotated90,
                        windowRotation = DeviceRotation.Natural
                    )
                )
            }
        }

        composeTestRule.onNodeWithTag(DEBUG_LAYOUT_READOUT_TAG).assertIsDisplayed()
        assertThat(readNodeText(DEBUG_WINDOW_SIZE_TAG)).isEqualTo("800x1280dp")
        assertThat(readNodeText(DEBUG_WINDOW_ORIENTATION_TAG)).isEqualTo("PORTRAIT")
        assertThat(readNodeText(DEBUG_LAYOUT_MODE_TAG)).isEqualTo("TABLET_PORTRAIT")
        assertThat(readNodeText(DEBUG_ACTIVE_LAYOUT_TAG)).isEqualTo("TabletPortraitLayout")
        assertThat(readNodeText(DEBUG_DEVICE_ROTATION_TAG)).isEqualTo("90°")
        assertThat(readNodeText(DEBUG_WINDOW_ROTATION_TAG)).isEqualTo("0°")
        assertThat(readNodeText(DEBUG_EXPECTED_LAYOUT_ROTATION_TAG)).isEqualTo("0°")
        assertThat(readNodeText(DEBUG_ICON_ROTATION_TAG)).isEqualTo("270°")
        assertThat(readNodeStateDescription(DEBUG_ICON_ROTATION_INDICATOR_TAG)).isEqualTo("270°")
    }

    @Test
    fun debugOverlay_whenDebugHidingComponentsIsTrue_hidesLayoutReadout() {
        composeTestRule.setContent {
            MaterialTheme {
                DebugOverlay(
                    onChangeZoomRatio = {},
                    debugUiState = DebugUiState.Enabled.Closed(
                        currentPhysicalCameraId = "0",
                        currentLogicalCameraId = "0",
                        currentPrimaryZoomRatio = 1f,
                        debugHidingComponents = true
                    ),
                    debugController = FakeDebugController(),
                    layoutReadoutState = DebugLayoutReadoutState(
                        widthDp = 412,
                        heightDp = 915,
                        cameraLayoutMode = "COMPACT",
                        activeLayoutName = "CompactPortraitLayout"
                    )
                )
            }
        }

        composeTestRule.onNodeWithTag(BTN_DEBUG_HIDE_COMPONENTS_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(DEBUG_LAYOUT_READOUT_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(DEBUG_WINDOW_SIZE_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(DEBUG_WINDOW_ORIENTATION_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(DEBUG_LAYOUT_MODE_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(DEBUG_ACTIVE_LAYOUT_TAG).assertDoesNotExist()
    }

    @Test
    fun expectedLayoutRotationDegrees_onlyCounterRotatesHorizontalCompactPortraitLayout() {
        // Portrait compact phone (heightDp >= widthDp) -> 0°
        assertThat(
            DebugLayoutReadoutState(
                widthDp = 412,
                heightDp = 915,
                isCompactPortraitLayout = true,
                deviceRotation = DeviceRotation.Rotated270,
                windowRotation = DeviceRotation.Natural
            ).expectedLayoutRotationDegrees
        ).isEqualTo(0)

        // Horizontal compact pane at 550x500dp (W > H even though H >= 480dp) -> counter-rotates
        val horizontalCompact550x500 = DebugLayoutReadoutState(
            widthDp = 550,
            heightDp = 500,
            isCompactPortraitLayout = true
        )
        assertThat(horizontalCompact550x500.windowOrientation)
            .isEqualTo(DebugWindowOrientation.HORIZONTAL)
        assertThat(horizontalCompact550x500.expectedLayoutRotationDegrees).isEqualTo(270)

        // Wide compact window with OS-rotated landscape window (Win 270°, Dev 270°) -> 270°
        assertThat(
            DebugLayoutReadoutState(
                widthDp = 915,
                heightDp = 412,
                isCompactPortraitLayout = true,
                deviceRotation = DeviceRotation.Rotated270,
                windowRotation = DeviceRotation.Rotated270
            ).expectedLayoutRotationDegrees
        ).isEqualTo(270)

        // OS-rotated landscape window (Win 90°) keeps its window counter-rotation (90°).
        assertThat(
            DebugLayoutReadoutState(
                widthDp = 915,
                heightDp = 412,
                isCompactPortraitLayout = true,
                deviceRotation = DeviceRotation.Rotated90,
                windowRotation = DeviceRotation.Rotated90
            ).expectedLayoutRotationDegrees
        ).isEqualTo(90)

        // OS-rotated landscape window (Win 270°) keeps its window counter-rotation (270°) even
        // when the device tilts upside-down (Dev 180°, gravity 90°).
        assertThat(
            DebugLayoutReadoutState(
                widthDp = 915,
                heightDp = 412,
                isCompactPortraitLayout = true,
                deviceRotation = DeviceRotation.Rotated180,
                windowRotation = DeviceRotation.Rotated270
            ).expectedLayoutRotationDegrees
        ).isEqualTo(270)

        // Natural window falls back to gravity (Dev 90° -> 270°) when horizontal.
        assertThat(
            DebugLayoutReadoutState(
                widthDp = 883,
                heightDp = 276,
                isCompactPortraitLayout = true,
                deviceRotation = DeviceRotation.Rotated90,
                windowRotation = DeviceRotation.Natural
            ).expectedLayoutRotationDegrees
        ).isEqualTo(270)

        // Layouts other than CompactPortraitLayout always remain upright (0°).
        assertThat(
            DebugLayoutReadoutState(
                widthDp = 1280,
                heightDp = 800,
                isCompactPortraitLayout = false,
                deviceRotation = DeviceRotation.Rotated270,
                windowRotation = DeviceRotation.Rotated270
            ).expectedLayoutRotationDegrees
        ).isEqualTo(0)
        assertThat(
            DebugLayoutReadoutState(widthDp = 433, heightDp = 346).expectedLayoutRotationDegrees
        ).isEqualTo(0)
    }

    private fun readNodeText(tag: String): String = composeTestRule
        .onNodeWithTag(tag)
        .fetchSemanticsNode()
        .config[SemanticsProperties.Text]
        .joinToString(separator = "") { it.text }

    private fun readNodeStateDescription(tag: String): String = composeTestRule
        .onNodeWithTag(tag)
        .fetchSemanticsNode()
        .config[SemanticsProperties.StateDescription]
}

private class FakeDebugController : DebugController {
    override fun toggleDebugHidingComponents() = Unit
    override fun toggleDebugOverlay() = Unit
    override fun setTestPattern(testPattern: TestPattern) = Unit
}
