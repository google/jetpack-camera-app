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

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.model.CaptureSubModeIndicatorVisibility
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureProgressUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureSubModeIndicatorUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CaptureSubModeIndicatorTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun shownState(visibility: CaptureSubModeIndicatorVisibility) =
        CaptureSubModeIndicatorUiState.Shown(
            iconResId = R.drawable.ic_nightlight_filled,
            contentDescriptionResId = R.string.quick_settings_text_capture_mode_image_only,
            visibility = visibility
        )

    private val idleImageCapture = CaptureButtonUiState.Enabled.Idle(
        captureMode = CaptureMode.IMAGE_ONLY
    )

    private val capturing = CaptureButtonUiState.Enabled.Capturing(
        progress = CaptureProgressUiState.Indeterminate
    )

    @Test
    fun indicatorIcon_whenDefaultOverride_isDisplayedWithDescription() {
        composeTestRule.setContent {
            MaterialTheme {
                CaptureSubModeIndicatorIcon(
                    captureSubModeIndicatorUiState = shownState(
                        CaptureSubModeIndicatorVisibility.DEFAULT_OVERRIDE
                    )
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Image Only").assertIsDisplayed()
    }

    @Test
    fun indicatorIcon_whenSubModeSelected_isNotDisplayed() {
        composeTestRule.setContent {
            MaterialTheme {
                CaptureSubModeIndicatorIcon(
                    captureSubModeIndicatorUiState = shownState(
                        CaptureSubModeIndicatorVisibility.SELECTED
                    )
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Image Only").assertDoesNotExist()
    }

    @Test
    fun captureButton_whenSubModeSelected_drawsSubModeIcon() {
        composeTestRule.setContent {
            MaterialTheme {
                CaptureButton(
                    captureButtonUiState = idleImageCapture,
                    captureSubModeIndicatorUiState = shownState(
                        CaptureSubModeIndicatorVisibility.SELECTED
                    )
                )
            }
        }

        composeTestRule.onNodeWithTag(CAPTURE_BUTTON_SUB_MODE_ICON, useUnmergedTree = true)
            .assertExists()
    }

    @Test
    fun captureButton_whenSubModeSelected_announcesSubModeAsStateDescription() {
        composeTestRule.setContent {
            MaterialTheme {
                CaptureButton(
                    captureButtonUiState = idleImageCapture,
                    captureSubModeIndicatorUiState = shownState(
                        CaptureSubModeIndicatorVisibility.SELECTED
                    )
                )
            }
        }

        composeTestRule.onNodeWithTag(CAPTURE_BUTTON)
            .assert(
                SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Image Only")
            )
    }

    @Test
    fun captureButton_whenDefaultOverride_hasNoSubModeStateDescription() {
        composeTestRule.setContent {
            MaterialTheme {
                CaptureButton(
                    captureButtonUiState = idleImageCapture,
                    captureSubModeIndicatorUiState = shownState(
                        CaptureSubModeIndicatorVisibility.DEFAULT_OVERRIDE
                    )
                )
            }
        }

        composeTestRule.onNodeWithTag(CAPTURE_BUTTON)
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
    }

    @Test
    fun captureButton_whenDefaultOverrideVisibility_doesNotDrawSubModeIcon() {
        composeTestRule.setContent {
            MaterialTheme {
                CaptureButton(
                    captureButtonUiState = idleImageCapture,
                    captureSubModeIndicatorUiState = shownState(
                        CaptureSubModeIndicatorVisibility.DEFAULT_OVERRIDE
                    )
                )
            }
        }

        composeTestRule.onNodeWithTag(CAPTURE_BUTTON_SUB_MODE_ICON, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun captureButton_whenIndicatorHidden_doesNotDrawSubModeIcon() {
        composeTestRule.setContent {
            MaterialTheme {
                CaptureButton(
                    captureButtonUiState = idleImageCapture,
                    captureSubModeIndicatorUiState = CaptureSubModeIndicatorUiState.Hidden
                )
            }
        }

        composeTestRule.onNodeWithTag(CAPTURE_BUTTON_SUB_MODE_ICON, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    @Test
    fun captureButton_whenCapturing_keepsSubModeIcon() {
        composeTestRule.setContent {
            MaterialTheme {
                CaptureButton(
                    captureButtonUiState = capturing,
                    captureSubModeIndicatorUiState = shownState(
                        CaptureSubModeIndicatorVisibility.SELECTED
                    )
                )
            }
        }

        composeTestRule.onNodeWithTag(CAPTURE_BUTTON_SUB_MODE_ICON, useUnmergedTree = true)
            .assertExists()
    }

    @Test
    fun captureButton_whenCapturing_announcesCaptureInProgressInsteadOfSubMode() {
        composeTestRule.setContent {
            MaterialTheme {
                CaptureButton(
                    captureButtonUiState = capturing,
                    captureSubModeIndicatorUiState = shownState(
                        CaptureSubModeIndicatorVisibility.SELECTED
                    )
                )
            }
        }

        composeTestRule.onNodeWithTag(CAPTURE_BUTTON)
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.StateDescription,
                    "Capture in progress"
                )
            )
    }

    @Test
    fun captureButton_whenRecording_hidesSubModeIconAndDescription() {
        composeTestRule.setContent {
            MaterialTheme {
                CaptureButton(
                    captureButtonUiState = CaptureButtonUiState.Enabled.Recording.LockedRecording,
                    captureSubModeIndicatorUiState = shownState(
                        CaptureSubModeIndicatorVisibility.SELECTED
                    )
                )
            }
        }

        composeTestRule.onNodeWithTag(CAPTURE_BUTTON_SUB_MODE_ICON, useUnmergedTree = true)
            .assertDoesNotExist()
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON)
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
    }

    @Test
    fun captureButton_whenUnavailable_hidesSubModeIconAndDescription() {
        composeTestRule.setContent {
            MaterialTheme {
                CaptureButton(
                    captureButtonUiState = CaptureButtonUiState.Unavailable,
                    captureSubModeIndicatorUiState = shownState(
                        CaptureSubModeIndicatorVisibility.SELECTED
                    )
                )
            }
        }

        composeTestRule.onNodeWithTag(CAPTURE_BUTTON_SUB_MODE_ICON, useUnmergedTree = true)
            .assertDoesNotExist()
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON)
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
    }

    @Test
    fun subModeIconTint_onLightNucleus_isDark() {
        assertThat(
            subModeIconTint(
                isCapturing = false,
                isVisuallyDisabled = false,
                isNucleusTransparent = false
            )
        ).isEqualTo(SUB_MODE_ICON_ON_LIGHT_COLOR)
    }

    @Test
    fun subModeIconTint_whileCapturing_isLight() {
        assertThat(
            subModeIconTint(
                isCapturing = true,
                isVisuallyDisabled = true,
                isNucleusTransparent = false
            )
        ).isEqualTo(SUB_MODE_ICON_ON_DARK_COLOR)
    }

    @Test
    fun subModeIconTint_whenVisuallyDisabled_isTranslucentLight() {
        for (isNucleusTransparent in listOf(false, true)) {
            val tint = subModeIconTint(
                isCapturing = false,
                isVisuallyDisabled = true,
                isNucleusTransparent = isNucleusTransparent
            )

            assertThat(tint.copy(alpha = 1f)).isEqualTo(SUB_MODE_ICON_ON_DARK_COLOR)
            assertThat(tint.alpha).isLessThan(1f)
        }
    }

    @Test
    fun subModeIconTint_onTransparentNucleus_isLight() {
        assertThat(
            subModeIconTint(
                isCapturing = false,
                isVisuallyDisabled = false,
                isNucleusTransparent = true
            )
        ).isEqualTo(SUB_MODE_ICON_ON_DARK_COLOR)
    }

    @Test
    fun subModeIconColors_meetNonTextContrastOnTheirNucleus() {
        // WCAG 2.1 requires a contrast ratio of at least 3:1 for graphical objects.
        assertThat(contrastRatio(SUB_MODE_ICON_ON_LIGHT_COLOR, Color.White)).isAtLeast(3f)
        assertThat(contrastRatio(SUB_MODE_ICON_ON_DARK_COLOR, Color.Black)).isAtLeast(3f)
    }

    private fun contrastRatio(first: Color, second: Color): Float {
        val lighter = maxOf(first.luminance(), second.luminance())
        val darker = minOf(first.luminance(), second.luminance())
        return (lighter + 0.05f) / (darker + 0.05f)
    }
}
