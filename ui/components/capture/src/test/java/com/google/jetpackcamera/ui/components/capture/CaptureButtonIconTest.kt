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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonIconUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureProgressUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CaptureButtonIconTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val icon = CaptureButtonIconUiState(
        iconResId = R.drawable.ic_nightlight_filled,
        descriptionResId = R.string.quick_settings_text_capture_mode_image_only
    )

    private val idle = CaptureButtonUiState.Enabled.Idle(captureMode = CaptureMode.IMAGE_ONLY)
    private val idleWithIcon = idle.copy(icon = icon)
    private val capturingWithIcon = CaptureButtonUiState.Enabled.Capturing(
        progress = CaptureProgressUiState.Indeterminate,
        icon = icon
    )

    private fun setCaptureButton(captureButtonUiState: CaptureButtonUiState) {
        composeTestRule.setContent {
            MaterialTheme {
                CaptureButton(captureButtonUiState = captureButtonUiState)
            }
        }
    }

    private fun assertIconDrawn() {
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON_ICON, useUnmergedTree = true).assertExists()
    }

    private fun assertNoIconDrawn() {
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON_ICON, useUnmergedTree = true)
            .assertDoesNotExist()
    }

    private fun assertStateDescription(expected: String) {
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, expected))
    }

    private fun assertNoStateDescription() {
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON)
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
    }

    @Test
    fun captureButton_whenIdleWithIcon_drawsIconAndAnnouncesItAsStateDescription() {
        setCaptureButton(idleWithIcon)

        assertIconDrawn()
        assertStateDescription("Image Only")
    }

    @Test
    fun captureButton_whenIdleWithoutIcon_drawsNoIconAndHasNoStateDescription() {
        setCaptureButton(idle)

        assertNoIconDrawn()
        assertNoStateDescription()
    }

    @Test
    fun captureButton_whenCapturingWithIcon_keepsIconAndAnnouncesCaptureInProgress() {
        setCaptureButton(capturingWithIcon)

        assertIconDrawn()
        assertStateDescription("Capture in progress")
    }

    @Test
    fun captureButton_whenCapturingWithoutIcon_drawsNoIcon() {
        setCaptureButton(
            CaptureButtonUiState.Enabled.Capturing(progress = CaptureProgressUiState.Indeterminate)
        )

        assertNoIconDrawn()
        assertStateDescription("Capture in progress")
    }

    @Test
    fun captureButton_whenRecording_drawsNoIconAndHasNoStateDescription() {
        setCaptureButton(CaptureButtonUiState.Enabled.Recording.LockedRecording)

        assertNoIconDrawn()
        assertNoStateDescription()
    }

    @Test
    fun captureButton_whenUnavailable_drawsNoIconAndHasNoStateDescription() {
        setCaptureButton(CaptureButtonUiState.Unavailable)

        assertNoIconDrawn()
        assertNoStateDescription()
    }

    @Test
    fun captureButton_whenStateChanges_addsAndRemovesIcon() {
        var captureButtonUiState: CaptureButtonUiState by mutableStateOf(idle)
        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                MaterialTheme {
                    CaptureButton(captureButtonUiState = captureButtonUiState)
                }
            }
        }
        assertNoIconDrawn()

        composeTestRule.runOnIdle { captureButtonUiState = idleWithIcon }
        composeTestRule.waitForIdle()
        assertIconDrawn()
        assertStateDescription("Image Only")

        composeTestRule.runOnIdle {
            captureButtonUiState = CaptureButtonUiState.Enabled.Recording.LockedRecording
        }
        composeTestRule.waitForIdle()
        assertNoIconDrawn()
        assertNoStateDescription()
    }

    @Test
    fun isCaptureButtonNucleusLight_whenIdle_dependsOnCaptureModeAndPress() {
        fun isLight(captureMode: CaptureMode, isPressed: Boolean) = isCaptureButtonNucleusLight(
            captureButtonUiState = CaptureButtonUiState.Enabled.Idle(captureMode = captureMode),
            isPressed = isPressed
        )

        // The photo-only nucleus is white whether or not it is pressed.
        assertThat(isLight(CaptureMode.IMAGE_ONLY, isPressed = false)).isTrue()
        assertThat(isLight(CaptureMode.IMAGE_ONLY, isPressed = true)).isTrue()
        // The standard-mode button draws its white nucleus only while it is pressed.
        assertThat(isLight(CaptureMode.STANDARD, isPressed = false)).isFalse()
        assertThat(isLight(CaptureMode.STANDARD, isPressed = true)).isTrue()
        // The video-only nucleus turns to the recording color while it is pressed.
        assertThat(isLight(CaptureMode.VIDEO_ONLY, isPressed = false)).isTrue()
        assertThat(isLight(CaptureMode.VIDEO_ONLY, isPressed = true)).isFalse()
    }

    @Test
    fun isCaptureButtonNucleusLight_whenNotIdle_isFalse() {
        val notIdleStates = listOf(
            capturingWithIcon,
            CaptureButtonUiState.Enabled.Recording.Starting,
            CaptureButtonUiState.Enabled.Recording.PressedRecording,
            CaptureButtonUiState.Enabled.Recording.LockedRecording,
            CaptureButtonUiState.Unavailable
        )

        for (state in notIdleStates) {
            for (isPressed in listOf(false, true)) {
                assertThat(isCaptureButtonNucleusLight(state, isPressed)).isFalse()
            }
        }
    }

    @Test
    fun captureButtonIconTint_onLightNucleus_isDark() {
        assertThat(
            captureButtonIconTint(
                isCapturing = false,
                isVisuallyDisabled = false,
                isNucleusLight = true
            )
        ).isEqualTo(CAPTURE_BUTTON_ICON_ON_LIGHT_COLOR)
    }

    @Test
    fun captureButtonIconTint_offLightNucleus_isLight() {
        assertThat(
            captureButtonIconTint(
                isCapturing = false,
                isVisuallyDisabled = false,
                isNucleusLight = false
            )
        ).isEqualTo(CAPTURE_BUTTON_ICON_ON_DARK_COLOR)
    }

    @Test
    fun captureButtonIconTint_whileCapturing_isLight() {
        assertThat(
            captureButtonIconTint(
                isCapturing = true,
                isVisuallyDisabled = true,
                isNucleusLight = false
            )
        ).isEqualTo(CAPTURE_BUTTON_ICON_ON_DARK_COLOR)
    }

    @Test
    fun captureButtonIconTint_whenVisuallyDisabled_isTranslucentLight() {
        for (isNucleusLight in listOf(false, true)) {
            val tint = captureButtonIconTint(
                isCapturing = false,
                isVisuallyDisabled = true,
                isNucleusLight = isNucleusLight
            )

            assertThat(tint.copy(alpha = 1f)).isEqualTo(CAPTURE_BUTTON_ICON_ON_DARK_COLOR)
            assertThat(tint.alpha).isLessThan(1f)
        }
    }

    @Test
    fun captureButtonIconColors_meetNonTextContrastOnTheirNucleus() {
        // WCAG 2.1 requires a contrast ratio of at least 3:1 for graphical objects.
        assertThat(contrastRatio(CAPTURE_BUTTON_ICON_ON_LIGHT_COLOR, Color.White)).isAtLeast(3f)
        assertThat(contrastRatio(CAPTURE_BUTTON_ICON_ON_DARK_COLOR, Color.Black)).isAtLeast(3f)
        assertThat(contrastRatio(CAPTURE_BUTTON_ICON_ON_DARK_COLOR, CaptureTokens.RecordingRed))
            .isAtLeast(3f)
    }

    private fun contrastRatio(first: Color, second: Color): Float {
        val lighter = maxOf(first.luminance(), second.luminance())
        val darker = minOf(first.luminance(), second.luminance())
        return (lighter + 0.05f) / (darker + 0.05f)
    }
}
