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
package com.google.jetpackcamera.ui.uistateadapter.capture

import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.core.camera.AudioStreamState
import com.google.jetpackcamera.core.camera.CameraState
import com.google.jetpackcamera.core.camera.VideoQualityInfo
import com.google.jetpackcamera.core.camera.VideoRecordingState
import com.google.jetpackcamera.core.camera.testing.FakeCameraSystem
import com.google.jetpackcamera.model.AspectRatio
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.model.CaptureSubModeDescriptor
import com.google.jetpackcamera.model.CaptureSubModeId
import com.google.jetpackcamera.model.CaptureSubModeIndicator
import com.google.jetpackcamera.model.CaptureSubModeVariantId
import com.google.jetpackcamera.model.DeviceRotation
import com.google.jetpackcamera.model.DynamicRange
import com.google.jetpackcamera.model.ExternalCaptureMode
import com.google.jetpackcamera.model.FlashMode
import com.google.jetpackcamera.model.GridType
import com.google.jetpackcamera.model.Illuminant
import com.google.jetpackcamera.model.ImageOutputFormat
import com.google.jetpackcamera.model.LensFacing
import com.google.jetpackcamera.model.StabilizationMode
import com.google.jetpackcamera.model.VideoQuality
import com.google.jetpackcamera.settings.model.CameraConstraints
import com.google.jetpackcamera.settings.model.CameraFeaturePolicy
import com.google.jetpackcamera.settings.model.CameraSystemConstraints
import com.google.jetpackcamera.settings.model.DEFAULT_CAMERA_APP_SETTINGS
import com.google.jetpackcamera.settings.model.OptionVisibility
import com.google.jetpackcamera.settings.model.SettingConfig
import com.google.jetpackcamera.settings.model.TYPICAL_SYSTEM_CONSTRAINTS
import com.google.jetpackcamera.ui.uistate.SingleSelectableUiState
import com.google.jetpackcamera.ui.uistate.capture.AspectRatioUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonIconUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureModeToggleUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureModeUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureSubModeIndicatorUiState
import com.google.jetpackcamera.ui.uistate.capture.FlashModeUiState
import com.google.jetpackcamera.ui.uistate.capture.HdrUiState
import com.google.jetpackcamera.ui.uistate.capture.StabilizationUiState
import com.google.jetpackcamera.ui.uistate.capture.TrackedCaptureUiState
import com.google.jetpackcamera.ui.uistate.capture.compound.CaptureUiState
import com.google.jetpackcamera.ui.uistate.capture.compound.QuickSettingsUiState
import com.google.jetpackcamera.ui.uistateadapter.capture.compound.captureUiState
import com.google.jetpackcamera.ui.uistateadapter.capture.compound.roundVideoRecordingState
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
internal class CaptureUiStateAdapterTest {

    private val cameraSystem = FakeCameraSystem().apply {
        setSystemConstraints(TYPICAL_SYSTEM_CONSTRAINTS)
    }
    private val trackedCaptureUiState = MutableStateFlow(TrackedCaptureUiState())
    private val externalCaptureMode = ExternalCaptureMode.Standard

    private val defaultPolicy = CameraFeaturePolicy(
        aspectRatio = SettingConfig(DEFAULT_CAMERA_APP_SETTINGS.aspectRatio),
        flashMode = SettingConfig(DEFAULT_CAMERA_APP_SETTINGS.flashMode),
        captureMode = SettingConfig(DEFAULT_CAMERA_APP_SETTINGS.captureMode),
        imageFormat = SettingConfig(DEFAULT_CAMERA_APP_SETTINGS.imageFormat),
        dynamicRange = SettingConfig(DEFAULT_CAMERA_APP_SETTINGS.dynamicRange)
    )

    private fun createCaptureUiStateFlow(
        cameraFeaturePolicy: CameraFeaturePolicy? = defaultPolicy
    ) = captureUiState(
        currentSettings = cameraSystem.getCurrentSettings(),
        cameraFeaturePolicy = cameraFeaturePolicy,
        systemConstraints = cameraSystem.getSystemConstraints(),
        currentCameraState = cameraSystem.getCurrentCameraState(),
        trackedCaptureUiState = trackedCaptureUiState,
        externalCaptureMode = externalCaptureMode
    )

