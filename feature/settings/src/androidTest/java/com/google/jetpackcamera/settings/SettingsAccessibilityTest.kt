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
package com.google.jetpackcamera.settings

import android.Manifest
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.MultiplePermissionsState
import com.google.accompanist.permissions.PermissionState
import com.google.accompanist.permissions.PermissionStatus
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResult.AccessibilityCheckResultType
import com.google.android.apps.common.testing.accessibility.framework.integrations.espresso.AccessibilityValidator
import com.google.jetpackcamera.core.location.testing.FakeLocationProvider
import com.google.jetpackcamera.settings.model.TYPICAL_SYSTEM_CONSTRAINTS
import com.google.jetpackcamera.settings.testing.FakeConstraintsRepository
import com.google.jetpackcamera.settings.testing.FakeSettingsDataSource
import com.google.jetpackcamera.settings.ui.BTN_OPEN_BUILD_INFO_TAG
import com.google.jetpackcamera.settings.ui.BTN_OPEN_DIALOG_SETTING_ASPECT_RATIO_TAG
import com.google.jetpackcamera.settings.ui.BTN_OPEN_DIALOG_SETTING_DARK_MODE_TAG
import com.google.jetpackcamera.settings.ui.CLOSE_BUTTON
import com.google.jetpackcamera.settings.ui.CONTAINER_BUILD_INFO_PAGE_TAG
import com.google.jetpackcamera.settings.ui.DIALOG_LOCATION_PERMISSION_RATIONALE_TAG
import com.google.jetpackcamera.settings.ui.PreviewBuildInfo
import com.google.jetpackcamera.settings.ui.theme.SettingsPreviewTheme
import java.util.Optional
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@SdkSuppress(minSdkVersion = 34)
@OptIn(ExperimentalPermissionsApi::class)
@RunWith(AndroidJUnit4::class)
class SettingsAccessibilityTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        composeTestRule.enableAccessibilityChecks(
            AccessibilityValidator()
                .setRunChecksFromRootView(true)
                .setThrowExceptionFor(AccessibilityCheckResultType.ERROR)
        )
    }

    private fun createSettingsViewModel(): SettingsViewModel {
        val settingsRepository = LocalSettingsRepository(
            settingsDataSource = FakeSettingsDataSource()
        )
        val constraintsRepository = FakeConstraintsRepository(TYPICAL_SYSTEM_CONSTRAINTS)
        return SettingsViewModel(
            settingsRepository,
            constraintsRepository,
            Optional.of(FakeLocationProvider())
        )
    }

    @Test
    fun settingsScreen_andPopupDialogs_meetAccessibilityChecks() {
        val viewModel = createSettingsViewModel()
        val buildInfo = PreviewBuildInfo.gitHubCi
        val buildInfoPageStatus = mutableStateOf(false)
        val grantedPermissions = FakeMultiplePermissionsState(
            permissions = listOf(
                FakePermissionState(Manifest.permission.CAMERA, PermissionStatus.Granted),
                FakePermissionState(Manifest.permission.RECORD_AUDIO, PermissionStatus.Granted),
                FakePermissionState(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    PermissionStatus.Granted
                ),
                FakePermissionState(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    PermissionStatus.Granted
                )
            ),
            allPermissionsGranted = true
        )
        val grantedLocationPermissions = FakeMultiplePermissionsState(
            permissions = listOf(
                FakePermissionState(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    PermissionStatus.Granted
                ),
                FakePermissionState(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    PermissionStatus.Granted
                )
            ),
            allPermissionsGranted = true
        )

        composeTestRule.setContent {
            SettingsPreviewTheme {
                SettingsScreen(
                    buildInfo = buildInfo,
                    onNavigateBack = {},
                    viewModel = viewModel,
                    onOpenAppSettings = {},
                    permissionStates = grantedPermissions,
                    buildInfoPageStatus = buildInfoPageStatus,
                    appSettingsSlot = {
                        DefaultAppSettings(
                            buildInfo = buildInfo,
                            viewModel = viewModel,
                            rememberLocationPermissionsState = { grantedLocationPermissions },
                            onOpenAppSettings = {},
                            onOpenBuildInfo = { buildInfoPageStatus.value = true }
                        )
                    }
                )
            }
        }

        composeTestRule.waitUntil(5_000) {
            viewModel.settingsUiState.value is SettingsUiState.Enabled
        }

        // Check main Settings screen list (top bar back button, switch rows, dialog rows)
        composeTestRule.onRoot().tryPerformAccessibilityChecks()

        // Open Aspect Ratio popup dialog and verify radio rows + Close button
        composeTestRule.onNodeWithTag(BTN_OPEN_DIALOG_SETTING_ASPECT_RATIO_TAG)
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag(CLOSE_BUTTON).assertIsDisplayed()
        composeTestRule.onRoot().tryPerformAccessibilityChecks()
        composeTestRule.onNodeWithTag(CLOSE_BUTTON).performClick()

        // Scroll down to App Settings, open Dark Mode popup dialog, and verify
        composeTestRule.onNodeWithTag(BTN_OPEN_DIALOG_SETTING_DARK_MODE_TAG)
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag(CLOSE_BUTTON).assertIsDisplayed()
        composeTestRule.onRoot().tryPerformAccessibilityChecks()
        composeTestRule.onNodeWithTag(CLOSE_BUTTON).performClick()

        // Open the build information page from the Version row and verify its rows and actions
        composeTestRule.onNodeWithTag(BTN_OPEN_BUILD_INFO_TAG)
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag(CONTAINER_BUILD_INFO_PAGE_TAG).assertIsDisplayed()
        composeTestRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun locationPermissionRationaleDialog_meetsAccessibilityChecks() {
        composeTestRule.setContent {
            SettingsPreviewTheme {
                LocationPermissionRationaleDialog(
                    onConfirm = {},
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithTag(DIALOG_LOCATION_PERMISSION_RATIONALE_TAG).assertIsDisplayed()
        composeTestRule.onRoot().tryPerformAccessibilityChecks()
    }
}

@OptIn(ExperimentalPermissionsApi::class)
private class FakeMultiplePermissionsState(
    override val permissions: List<PermissionState>,
    override val allPermissionsGranted: Boolean = false,
    override val revokedPermissions: List<PermissionState> = emptyList(),
    override val shouldShowRationale: Boolean = false
) : MultiplePermissionsState {
    override fun launchMultiplePermissionRequest() {}
}

@OptIn(ExperimentalPermissionsApi::class)
private class FakePermissionState(
    override val permission: String,
    status: PermissionStatus
) : PermissionState {
    override var status: PermissionStatus by mutableStateOf(status)
    override fun launchPermissionRequest() {}
}
