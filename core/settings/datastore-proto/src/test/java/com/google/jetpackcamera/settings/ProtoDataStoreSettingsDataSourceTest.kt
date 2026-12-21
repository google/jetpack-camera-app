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

import android.content.Context
import android.content.ContextWrapper
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.model.AspectRatio
import com.google.jetpackcamera.model.CameraEffectId
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.model.CaptureSubModeId
import com.google.jetpackcamera.model.DarkMode
import com.google.jetpackcamera.model.DynamicRange
import com.google.jetpackcamera.model.FlashMode
import com.google.jetpackcamera.model.GridType
import com.google.jetpackcamera.model.ImageOutputFormat
import com.google.jetpackcamera.model.LensFacing
import com.google.jetpackcamera.model.LowLightBoostPriority
import com.google.jetpackcamera.model.MirrorMode
import com.google.jetpackcamera.model.NONE_EFFECT_ID
import com.google.jetpackcamera.model.StabilizationMode
import com.google.jetpackcamera.model.TARGET_FPS_30
import com.google.jetpackcamera.model.TARGET_FPS_AUTO
import com.google.jetpackcamera.model.VideoQuality
import com.google.jetpackcamera.settings.model.CameraAppSettings
import com.google.jetpackcamera.settings.model.CameraFeaturePolicy
import com.google.jetpackcamera.settings.model.DEFAULT_CAMERA_APP_SETTINGS
import com.google.jetpackcamera.settings.model.SettingConfig
import com.google.jetpackcamera.settings.proto.CameraAppSettings as CameraAppSettingsProto
import java.io.File
import java.io.IOException
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
@OptIn(ExperimentalCoroutinesApi::class)
class ProtoDataStoreSettingsDataSourceTest {

    @get:Rule
    val tempFolder = TemporaryFolder()
    private lateinit var testFile: File

    private lateinit var testDataStore: DataStore<CameraAppSettingsProto>
    private lateinit var datastoreScope: CoroutineScope
    private lateinit var repository: ProtoDataStoreSettingsDataSource

    @Before
    fun setup() {
        Dispatchers.setMain(StandardTestDispatcher())
        testFile = File(tempFolder.root, "test_jca_settings.pb")
        datastoreScope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())