    @Test
    fun roundVideoRecordingState_nanoseconds_noRounding() {
        val state = VideoRecordingState.Active.Recording(
            0L,
            AudioStreamState.Active(0.0),
            1234567890L
        )
        val rounded = roundVideoRecordingState(state, TimeUnit.NANOSECONDS)
        assertThat((rounded as VideoRecordingState.Active).elapsedTimeNanos).isEqualTo(1234567890L)
    }

    @Test
    fun roundVideoRecordingState_milliseconds_roundsToMillis() {
        val state = VideoRecordingState.Active.Recording(
            0L,
            AudioStreamState.Active(0.0),
            1234567890L
        )
        val rounded = roundVideoRecordingState(state, TimeUnit.MILLISECONDS)
        assertThat((rounded as VideoRecordingState.Active).elapsedTimeNanos).isEqualTo(1234000000L)
    }

    @Test
    fun roundVideoRecordingState_seconds_roundsToSeconds() {
        val state = VideoRecordingState.Active.Recording(
            0L,
            AudioStreamState.Active(0.0),
            1234567890L
        )
        val rounded = roundVideoRecordingState(state, TimeUnit.SECONDS)
        assertThat((rounded as VideoRecordingState.Active).elapsedTimeNanos).isEqualTo(1000000000L)
    }

    @Test
    fun roundVideoRecordingState_pausedState_roundsToSeconds() {
        val state = VideoRecordingState.Active.Paused(0L, AudioStreamState.Active(0.0), 1234567890L)
        val rounded = roundVideoRecordingState(state, TimeUnit.SECONDS)
        assertThat((rounded as VideoRecordingState.Active).elapsedTimeNanos).isEqualTo(1000000000L)
    }

    @Test
    fun captureUiState_initialEmitsReadyState() = runTest {
        val uiStateFlow = createCaptureUiStateFlow()

        val firstState = uiStateFlow.first()
        assertThat(firstState).isInstanceOf(CaptureUiState.Ready::class.java)
    }

    @Test
    fun captureUiState_gridTypeUpdate_emitsGridTypeInPreviewDisplayUiState() = runTest {
        val uiStateFlow = createCaptureUiStateFlow()
        val states = mutableListOf<CaptureUiState>()
        backgroundScope.launch {
            uiStateFlow.collect { states.add(it) }
        }

        runCurrent()
        assertThat(assertIsReady(states.last()).previewDisplayUiState.gridType)
            .isEqualTo(GridType.NONE)

        trackedCaptureUiState.update { it.copy(gridType = GridType.FOUR_BY_FOUR) }
        runCurrent()

        assertThat(assertIsReady(states.last()).previewDisplayUiState.gridType)
            .isEqualTo(GridType.FOUR_BY_FOUR)
    }

    @Test
    fun captureUiState_aspectRatioUpdate_emitsUpdatedState() = runTest {
        val uiStateFlow = createCaptureUiStateFlow()
        val states = mutableListOf<CaptureUiState>()
        backgroundScope.launch {
            uiStateFlow.collect { states.add(it) }
        }

        runCurrent()
        val initialState = assertIsReady(states.last())
        assertThat(
            initialState.aspectRatioUiState
        ).isInstanceOf(AspectRatioUiState.Available::class.java)
        val initialRatio =
            (initialState.aspectRatioUiState as AspectRatioUiState.Available).selectedAspectRatio
        assertThat(initialRatio).isEqualTo(AspectRatio.NINE_SIXTEEN)

        // Change aspect ratio in camera system
        cameraSystem.setAspectRatio(AspectRatio.THREE_FOUR)
        runCurrent()

        val updatedState = assertIsReady(states.last())
        assertThat(
            updatedState.aspectRatioUiState
        ).isInstanceOf(AspectRatioUiState.Available::class.java)
        val updatedRatio =
            (updatedState.aspectRatioUiState as AspectRatioUiState.Available).selectedAspectRatio
        assertThat(updatedRatio).isEqualTo(AspectRatio.THREE_FOUR)
    }

