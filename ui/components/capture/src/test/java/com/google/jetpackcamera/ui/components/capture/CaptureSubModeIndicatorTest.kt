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
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import com.google.jetpackcamera.model.CaptureSubModeIndicatorVisibility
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

    @Test
    fun indicatorIcon_whenVisibilityIncludesTopBar_isDisplayedWithDescription() {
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
    fun indicatorIcon_whenVisibilityExcludesTopBar_isNotDisplayed() {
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
    fun indicatorIcon_whenHidden_isNotDisplayed() {
        composeTestRule.setContent {
            MaterialTheme {
                CaptureSubModeIndicatorIcon(
                    captureSubModeIndicatorUiState = CaptureSubModeIndicatorUiState.Hidden
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Image Only").assertDoesNotExist()
    }
}