        testDataStore = DataStoreFactory.create(
            serializer = ProtoCameraAppSettingsSerializer,
            scope = datastoreScope
        ) {
            testFile
        }
        repository = ProtoDataStoreSettingsDataSource(
            jcaSettings = testDataStore,
            defaultCaptureModeOverride = CaptureMode.STANDARD
        )
    }

    @After
    fun tearDown() {
        datastoreScope.cancel()
        Dispatchers.resetMain()
    }

    @Test
    fun repository_can_fetch_initial_datastore() = runTest {
        val cameraAppSettings: CameraAppSettings = repository.getCurrentDefaultCameraAppSettings()

        advanceUntilIdle()
        assertThat(cameraAppSettings).isEqualTo(DEFAULT_CAMERA_APP_SETTINGS)
    }

    @Test
    fun can_update_dark_mode() = runTest {
        val initialDarkModeStatus = repository.getCurrentDefaultCameraAppSettings().darkMode
        repository.updateDarkModeStatus(DarkMode.LIGHT)
        val newDarkModeStatus = repository.getCurrentDefaultCameraAppSettings().darkMode

        advanceUntilIdle()
        assertThat(initialDarkModeStatus).isEqualTo(DarkMode.DARK)
        assertThat(newDarkModeStatus).isEqualTo(DarkMode.LIGHT)
    }

    @Test
    fun can_update_default_to_front_camera() = runTest {
        val initialDefaultLensFacing =
            repository.getCurrentDefaultCameraAppSettings().cameraLensFacing
        repository.updateDefaultLensFacing(LensFacing.FRONT)
        val newDefaultLensFacing = repository.getCurrentDefaultCameraAppSettings().cameraLensFacing
        advanceUntilIdle()

        assertThat(initialDefaultLensFacing).isEqualTo(LensFacing.BACK)
        assertThat(newDefaultLensFacing).isEqualTo(LensFacing.FRONT)
    }

    @Test
    fun can_update_flash_mode() = runTest {
        val initialFlashModeStatus = repository.getCurrentDefaultCameraAppSettings().flashMode
        repository.updateFlashModeStatus(FlashMode.ON)
        val newFlashModeStatus = repository.getCurrentDefaultCameraAppSettings().flashMode
        advanceUntilIdle()

        assertThat(initialFlashModeStatus).isEqualTo(FlashMode.OFF)
        assertThat(newFlashModeStatus).isEqualTo(FlashMode.ON)
    }

    @Test
    fun can_update_dynamic_range() = runTest {
        val initialDynamicRange = repository.getCurrentDefaultCameraAppSettings().dynamicRange
        repository.updateDynamicRange(dynamicRange = DynamicRange.HLG10)
        advanceUntilIdle()
        val newDynamicRange = repository.getCurrentDefaultCameraAppSettings().dynamicRange

        assertThat(initialDynamicRange).isEqualTo(DynamicRange.SDR)
        assertThat(newDynamicRange).isEqualTo(DynamicRange.HLG10)
    }

    @Test
    fun can_update_image_format() = runTest {
        val initialImageFormat = repository.getCurrentDefaultCameraAppSettings().imageFormat
        repository.updateImageFormat(imageFormat = ImageOutputFormat.JPEG_ULTRA_HDR)
        advanceUntilIdle()
        val newImageFormat = repository.getCurrentDefaultCameraAppSettings().imageFormat

        assertThat(initialImageFormat).isEqualTo(ImageOutputFormat.JPEG)
        assertThat(newImageFormat).isEqualTo(ImageOutputFormat.JPEG_ULTRA_HDR)
    }

    @Test
    fun can_update_mirror_mode() = runTest {
        val initialMirrorMode = repository.getCurrentDefaultCameraAppSettings().mirrorMode
        repository.updateMirrorMode(mirrorMode = MirrorMode.ON_FRONT_ONLY)
        advanceUntilIdle()
        val newMirrorMode = repository.getCurrentDefaultCameraAppSettings().mirrorMode

        assertThat(initialMirrorMode).isEqualTo(MirrorMode.OFF)
        assertThat(newMirrorMode).isEqualTo(MirrorMode.ON_FRONT_ONLY)
    }

    @Test
    fun can_update_aspect_ratio() = runTest {
        val initial = repository.getCurrentDefaultCameraAppSettings().aspectRatio
        repository.updateAspectRatio(AspectRatio.ONE_ONE)
        advanceUntilIdle()
        val new = repository.getCurrentDefaultCameraAppSettings().aspectRatio

        assertThat(initial).isEqualTo(AspectRatio.NINE_SIXTEEN)
        assertThat(new).isEqualTo(AspectRatio.ONE_ONE)
    }

    @Test
    fun can_update_selected_camera_effect() = runTest {
        val initial = repository.getCurrentDefaultCameraAppSettings().selectedCameraEffect
        repository.updateSelectedCameraEffect(CameraEffectId("test_effect"))
        advanceUntilIdle()
        val new = repository.getCurrentDefaultCameraAppSettings().selectedCameraEffect

        assertThat(initial).isEqualTo(NONE_EFFECT_ID)
        assertThat(new).isEqualTo(CameraEffectId("test_effect"))
    }

    @Test
    fun can_update_low_light_boost_priority() = runTest {
        val initial = repository.getCurrentDefaultCameraAppSettings().lowLightBoostPriority
        repository.updateLowLightBoostPriority(
            LowLightBoostPriority.PRIORITIZE_GOOGLE_PLAY_SERVICES
        )
        advanceUntilIdle()
        val new = repository.getCurrentDefaultCameraAppSettings().lowLightBoostPriority

        assertThat(initial).isEqualTo(LowLightBoostPriority.PRIORITIZE_AE_MODE)
        assertThat(new).isEqualTo(LowLightBoostPriority.PRIORITIZE_GOOGLE_PLAY_SERVICES)
    }

    @Test
    fun can_update_stabilization_mode() = runTest {
        val initial = repository.getCurrentDefaultCameraAppSettings().stabilizationMode
        repository.updateStabilizationMode(StabilizationMode.ON)
        advanceUntilIdle()
        val new = repository.getCurrentDefaultCameraAppSettings().stabilizationMode

        assertThat(initial).isEqualTo(StabilizationMode.AUTO)
        assertThat(new).isEqualTo(StabilizationMode.ON)
    }

    @Test
    fun can_update_target_frame_rate() = runTest {
        val initial = repository.getCurrentDefaultCameraAppSettings().targetFrameRate
        repository.updateTargetFrameRate(60)
        advanceUntilIdle()
        val new = repository.getCurrentDefaultCameraAppSettings().targetFrameRate

        assertThat(initial).isEqualTo(DEFAULT_CAMERA_APP_SETTINGS.targetFrameRate)
        assertThat(new).isEqualTo(60)
    }

    @Test
    fun can_update_max_video_duration() = runTest {
        val initial = repository.getCurrentDefaultCameraAppSettings().maxVideoDurationMillis
        repository.updateMaxVideoDuration(10000L)
        advanceUntilIdle()
        val new = repository.getCurrentDefaultCameraAppSettings().maxVideoDurationMillis

        assertThat(initial).isEqualTo(0L) // UNLIMITED_VIDEO_DURATION is 0L
        assertThat(new).isEqualTo(10000L)
    }

    @Test
    fun can_update_video_quality() = runTest {
        val initial = repository.getCurrentDefaultCameraAppSettings().videoQuality
        repository.updateVideoQuality(VideoQuality.FHD)
        advanceUntilIdle()
        val new = repository.getCurrentDefaultCameraAppSettings().videoQuality

        assertThat(initial).isEqualTo(VideoQuality.UNSPECIFIED)
        assertThat(new).isEqualTo(VideoQuality.FHD)
    }

    @Test
    fun can_update_audio_enabled() = runTest {
        val initial = repository.getCurrentDefaultCameraAppSettings().audioEnabled
        repository.updateAudioEnabled(false)
        advanceUntilIdle()
        val new = repository.getCurrentDefaultCameraAppSettings().audioEnabled

        assertThat(initial).isTrue()
        assertThat(new).isFalse()
    }

    @Test
    fun can_update_location_enabled() = runTest {
        val initial = repository.getCurrentDefaultCameraAppSettings().locationEnabled
        repository.updateLocationEnabled(true)
        advanceUntilIdle()
        val new = repository.getCurrentDefaultCameraAppSettings().locationEnabled

        assertThat(initial).isFalse()
        assertThat(new).isTrue()
    }

    @Test
    fun can_update_grid_type() = runTest {
        val initial = repository.getCurrentDefaultCameraAppSettings().gridType
        repository.updateGridType(GridType.FOUR_BY_FOUR)
        advanceUntilIdle()
        val new = repository.getCurrentDefaultCameraAppSettings().gridType

        assertThat(initial).isEqualTo(GridType.NONE)
        assertThat(new).isEqualTo(GridType.FOUR_BY_FOUR)
    }

    @Test
    fun can_update_default_capture_sub_mode() = runTest {
        val initial =
            repository.getCurrentDefaultCameraAppSettings().defaultCaptureSubModeSelections
        repository.updateDefaultCaptureSubMode(CaptureMode.IMAGE_ONLY, CaptureSubModeId.DEFAULT)
        advanceUntilIdle()
        val turnedOff =
            repository.getCurrentDefaultCameraAppSettings().defaultCaptureSubModeSelections
        repository.updateDefaultCaptureSubMode(CaptureMode.IMAGE_ONLY, null)
        advanceUntilIdle()
        val cleared =
            repository.getCurrentDefaultCameraAppSettings().defaultCaptureSubModeSelections

        assertThat(initial).isEmpty()
        assertThat(turnedOff).containsExactly(CaptureMode.IMAGE_ONLY, CaptureSubModeId.DEFAULT)
        assertThat(cleared).isEmpty()
    }

    @Test
    fun persisted_settings_survive_new_datastore_instance() = runTest {
        repository.updateDarkModeStatus(DarkMode.LIGHT)
        repository.updateTargetFrameRate(60)
        advanceUntilIdle()
        datastoreScope.cancel()

        val secondScope = CoroutineScope(Dispatchers.Unconfined + SupervisorJob())
        try {
            val rehydratedDataStore = DataStoreFactory.create(
                serializer = ProtoCameraAppSettingsSerializer,
                scope = secondScope
            ) { testFile }
            val rehydratedRepository = ProtoDataStoreSettingsDataSource(
                jcaSettings = rehydratedDataStore,
                defaultCaptureModeOverride = CaptureMode.STANDARD
            )

            val restoredSettings = rehydratedRepository.getCurrentDefaultCameraAppSettings()
            assertThat(restoredSettings.darkMode).isEqualTo(DarkMode.LIGHT)
            assertThat(restoredSettings.targetFrameRate).isEqualTo(60)
        } finally {
            secondScope.cancel()
        }
    }

    @Test
    fun unconfiguredSettings_fallBackToCameraFeaturePolicyDefaults() = runTest {
        val policy = CameraFeaturePolicy(
            captureMode = SettingConfig(defaultValue = CaptureMode.IMAGE_ONLY),
            aspectRatio = SettingConfig(defaultValue = AspectRatio.ONE_ONE),
            flashMode = SettingConfig(defaultValue = FlashMode.ON),
            dynamicRange = SettingConfig(defaultValue = DynamicRange.HLG10),
            imageFormat = SettingConfig(defaultValue = ImageOutputFormat.JPEG_ULTRA_HDR),
            stabilizationMode = SettingConfig(defaultValue = StabilizationMode.OFF),
            targetFrameRate = SettingConfig(defaultValue = TARGET_FPS_30)
        )
        val policyRepository = ProtoDataStoreSettingsDataSource(
            jcaSettings = testDataStore,
            defaultCaptureModeOverride = CaptureMode.STANDARD,
            cameraFeaturePolicy = policy
        )

        val settings = policyRepository.getCurrentDefaultCameraAppSettings()

        assertThat(settings.captureMode).isEqualTo(CaptureMode.IMAGE_ONLY)
        assertThat(settings.aspectRatio).isEqualTo(AspectRatio.ONE_ONE)
        assertThat(settings.flashMode).isEqualTo(FlashMode.ON)
        assertThat(settings.dynamicRange).isEqualTo(DynamicRange.HLG10)
        assertThat(settings.imageFormat).isEqualTo(ImageOutputFormat.JPEG_ULTRA_HDR)
        assertThat(settings.stabilizationMode).isEqualTo(StabilizationMode.OFF)
        assertThat(settings.targetFrameRate).isEqualTo(TARGET_FPS_30)
    }

    @Test
    fun unconfiguredSettings_fallBackToPolicyDefaults_afterUnrelatedSettingIsStored() = runTest {
        // Storing an unrelated setting persists the seeded message. The policy-configurable
        // fields must remain unset so that they still resolve to the policy defaults.
        repository.updateDarkModeStatus(DarkMode.LIGHT)
        advanceUntilIdle()

        val policy = CameraFeaturePolicy(
            imageFormat = SettingConfig(defaultValue = ImageOutputFormat.JPEG_ULTRA_HDR),
            stabilizationMode = SettingConfig(defaultValue = StabilizationMode.OFF),
            targetFrameRate = SettingConfig(defaultValue = TARGET_FPS_30)
        )
        val policyRepository = ProtoDataStoreSettingsDataSource(
            jcaSettings = testDataStore,
            defaultCaptureModeOverride = CaptureMode.STANDARD,
            cameraFeaturePolicy = policy
        )

        val settings = policyRepository.getCurrentDefaultCameraAppSettings()
        assertThat(settings.darkMode).isEqualTo(DarkMode.LIGHT)
        assertThat(settings.imageFormat).isEqualTo(ImageOutputFormat.JPEG_ULTRA_HDR)
        assertThat(settings.stabilizationMode).isEqualTo(StabilizationMode.OFF)
        assertThat(settings.targetFrameRate).isEqualTo(TARGET_FPS_30)
    }

    @Test
    fun storedUserPreferences_takePrecedenceOverCameraFeaturePolicyDefaults() = runTest {
        // User selects 3:4, standard JPEG, ON stabilization, and explicit TARGET_FPS_AUTO (0)
        repository.updateAspectRatio(AspectRatio.THREE_FOUR)
        repository.updateImageFormat(ImageOutputFormat.JPEG)
        repository.updateStabilizationMode(StabilizationMode.ON)
        repository.updateTargetFrameRate(TARGET_FPS_AUTO)
        advanceUntilIdle()

        val policy = CameraFeaturePolicy(
            aspectRatio = SettingConfig(defaultValue = AspectRatio.ONE_ONE),
            flashMode = SettingConfig(defaultValue = FlashMode.ON),
            imageFormat = SettingConfig(defaultValue = ImageOutputFormat.JPEG_ULTRA_HDR),
            stabilizationMode = SettingConfig(defaultValue = StabilizationMode.OFF),
            targetFrameRate = SettingConfig(defaultValue = TARGET_FPS_30)
        )
        val policyRepository = ProtoDataStoreSettingsDataSource(
            jcaSettings = testDataStore,
            defaultCaptureModeOverride = CaptureMode.STANDARD,
            cameraFeaturePolicy = policy
        )

        val settings = policyRepository.getCurrentDefaultCameraAppSettings()
        // Stored user preferences are preserved
        assertThat(settings.aspectRatio).isEqualTo(AspectRatio.THREE_FOUR)
        assertThat(settings.imageFormat).isEqualTo(ImageOutputFormat.JPEG)
        assertThat(settings.stabilizationMode).isEqualTo(StabilizationMode.ON)
        assertThat(settings.targetFrameRate).isEqualTo(TARGET_FPS_AUTO)
        // Policy default is used for the setting the user has not configured
        assertThat(settings.flashMode).isEqualTo(FlashMode.ON)
    }

    @Test
    fun cameraFeaturePolicyCameraEffectDefault_appliesUntilUserSelectsEffect() = runTest {
        val policyEffect = CameraEffectId("policy_effect")
        val policy = CameraFeaturePolicy(cameraEffect = SettingConfig(defaultValue = policyEffect))
        val policyRepository = ProtoDataStoreSettingsDataSource(
            jcaSettings = testDataStore,
            defaultCaptureModeOverride = CaptureMode.STANDARD,
            cameraFeaturePolicy = policy
        )

        assertThat(policyRepository.getCurrentDefaultCameraAppSettings().selectedCameraEffect)
            .isEqualTo(policyEffect)

        // An explicit selection, including no effect, takes precedence over the policy default.
        repository.updateSelectedCameraEffect(NONE_EFFECT_ID)
        advanceUntilIdle()

        assertThat(policyRepository.getCurrentDefaultCameraAppSettings().selectedCameraEffect)
            .isEqualTo(NONE_EFFECT_ID)
    }

    @Test
    fun mirrorMode_usesPolicyDefaultUntilUserSelectsValue() = runTest {
        val policy = CameraFeaturePolicy(
            mirrorMode = SettingConfig(defaultValue = MirrorMode.ON_FRONT_ONLY)
        )
        val policyRepository = ProtoDataStoreSettingsDataSource(
            jcaSettings = testDataStore,
            defaultCaptureModeOverride = CaptureMode.STANDARD,
            cameraFeaturePolicy = policy
        )
        assertThat(policyRepository.getCurrentDefaultCameraAppSettings().mirrorMode)
            .isEqualTo(MirrorMode.ON_FRONT_ONLY)

        policyRepository.updateMirrorMode(MirrorMode.OFF)
        advanceUntilIdle()

        assertThat(policyRepository.getCurrentDefaultCameraAppSettings().mirrorMode)
            .isEqualTo(MirrorMode.OFF)
    }

    @Test
    fun corrupted_proto_file_falls_back_to_default_settings() = runTest {
        testFile.writeBytes(byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte()))

        val cameraAppSettings = repository.getCurrentDefaultCameraAppSettings()

        advanceUntilIdle()
        assertThat(cameraAppSettings).isEqualTo(DEFAULT_CAMERA_APP_SETTINGS)
    }

    @Test
    fun read_failure_falls_back_to_default_settings() = runTest {
        val failingDataStore = object : DataStore<CameraAppSettingsProto> {
            override val data: Flow<CameraAppSettingsProto> =
                flow { throw IOException("Unable to read settings.") }

            override suspend fun updateData(
                transform: suspend (t: CameraAppSettingsProto) -> CameraAppSettingsProto
            ): CameraAppSettingsProto = throw UnsupportedOperationException()
        }
        val failingRepository = ProtoDataStoreSettingsDataSource(
            jcaSettings = failingDataStore,
            defaultCaptureModeOverride = CaptureMode.STANDARD
        )

        val cameraAppSettings = failingRepository.getCurrentDefaultCameraAppSettings()

        advanceUntilIdle()
        assertThat(cameraAppSettings).isEqualTo(DEFAULT_CAMERA_APP_SETTINGS)
    }

    @Test(expected = IllegalStateException::class)
    fun non_io_exception_is_rethrown() = runTest {
        val failingDataStore = object : DataStore<CameraAppSettingsProto> {
            override val data: Flow<CameraAppSettingsProto> =
                flow { throw IllegalStateException("Unexpected failure.") }

            override suspend fun updateData(
                transform: suspend (t: CameraAppSettingsProto) -> CameraAppSettingsProto
            ): CameraAppSettingsProto = throw UnsupportedOperationException()
        }
        val failingRepository = ProtoDataStoreSettingsDataSource(
            jcaSettings = failingDataStore,
            defaultCaptureModeOverride = CaptureMode.STANDARD
        )

        val unused = failingRepository.getCurrentDefaultCameraAppSettings()
        assertThat(unused).isNotNull()
    }

    @Test
    fun create_initializes_datastore_with_capture_mode_override() = runTest {
        val createdDataSource = ProtoDataStoreSettingsDataSource.create(
            context = fakeContext(),
            defaultCaptureModeOverride = CaptureMode.VIDEO_ONLY
        )

        createdDataSource.updateAudioEnabled(false)
        val settings = createdDataSource.getCurrentDefaultCameraAppSettings()

        assertThat(settings.captureMode).isEqualTo(CaptureMode.VIDEO_ONLY)
        assertThat(settings.audioEnabled).isFalse()
        assertThat(File(tempFolder.root, "datastore/CameraAppSettings.pb").exists()).isTrue()
    }

    @Test
    fun create_runs_datastore_work_on_provided_dispatcher() = runTest {
        val testDispatcher = StandardTestDispatcher(testScheduler)
        var dispatchCount = 0
        val countingDispatcher = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                dispatchCount++
                testDispatcher.dispatch(context, block)
            }
        }
        val createdDataSource = ProtoDataStoreSettingsDataSource.create(
            context = fakeContext(),
            defaultCaptureModeOverride = CaptureMode.STANDARD,
            coroutineContext = backgroundScope.coroutineContext + countingDispatcher
        )

        createdDataSource.updateAudioEnabled(false)

        assertThat(dispatchCount).isGreaterThan(0)
        assertThat(createdDataSource.getCurrentDefaultCameraAppSettings().audioEnabled).isFalse()
    }

    @Test
    fun create_stops_datastore_when_provided_job_is_cancelled() = runTest {
        val parentJob = Job()
        val createdDataSource = ProtoDataStoreSettingsDataSource.create(
            context = fakeContext(),
            defaultCaptureModeOverride = CaptureMode.STANDARD,
            coroutineContext = StandardTestDispatcher(testScheduler) + parentJob
        )
        createdDataSource.updateAudioEnabled(false)

        parentJob.cancel()
        val result = runCatching { createdDataSource.updateAudioEnabled(true) }

        assertThat(result.exceptionOrNull()).isInstanceOf(CancellationException::class.java)
    }

    private fun fakeContext(): Context = object : ContextWrapper(null) {
        override fun getFilesDir(): File = tempFolder.root
    }
}