    @Test
    fun captureUiState_flashModeUpdate_emitsUpdatedState() = runTest {
        cameraSystem.setSystemConstraints(
            CameraSystemConstraints(
                availableLenses = listOf(LensFacing.BACK),
                perLensConstraints = mapOf(
                    LensFacing.BACK to CameraConstraints(
                        supportedFixedFrameRates = emptySet(),
                        supportedStabilizationModes = emptySet(),
                        supportedDynamicRanges = emptySet(),
                        supportedVideoQualitiesMap = emptyMap(),
                        supportedImageFormatsMap = emptyMap(),
                        supportedIlluminants = setOf(Illuminant.FLASH_UNIT),
                        supportedFlashModes = setOf(FlashMode.OFF, FlashMode.ON),
                        supportedZoomRange = null,
                        unsupportedStabilizationFpsMap = emptyMap(),
                        supportedTestPatterns = emptySet()
                    )
                )
            )
        )

        val uiStateFlow = createCaptureUiStateFlow()
        val states = mutableListOf<CaptureUiState>()
        backgroundScope.launch {
            uiStateFlow.collect { states.add(it) }
        }

        runCurrent()
        val initialState = assertIsReady(states.last())
        assertThat(
            initialState.flashModeUiState
        ).isInstanceOf(FlashModeUiState.Available::class.java)
        val initialFlash =
            (initialState.flashModeUiState as FlashModeUiState.Available).selectedFlashMode
        assertThat(initialFlash).isEqualTo(FlashMode.OFF)

        // Change flash mode in camera system
        cameraSystem.setFlashMode(FlashMode.ON)
        runCurrent()

        val updatedState = assertIsReady(states.last())
        assertThat(
            updatedState.flashModeUiState
        ).isInstanceOf(FlashModeUiState.Available::class.java)
        val updatedFlash =
            (updatedState.flashModeUiState as FlashModeUiState.Available).selectedFlashMode
        assertThat(updatedFlash).isEqualTo(FlashMode.ON)
    }

    @Test
    fun captureUiState_withRestrictedPolicy_emitsRestrictedUiStates() = runTest {
        val restrictedConfig = defaultPolicy.copy(
            captureMode = SettingConfig(
                defaultValue = CaptureMode.IMAGE_ONLY,
                visibility = OptionVisibility.Hidden
            )
        )
        val uiStateFlow = createCaptureUiStateFlow(cameraFeaturePolicy = restrictedConfig)
        val state = assertIsReady(uiStateFlow.first())
        assertThat(
            state.quickSettingsUiState
        ).isInstanceOf(QuickSettingsUiState.Available::class.java)
        val quickSettings = state.quickSettingsUiState as QuickSettingsUiState.Available
        assertThat(quickSettings.captureModeUiState).isEqualTo(CaptureModeUiState.Unavailable)
        assertThat(state.captureModeToggleUiState).isEqualTo(CaptureModeToggleUiState.Unavailable)
    }

    @Test
    fun captureUiState_stabilizationOff_emitsOff() = runTest {
        setStabilizationOffOnLensThatCanStabilize()

        val state = assertIsReady(createCaptureUiStateFlow(cameraFeaturePolicy = null).first())

        assertThat(state.stabilizationUiState).isEqualTo(StabilizationUiState.Off)
    }

    @Test
    fun captureUiState_stabilizationOffAndHiddenByPolicy_emitsDisabled() = runTest {
        setStabilizationOffOnLensThatCanStabilize()
        val policy = defaultPolicy.copy(
            stabilizationMode = SettingConfig(StabilizationMode.OFF, OptionVisibility.Hidden)
        )

        val state = assertIsReady(createCaptureUiStateFlow(cameraFeaturePolicy = policy).first())

        assertThat(state.stabilizationUiState).isEqualTo(StabilizationUiState.Disabled)
    }

