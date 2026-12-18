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

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.google.common.truth.Truth.assertWithMessage
import com.google.jetpackcamera.ui.components.capture.CAPTURE_BUTTON
import com.google.jetpackcamera.ui.components.capture.FLIP_CAMERA_BUTTON
import com.google.jetpackcamera.ui.components.capture.QUICK_SETTINGS_BOTTOM_SHEET
import com.google.jetpackcamera.ui.components.capture.QUICK_SETTINGS_DRAG_HANDLE
import com.google.jetpackcamera.ui.components.capture.QUICK_SETTINGS_DROP_DOWN
import com.google.jetpackcamera.ui.components.capture.QUICK_SETTINGS_SCRIM
import com.google.jetpackcamera.ui.debug.DEBUG_OVERLAY_BUTTON
import com.google.jetpackcamera.ui.debug.DEBUG_OVERLAY_SET_ZOOM_RATIO_BUTTON
import com.google.jetpackcamera.ui.debug.DEBUG_OVERLAY_SET_ZOOM_RATIO_SET_BUTTON
import com.google.jetpackcamera.ui.debug.DEBUG_OVERLAY_SET_ZOOM_RATIO_TEXT_FIELD
import com.google.jetpackcamera.utils.APP_START_TIMEOUT_MILLIS
import com.google.jetpackcamera.utils.DEFAULT_TIMEOUT_MILLIS
import com.google.jetpackcamera.utils.TEST_REQUIRED_PERMISSIONS
import com.google.jetpackcamera.utils.debugExtra
import com.google.jetpackcamera.utils.hasFrontAndBackCameras
import com.google.jetpackcamera.utils.runMainActivityScenarioTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExternalAutomationCompatibilityTest {

    @get:Rule
    val permissionsRule: GrantPermissionRule =
        GrantPermissionRule.grant(*(TEST_REQUIRED_PERMISSIONS).toTypedArray())

    private lateinit var device: UiDevice

    @Before
    fun setUp() {
        device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    }

    @After
    fun tearDown() {
        device.pressBack()
        device.pressHome()
    }

    @Test
    fun verifyUiAutomator_canFindCaptureControls() {
        runMainActivityScenarioTest {
            // Wait for the capture button to become enabled so JCA exits the loading skeleton
            val captureButton =
                device.wait(
                    Until.findObject(By.res(CAPTURE_BUTTON).enabled(true)),
                    APP_START_TIMEOUT_MILLIS
                )
            assertWithMessage("Enabled capture button not found by UI Automator via Resource ID")
                .that(captureButton)
                .isNotNull()

            if (hasFrontAndBackCameras()) {
                // Verify flip camera button is visible via Resource ID
                val flipButton = device.findObject(By.res(FLIP_CAMERA_BUTTON))
                assertWithMessage("Flip camera button not found by UI Automator via Resource ID")
                    .that(flipButton)
                    .isNotNull()
            } else {
                val flipButton = device.findObject(By.res(FLIP_CAMERA_BUTTON))
                assertWithMessage(
                    "Flip camera button should not be present on single-camera devices"
                )
                    .that(flipButton)
                    .isNull()
            }
        }
    }

    @Test
    fun verifyUiAutomator_canFindDebugOverlayControls() {
        runMainActivityScenarioTest(debugExtra) {
            // Verify debug overlay button is visible via Resource ID
            val debugButton = device.wait(
                Until.findObject(By.res(DEBUG_OVERLAY_BUTTON)),
                APP_START_TIMEOUT_MILLIS
            )
            assertWithMessage("Debug overlay button not found by UI Automator via Resource ID")
                .that(debugButton)
                .isNotNull()
        }
    }

    @Test
    fun verifyUiAutomator_canFindDebugZoomDialogControls() {
        runMainActivityScenarioTest(debugExtra) {
            // Open debug menu using UI Automator
            val debugButton = device.wait(
                Until.findObject(By.res(DEBUG_OVERLAY_BUTTON)),
                APP_START_TIMEOUT_MILLIS
            )
            assertWithMessage("Debug overlay button not found").that(debugButton).isNotNull()
            debugButton.click()

            // Click "Set Zoom Ratio" button using UI Automator
            val setZoomButton = device.wait(
                Until.findObject(By.res(DEBUG_OVERLAY_SET_ZOOM_RATIO_BUTTON)),
                DEFAULT_TIMEOUT_MILLIS
            )
            assertWithMessage("Set Zoom Ratio button not found").that(setZoomButton).isNotNull()
            setZoomButton.click()

            // Verify the zoom dialog text field is visible to UI Automator
            val textField = device.wait(
                Until.findObject(By.res(DEBUG_OVERLAY_SET_ZOOM_RATIO_TEXT_FIELD)),
                DEFAULT_TIMEOUT_MILLIS
            )
            assertWithMessage(
                "Zoom text field not found by UI Automator"
            ).that(textField).isNotNull()

            // Verify the confirm button is visible to UI Automator
            val confirmButton = device.findObject(By.res(DEBUG_OVERLAY_SET_ZOOM_RATIO_SET_BUTTON))
            assertWithMessage(
                "Confirm button not found by UI Automator"
            ).that(confirmButton).isNotNull()
        }
    }

    @Test
    fun verifyUiAutomator_afterDismissingQuickSettings_canFindDebugAndCaptureControls() {
        runMainActivityScenarioTest(debugExtra) {
            val captureButton = device.wait(
                Until.findObject(By.res(CAPTURE_BUTTON).enabled(true)),
                APP_START_TIMEOUT_MILLIS
            )
            assertWithMessage("Enabled capture button not found").that(captureButton).isNotNull()

            val quickSettingsButton = device.wait(
                Until.findObject(By.res(QUICK_SETTINGS_DROP_DOWN)),
                DEFAULT_TIMEOUT_MILLIS
            )
            assertWithMessage("Quick settings button not found")
                .that(quickSettingsButton)
                .isNotNull()
            quickSettingsButton.click()

            val quickSettingsContent = device.wait(
                Until.findObject(By.res(QUICK_SETTINGS_BOTTOM_SHEET)),
                DEFAULT_TIMEOUT_MILLIS
            )
            assertWithMessage("Quick settings content not found after opening")
                .that(quickSettingsContent)
                .isNotNull()

            // Dismiss via the in-hierarchy drag handle without pressBack or clearCache
            val dismissTarget = device.wait(
                Until.findObject(By.res(QUICK_SETTINGS_DRAG_HANDLE)),
                DEFAULT_TIMEOUT_MILLIS
            )
            assertWithMessage("Quick settings drag handle not found")
                .that(dismissTarget)
                .isNotNull()
            dismissTarget.click()

            val scrimGone = device.wait(
                Until.gone(By.res(QUICK_SETTINGS_SCRIM)),
                DEFAULT_TIMEOUT_MILLIS
            )
            assertWithMessage("Quick settings scrim remained visible to UI Automator after dismiss")
                .that(scrimGone)
                .isTrue()

            val debugButton = device.wait(
                Until.findObject(By.res(DEBUG_OVERLAY_BUTTON)),
                DEFAULT_TIMEOUT_MILLIS
            )
            assertWithMessage(
                "Debug overlay button not found by UI Automator after dismissing Quick Settings"
            ).that(debugButton).isNotNull()

            val captureButtonAfterDismiss = device.wait(
                Until.findObject(By.res(CAPTURE_BUTTON)),
                DEFAULT_TIMEOUT_MILLIS
            )
            assertWithMessage(
                "Capture button not found by UI Automator after dismissing Quick Settings"
            ).that(captureButtonAfterDismiss).isNotNull()

            debugButton.click()
            val setZoomButton = device.wait(
                Until.findObject(By.res(DEBUG_OVERLAY_SET_ZOOM_RATIO_BUTTON)),
                DEFAULT_TIMEOUT_MILLIS
            )
            assertWithMessage(
                "Set Zoom Ratio button not found after reopening debug overlay post-Quick Settings"
            ).that(setZoomButton).isNotNull()
        }
    }
}
