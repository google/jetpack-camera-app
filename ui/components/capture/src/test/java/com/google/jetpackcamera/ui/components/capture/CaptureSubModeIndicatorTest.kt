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
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import com.google.jetpackcamera.ui.uistate.capture.CaptureSubModeIndicatorUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CaptureSubModeIndicatorTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun indicatorIcon_whenShown_isDisplayedWithDescription() {
        composeTestRule.setContent {
            MaterialTheme {
                CaptureSubModeIndicatorIcon(
                    captureSubModeIndicatorUiState = CaptureSubModeIndicatorUiState.Shown(
                        iconResId = R.drawable.ic_nightlight_filled,
                        contentDescriptionResId =
                        R.string.quick_settings_text_capture_mode_image_only
                    )
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Image Only").assertIsDisplayed()
    }

    @Test
    fun indicatorIcon_whenHidden_isNotDisplayed() {
        composeTestRule.setContent {
            MaterialTheme {
                CaptureSubModeIndicatorIcon(
                    captureSubModeIndicatorUiState = CaptureSubModeIndicatorUiState.Hidden
                )
            }
        }

        composeTestRule.onNodeWithTag(CAPTURE_SUB_MODE_INDICATOR).assertDoesNotExist()
    }

    @Test
    fun indicatorIcon_whenShownThenHidden_isRemoved() {
        var uiState: CaptureSubModeIndicatorUiState by mutableStateOf(
            CaptureSubModeIndicatorUiState.Shown(
                iconResId = R.drawable.ic_nightlight_filled,
                contentDescriptionResId = R.string.quick_settings_text_capture_mode_image_only
            )
        )
        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                MaterialTheme {
                    CaptureSubModeIndicatorIcon(captureSubModeIndicatorUiState = uiState)
                }
            }
        }
        composeTestRule.onNodeWithTag(CAPTURE_SUB_MODE_INDICATOR).assertIsDisplayed()

        uiState = CaptureSubModeIndicatorUiState.Hidden

        composeTestRule.onNodeWithTag(CAPTURE_SUB_MODE_INDICATOR).assertDoesNotExist()
    }
}