    private suspend fun setStabilizationOffOnLensThatCanStabilize() {
        cameraSystem.setSystemConstraints(
            TYPICAL_SYSTEM_CONSTRAINTS.copy(
                perLensConstraints = TYPICAL_SYSTEM_CONSTRAINTS.perLensConstraints.mapValues {
                    it.value.copy(
                        supportedStabilizationModes = setOf(
                            StabilizationMode.OFF,
                            StabilizationMode.ON
                        )
                    )
                }
            )
        )
        cameraSystem.setStabilizationMode(StabilizationMode.OFF)
    }

    @Test
    fun captureUiState_withNullPolicy_defaultsCleanly() = runTest {
        val uiStateFlow = createCaptureUiStateFlow(cameraFeaturePolicy = null)
        val state = assertIsReady(uiStateFlow.first())
        assertThat(state).isInstanceOf(CaptureUiState.Ready::class.java)
    }

    @Test
    fun captureUiState_withFlashModeAndHdrHidden_emitsUnavailableUiStates() = runTest {
        cameraSystem.setSystemConstraints(
            CameraSystemConstraints(
                availableLenses = listOf(LensFacing.BACK),
                perLensConstraints = mapOf(
                    LensFacing.BACK to CameraConstraints(
                        supportedFixedFrameRates = emptySet(),
                        supportedStabilizationModes = emptySet(),
                        supportedDynamicRanges = emptySet(),
                        supportedVideoQualitiesMap = emptyMap(),
                        supportedImageFormatsMap = emptyMap(),
                        supportedIlluminants = setOf(Illuminant.FLASH_UNIT),
                        supportedFlashModes = setOf(FlashMode.OFF, FlashMode.ON),
                        supportedZoomRange = null,
                        unsupportedStabilizationFpsMap = emptyMap(),
                        supportedTestPatterns = emptySet()
                    )
                )
            )
        )

        val restrictedConfig = defaultPolicy.copy(
            flashMode = SettingConfig(
                defaultValue = FlashMode.OFF,
                visibility = OptionVisibility.Hidden
            ),
            imageFormat = SettingConfig(
                defaultValue = ImageOutputFormat.JPEG,
                visibility = OptionVisibility.Hidden
            ),
            dynamicRange = SettingConfig(
                defaultValue = DynamicRange.SDR,
                visibility = OptionVisibility.Hidden
            )
        )

        val uiStateFlow = createCaptureUiStateFlow(cameraFeaturePolicy = restrictedConfig)
        val state = assertIsReady(uiStateFlow.first())
        assertThat(state.flashModeUiState).isEqualTo(FlashModeUiState.Unavailable)
        val quickSettings = state.quickSettingsUiState as QuickSettingsUiState.Available
        assertThat(quickSettings.flashModeUiState).isEqualTo(FlashModeUiState.Unavailable)
        assertThat(quickSettings.hdrUiState).isEqualTo(HdrUiState.Unavailable)
    }

    @Test
    fun captureUiState_withARHidden_emitsUnavailableAndPreservesPreviewAspectRatio() = runTest {
        val restrictedConfig = defaultPolicy.copy(
            aspectRatio = SettingConfig(
                defaultValue = AspectRatio.ONE_ONE,
                visibility = OptionVisibility.Hidden
            )
        )

        val uiStateFlow = createCaptureUiStateFlow(cameraFeaturePolicy = restrictedConfig)
        val state = assertIsReady(uiStateFlow.first())
        assertThat(state.aspectRatioUiState).isEqualTo(AspectRatioUiState.Unavailable)
        val quickSettings = state.quickSettingsUiState as QuickSettingsUiState.Available
        assertThat(quickSettings.aspectRatioUiState).isEqualTo(AspectRatioUiState.Unavailable)
        assertThat(state.previewDisplayUiState.aspectRatioUiState).isEqualTo(
            AspectRatioUiState.Available(
                selectedAspectRatio = AspectRatio.NINE_SIXTEEN,
                availableAspectRatios = listOf(
                    SingleSelectableUiState.SelectableUi(AspectRatio.NINE_SIXTEEN)
                )
            )
        )
    }

