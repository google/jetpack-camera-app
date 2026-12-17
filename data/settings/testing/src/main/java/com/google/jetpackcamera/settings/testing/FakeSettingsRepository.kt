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
package com.google.jetpackcamera.settings.testing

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
import com.google.jetpackcamera.model.StabilizationMode
import com.google.jetpackcamera.model.VideoQuality
import com.google.jetpackcamera.settings.SettingsRepository
import com.google.jetpackcamera.settings.model.CameraAppSettings
import com.google.jetpackcamera.settings.model.CameraFeaturePolicy
import com.google.jetpackcamera.settings.model.DEFAULT_CAMERA_APP_SETTINGS
import com.google.jetpackcamera.settings.model.withDefaultCaptureSubModeSelection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class FakeSettingsRepository(
    initialSettings: CameraAppSettings = DEFAULT_CAMERA_APP_SETTINGS
) : SettingsRepository {

    constructor(
        cameraFeaturePolicy: CameraFeaturePolicy,
        initialSettings: CameraAppSettings = DEFAULT_CAMERA_APP_SETTINGS
    ) : this(cameraFeaturePolicy.toCameraAppSettings(initialSettings))
    private val _defaultCameraAppSettings = MutableStateFlow(initialSettings)
    override val defaultCameraAppSettings: Flow<CameraAppSettings> =
        _defaultCameraAppSettings.asStateFlow()

    override suspend fun getCurrentDefaultCameraAppSettings() = _defaultCameraAppSettings.value

    override suspend fun updateDefaultLensFacing(lensFacing: LensFacing) {
        _defaultCameraAppSettings.value =
            _defaultCameraAppSettings.value.copy(cameraLensFacing = lensFacing)
    }

    override suspend fun updateDarkModeStatus(darkMode: DarkMode) {
        _defaultCameraAppSettings.value = _defaultCameraAppSettings.value.copy(darkMode = darkMode)
    }

    override suspend fun updateFlashModeStatus(flashMode: FlashMode) {
        _defaultCameraAppSettings.value = _defaultCameraAppSettings.value.copy(
            flashMode = flashMode
        )
    }

    override suspend fun updateSelectedCameraEffect(selectedCameraEffect: CameraEffectId) {
        _defaultCameraAppSettings.value =
            _defaultCameraAppSettings.value.copy(selectedCameraEffect = selectedCameraEffect)
    }

    override suspend fun updateLowLightBoostPriority(lowLightBoostPriority: LowLightBoostPriority) {
        _defaultCameraAppSettings.value =
            _defaultCameraAppSettings.value.copy(lowLightBoostPriority = lowLightBoostPriority)
    }

    override suspend fun updateStabilizationMode(stabilizationMode: StabilizationMode) {
        _defaultCameraAppSettings.value =
            _defaultCameraAppSettings.value.copy(stabilizationMode = stabilizationMode)
    }

    override suspend fun updateDynamicRange(dynamicRange: DynamicRange) {
        _defaultCameraAppSettings.value =
            _defaultCameraAppSettings.value.copy(dynamicRange = dynamicRange)
    }

    override suspend fun updateAspectRatio(aspectRatio: AspectRatio) {
        _defaultCameraAppSettings.value =
            _defaultCameraAppSettings.value.copy(aspectRatio = aspectRatio)
    }

    override suspend fun updateTargetFrameRate(targetFrameRate: Int) {
        _defaultCameraAppSettings.value =
            _defaultCameraAppSettings.value.copy(targetFrameRate = targetFrameRate)
    }

    override suspend fun updateImageFormat(imageFormat: ImageOutputFormat) {
        _defaultCameraAppSettings.value =
            _defaultCameraAppSettings.value.copy(imageFormat = imageFormat)
    }

    override suspend fun updateMirrorMode(mirrorMode: MirrorMode) {
        _defaultCameraAppSettings.value =
            _defaultCameraAppSettings.value.copy(mirrorMode = mirrorMode)
    }

    override suspend fun updateMaxVideoDuration(durationMillis: Long) {
        _defaultCameraAppSettings.value =
            _defaultCameraAppSettings.value.copy(maxVideoDurationMillis = durationMillis)
    }

    override suspend fun updateVideoQuality(videoQuality: VideoQuality) {
        _defaultCameraAppSettings.value =
            _defaultCameraAppSettings.value.copy(videoQuality = videoQuality)
    }

    override suspend fun updateAudioEnabled(isAudioEnabled: Boolean) {
        _defaultCameraAppSettings.value =
            _defaultCameraAppSettings.value.copy(audioEnabled = isAudioEnabled)
    }

    override suspend fun updateLocationEnabled(locationEnabled: Boolean) {
        _defaultCameraAppSettings.update {
            it.copy(locationEnabled = locationEnabled)
        }
    }

    override suspend fun updateGridType(gridType: GridType) {
        _defaultCameraAppSettings.update {
            it.copy(gridType = gridType)
        }
    }

    override suspend fun updateDefaultCaptureSubMode(
        captureMode: CaptureMode,
        captureSubModeId: CaptureSubModeId?
    ) {
        _defaultCameraAppSettings.update {
            it.withDefaultCaptureSubModeSelection(captureMode, captureSubModeId)
        }
    }
}
