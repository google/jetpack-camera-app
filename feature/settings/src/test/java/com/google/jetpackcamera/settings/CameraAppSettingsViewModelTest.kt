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
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertAll
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isNotEnabled
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.core.location.testing.FakeLocationProvider
import com.google.jetpackcamera.model.AspectRatio
import com.google.jetpackcamera.model.CameraEffectId
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.model.CaptureSubModeDescriptor
import com.google.jetpackcamera.model.CaptureSubModeId
import com.google.jetpackcamera.model.DarkMode
import com.google.jetpackcamera.model.DynamicRange
import com.google.jetpackcamera.model.FlashMode
import com.google.jetpackcamera.model.GridType
import com.google.jetpackcamera.model.ImageOutputFormat
import com.google.jetpackcamera.model.LensFacing
import com.google.jetpackcamera.model.MirrorMode
import com.google.jetpackcamera.model.NONE_EFFECT_ID
import com.google.jetpackcamera.model.StabilizationMode
import com.google.jetpackcamera.model.TARGET_FPS_30
import com.google.jetpackcamera.model.TARGET_FPS_AUTO
import com.google.jetpackcamera.model.VideoQuality
import com.google.jetpackcamera.settings.model.CameraAppSettings
import com.google.jetpackcamera.settings.model.CameraFeaturePolicy
import com.google.jetpackcamera.settings.model.CameraSystemConstraints
import com.google.jetpackcamera.settings.model.DEFAULT_CAMERA_APP_SETTINGS
import com.google.jetpackcamera.settings.model.OptionVisibility
import com.google.jetpackcamera.settings.model.SettingConfig
import com.google.jetpackcamera.settings.model.TYPICAL_SYSTEM_CONSTRAINTS
import com.google.jetpackcamera.settings.testing.FakeConstraintsRepository
import com.google.jetpackcamera.settings.testing.FakeSettingsDataSource
import com.google.jetpackcamera.settings.testing.FakeSettingsRepository
import com.google.jetpackcamera.settings.ui.AspectRatioSetting
import com.google.jetpackcamera.settings.ui.BTN_DIALOG_GRID_TYPE_OPTION_GOLDEN_RATIO_TAG
import com.google.jetpackcamera.settings.ui.BTN_OPEN_DIALOG_SETTING_FLASH_TAG
import com.google.jetpackcamera.settings.ui.BTN_OPEN_DIALOG_SETTING_GRID_TYPE_TAG
import com.google.jetpackcamera.settings.ui.BTN_SWITCH_SETTING_DEFAULT_CAPTURE_SUB_MODE_TAG
import com.google.jetpackcamera.settings.ui.BTN_SWITCH_SETTING_MIRROR_FRONT_CAMERA_TAG
import com.google.jetpackcamera.settings.ui.DefaultCaptureSubModeSetting
import com.google.jetpackcamera.settings.ui.FlashModeSetting
import com.google.jetpackcamera.settings.ui.SingleChoiceSelector
import java.util.Optional
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private val TEST_SUB_MODE_ID = CaptureSubModeId("test_sub_mode")
private const val TEST_SUB_MODE_LABEL_RES_ID = 42
private val TEST_EFFECT_ID = CameraEffectId("test_effect")

/**
 * Constraints that support Low Light Boost, stabilization, and [TEST_EFFECT_ID], with a registered
 * capture sub-mode whose policy is [policy].
 */
private fun constraintsWithSubModePolicy(policy: CameraFeaturePolicy): CameraSystemConstraints =
    TYPICAL_SYSTEM_CONSTRAINTS.copy(
        perLensConstraints = TYPICAL_SYSTEM_CONSTRAINTS.perLensConstraints.mapValues {
            it.value.copy(
                supportedFlashModes = setOf(
                    FlashMode.OFF,
                    FlashMode.ON,
                    FlashMode.AUTO,
                    FlashMode.LOW_LIGHT_BOOST
                ),
                supportedStabilizationModes = setOf(StabilizationMode.OFF, StabilizationMode.ON),
                supportedEffects = setOf(TEST_EFFECT_ID)
            )
        },
        captureSubModeDescriptors = mapOf(
            TEST_SUB_MODE_ID to CaptureSubModeDescriptor(
                id = TEST_SUB_MODE_ID,
                parentCaptureMode = CaptureMode.VIDEO_ONLY,
                labelResId = TEST_SUB_MODE_LABEL_RES_ID
            )
        ),
        captureSubModePolicies = mapOf(TEST_SUB_MODE_ID to policy)
    )

private val HIDING_SUB_MODE_POLICY = CameraFeaturePolicy(
    flashMode = SettingConfig(
        defaultValue = FlashMode.OFF,
        visibility = OptionVisibility.from(FlashMode.OFF, FlashMode.ON, FlashMode.AUTO)
    ),
    stabilizationMode = SettingConfig(StabilizationMode.OFF, OptionVisibility.Hidden),
    targetFrameRate = SettingConfig(TARGET_FPS_AUTO, OptionVisibility.Hidden),
    cameraEffect = SettingConfig(NONE_EFFECT_ID, OptionVisibility.Hidden)
)