    @Test
    fun captureUiState_activeSubModeWithHostPolicy_appliesIntersectedPolicy() = runTest {
        setActiveSubMode(
            subModePolicy = CameraFeaturePolicy(
                aspectRatio = SettingConfig(AspectRatio.ONE_ONE, OptionVisibility.Hidden)
            )
        )

        val uiStateFlow = createCaptureUiStateFlow(cameraFeaturePolicy = defaultPolicy)
        val state = assertIsReady(uiStateFlow.first())

        assertThat(state.aspectRatioUiState).isEqualTo(AspectRatioUiState.Unavailable)
    }

    @Test
    fun captureUiState_activeSubModeWithoutHostPolicy_appliesSubModePolicy() = runTest {
        setActiveSubMode(
            subModePolicy = CameraFeaturePolicy(
                aspectRatio = SettingConfig(AspectRatio.ONE_ONE, OptionVisibility.Hidden)
            )
        )

        val state = assertIsReady(createCaptureUiStateFlow(cameraFeaturePolicy = null).first())

        assertThat(state.aspectRatioUiState).isEqualTo(AspectRatioUiState.Unavailable)
    }

    @Test
    fun captureUiState_selectedSubMode_usesSubModeQuickSettingsTitle() = runTest {
        setActiveSubMode(subModePolicy = CameraFeaturePolicy())

        val state = assertIsReady(createCaptureUiStateFlow().first())

        val quickSettings = state.quickSettingsUiState as QuickSettingsUiState.Available
        assertThat(quickSettings.titleResId).isEqualTo(SUB_MODE_QUICK_SETTINGS_TITLE_RES_ID)
    }

    @Test
    fun captureUiState_defaultSubMode_hasNoQuickSettingsTitleOverride() = runTest {
        val state = assertIsReady(createCaptureUiStateFlow().first())

        val quickSettings = state.quickSettingsUiState as QuickSettingsUiState.Available
        assertThat(quickSettings.titleResId).isNull()
    }

    @Test
    fun captureUiState_defaultOverrideActive_keepsParentQuickSettingsTitle() = runTest {
        setActiveSubMode(
            subModePolicy = CameraFeaturePolicy(
                aspectRatio = SettingConfig(AspectRatio.ONE_ONE, OptionVisibility.Hidden)
            ),
            selectedSubModeId = CaptureSubModeId.DEFAULT
        )

        val state = assertIsReady(createCaptureUiStateFlow(cameraFeaturePolicy = null).first())

        val quickSettings = state.quickSettingsUiState as QuickSettingsUiState.Available
        assertThat(quickSettings.titleResId).isNull()
        // The active override's policy still applies even though its title does not.
        assertThat(state.aspectRatioUiState).isEqualTo(AspectRatioUiState.Unavailable)
    }

    @Test
    fun captureUiState_noActiveSubMode_hasNoCaptureButtonIcon() = runTest {
        val state = assertIsReady(createCaptureUiStateFlow().first())

        assertThat(captureButtonIcon(state)).isNull()
    }

    @Test
    fun captureUiState_selectedSubMode_showsIndicatorOnCaptureButton() = runTest {
        setActiveSubMode(subModePolicy = CameraFeaturePolicy())

        val state = assertIsReady(createCaptureUiStateFlow().first())

        assertThat(captureButtonIcon(state)).isEqualTo(TEST_SUB_MODE_BUTTON_ICON)
    }

    @Test
    fun captureUiState_defaultOverrideActive_hasNoCaptureButtonIcon() = runTest {
        setActiveSubMode(
            subModePolicy = CameraFeaturePolicy(),
            selectedSubModeId = CaptureSubModeId.DEFAULT
        )

        val state = assertIsReady(createCaptureUiStateFlow().first())

        assertThat(captureButtonIcon(state)).isNull()
    }

    @Test
    fun captureUiState_noActiveSubMode_hidesTopBarIndicator() = runTest {
        val state = assertIsReady(createCaptureUiStateFlow().first())

        assertThat(state.captureSubModeIndicatorUiState)
            .isEqualTo(CaptureSubModeIndicatorUiState.Hidden)
    }

