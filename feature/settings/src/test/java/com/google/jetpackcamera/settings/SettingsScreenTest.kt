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
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.MultiplePermissionsState
import com.google.accompanist.permissions.PermissionState
import com.google.accompanist.permissions.PermissionStatus
import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.core.location.testing.FakeLocationProvider
import com.google.jetpackcamera.model.AspectRatio
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.model.CaptureSubModeDescriptor
import com.google.jetpackcamera.model.CaptureSubModeId
import com.google.jetpackcamera.settings.model.CameraSystemConstraints
import com.google.jetpackcamera.settings.model.TYPICAL_SYSTEM_CONSTRAINTS
import com.google.jetpackcamera.settings.testing.FakeConstraintsRepository
import com.google.jetpackcamera.settings.testing.FakeSettingsDataSource
import com.google.jetpackcamera.settings.ui.AspectRatioSetting
import com.google.jetpackcamera.settings.ui.BACK_BUTTON
import com.google.jetpackcamera.settings.ui.BTN_DIALOG_ASPECT_RATIO_OPTION_1_1_TAG
import com.google.jetpackcamera.settings.ui.BTN_DIALOG_ASPECT_RATIO_OPTION_3_4_TAG
import com.google.jetpackcamera.settings.ui.BTN_DIALOG_ASPECT_RATIO_OPTION_9_16_TAG
import com.google.jetpackcamera.settings.ui.BTN_LOCATION_PERMISSION_DIALOG_CANCEL_TAG
import com.google.jetpackcamera.settings.ui.BTN_LOCATION_PERMISSION_DIALOG_CONFIRM_TAG
import com.google.jetpackcamera.settings.ui.BTN_OPEN_BUILD_INFO_TAG
import com.google.jetpackcamera.settings.ui.BTN_OPEN_DIALOG_SETTING_ASPECT_RATIO_TAG
import com.google.jetpackcamera.settings.ui.BTN_SWITCH_SETTING_DEFAULT_CAPTURE_SUB_MODE_TAG
import com.google.jetpackcamera.settings.ui.BTN_SWITCH_SETTING_LOCATION_TAG
import com.google.jetpackcamera.settings.ui.BTN_SWITCH_SETTING_MIRROR_FRONT_CAMERA_TAG
import com.google.jetpackcamera.settings.ui.CONTAINER_BUILD_INFO_PAGE_TAG
import com.google.jetpackcamera.settings.ui.DIALOG_LOCATION_PERMISSION_RATIONALE_TAG
import com.google.jetpackcamera.settings.ui.LocationSetting
import com.google.jetpackcamera.settings.ui.PreviewBuildInfo
import com.google.jetpackcamera.settings.ui.SETTINGS_TITLE
import java.util.Optional
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalPermissionsApi::class)
@RunWith(RobolectricTestRunner::class)
class SettingsScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun createSettingsViewModel(
        systemConstraints: CameraSystemConstraints = TYPICAL_SYSTEM_CONSTRAINTS
    ): SettingsViewModel {
        val settingsRepository = LocalSettingsRepository(
            settingsDataSource = FakeSettingsDataSource()
        )
        val constraintsRepository = FakeConstraintsRepository(systemConstraints)
        return SettingsViewModel(
            settingsRepository,
            constraintsRepository,
            Optional.of(FakeLocationProvider())
        )
    }

    private fun locationPermissionStates(
        status: PermissionStatus,
        onLaunch: () -> Unit = {}
    ): MultiplePermissionsState = FakeMultiplePermissionsState(
        permissions = listOf(
            FakePermissionState(Manifest.permission.ACCESS_FINE_LOCATION, status),
            FakePermissionState(Manifest.permission.ACCESS_COARSE_LOCATION, status)
        ),
        onLaunch = onLaunch
    )

    // Result callback passed by DefaultAppSettings when it creates the location permission state.
    private var locationPermissionsResult: (Map<String, Boolean>) -> Unit = {}

    private fun setAppSettingsContent(
        locationPermissionStates: MultiplePermissionsState,
        settingsViewModel: SettingsViewModel = createSettingsViewModel(),
        onOpenAppSettings: () -> Unit = {}
    ) {
        composeTestRule.setContent {
            // DefaultAppSettings emits sibling rows, so it needs a layout parent.
            Column {
                DefaultAppSettings(
                    buildInfo = PreviewBuildInfo.gitHubCi,
                    viewModel = settingsViewModel,
                    rememberLocationPermissionsState = { onPermissionsResult ->
                        locationPermissionsResult = onPermissionsResult
                        locationPermissionStates
                    },
                    onOpenAppSettings = onOpenAppSettings
                )
            }
        }
        composeTestRule.waitUntil(5_000) {
            settingsViewModel.settingsUiState.value is SettingsUiState.Enabled
        }
    }

    /**
     * Returns a location permission state whose request sets both permissions to [statusAfter] and
     * then reports a denied result, as the platform does when a request ends without a grant.
     */
    private fun deniedLocationRequest(
        statusBefore: PermissionStatus,
        statusAfter: PermissionStatus,
        onLaunch: () -> Unit = {}
    ): MultiplePermissionsState {
        val fine = FakePermissionState(Manifest.permission.ACCESS_FINE_LOCATION, statusBefore)
        val coarse = FakePermissionState(Manifest.permission.ACCESS_COARSE_LOCATION, statusBefore)
        return FakeMultiplePermissionsState(
            permissions = listOf(fine, coarse),
            onLaunch = {
                onLaunch()
                fine.status = statusAfter
                coarse.status = statusAfter
                locationPermissionsResult(
                    mapOf(fine.permission to false, coarse.permission to false)
                )
            }
        )
    }

    private fun clickLocationSwitch() {
        composeTestRule.onNodeWithTag(BTN_SWITCH_SETTING_LOCATION_TAG).performClick()
    }

    @Test
    fun locationPermanentlyDenied_secondToggle_showsRationaleDialogThatOpensSettings() {
        var launchCount = 0
        var openAppSettingsCalled = false
        setAppSettingsContent(
            locationPermissionStates = locationPermissionStates(
                status = PermissionStatus.Denied(shouldShowRationale = false),
                onLaunch = { launchCount++ }
            ),
            onOpenAppSettings = { openAppSettingsCalled = true }
        )

        // First toggle requests the permission.
        clickLocationSwitch()
        assertThat(launchCount).isEqualTo(1)

        // The system no longer prompts after a denial, so the second toggle shows the dialog.
        clickLocationSwitch()
        assertThat(launchCount).isEqualTo(1)
        composeTestRule.onNodeWithTag(DIALOG_LOCATION_PERMISSION_RATIONALE_TAG).assertIsDisplayed()

        composeTestRule.onNodeWithTag(BTN_LOCATION_PERMISSION_DIALOG_CONFIRM_TAG).performClick()
        assertThat(openAppSettingsCalled).isTrue()
    }

    @Test
    fun locationPermanentlyDenied_requestEndsWithoutPrompt_showsRationaleDialogOnFirstToggle() {
        var launchCount = 0
        setAppSettingsContent(
            locationPermissionStates = deniedLocationRequest(
                statusBefore = PermissionStatus.Denied(shouldShowRationale = false),
                statusAfter = PermissionStatus.Denied(shouldShowRationale = false),
                onLaunch = { launchCount++ }
            )
        )

        clickLocationSwitch()

        assertThat(launchCount).isEqualTo(1)
        composeTestRule.onNodeWithTag(DIALOG_LOCATION_PERMISSION_RATIONALE_TAG).assertIsDisplayed()
    }

    @Test
    fun locationDeniedForFirstTime_doesNotShowRationaleDialog() {
        setAppSettingsContent(
            locationPermissionStates = deniedLocationRequest(
                statusBefore = PermissionStatus.Denied(shouldShowRationale = false),
                statusAfter = PermissionStatus.Denied(shouldShowRationale = true)
            )
        )

        clickLocationSwitch()

        composeTestRule.onNodeWithTag(DIALOG_LOCATION_PERMISSION_RATIONALE_TAG).assertDoesNotExist()
    }

    @Test
    fun locationDeniedAfterRationale_doesNotShowRationaleDialog() {
        setAppSettingsContent(
            locationPermissionStates = deniedLocationRequest(
                statusBefore = PermissionStatus.Denied(shouldShowRationale = true),
                statusAfter = PermissionStatus.Denied(shouldShowRationale = false)
            )
        )

        clickLocationSwitch()

        composeTestRule.onNodeWithTag(DIALOG_LOCATION_PERMISSION_RATIONALE_TAG).assertDoesNotExist()
    }

    @Test
    fun locationPermissionGranted_isReportedToViewModel() {
        val settingsViewModel = createSettingsViewModel()
        setAppSettingsContent(
            locationPermissionStates = locationPermissionStates(status = PermissionStatus.Granted),
            settingsViewModel = settingsViewModel
        )

        composeTestRule.waitUntil(5_000) {
            (settingsViewModel.settingsUiState.value as? SettingsUiState.Enabled)
                ?.locationUiState is LocationUiState.Enabled
        }
    }

    @Test
    fun updateGrantedPermissions_leavesPermissionsOutsideTheUpdateUnchanged() {
        val settingsViewModel = createSettingsViewModel()
        setAppSettingsContent(
            locationPermissionStates = locationPermissionStates(status = PermissionStatus.Granted),
            settingsViewModel = settingsViewModel
        )
        settingsViewModel.setGrantedPermissions(mutableSetOf(Manifest.permission.RECORD_AUDIO))

        settingsViewModel.updateGrantedPermissions(
            locationPermissionStates(status = PermissionStatus.Granted)
        )

        composeTestRule.waitForIdle()
        val state = settingsViewModel.settingsUiState.value as SettingsUiState.Enabled
        assertThat(state.locationUiState).isInstanceOf(LocationUiState.Enabled::class.java)
        assertThat(state.audioUiState).isInstanceOf(AudioUiState.Enabled::class.java)
    }

    @Test
    fun locationRationaleDialog_cancel_dismissesWithoutOpeningSettings() {
        var openAppSettingsCalled = false
        setAppSettingsContent(
            locationPermissionStates = locationPermissionStates(
                status = PermissionStatus.Denied(shouldShowRationale = false)
            ),
            onOpenAppSettings = { openAppSettingsCalled = true }
        )

        clickLocationSwitch()
        clickLocationSwitch()
        composeTestRule.onNodeWithTag(BTN_LOCATION_PERMISSION_DIALOG_CANCEL_TAG).performClick()

        composeTestRule.onNodeWithTag(DIALOG_LOCATION_PERMISSION_RATIONALE_TAG).assertDoesNotExist()
        assertThat(openAppSettingsCalled).isFalse()
    }

    @Test
    fun locationRationaleAvailable_toggle_requestsPermissionAgain() {
        var launchCount = 0
        setAppSettingsContent(
            locationPermissionStates = locationPermissionStates(
                status = PermissionStatus.Denied(shouldShowRationale = true),
                onLaunch = { launchCount++ }
            )
        )

        clickLocationSwitch()
        clickLocationSwitch()

        assertThat(launchCount).isEqualTo(2)
        composeTestRule.onNodeWithTag(DIALOG_LOCATION_PERMISSION_RATIONALE_TAG).assertDoesNotExist()
    }

    @Test
    fun locationPermissionGranted_toggle_doesNotRequestOrShowDialog() {
        var launchCount = 0
        setAppSettingsContent(
            locationPermissionStates = locationPermissionStates(
                status = PermissionStatus.Granted,
                onLaunch = { launchCount++ }
            )
        )

        clickLocationSwitch()

        assertThat(launchCount).isEqualTo(0)
        composeTestRule.onNodeWithTag(DIALOG_LOCATION_PERMISSION_RATIONALE_TAG).assertDoesNotExist()
    }

    @Test
    fun locationPermissionDenied_toggle_thenGrant_enablesLocationSetting() {
        val settingsViewModel = createSettingsViewModel()
        val fine = FakePermissionState(
            Manifest.permission.ACCESS_FINE_LOCATION,
            PermissionStatus.Denied(shouldShowRationale = false)
        )
        val coarse = FakePermissionState(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            PermissionStatus.Denied(shouldShowRationale = false)
        )
        val permissionStates = FakeMultiplePermissionsState(
            permissions = listOf(fine, coarse),
            onLaunch = {
                fine.status = PermissionStatus.Granted
                coarse.status = PermissionStatus.Granted
                locationPermissionsResult(
                    mapOf(fine.permission to true, coarse.permission to true)
                )
            }
        )
        setAppSettingsContent(
            locationPermissionStates = permissionStates,
            settingsViewModel = settingsViewModel
        )

        clickLocationSwitch()

        composeTestRule.waitUntil(5_000) {
            (settingsViewModel.settingsUiState.value as? SettingsUiState.Enabled)
                ?.locationUiState is LocationUiState.Enabled.On
        }
    }

    @Test
    fun locationSetting_whenHidden_isNotDisplayed() {
        composeTestRule.setContent {
            LocationSetting(
                locationUiState = LocationUiState.Hidden,
                onLocationToggled = {}
            )
        }

        composeTestRule.onNodeWithTag(BTN_SWITCH_SETTING_LOCATION_TAG).assertDoesNotExist()
    }

    @Test
    fun aspectRatioSetting_displaysOptionsInOrderAndInvokesCallback() {
        val selectedRatios = mutableListOf<AspectRatio>()
        composeTestRule.setContent {
            AspectRatioSetting(
                aspectRatioUiState = AspectRatioUiState.Enabled(AspectRatio.THREE_FOUR),
                setAspectRatio = { selectedRatios.add(it) }
            )
        }

        composeTestRule.onNodeWithTag(BTN_OPEN_DIALOG_SETTING_ASPECT_RATIO_TAG).performClick()

        val node34 = composeTestRule.onNodeWithTag(BTN_DIALOG_ASPECT_RATIO_OPTION_3_4_TAG)
            .assertIsDisplayed()
        val node11 = composeTestRule.onNodeWithTag(BTN_DIALOG_ASPECT_RATIO_OPTION_1_1_TAG)
            .assertIsDisplayed()
        val node916 = composeTestRule.onNodeWithTag(BTN_DIALOG_ASPECT_RATIO_OPTION_9_16_TAG)
            .assertIsDisplayed()

        val top34 = node34.fetchSemanticsNode().boundsInRoot.top
        val top11 = node11.fetchSemanticsNode().boundsInRoot.top
        val top916 = node916.fetchSemanticsNode().boundsInRoot.top
        assertThat(top34).isLessThan(top11)
        assertThat(top11).isLessThan(top916)

        node34.performClick()
        node11.performClick()
        node916.performClick()

        assertThat(selectedRatios).containsExactly(
            AspectRatio.THREE_FOUR,
            AspectRatio.ONE_ONE,
            AspectRatio.NINE_SIXTEEN
        ).inOrder()
    }

    @Test
    fun settingsScreen_versionRow_opensAndClosesBuildInfoPage() {
        val settingsViewModel = createSettingsViewModel()
        composeTestRule.setContent {
            SettingsScreen(
                onNavigateBack = {},
                viewModel = settingsViewModel,
                buildInfo = PreviewBuildInfo.gitHubCi
            )
        }
        composeTestRule.waitUntil(5_000) {
            settingsViewModel.settingsUiState.value is SettingsUiState.Enabled
        }

        composeTestRule.onNodeWithTag(BTN_OPEN_BUILD_INFO_TAG).performScrollTo().performClick()
        composeTestRule.onNodeWithTag(CONTAINER_BUILD_INFO_PAGE_TAG).assertIsDisplayed()

        composeTestRule.onNodeWithTag(BACK_BUTTON).performClick()
        composeTestRule.onNodeWithTag(CONTAINER_BUILD_INFO_PAGE_TAG).assertDoesNotExist()
        // The settings list keeps its scroll position, so the row is still on screen.
        composeTestRule.onNodeWithTag(BTN_OPEN_BUILD_INFO_TAG).assertIsDisplayed()
    }

    @Test
    fun settingsScreen_customAppSettingsSlot_canOpenBuildInfoPage() {
        val settingsViewModel = createSettingsViewModel()
        composeTestRule.setContent {
            SettingsScreen(
                onNavigateBack = {},
                viewModel = settingsViewModel,
                buildInfo = PreviewBuildInfo.gitHubCi,
                appSettingsSlot = { openBuildInfo ->
                    Button(onClick = openBuildInfo) { Text("Custom about") }
                }
            )
        }
        composeTestRule.waitUntil(5_000) {
            settingsViewModel.settingsUiState.value is SettingsUiState.Enabled
        }

        composeTestRule.onNodeWithText("Custom about").performScrollTo().performClick()

        composeTestRule.onNodeWithTag(CONTAINER_BUILD_INFO_PAGE_TAG).assertIsDisplayed()
    }

    @Test
    fun settingsScreen_buildInfoPageBeforeBuildInfoLoads_showsLoadingIndicator() {
        val settingsViewModel = createSettingsViewModel()
        composeTestRule.setContent {
            SettingsScreen(
                onNavigateBack = {},
                viewModel = settingsViewModel,
                buildInfo = null,
                appSettingsSlot = { openBuildInfo ->
                    Button(onClick = openBuildInfo) { Text("Custom about") }
                }
            )
        }
        composeTestRule.waitUntil(5_000) {
            settingsViewModel.settingsUiState.value is SettingsUiState.Enabled
        }

        composeTestRule.onNodeWithText("Custom about").performScrollTo().performClick()

        composeTestRule.onNodeWithTag(CONTAINER_BUILD_INFO_PAGE_TAG).assertDoesNotExist()
        composeTestRule.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate))
            .assertIsDisplayed()
    }

    @Test
    fun defaultAppSettings_whileBuildInfoLoads_versionRowIsNotClickable() {
        val settingsViewModel = createSettingsViewModel()
        composeTestRule.setContent {
            Column {
                DefaultAppSettings(
                    buildInfo = null,
                    viewModel = settingsViewModel,
                    rememberLocationPermissionsState = {
                        locationPermissionStates(PermissionStatus.Granted)
                    },
                    onOpenBuildInfo = {}
                )
            }
        }
        composeTestRule.waitUntil(5_000) {
            settingsViewModel.settingsUiState.value is SettingsUiState.Enabled
        }

        composeTestRule.onNodeWithTag(BTN_OPEN_BUILD_INFO_TAG)
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
    }

    @Test
    fun settingsScreen_keepsSlotStateWhileBuildInfoPageIsShown() {
        val settingsViewModel = createSettingsViewModel()
        composeTestRule.setContent {
            SettingsScreen(
                onNavigateBack = {},
                viewModel = settingsViewModel,
                buildInfo = PreviewBuildInfo.gitHubCi,
                appSettingsSlot = { openBuildInfo ->
                    var count by rememberSaveable { mutableIntStateOf(0) }
                    Button(onClick = { count++ }) { Text("Count $count") }
                    Button(onClick = openBuildInfo) { Text("Custom about") }
                }
            )
        }
        composeTestRule.waitUntil(5_000) {
            settingsViewModel.settingsUiState.value is SettingsUiState.Enabled
        }

        composeTestRule.onNodeWithText("Count 0").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Custom about").performScrollTo().performClick()
        composeTestRule.onNodeWithTag(CONTAINER_BUILD_INFO_PAGE_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(BACK_BUTTON).performClick()

        composeTestRule.onNodeWithText("Count 1").assertExists()
    }

    @Test
    fun settingsScreen_systemBack_closesBuildInfoPageBeforeLeavingSettings() {
        val settingsViewModel = createSettingsViewModel()
        var navigatedBack = false
        var backDispatcher: OnBackPressedDispatcher? = null
        composeTestRule.setContent {
            backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            SettingsScreen(
                onNavigateBack = { navigatedBack = true },
                viewModel = settingsViewModel,
                buildInfo = PreviewBuildInfo.gitHubCi
            )
        }
        composeTestRule.waitUntil(5_000) {
            settingsViewModel.settingsUiState.value is SettingsUiState.Enabled
        }

        composeTestRule.onNodeWithTag(BTN_OPEN_BUILD_INFO_TAG).performScrollTo().performClick()
        composeTestRule.onNodeWithTag(CONTAINER_BUILD_INFO_PAGE_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SETTINGS_TITLE)
            .assert(hasAnyDescendant(hasText("Build information")))

        composeTestRule.runOnUiThread { checkNotNull(backDispatcher).onBackPressed() }

        composeTestRule.onNodeWithTag(CONTAINER_BUILD_INFO_PAGE_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(SETTINGS_TITLE)
            .assert(hasAnyDescendant(hasText("Settings")))
        assertThat(navigatedBack).isFalse()
    }

    @Test
    fun settingsScreen_defaultCaptureSubMode_hiddenWhenNoDefaultRegistered() {
        val viewModel = createSettingsViewModel()
        composeTestRule.setContent {
            SettingsScreen(
                onNavigateBack = {},
                viewModel = viewModel,
                buildInfo = PreviewBuildInfo.gitHubCi
            )
        }
        composeTestRule.waitUntil(5_000) {
            viewModel.settingsUiState.value is SettingsUiState.Enabled
        }

        composeTestRule.onNodeWithTag(BTN_SWITCH_SETTING_MIRROR_FRONT_CAMERA_TAG)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(BTN_SWITCH_SETTING_DEFAULT_CAPTURE_SUB_MODE_TAG)
            .assertDoesNotExist()
    }

    @Test
    fun settingsScreen_defaultCaptureSubMode_togglesAndShowsOffSubtitle() {
        val subModeId = CaptureSubModeId("test_default")
        val viewModel = createSettingsViewModel(
            systemConstraints = TYPICAL_SYSTEM_CONSTRAINTS.copy(
                defaultCaptureSubModes = mapOf(CaptureMode.IMAGE_ONLY to subModeId),
                captureSubModeDescriptors = mapOf(
                    subModeId to CaptureSubModeDescriptor(
                        id = subModeId,
                        parentCaptureMode = CaptureMode.IMAGE_ONLY,
                        labelResId = R.string.settings_title
                    )
                ),
                perLensConstraints = TYPICAL_SYSTEM_CONSTRAINTS.perLensConstraints.mapValues {
                    it.value.copy(supportedCaptureSubModes = setOf(subModeId))
                }
            )
        )
        composeTestRule.setContent {
            SettingsScreen(
                onNavigateBack = {},
                viewModel = viewModel,
                buildInfo = PreviewBuildInfo.gitHubCi
            )
        }
        composeTestRule.waitUntil(5_000) {
            viewModel.settingsUiState.value is SettingsUiState.Enabled
        }

        val toggle = composeTestRule.onNodeWithTag(BTN_SWITCH_SETTING_DEFAULT_CAPTURE_SUB_MODE_TAG)
        toggle.performScrollTo().assertIsDisplayed().assertIsOn()
        composeTestRule.onNodeWithText("Default to Settings Capture Mode")
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Using Settings mode for default photo capture")
            .assertIsDisplayed()

        toggle.performClick()
        composeTestRule.waitUntil(5_000) {
            (viewModel.settingsUiState.value as? SettingsUiState.Enabled)
                ?.defaultCaptureSubModeUiState == DefaultCaptureSubModeUiState.Enabled(
                isEnabled = false,
                subModeLabelResId = R.string.settings_title
            )
        }
        toggle.assertIsOff()
        composeTestRule.onNodeWithText("Not using Settings mode for default photo capture")
            .assertIsDisplayed()

        toggle.performClick()
        composeTestRule.waitUntil(5_000) {
            (viewModel.settingsUiState.value as? SettingsUiState.Enabled)
                ?.defaultCaptureSubModeUiState == DefaultCaptureSubModeUiState.Enabled(
                isEnabled = true,
                subModeLabelResId = R.string.settings_title
            )
        }
        toggle.assertIsOn()
    }
}

@OptIn(ExperimentalPermissionsApi::class)
private class FakeMultiplePermissionsState(
    override val permissions: List<PermissionState>,
    override val allPermissionsGranted: Boolean = false,
    override val revokedPermissions: List<PermissionState> = emptyList(),
    override val shouldShowRationale: Boolean = false,
    private val onLaunch: () -> Unit = {}
) : MultiplePermissionsState {
    override fun launchMultiplePermissionRequest() {
        onLaunch()
    }
}

@OptIn(ExperimentalPermissionsApi::class)
private class FakePermissionState(
    override val permission: String,
    status: PermissionStatus
) : PermissionState {
    override var status: PermissionStatus by mutableStateOf(status)

    override fun launchPermissionRequest() {}
}