private fun subModeRationale(affectedSettingNameResId: Int) =
    DisabledRationale.CaptureSubModeActiveRationale(
        affectedSettingNameResId = affectedSettingNameResId,
        captureSubModeLabelResId = TEST_SUB_MODE_LABEL_RES_ID
    )

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
internal class CameraAppSettingsViewModelTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var settingsDataSource: FakeSettingsDataSource
    private lateinit var settingsViewModel: SettingsViewModel
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var constraintsRepository: FakeConstraintsRepository

    @Before
    fun setup() = runTest(StandardTestDispatcher()) {
        Dispatchers.setMain(StandardTestDispatcher())
        settingsDataSource = FakeSettingsDataSource()
        settingsRepository = LocalSettingsRepository(
            settingsDataSource = settingsDataSource
        )
        constraintsRepository = FakeConstraintsRepository(TYPICAL_SYSTEM_CONSTRAINTS)
        settingsViewModel = SettingsViewModel(
            settingsRepository,
            constraintsRepository,
            Optional.of(FakeLocationProvider())
        )
        advanceUntilIdle()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun locationSetting_whenLocationProviderNotPresent_isHidden() =
        runTest(StandardTestDispatcher()) {
            val vm = SettingsViewModel(
                settingsRepository,
                constraintsRepository,
                Optional.empty()
            )
            val uiState = vm.settingsUiState.first { it is SettingsUiState.Enabled }
            assertThat(assertIsEnabled(uiState).locationUiState).isEqualTo(LocationUiState.Hidden)
        }

    @Test
    fun getSettingsUiState() = runTest(StandardTestDispatcher()) {
        settingsViewModel.setGrantedPermissions(
            mutableSetOf(Manifest.permission.RECORD_AUDIO)
        )
        val uiState = settingsViewModel.settingsUiState.first {
            it is SettingsUiState.Enabled
        }

        assertThat(uiState).isEqualTo(
            TYPICAL_SETTINGS_UISTATE
        )
    }

    /**
     * Verifies that the settings UI state stays loading, rather than showing an empty screen,
     * until the camera system constraints become available.
     */
    @Test
    fun settingsUiState_whenConstraintsUnavailable_isLoading() = runTest(StandardTestDispatcher()) {
        val constraintsRepository = FakeConstraintsRepository()
        val customViewModel = SettingsViewModel(
            FakeSettingsRepository(),
            constraintsRepository
        )
        backgroundScope.launch { customViewModel.settingsUiState.collect {} }
        advanceUntilIdle()

        assertThat(customViewModel.settingsUiState.value).isEqualTo(SettingsUiState.Loading)

        constraintsRepository.setSystemConstraints(TYPICAL_SYSTEM_CONSTRAINTS)
        advanceUntilIdle()

        assertThat(customViewModel.settingsUiState.value)
            .isInstanceOf(SettingsUiState.Enabled::class.java)
    }

    @Test
    fun setMute_permission_granted() = runTest(StandardTestDispatcher()) {
        // permission must be granted or the setting will be disabled
        // Wait for first Enabled state
        settingsViewModel.setGrantedPermissions(
            mutableSetOf(Manifest.permission.RECORD_AUDIO)
        )
        val initialState = settingsViewModel.settingsUiState.first {
            it is SettingsUiState.Enabled
        }

        val initialAudioState = assertIsEnabled(initialState).audioUiState
        // assert that muteUiState is Enabled
        assertThat(initialAudioState).isInstanceOf(AudioUiState.Enabled.On::class.java)

        val nextAudioUiState = AudioUiState.Enabled.Mute()
        settingsViewModel.setVideoAudio(false)

        advanceUntilIdle()

        assertIsEnabled(settingsViewModel.settingsUiState.value).also {
            assertThat(it.audioUiState).isEqualTo(nextAudioUiState)
        }
    }

    @Test
    fun setMute_permission_not_granted() = runTest(StandardTestDispatcher()) {
        // Wait for first Enabled state
        val initialState = settingsViewModel.settingsUiState.first {
            it is SettingsUiState.Enabled
        }

        val initialAudioState = assertIsEnabled(initialState).audioUiState
        // assert that muteUiState is disabled
        assertThat(initialAudioState).isNotInstanceOf(AudioUiState.Enabled::class.java)

        settingsViewModel.setVideoAudio(false)

        advanceUntilIdle()

        // ensure still disabled
        assertIsEnabled(settingsViewModel.settingsUiState.value).also {
            assertThat(it.audioUiState).isNotInstanceOf(AudioUiState.Enabled::class.java)
        }
    }

    @Test
    fun setLocation_permission_granted() = runTest(StandardTestDispatcher()) {
        // Wait for first Enabled state
        settingsViewModel.setGrantedPermissions(
            mutableSetOf(Manifest.permission.ACCESS_FINE_LOCATION)
        )
        val initialState = settingsViewModel.settingsUiState.first {
            it is SettingsUiState.Enabled
        }

        val initialLocationState = assertIsEnabled(initialState).locationUiState
        // assert that locationUiState is Enabled.Off
        assertThat(initialLocationState).isInstanceOf(LocationUiState.Enabled.Off::class.java)

        val nextLocationUiState = LocationUiState.Enabled.On
        settingsViewModel.setLocationEnabled(true)

        advanceUntilIdle()

        assertIsEnabled(settingsViewModel.settingsUiState.value).also {
            assertThat(it.locationUiState).isEqualTo(nextLocationUiState)
        }
    }

    @Test
    fun setLocation_permission_not_granted() = runTest(StandardTestDispatcher()) {
        // Wait for first Enabled state
        val initialState = settingsViewModel.settingsUiState.first {
            it is SettingsUiState.Enabled
        }

        val initialLocationState = assertIsEnabled(initialState).locationUiState
        // assert that locationUiState is disabled
        assertThat(initialLocationState).isNotInstanceOf(LocationUiState.Enabled::class.java)

        settingsViewModel.setLocationEnabled(true)

        advanceUntilIdle()

        // ensure still disabled
        assertIsEnabled(settingsViewModel.settingsUiState.value).also {
            assertThat(it.locationUiState).isNotInstanceOf(LocationUiState.Enabled::class.java)
        }
    }

    @Test
    fun setLocation_coarsePermissionOnly_granted() = runTest(StandardTestDispatcher()) {
        settingsViewModel.setGrantedPermissions(
            mutableSetOf(Manifest.permission.ACCESS_COARSE_LOCATION)
        )
        advanceUntilIdle()

        val initialState = settingsViewModel.settingsUiState.first {
            it is SettingsUiState.Enabled
        }

        val initialLocationState = assertIsEnabled(initialState).locationUiState
        assertThat(initialLocationState).isInstanceOf(LocationUiState.Enabled.Off::class.java)

        settingsViewModel.setLocationEnabled(true)
        advanceUntilIdle()

        assertIsEnabled(settingsViewModel.settingsUiState.value).also {
            assertThat(it.locationUiState).isEqualTo(LocationUiState.Enabled.On)
        }
    }

    @Test
    fun locationUiState_permissionRevoked_disablesLocationUiState() =
        runTest(StandardTestDispatcher()) {
            // Start with permission granted and location enabled
            settingsViewModel.setGrantedPermissions(
                mutableSetOf(Manifest.permission.ACCESS_FINE_LOCATION)
            )
            settingsViewModel.setLocationEnabled(true)
            advanceUntilIdle()

            val stateWithPerm = assertIsEnabled(
                settingsViewModel.settingsUiState.first { it is SettingsUiState.Enabled }
            )
            assertThat(stateWithPerm.locationUiState).isEqualTo(LocationUiState.Enabled.On)

            // Revoke location permission
            settingsViewModel.setGrantedPermissions(mutableSetOf())
            advanceUntilIdle()

            val stateWithoutPerm = assertIsEnabled(settingsViewModel.settingsUiState.value)
            assertThat(stateWithoutPerm.locationUiState)
                .isInstanceOf(LocationUiState.Disabled::class.java)
            val disabledRationale =
                (stateWithoutPerm.locationUiState as LocationUiState.Disabled).disabledRationale
            assertThat(disabledRationale)
                .isInstanceOf(DisabledRationale.PermissionLocationNotGrantedRationale::class.java)
        }

    @Test
    fun setDefaultToFrontCamera() = runTest(StandardTestDispatcher()) {
        // Wait for first Enabled state
        val initialState = settingsViewModel.settingsUiState.first {
            it is SettingsUiState.Enabled
        }

        val initialCameraLensFacing =
            assertIsEnabled(initialState).lensFlipUiState.currentLensFacing
        val nextCameraLensFacing = if (initialCameraLensFacing == LensFacing.FRONT) {
            LensFacing.BACK
        } else {
            LensFacing.FRONT
        }
        settingsViewModel.setDefaultLensFacing(nextCameraLensFacing)

        advanceUntilIdle()

        assertIsEnabled(settingsViewModel.settingsUiState.value).also {
            assertThat(it.lensFlipUiState.currentLensFacing).isEqualTo(nextCameraLensFacing)
        }
    }

    @Test
    fun setMirrorMode() = runTest(StandardTestDispatcher()) {
        // Wait for first Enabled state
        val initialState = settingsViewModel.settingsUiState.first {
            it is SettingsUiState.Enabled
        }
        assertThat(assertIsEnabled(initialState).mirrorModeUiState)
            .isEqualTo(MirrorModeUiState.Enabled(MirrorMode.OFF))

        settingsViewModel.setMirrorMode(MirrorMode.ON_FRONT_ONLY)

        advanceUntilIdle()

        assertThat(assertIsEnabled(settingsViewModel.settingsUiState.value).mirrorModeUiState)
            .isEqualTo(MirrorModeUiState.Enabled(MirrorMode.ON_FRONT_ONLY))
    }

    @Test
    fun setGridType() = runTest(StandardTestDispatcher()) {
        val initialState = settingsViewModel.settingsUiState.first {
            it is SettingsUiState.Enabled
        }
        assertThat(assertIsEnabled(initialState).gridTypeUiState)
            .isEqualTo(GridTypeUiState.Enabled(GridType.NONE))

        settingsViewModel.setGridType(GridType.FOUR_BY_FOUR)

        advanceUntilIdle()

        assertThat(assertIsEnabled(settingsViewModel.settingsUiState.value).gridTypeUiState)
            .isEqualTo(GridTypeUiState.Enabled(GridType.FOUR_BY_FOUR))
    }

    @Test
    fun setDarkMode() = runTest(StandardTestDispatcher()) {
        // Wait for first Enabled state
        val initialState = settingsViewModel.settingsUiState.first {
            it is SettingsUiState.Enabled
        }

        val initialDarkMode =
            (assertIsEnabled(initialState).darkModeUiState as DarkModeUiState.Enabled)
                .currentDarkMode

        settingsViewModel.setDarkMode(DarkMode.SYSTEM)

        advanceUntilIdle()

        val newDarkMode =
            (
                assertIsEnabled(settingsViewModel.settingsUiState.value)
                    .darkModeUiState as DarkModeUiState.Enabled
                )
                .currentDarkMode

        assertThat(initialDarkMode).isEqualTo(DarkMode.DARK)
        assertThat(newDarkMode).isEqualTo(DarkMode.SYSTEM)
    }

    private fun createViewModelWithConstraints(
        systemConstraints: CameraSystemConstraints = TYPICAL_SYSTEM_CONSTRAINTS,
        defaultCaptureMode: CaptureMode = CaptureMode.VIDEO_ONLY,
        activeCaptureSubModeId: CaptureSubModeId = CaptureSubModeId.DEFAULT,
        constraintsRepository: FakeConstraintsRepository =
            FakeConstraintsRepository(systemConstraints, activeCaptureSubModeId),
        initialSettings: CameraAppSettings = DEFAULT_CAMERA_APP_SETTINGS,
        settingsDataSource: FakeSettingsDataSource = FakeSettingsDataSource(
            initialSettings.copy(captureMode = defaultCaptureMode)
        )
    ): SettingsViewModel {
        val settingsRepository = LocalSettingsRepository(
            settingsDataSource = settingsDataSource
        )
        return SettingsViewModel(
            settingsRepository,
            constraintsRepository
        ).apply {
            setGrantedPermissions(mutableSetOf(Manifest.permission.RECORD_AUDIO))
        }
    }

    /**
     * Verifies that while a capture sub-mode is active, settings that its policy hides are
     * disabled, and options that its policy excludes are disabled, with a rationale naming the
     * sub-mode.
     */
    @Test
    fun settings_whenCaptureSubModeActive_disableSettingsRestrictedByItsPolicy() =
        runTest(StandardTestDispatcher()) {
            val customViewModel = createViewModelWithConstraints(
                systemConstraints = constraintsWithSubModePolicy(HIDING_SUB_MODE_POLICY),
                activeCaptureSubModeId = TEST_SUB_MODE_ID
            )
            advanceUntilIdle()

            val enabledState = assertIsEnabled(
                customViewModel.settingsUiState.first { it is SettingsUiState.Enabled }
            )

            assertThat(enabledState.fpsUiState)
                .isEqualTo(FpsUiState.Disabled(subModeRationale(R.string.fps_rationale_prefix)))
            assertThat(enabledState.stabilizationUiState).isEqualTo(
                StabilizationUiState.Disabled(
                    subModeRationale(R.string.stabilization_rationale_prefix)
                )
            )
            assertThat(enabledState.cameraEffectUiState).isEqualTo(
                CameraEffectUiState.Disabled(
                    subModeRationale(R.string.stream_config_rationale_prefix)
                )
            )
            val flashState = enabledState.flashUiState as FlashUiState.Enabled
            assertThat(flashState.onSelectableState).isEqualTo(SingleSelectableState.Selectable)
            assertThat(flashState.autoSelectableState).isEqualTo(SingleSelectableState.Selectable)
            assertThat(flashState.lowLightSelectableState).isEqualTo(
                SingleSelectableState.Disabled(
                    subModeRationale(R.string.flash_llb_rationale_prefix)
                )
            )
        }

    /**
     * Verifies that an [OptionVisibility.Only] restriction disables only the excluded options,
     * and that options already disabled for another reason keep that reason.
     */
    @Test
    fun fps_whenCaptureSubModeAllowsOnlySomeOptions_disablesExcludedOptions() =
        runTest(StandardTestDispatcher()) {
            val policy = CameraFeaturePolicy(
                targetFrameRate = SettingConfig(
                    defaultValue = TARGET_FPS_AUTO,
                    visibility = OptionVisibility.Only(TARGET_FPS_AUTO, TARGET_FPS_30)
                )
            )
            val customViewModel = createViewModelWithSubModePolicy(policy)
            advanceUntilIdle()

            val fpsState = assertIsEnabled(
                customViewModel.settingsUiState.first { it is SettingsUiState.Enabled }
            ).fpsUiState as FpsUiState.Enabled

            assertThat(fpsState.fpsAutoState).isEqualTo(SingleSelectableState.Selectable)
            assertThat(fpsState.fpsThirtyState).isEqualTo(SingleSelectableState.Selectable)
            assertThat(fpsState.fpsFifteenState).isEqualTo(
                SingleSelectableState.Disabled(subModeRationale(R.string.fps_rationale_prefix))
            )
            // 60 fps is unsupported by the typical constraints, which stays the reason.
            val sixtyState = fpsState.fpsSixtyState as SingleSelectableState.Disabled
            assertThat(sixtyState.disabledRationale)
                .isNotInstanceOf(DisabledRationale.CaptureSubModeActiveRationale::class.java)
        }

    /**
     * Verifies that a registered sub-mode's policy only applies while that sub-mode is active.
     */
    @Test
    fun settings_whenActiveCaptureSubModeEnds_restrictionsAreRemoved() =
        runTest(StandardTestDispatcher()) {
            val constraintsRepository = FakeConstraintsRepository(
                constraintsWithSubModePolicy(HIDING_SUB_MODE_POLICY),
                TEST_SUB_MODE_ID
            )
            val customViewModel = createViewModelWithConstraints(
                constraintsRepository = constraintsRepository
            )
            advanceUntilIdle()
            assertThat(
                assertIsEnabled(
                    customViewModel.settingsUiState.first { it is SettingsUiState.Enabled }
                ).fpsUiState
            ).isInstanceOf(FpsUiState.Disabled::class.java)

            constraintsRepository.setActiveCaptureSubModeId(CaptureSubModeId.DEFAULT)
            advanceUntilIdle()

            val enabledState = assertIsEnabled(
                customViewModel.settingsUiState.first {
                    it is SettingsUiState.Enabled && it.fpsUiState is FpsUiState.Enabled
                }
            )
            assertThat(enabledState.stabilizationUiState)
                .isInstanceOf(StabilizationUiState.Enabled::class.java)
            assertThat(enabledState.cameraEffectUiState)
                .isInstanceOf(CameraEffectUiState.Enabled::class.java)
            assertThat(
                (enabledState.flashUiState as FlashUiState.Enabled).lowLightSelectableState
            ).isEqualTo(SingleSelectableState.Selectable)
        }

    /**
     * Creates a view model that supports [effects] and all video qualities, and whose active
     * capture sub-mode has [policy].
     */
    private fun createViewModelWithSubModePolicy(
        policy: CameraFeaturePolicy,
        effects: Set<CameraEffectId> = setOf(TEST_EFFECT_ID)
    ): SettingsViewModel {
        val constraints = constraintsWithSubModePolicy(policy)
        return createViewModelWithConstraints(
            systemConstraints = constraints.copy(
                perLensConstraints = constraints.perLensConstraints.mapValues {
                    it.value.copy(
                        supportedEffects = effects,
                        supportedVideoQualitiesMap = mapOf(
                            DynamicRange.SDR to listOf(
                                VideoQuality.SD,
                                VideoQuality.HD,
                                VideoQuality.FHD,
                                VideoQuality.UHD
                            )
                        )
                    )
                }
            ),
            activeCaptureSubModeId = TEST_SUB_MODE_ID
        )
    }

    @Test
    fun stabilization_whenCaptureSubModeAllowsOnlySomeOptions_disablesExcludedOptions() =
        runTest(StandardTestDispatcher()) {
            val customViewModel = createViewModelWithSubModePolicy(
                CameraFeaturePolicy(
                    stabilizationMode = SettingConfig(
                        defaultValue = StabilizationMode.OFF,
                        visibility = OptionVisibility.Only(
                            StabilizationMode.OFF,
                            StabilizationMode.AUTO
                        )
                    )
                )
            )
            advanceUntilIdle()

            val stabilizationState = assertIsEnabled(
                customViewModel.settingsUiState.first { it is SettingsUiState.Enabled }
            ).stabilizationUiState as StabilizationUiState.Enabled

            assertThat(stabilizationState.stabilizationOnState).isEqualTo(
                SingleSelectableState.Disabled(
                    subModeRationale(R.string.stabilization_rationale_prefix)
                )
            )
        }

    @Test
    fun flash_whenCaptureSubModeExcludesOnAndAuto_disablesThemWithOptionRationales() =
        runTest(StandardTestDispatcher()) {
            val customViewModel = createViewModelWithSubModePolicy(
                CameraFeaturePolicy(
                    flashMode = SettingConfig(
                        defaultValue = FlashMode.OFF,
                        visibility = OptionVisibility.Only(
                            FlashMode.OFF,
                            FlashMode.LOW_LIGHT_BOOST
                        )
                    )
                )
            )
            advanceUntilIdle()

            val flashState = assertIsEnabled(
                customViewModel.settingsUiState.first { it is SettingsUiState.Enabled }
            ).flashUiState as FlashUiState.Enabled

            assertThat(flashState.onSelectableState).isEqualTo(
                SingleSelectableState.Disabled(subModeRationale(R.string.flash_on_rationale_prefix))
            )
            assertThat(flashState.autoSelectableState).isEqualTo(
                SingleSelectableState.Disabled(
                    subModeRationale(R.string.flash_auto_rationale_prefix)
                )
            )
            assertThat(flashState.lowLightSelectableState)
                .isEqualTo(SingleSelectableState.Selectable)
        }

    @Test
    fun flash_whenCaptureSubModeHidesFlash_disablesWholeSetting() =
        runTest(StandardTestDispatcher()) {
            val customViewModel = createViewModelWithSubModePolicy(
                CameraFeaturePolicy(
                    flashMode = SettingConfig(FlashMode.OFF, OptionVisibility.Hidden)
                )
            )
            advanceUntilIdle()

            assertThat(
                assertIsEnabled(
                    customViewModel.settingsUiState.first { it is SettingsUiState.Enabled }
                ).flashUiState
            ).isEqualTo(FlashUiState.Disabled(subModeRationale(R.string.flash_rationale_prefix)))
        }

    @Test
    fun cameraEffect_whenCaptureSubModeAllowsOnlySomeEffects_offersOnlyThoseEffects() =
        runTest(StandardTestDispatcher()) {
            val otherEffect = CameraEffectId("other_effect")
            val customViewModel = createViewModelWithSubModePolicy(
                policy = CameraFeaturePolicy(
                    cameraEffect = SettingConfig(
                        defaultValue = NONE_EFFECT_ID,
                        visibility = OptionVisibility.Only(NONE_EFFECT_ID, TEST_EFFECT_ID)
                    )
                ),
                effects = setOf(TEST_EFFECT_ID, otherEffect)
            )
            advanceUntilIdle()

            val effectState = assertIsEnabled(
                customViewModel.settingsUiState.first { it is SettingsUiState.Enabled }
            ).cameraEffectUiState as CameraEffectUiState.Enabled

            assertThat(effectState.supportedEffects).containsExactly(TEST_EFFECT_ID)
        }

    /**
     * Verifies that the sub-mode isn't blamed for an effect setting that has no effects to offer
     * anyway.
     */
    @Test
    fun cameraEffect_whenNoEffectsSupported_isNotDisabledBySubMode() =
        runTest(StandardTestDispatcher()) {
            val customViewModel = createViewModelWithSubModePolicy(
                policy = CameraFeaturePolicy(
                    cameraEffect = SettingConfig(
                        defaultValue = NONE_EFFECT_ID,
                        visibility = OptionVisibility.Only(NONE_EFFECT_ID, TEST_EFFECT_ID)
                    )
                ),
                effects = emptySet()
            )
            advanceUntilIdle()

            assertThat(
                assertIsEnabled(
                    customViewModel.settingsUiState.first { it is SettingsUiState.Enabled }
                ).cameraEffectUiState
            ).isInstanceOf(CameraEffectUiState.Enabled::class.java)
        }

    /**
     * Verifies that the effect setting is disabled, naming the sub-mode, if the sub-mode permits
     * none of the supported effects.
     */
    @Test
    fun cameraEffect_whenCaptureSubModePermitsNoSupportedEffect_isDisabled() =
        runTest(StandardTestDispatcher()) {
            val customViewModel = createViewModelWithSubModePolicy(
                policy = CameraFeaturePolicy(
                    cameraEffect = SettingConfig(
                        defaultValue = NONE_EFFECT_ID,
                        visibility = OptionVisibility.Only(
                            NONE_EFFECT_ID,
                            CameraEffectId("unsupported_effect")
                        )
                    )
                ),
                effects = setOf(TEST_EFFECT_ID)
            )
            advanceUntilIdle()

            assertThat(
                assertIsEnabled(
                    customViewModel.settingsUiState.first { it is SettingsUiState.Enabled }
                ).cameraEffectUiState
            ).isEqualTo(
                CameraEffectUiState.Disabled(
                    subModeRationale(R.string.stream_config_rationale_prefix)
                )
            )
        }

    /**
     * Verifies that the effect setting is disabled if the sub-mode permits a single supported
     * effect but not [NONE_EFFECT_ID], since that leaves only one option to choose.
     */
    @Test
    fun cameraEffect_whenCaptureSubModePermitsOneEffectButNotNone_isDisabled() =
        runTest(StandardTestDispatcher()) {
            val customViewModel = createViewModelWithSubModePolicy(
                policy = CameraFeaturePolicy(
                    cameraEffect = SettingConfig(
                        defaultValue = TEST_EFFECT_ID,
                        visibility = OptionVisibility.Only(
                            TEST_EFFECT_ID,
                            CameraEffectId("unsupported_effect")
                        )
                    )
                ),
                effects = setOf(TEST_EFFECT_ID)
            )
            advanceUntilIdle()

            assertThat(
                assertIsEnabled(
                    customViewModel.settingsUiState.first { it is SettingsUiState.Enabled }
                ).cameraEffectUiState
            ).isEqualTo(
                CameraEffectUiState.Disabled(
                    subModeRationale(R.string.stream_config_rationale_prefix)
                )
            )
        }

    /**
     * Verifies that a setting the active sub-mode hides shows the sub-mode as the reason, even if
     * the setting is also disabled for another reason, since the sub-mode is what the user can
     * change.
     */
    @Test
    fun stabilization_whenUnsupportedAndHiddenBySubMode_showsSubModeRationale() =
        runTest(StandardTestDispatcher()) {
            val policy = CameraFeaturePolicy(
                stabilizationMode = SettingConfig(StabilizationMode.OFF, OptionVisibility.Hidden)
            )
            // The typical constraints support no stabilization, so it is already disabled.
            val customViewModel = createViewModelWithConstraints(
                systemConstraints = TYPICAL_SYSTEM_CONSTRAINTS.copy(
                    captureSubModeDescriptors = constraintsWithSubModePolicy(policy)
                        .captureSubModeDescriptors,
                    captureSubModePolicies = mapOf(TEST_SUB_MODE_ID to policy)
                ),
                activeCaptureSubModeId = TEST_SUB_MODE_ID
            )
            advanceUntilIdle()

            assertThat(
                assertIsEnabled(
                    customViewModel.settingsUiState.first { it is SettingsUiState.Enabled }
                ).stabilizationUiState
            ).isEqualTo(
                StabilizationUiState.Disabled(
                    subModeRationale(R.string.stabilization_rationale_prefix)
                )
            )
        }

    @Test
    fun flashSetting_whenDisabledByCaptureSubMode_showsRationale() {
        Dispatchers.resetMain()
        composeTestRule.setContent {
            FlashModeSetting(
                flashUiState = FlashUiState.Disabled(
                    DisabledRationale.CaptureSubModeActiveRationale(
                        affectedSettingNameResId = R.string.flash_rationale_prefix,
                        captureSubModeLabelResId = R.string.settings_title
                    )
                ),
                setFlashMode = {}
            )
        }

        composeTestRule.onNodeWithText("Flash is unsupported in Settings mode").assertIsDisplayed()
    }

    @Test
    fun videoQuality_whenCaptureSubModeHidesVideoQuality_disablesWholeSetting() =
        runTest(StandardTestDispatcher()) {
            val customViewModel = createViewModelWithSubModePolicy(
                CameraFeaturePolicy(
                    videoQuality = SettingConfig(VideoQuality.UNSPECIFIED, OptionVisibility.Hidden)
                )
            )
            advanceUntilIdle()

            assertThat(
                assertIsEnabled(
                    customViewModel.settingsUiState.first { it is SettingsUiState.Enabled }
                ).videoQualityUiState
            ).isEqualTo(
                VideoQualityUiState.Disabled(
                    subModeRationale(R.string.video_quality_rationale_prefix)
                )
            )
        }

    @Test
    fun videoQuality_whenCaptureSubModeAllowsOnlySomeOptions_disablesExcludedOptions() =
        runTest(StandardTestDispatcher()) {
            val customViewModel = createViewModelWithSubModePolicy(
                CameraFeaturePolicy(
                    videoQuality = SettingConfig(
                        defaultValue = VideoQuality.UNSPECIFIED,
                        visibility = OptionVisibility.Only(
                            VideoQuality.UNSPECIFIED,
                            VideoQuality.HD,
                            VideoQuality.FHD
                        )
                    )
                )
            )
            advanceUntilIdle()

            val videoQualityState = assertIsEnabled(
                customViewModel.settingsUiState.first { it is SettingsUiState.Enabled }
            ).videoQualityUiState as VideoQualityUiState.Enabled
            val subModeDisabled = SingleSelectableState.Disabled(
                subModeRationale(R.string.video_quality_rationale_prefix)
            )

            assertThat(videoQualityState.videoQualityAutoState)
                .isEqualTo(SingleSelectableState.Selectable)
            assertThat(videoQualityState.videoQualityHDState)
                .isEqualTo(SingleSelectableState.Selectable)
            assertThat(videoQualityState.videoQualityFHDState)
                .isEqualTo(SingleSelectableState.Selectable)
            assertThat(videoQualityState.videoQualitySDState).isEqualTo(subModeDisabled)
            assertThat(videoQualityState.videoQualityUHDState).isEqualTo(subModeDisabled)
        }

    @Test
    fun aspectRatio_whenCaptureSubModeHidesAspectRatio_disablesWholeSetting() =
        runTest(StandardTestDispatcher()) {
            val customViewModel = createViewModelWithSubModePolicy(
                CameraFeaturePolicy(
                    aspectRatio = SettingConfig(AspectRatio.NINE_SIXTEEN, OptionVisibility.Hidden)
                )
            )
            advanceUntilIdle()

            assertThat(
                assertIsEnabled(
                    customViewModel.settingsUiState.first { it is SettingsUiState.Enabled }
                ).aspectRatioUiState
            ).isEqualTo(
                AspectRatioUiState.Disabled(
                    subModeRationale(R.string.aspect_ratio_rationale_prefix)
                )
            )
        }

    @Test
    fun aspectRatio_whenCaptureSubModeAllowsOnlySomeOptions_disablesExcludedOptions() =
        runTest(StandardTestDispatcher()) {
            val customViewModel = createViewModelWithSubModePolicy(
                CameraFeaturePolicy(
                    aspectRatio = SettingConfig(
                        defaultValue = AspectRatio.NINE_SIXTEEN,
                        visibility = OptionVisibility.Only(
                            AspectRatio.NINE_SIXTEEN,
                            AspectRatio.THREE_FOUR
                        )
                    )
                )
            )
            advanceUntilIdle()

            val aspectRatioState = assertIsEnabled(
                customViewModel.settingsUiState.first { it is SettingsUiState.Enabled }
            ).aspectRatioUiState as AspectRatioUiState.Enabled

            assertThat(aspectRatioState.nineSixteenState)
                .isEqualTo(SingleSelectableState.Selectable)
            assertThat(aspectRatioState.threeFourState)
                .isEqualTo(SingleSelectableState.Selectable)
            assertThat(aspectRatioState.oneOneState).isEqualTo(
                SingleSelectableState.Disabled(
                    subModeRationale(R.string.aspect_ratio_rationale_prefix)
                )
            )
        }

    @Test
    fun aspectRatioSetting_whenDisabledByCaptureSubMode_showsRationale() {
        Dispatchers.resetMain()
        composeTestRule.setContent {
            AspectRatioSetting(
                aspectRatioUiState = AspectRatioUiState.Disabled(
                    DisabledRationale.CaptureSubModeActiveRationale(
                        affectedSettingNameResId = R.string.aspect_ratio_rationale_prefix,
                        captureSubModeLabelResId = R.string.settings_title
                    )
                ),
                setAspectRatio = {}
            )
        }

        composeTestRule.onNodeWithText("Aspect ratio is unsupported in Settings mode")
            .assertIsDisplayed()
    }

    @Test
    fun singleChoiceSelector_whenOptionDisabled_showsRationaleAndIsNotEnabled() {
        Dispatchers.resetMain()
        composeTestRule.setContent {
            SingleChoiceSelector(
                text = "On",
                selected = false,
                onClick = {},
                selectableState = SingleSelectableState.Disabled(
                    DisabledRationale.CaptureSubModeActiveRationale(
                        affectedSettingNameResId = R.string.flash_on_rationale_prefix,
                        captureSubModeLabelResId = R.string.settings_title
                    )
                )
            )
        }

        composeTestRule.onNodeWithText("Flash On is unsupported in Settings mode")
            .assertIsDisplayed()
        // Only the row owns selection semantics (RadioButton uses onClick = null), and it does not
        // accept input when disabled.
        composeTestRule.onAllNodes(isSelectable())
            .assertCountEquals(1)
            .assertAll(isNotEnabled())
    }

    @Test
    fun cameraEffectDisabled_whenUltraHdrEnabled() = runTest(StandardTestDispatcher()) {
        settingsDataSource.updateImageFormat(ImageOutputFormat.JPEG_ULTRA_HDR)
        advanceUntilIdle()

        val uiState = settingsViewModel.settingsUiState.first {
            it is SettingsUiState.Enabled
        }

        val cameraEffectUiState = assertIsEnabled(uiState).cameraEffectUiState
        assertThat(cameraEffectUiState).isInstanceOf(CameraEffectUiState.Disabled::class.java)
        val disabledRationale =
            (cameraEffectUiState as CameraEffectUiState.Disabled).disabledRationale
        assertThat(disabledRationale)
            .isInstanceOf(DisabledRationale.UltraHdrUnsupportedRationale::class.java)
    }

    @Test
    fun settingsScreen_defaultSlots_rendersDefaultSections() {
        Dispatchers.resetMain()
        // Create the view model after resetting the main dispatcher so that its coroutines run on
        // the main looper that the compose test rule drives.
        val viewModel = SettingsViewModel(
            settingsRepository,
            constraintsRepository,
            Optional.of(FakeLocationProvider())
        )
        composeTestRule.setContent {
            SettingsScreen(
                versionInfo = VersionInfoHolder(versionName = "1.0.0", buildType = "debug"),
                onNavigateBack = {},
                viewModel = viewModel
            )
        }
        composeTestRule.onNodeWithTag(BTN_OPEN_DIALOG_SETTING_FLASH_TAG)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun settingsScreen_mirrorFrontCameraSwitch_togglesMirrorMode() {
        Dispatchers.resetMain()
        // Create the view model after resetting the main dispatcher so that its coroutines run on
        // the main looper that the compose test rule drives.
        val viewModel = SettingsViewModel(
            settingsRepository,
            constraintsRepository,
            Optional.of(FakeLocationProvider())
        )
        composeTestRule.setContent {
            SettingsScreen(
                versionInfo = VersionInfoHolder(versionName = "1.0.0", buildType = "debug"),
                onNavigateBack = {},
                viewModel = viewModel
            )
        }
        val mirrorSwitch =
            composeTestRule.onNodeWithTag(BTN_SWITCH_SETTING_MIRROR_FRONT_CAMERA_TAG)
        mirrorSwitch.performScrollTo().assertIsOff()

        mirrorSwitch.performClick()

        composeTestRule.waitUntil(5_000) {
            (viewModel.settingsUiState.value as? SettingsUiState.Enabled)
                ?.mirrorModeUiState == MirrorModeUiState.Enabled(MirrorMode.ON_FRONT_ONLY)
        }
        mirrorSwitch.assertIsOn()
    }

    @Test
    fun settingsScreen_gridTypeDialog_selectsGridType() {
        Dispatchers.resetMain()
        // Create the view model after resetting the main dispatcher so that its coroutines run on
        // the main looper that the compose test rule drives.
        val viewModel = SettingsViewModel(
            settingsRepository,
            constraintsRepository,
            Optional.of(FakeLocationProvider())
        )
        composeTestRule.setContent {
            SettingsScreen(
                versionInfo = VersionInfoHolder(versionName = "1.0.0", buildType = "debug"),
                onNavigateBack = {},
                viewModel = viewModel
            )
        }
        composeTestRule.onNodeWithTag(BTN_OPEN_DIALOG_SETTING_GRID_TYPE_TAG)
            .performScrollTo()
            .assert(hasText("No Grid"))
            .performClick()

        composeTestRule.onNodeWithText("3 × 3").assertIsDisplayed()
        composeTestRule.onNodeWithTag(BTN_DIALOG_GRID_TYPE_OPTION_GOLDEN_RATIO_TAG).performClick()

        composeTestRule.waitUntil(5_000) {
            (viewModel.settingsUiState.value as? SettingsUiState.Enabled)
                ?.gridTypeUiState == GridTypeUiState.Enabled(GridType.GOLDEN_RATIO)
        }
        composeTestRule.onNodeWithTag(BTN_DIALOG_GRID_TYPE_OPTION_GOLDEN_RATIO_TAG)
            .assertIsSelected()
    }

    @Test
    fun settingsUiState_frontOnlyDeviceWithDefaultBackLens_fallsBackToFrontLens() =
        runTest(StandardTestDispatcher()) {
            val frontOnlyConstraints = TYPICAL_SYSTEM_CONSTRAINTS.copy(
                availableLenses = listOf(LensFacing.FRONT),
                perLensConstraints = mapOf(
                    LensFacing.FRONT to
                        TYPICAL_SYSTEM_CONSTRAINTS.perLensConstraints[LensFacing.FRONT]!!.copy(
                            supportedStabilizationModes = setOf(
                                StabilizationMode.OFF,
                                StabilizationMode.ON
                            )
                        )
                )
            )
            val customViewModel = createViewModelWithConstraints(
                systemConstraints = frontOnlyConstraints,
                initialSettings = DEFAULT_CAMERA_APP_SETTINGS.copy(
                    cameraLensFacing = LensFacing.BACK
                )
            )
            advanceUntilIdle()

            val uiState = customViewModel.settingsUiState.first { it is SettingsUiState.Enabled }
            val enabledState = assertIsEnabled(uiState)

            assertThat(enabledState.lensFlipUiState)
                .isInstanceOf(FlipLensUiState.Disabled::class.java)
            assertThat(enabledState.lensFlipUiState.currentLensFacing)
                .isEqualTo(LensFacing.FRONT)
            assertThat(enabledState.flashUiState)
                .isInstanceOf(FlashUiState.Enabled::class.java)
            assertThat(enabledState.stabilizationUiState)
                .isInstanceOf(StabilizationUiState.Enabled::class.java)
            assertThat(enabledState.fpsUiState)
                .isInstanceOf(FpsUiState.Enabled::class.java)
        }

    @Test
    fun settingsUiState_backOnlyDeviceWithDefaultFrontLens_fallsBackToBackLens() =
        runTest(StandardTestDispatcher()) {
            val backOnlyConstraints = TYPICAL_SYSTEM_CONSTRAINTS.copy(
                availableLenses = listOf(LensFacing.BACK),
                perLensConstraints = mapOf(
                    LensFacing.BACK to
                        TYPICAL_SYSTEM_CONSTRAINTS.perLensConstraints[LensFacing.BACK]!!.copy(
                            supportedStabilizationModes = setOf(
                                StabilizationMode.OFF,
                                StabilizationMode.ON
                            )
                        )
                )
            )
            val customViewModel = createViewModelWithConstraints(
                systemConstraints = backOnlyConstraints,
                initialSettings = DEFAULT_CAMERA_APP_SETTINGS.copy(
                    cameraLensFacing = LensFacing.FRONT
                )
            )
            advanceUntilIdle()

            val uiState = customViewModel.settingsUiState.first { it is SettingsUiState.Enabled }
            val enabledState = assertIsEnabled(uiState)

            assertThat(enabledState.lensFlipUiState)
                .isInstanceOf(FlipLensUiState.Disabled::class.java)
            assertThat(enabledState.lensFlipUiState.currentLensFacing)
                .isEqualTo(LensFacing.BACK)
            assertThat(enabledState.flashUiState)
                .isInstanceOf(FlashUiState.Enabled::class.java)
            assertThat(enabledState.stabilizationUiState)
                .isInstanceOf(StabilizationUiState.Enabled::class.java)
            assertThat(enabledState.fpsUiState)
                .isInstanceOf(FpsUiState.Enabled::class.java)
        }

    @Test
    fun defaultCaptureSubMode_whenSupportedOnCurrentLens_isEnabledAndToggles() =
        runTest(StandardTestDispatcher()) {
            val constraints = TYPICAL_SYSTEM_CONSTRAINTS.copy(
                defaultCaptureSubModes = mapOf(CaptureMode.IMAGE_ONLY to TEST_SUB_MODE_ID),
                captureSubModeDescriptors = mapOf(
                    TEST_SUB_MODE_ID to CaptureSubModeDescriptor(
                        id = TEST_SUB_MODE_ID,
                        parentCaptureMode = CaptureMode.IMAGE_ONLY,
                        labelResId = TEST_SUB_MODE_LABEL_RES_ID
                    )
                ),
                perLensConstraints = TYPICAL_SYSTEM_CONSTRAINTS.perLensConstraints.mapValues {
                    it.value.copy(supportedCaptureSubModes = setOf(TEST_SUB_MODE_ID))
                }
            )
            val settingsDataSource = FakeSettingsDataSource(
                DEFAULT_CAMERA_APP_SETTINGS.copy(captureMode = CaptureMode.VIDEO_ONLY)
            )
            val customViewModel = createViewModelWithConstraints(
                systemConstraints = constraints,
                settingsDataSource = settingsDataSource
            )
            backgroundScope.launch { customViewModel.settingsUiState.collect {} }
            advanceUntilIdle()

            val initialState = assertIsEnabled(
                customViewModel.settingsUiState.first { it is SettingsUiState.Enabled }
            )
            assertThat(initialState.defaultCaptureSubModeUiState).isEqualTo(
                DefaultCaptureSubModeUiState.Enabled(
                    isEnabled = true,
                    subModeLabelResId = TEST_SUB_MODE_LABEL_RES_ID
                )
            )

            customViewModel.setDefaultCaptureSubModeEnabled(false)
            advanceUntilIdle()

            val updatedState = assertIsEnabled(customViewModel.settingsUiState.value)
            assertThat(updatedState.defaultCaptureSubModeUiState).isEqualTo(
                DefaultCaptureSubModeUiState.Enabled(
                    isEnabled = false,
                    subModeLabelResId = TEST_SUB_MODE_LABEL_RES_ID
                )
            )
            assertThat(
                settingsDataSource.getCurrentDefaultCameraAppSettings()
                    .defaultCaptureSubModeSelections
            ).containsExactly(CaptureMode.IMAGE_ONLY, CaptureSubModeId.DEFAULT)

            customViewModel.setDefaultCaptureSubModeEnabled(true)
            advanceUntilIdle()

            val reEnabledState = assertIsEnabled(customViewModel.settingsUiState.value)
            assertThat(reEnabledState.defaultCaptureSubModeUiState).isEqualTo(
                DefaultCaptureSubModeUiState.Enabled(
                    isEnabled = true,
                    subModeLabelResId = TEST_SUB_MODE_LABEL_RES_ID
                )
            )
            assertThat(
                settingsDataSource.getCurrentDefaultCameraAppSettings()
                    .defaultCaptureSubModeSelections
            ).containsExactly(CaptureMode.IMAGE_ONLY, TEST_SUB_MODE_ID)
        }

    @Test
    fun defaultCaptureSubMode_whenUnsupportedByDevice_isDisabledWithDeviceRationale() =
        runTest(StandardTestDispatcher()) {
            val constraints = TYPICAL_SYSTEM_CONSTRAINTS.copy(
                defaultCaptureSubModes = mapOf(CaptureMode.IMAGE_ONLY to TEST_SUB_MODE_ID),
                captureSubModeDescriptors = mapOf(
                    TEST_SUB_MODE_ID to CaptureSubModeDescriptor(
                        id = TEST_SUB_MODE_ID,
                        parentCaptureMode = CaptureMode.IMAGE_ONLY,
                        labelResId = TEST_SUB_MODE_LABEL_RES_ID
                    )
                )
            )
            val customViewModel = createViewModelWithConstraints(systemConstraints = constraints)
            advanceUntilIdle()

            val enabledState = assertIsEnabled(
                customViewModel.settingsUiState.first { it is SettingsUiState.Enabled }
            )
            assertThat(enabledState.defaultCaptureSubModeUiState).isEqualTo(
                DefaultCaptureSubModeUiState.Disabled(
                    isEnabled = false,
                    subModeLabelResId = TEST_SUB_MODE_LABEL_RES_ID,
                    disabledRationale = DisabledRationale.DeviceUnsupportedRationale(
                        R.string.default_capture_sub_mode_rationale_prefix
                    )
                )
            )
        }

    @Test
    fun defaultCaptureSubMode_whenUnsupportedByCurrentLens_staysToggleableWithLensRationale() =
        runTest(StandardTestDispatcher()) {
            val constraints = TYPICAL_SYSTEM_CONSTRAINTS.copy(
                defaultCaptureSubModes = mapOf(CaptureMode.IMAGE_ONLY to TEST_SUB_MODE_ID),
                captureSubModeDescriptors = mapOf(
                    TEST_SUB_MODE_ID to CaptureSubModeDescriptor(
                        id = TEST_SUB_MODE_ID,
                        parentCaptureMode = CaptureMode.IMAGE_ONLY,
                        labelResId = TEST_SUB_MODE_LABEL_RES_ID
                    )
                ),
                perLensConstraints = TYPICAL_SYSTEM_CONSTRAINTS.perLensConstraints
                    .mapValues { (lens, lensConstraints) ->
                        if (lens == LensFacing.FRONT) {
                            lensConstraints.copy(supportedCaptureSubModes = setOf(TEST_SUB_MODE_ID))
                        } else {
                            lensConstraints
                        }
                    }
            )
            val settingsDataSource = FakeSettingsDataSource(DEFAULT_CAMERA_APP_SETTINGS)
            val customViewModel = createViewModelWithConstraints(
                systemConstraints = constraints,
                settingsDataSource = settingsDataSource
            )
            backgroundScope.launch { customViewModel.settingsUiState.collect {} }
            advanceUntilIdle()

            // Default lens is BACK, which does not support TEST_SUB_MODE_ID.
            val enabledState = assertIsEnabled(
                customViewModel.settingsUiState.first { it is SettingsUiState.Enabled }
            )
            assertThat(enabledState.defaultCaptureSubModeUiState).isEqualTo(
                DefaultCaptureSubModeUiState.Enabled(
                    // The selection still applies to the front lens, so it stays toggleable.
                    isEnabled = true,
                    subModeLabelResId = TEST_SUB_MODE_LABEL_RES_ID,
                    unsupportedLensRationale =
                    DisabledRationale.LensUnsupportedRationale.RearLensUnsupportedRationale(
                        R.string.default_capture_sub_mode_rationale_prefix
                    )
                )
            )

            customViewModel.setDefaultCaptureSubModeEnabled(false)
            advanceUntilIdle()

            assertThat(
                settingsDataSource.getCurrentDefaultCameraAppSettings()
                    .defaultCaptureSubModeSelections
            ).containsExactly(CaptureMode.IMAGE_ONLY, CaptureSubModeId.DEFAULT)
        }

    @Test
    fun defaultCaptureSubModeSetting_whenDisabled_showsRationaleAndIsNotEnabled() {
        Dispatchers.resetMain()
        composeTestRule.setContent {
            DefaultCaptureSubModeSetting(
                defaultCaptureSubModeUiState = DefaultCaptureSubModeUiState.Disabled(
                    isEnabled = false,
                    subModeLabelResId = R.string.settings_title,
                    disabledRationale = DisabledRationale.DeviceUnsupportedRationale(
                        R.string.default_capture_sub_mode_rationale_prefix
                    )
                ),
                setDefaultCaptureSubModeEnabled = {}
            )
        }

        composeTestRule.onNodeWithTag(BTN_SWITCH_SETTING_DEFAULT_CAPTURE_SUB_MODE_TAG)
            .assertIsDisplayed()
            .assert(isNotEnabled())
        composeTestRule.onNodeWithText(
            "Default photo capture mode is unsupported by the device"
        ).assertIsDisplayed()
    }

    @Test
    fun defaultCaptureSubModeSetting_whenLensUnsupported_showsLensNoteAndIsEnabled() {
        Dispatchers.resetMain()
        composeTestRule.setContent {
            DefaultCaptureSubModeSetting(
                defaultCaptureSubModeUiState = DefaultCaptureSubModeUiState.Enabled(
                    isEnabled = true,
                    subModeLabelResId = R.string.settings_title,
                    unsupportedLensRationale =
                    DisabledRationale.LensUnsupportedRationale.RearLensUnsupportedRationale(
                        R.string.default_capture_sub_mode_rationale_prefix
                    )
                ),
                setDefaultCaptureSubModeEnabled = {}
            )
        }

        composeTestRule.onNodeWithTag(BTN_SWITCH_SETTING_DEFAULT_CAPTURE_SUB_MODE_TAG)
            .assertIsDisplayed()
            .assert(isEnabled())
            .assert(isOn())
        composeTestRule.onNodeWithText(
            "Default photo capture mode is unsupported by the rear lens"
        ).assertIsDisplayed()
    }
}

private fun assertIsEnabled(settingsUiState: SettingsUiState): SettingsUiState.Enabled =
    when (settingsUiState) {
        is SettingsUiState.Enabled -> settingsUiState
        else -> throw AssertionError(
            "SettingsUiState expected to be Enabled, but was ${settingsUiState::class}"
        )
    }