    @Test
    fun captureUiState_selectedSubMode_hidesTopBarIndicator() = runTest {
        setActiveSubMode(subModePolicy = CameraFeaturePolicy())

        val state = assertIsReady(createCaptureUiStateFlow().first())

        assertThat(state.captureSubModeIndicatorUiState)
            .isEqualTo(CaptureSubModeIndicatorUiState.Hidden)
    }

    @Test
    fun captureUiState_defaultOverrideActive_showsTopBarIndicator() = runTest {
        setActiveSubMode(
            subModePolicy = CameraFeaturePolicy(),
            selectedSubModeId = CaptureSubModeId.DEFAULT
        )

        val state = assertIsReady(createCaptureUiStateFlow().first())

        assertThat(state.captureSubModeIndicatorUiState).isEqualTo(
            CaptureSubModeIndicatorUiState.Shown(
                iconResId = TEST_SUB_MODE_INDICATOR.iconResId,
                contentDescriptionResId = TEST_SUB_MODE_INDICATOR.contentDescriptionResId
            )
        )
    }

    @Test
    fun captureUiState_defaultOverrideReportsVariant_forwardsVariantIconToCaptureButton() =
        runTest {
            setActiveSubMode(
                subModePolicy = CameraFeaturePolicy(),
                selectedSubModeId = CaptureSubModeId.DEFAULT,
                indicator = TEST_SUB_MODE_INDICATOR.copy(
                    variants = mapOf(TEST_VARIANT_ID to TEST_VARIANT_INDICATOR)
                )
            )
            val states = mutableListOf<CaptureUiState>()
            backgroundScope.launch { createCaptureUiStateFlow().collect { states.add(it) } }

            runCurrent()
            assertThat(captureButtonIcon(assertIsReady(states.last()))).isNull()

            cameraSystem.setCurrentCameraState(
                CameraState(activeCaptureSubModeVariant = TEST_VARIANT_ID)
            )
            runCurrent()
            assertThat(captureButtonIcon(assertIsReady(states.last()))).isEqualTo(
                CaptureButtonIconUiState(
                    iconResId = TEST_VARIANT_INDICATOR.iconResId,
                    descriptionResId = TEST_VARIANT_INDICATOR.contentDescriptionResId
                )
            )

            cameraSystem.setCurrentCameraState(CameraState(activeCaptureSubModeVariant = null))
            runCurrent()
            assertThat(captureButtonIcon(assertIsReady(states.last()))).isNull()
        }

    private fun captureButtonIcon(state: CaptureUiState.Ready): CaptureButtonIconUiState? =
        (state.captureButtonUiState as CaptureButtonUiState.Enabled.Idle).icon

    /**
     * Registers a test sub-mode with [subModePolicy] and makes it the active sub-mode.
     *
     * @param selectedSubModeId the sub-mode the user explicitly selected. Pass
     * [CaptureSubModeId.DEFAULT] to simulate the test sub-mode running as a default override.
     */
    private suspend fun setActiveSubMode(
        subModePolicy: CameraFeaturePolicy,
        selectedSubModeId: CaptureSubModeId = TEST_SUB_MODE_ID,
        indicator: CaptureSubModeIndicator = TEST_SUB_MODE_INDICATOR
    ) {
        cameraSystem.setSystemConstraints(
            TYPICAL_SYSTEM_CONSTRAINTS.copy(
                captureSubModeDescriptors = mapOf(
                    TEST_SUB_MODE_ID to CaptureSubModeDescriptor(
                        id = TEST_SUB_MODE_ID,
                        parentCaptureMode = CaptureMode.IMAGE_ONLY,
                        labelResId = 0,
                        quickSettingsTitleResId = SUB_MODE_QUICK_SETTINGS_TITLE_RES_ID,
                        indicator = indicator
                    )
                ),
                captureSubModePolicies = mapOf(TEST_SUB_MODE_ID to subModePolicy)
            )
        )
        cameraSystem.initialize(
            DEFAULT_CAMERA_APP_SETTINGS.copy(
                captureMode = CaptureMode.IMAGE_ONLY,
                captureSubModeId = selectedSubModeId,
                activeCaptureSubModeId = TEST_SUB_MODE_ID
            )
        ) {}
    }

