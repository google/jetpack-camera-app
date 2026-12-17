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
package com.google.jetpackcamera

import android.provider.MediaStore
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isNotDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.google.jetpackcamera.core.camera.auto.R as AutoR
import com.google.jetpackcamera.core.camera.night.NIGHT_SUB_MODE_ID
import com.google.jetpackcamera.core.camera.night.R as NightR
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.settings.R as SettingsR
import com.google.jetpackcamera.ui.components.capture.CAPTURE_BUTTON
import com.google.jetpackcamera.ui.components.capture.CAPTURE_SUB_MODE_INDICATOR
import com.google.jetpackcamera.ui.components.capture.R as CaptureR
import com.google.jetpackcamera.ui.uistateadapter.capture.R as StateR
import com.google.jetpackcamera.utils.DEFAULT_TIMEOUT_MILLIS
import com.google.jetpackcamera.utils.IMAGE_CAPTURE_TIMEOUT_MILLIS
import com.google.jetpackcamera.utils.MESSAGE_DISAPPEAR_TIMEOUT_MILLIS
import com.google.jetpackcamera.utils.TEST_REQUIRED_PERMISSIONS
import com.google.jetpackcamera.utils.getResString
import com.google.jetpackcamera.utils.onNodeWithText
import com.google.jetpackcamera.utils.runMainActivityMediaStoreAutoDeleteScenarioTest
import com.google.jetpackcamera.utils.selectCaptureSubMode
import com.google.jetpackcamera.utils.selectSingleStreamEffect
import com.google.jetpackcamera.utils.setCaptureMode
import com.google.jetpackcamera.utils.setDefaultCaptureSubModeEnabled
import com.google.jetpackcamera.utils.waitForCaptureButton
import com.google.jetpackcamera.utils.waitForSettingsText
import com.google.jetpackcamera.utils.waitForSnackbarWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AutoCaptureSubModeTest {
    @get:Rule
    val permissionsRule: GrantPermissionRule =
        GrantPermissionRule.grant(*(TEST_REQUIRED_PERMISSIONS).toTypedArray())

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    /**
     * Verifies that the Auto extension default capture sub-mode in [CaptureMode.IMAGE_ONLY] turns
     * off an incompatible camera effect while active, captures a photo, and restores the effect
     * and captures a non-Auto photo when toggled off in Settings.
     */
    @Test
    fun autoExtension_whenDefaultSubModeToggled_enforcesAndRestoresSingleStreamEffect() =
        runMainActivityMediaStoreAutoDeleteScenarioTest(
            mediaUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            filePrefix = "JCA",
            expectedNumFiles = 2
        ) {
            with(composeTestRule) {
                waitForCaptureButton()
                selectSingleStreamEffect()
                setDefaultCaptureSubModeEnabled(enabled = true, requireSupported = true)

                setCaptureMode(CaptureMode.IMAGE_ONLY)
                waitForCaptureButton()
                waitForSettingsText(
                    getResString(SettingsR.string.capture_sub_mode_active).format(
                        getResString(SettingsR.string.stream_config_rationale_prefix),
                        getResString(AutoR.string.capture_mode_auto)
                    )
                )
                waitForAutoIndicator(shown = true)

                // The Auto extension session captures without the effect.
                capturePhotoAndDismissSuccessMessage()

                // Toggling the default capture sub-mode off restores the effect in IMAGE_ONLY
                // and captures a standard non-Auto photo.
                setDefaultCaptureSubModeEnabled(enabled = false, requireSupported = true)
                waitForSettingsText(
                    getResString(SettingsR.string.stream_config_description_single_stream)
                )
                waitForAutoIndicator(shown = false)
                capturePhotoAndDismissSuccessMessage()
            }
        }

    /**
     * Verifies switching between the Night extension and the Auto / default sub-mode in
     * [CaptureMode.IMAGE_ONLY] and capturing photos in each mode.
     */
    @Test
    fun autoExtension_switchesBetweenNightAndAutoOrDefault_andCapturesInEachMode() =
        runMainActivityMediaStoreAutoDeleteScenarioTest(
            mediaUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            filePrefix = "JCA",
            expectedNumFiles = 3
        ) {
            with(composeTestRule) {
                waitForCaptureButton()
                selectSingleStreamEffect()
                setDefaultCaptureSubModeEnabled(enabled = true, requireSupported = true)

                // Switch to Night mode and capture.
                selectNightSubMode(enabled = true)
                waitForSettingsText(
                    getResString(SettingsR.string.capture_sub_mode_active).format(
                        getResString(SettingsR.string.stream_config_rationale_prefix),
                        getResString(NightR.string.capture_mode_night)
                    )
                )
                waitForAutoIndicator(shown = false)
                capturePhotoAndDismissSuccessMessage()

                // Switch back to the default Photo option (which resolves to Auto) and capture.
                selectNightSubMode(enabled = false)
                waitForSettingsText(
                    getResString(SettingsR.string.capture_sub_mode_active).format(
                        getResString(SettingsR.string.stream_config_rationale_prefix),
                        getResString(AutoR.string.capture_mode_auto)
                    )
                )
                waitForAutoIndicator(shown = true)
                capturePhotoAndDismissSuccessMessage()

                // Disable default capture sub-mode in Settings, switch from Night to standard
                // default Photo, and capture.
                setDefaultCaptureSubModeEnabled(enabled = false, requireSupported = true)
                selectNightSubMode(enabled = true)
                selectNightSubMode(enabled = false)
                waitForSettingsText(
                    getResString(SettingsR.string.stream_config_description_single_stream)
                )
                waitForAutoIndicator(shown = false)
                capturePhotoAndDismissSuccessMessage()
            }
        }

    private fun selectNightSubMode(enabled: Boolean) = composeTestRule.selectCaptureSubMode(
        subModeId = NIGHT_SUB_MODE_ID,
        parentCaptureMode = CaptureMode.IMAGE_ONLY,
        subModeName = getResString(NightR.string.capture_mode_night),
        enabled = enabled
    )

    /**
     * Waits until the Auto indicator in the preview's indicator row, identified by its test tag
     * and its "Auto mode on" content description, is shown or gone.
     */
    private fun waitForAutoIndicator(shown: Boolean) = with(composeTestRule) {
        val autoIndicator = hasTestTag(CAPTURE_SUB_MODE_INDICATOR) and hasAnyDescendant(
            hasContentDescription(getResString(AutoR.string.auto_mode_indicator_description))
        )
        waitUntil(timeoutMillis = DEFAULT_TIMEOUT_MILLIS) {
            onAllNodes(autoIndicator, useUnmergedTree = true)
                .fetchSemanticsNodes()
                .isNotEmpty() == shown
        }
        if (shown) {
            onNode(autoIndicator, useUnmergedTree = true).assertIsDisplayed()
        }
    }

    private fun capturePhotoAndDismissSuccessMessage() = with(composeTestRule) {
        waitForCaptureButton()
        onNodeWithTag(CAPTURE_BUTTON)
            .assertExists()
            .performClick()
        waitForSnackbarWithText(
            StateR.string.toast_image_capture_success,
            IMAGE_CAPTURE_TIMEOUT_MILLIS
        )
        val dismissButtonMatcher = hasContentDescription(
            getResString(CaptureR.string.snackbar_dismiss_content_description)
        )
        waitUntil(timeoutMillis = MESSAGE_DISAPPEAR_TIMEOUT_MILLIS) {
            val dismissButtons = onAllNodes(dismissButtonMatcher, useUnmergedTree = true)
            if (dismissButtons.fetchSemanticsNodes().isNotEmpty()) {
                // The snackbar can dismiss itself between finding the button and clicking it.
                runCatching { dismissButtons.onFirst().performClick() }
            }
            onNodeWithText(StateR.string.toast_image_capture_success).isNotDisplayed()
        }
    }
}