    @Test
    fun captureUiState_imageOnlyCaptureMode_hidesVideoQuality() = runTest {
        cameraSystem.setCurrentCameraState(
            CameraState(videoQualityInfo = VideoQualityInfo(VideoQuality.FHD, 1920, 1080))
        )
        val uiStateFlow = createCaptureUiStateFlow()
        val states = mutableListOf<CaptureUiState>()
        backgroundScope.launch {
            uiStateFlow.collect { states.add(it) }
        }

        runCurrent()
        val initialState = assertIsReady(states.last())
        assertThat(initialState.videoQuality).isEqualTo(VideoQuality.FHD)

        cameraSystem.setCaptureMode(CaptureMode.IMAGE_ONLY)
        runCurrent()
        val imageOnlyState = assertIsReady(states.last())
        assertThat(imageOnlyState.videoQuality).isEqualTo(VideoQuality.UNSPECIFIED)

        cameraSystem.setCaptureMode(CaptureMode.VIDEO_ONLY)
        runCurrent()
        val videoOnlyState = assertIsReady(states.last())
        assertThat(videoOnlyState.videoQuality).isEqualTo(VideoQuality.FHD)
    }

    @Test
    fun captureUiState_isPreviewLandscape_propagatesFromCameraState() = runTest {
        val uiStateFlow = createCaptureUiStateFlow()
        val states = mutableListOf<CaptureUiState>()
        backgroundScope.launch {
            uiStateFlow.collect { states.add(it) }
        }

        runCurrent()
        assertThat(assertIsReady(states.last()).previewDisplayUiState.isPreviewLandscape).isNull()
        assertThat(assertIsReady(states.last()).previewDisplayUiState.previewWindowRotation)
            .isNull()

        cameraSystem.setCurrentCameraState(
            CameraState(
                isPreviewLandscape = true,
                previewWindowRotation = DeviceRotation.Rotated270
            )
        )
        runCurrent()
        assertThat(assertIsReady(states.last()).previewDisplayUiState.isPreviewLandscape).isTrue()
        assertThat(assertIsReady(states.last()).previewDisplayUiState.previewWindowRotation)
            .isEqualTo(DeviceRotation.Rotated270)

        cameraSystem.setCurrentCameraState(
            CameraState(
                isPreviewLandscape = false,
                previewWindowRotation = DeviceRotation.Natural
            )
        )
        runCurrent()
        assertThat(assertIsReady(states.last()).previewDisplayUiState.isPreviewLandscape).isFalse()
        assertThat(assertIsReady(states.last()).previewDisplayUiState.previewWindowRotation)
            .isEqualTo(DeviceRotation.Natural)
    }

    private fun assertIsReady(uiState: CaptureUiState): CaptureUiState.Ready = when (uiState) {
        is CaptureUiState.Ready -> uiState
        else -> throw AssertionError(
            "CaptureUiState expected to be Ready, but was ${uiState::class}"
        )
    }

    private companion object {
        val TEST_SUB_MODE_ID = CaptureSubModeId("test_sub_mode")
        const val SUB_MODE_QUICK_SETTINGS_TITLE_RES_ID = 2001
        val TEST_SUB_MODE_INDICATOR = CaptureSubModeIndicator(
            iconResId = 3001,
            contentDescriptionResId = 3002
        )
        val TEST_SUB_MODE_BUTTON_ICON = CaptureButtonIconUiState(
            iconResId = TEST_SUB_MODE_INDICATOR.iconResId,
            descriptionResId = TEST_SUB_MODE_INDICATOR.contentDescriptionResId
        )
        val TEST_VARIANT_ID = CaptureSubModeVariantId("test_variant")
        val TEST_VARIANT_INDICATOR = CaptureSubModeIndicator(
            iconResId = 3003,
            contentDescriptionResId = 3004
        )
    }
}
