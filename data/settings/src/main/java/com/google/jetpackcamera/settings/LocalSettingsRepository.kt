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
import com.google.jetpackcamera.settings.model.CameraAppSettings
import com.google.jetpackcamera.settings.model.CameraFeaturePolicy
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Implementation of [SettingsRepository] delegating to [SettingsDataSource].
 */
class LocalSettingsRepository @Inject constructor(
    private val settingsDataSource: SettingsDataSource,
    private val cameraFeaturePolicy: CameraFeaturePolicy = CameraFeaturePolicy()
) : SettingsRepository {

    override val defaultCameraAppSettings: Flow<CameraAppSettings> =
        settingsDataSource.defaultCameraAppSettings.map { storedSettings ->
            cameraFeaturePolicy.enforceRestrictions(storedSettings)
        }

    override suspend fun getCurrentDefaultCameraAppSettings(): CameraAppSettings =
        defaultCameraAppSettings.first()

    override suspend fun updateDefaultLensFacing(lensFacing: LensFacing) {
        settingsDataSource.updateDefaultLensFacing(lensFacing)
    }

    override suspend fun updateDarkModeStatus(darkMode: DarkMode) {
        settingsDataSource.updateDarkModeStatus(darkMode)
    }

    override suspend fun updateFlashModeStatus(flashMode: FlashMode) {
        settingsDataSource.updateFlashModeStatus(flashMode)
    }

    override suspend fun updateAspectRatio(aspectRatio: AspectRatio) {
        settingsDataSource.updateAspectRatio(aspectRatio)
    }

    override suspend fun updateSelectedCameraEffect(selectedCameraEffect: CameraEffectId) {
        settingsDataSource.updateSelectedCameraEffect(selectedCameraEffect)
    }

    override suspend fun updateLowLightBoostPriority(lowLightBoostPriority: LowLightBoostPriority) {
        settingsDataSource.updateLowLightBoostPriority(lowLightBoostPriority)
    }

    override suspend fun updateStabilizationMode(stabilizationMode: StabilizationMode) {
        settingsDataSource.updateStabilizationMode(stabilizationMode)
    }

    override suspend fun updateDynamicRange(dynamicRange: DynamicRange) {
        settingsDataSource.updateDynamicRange(dynamicRange)
    }

    override suspend fun updateTargetFrameRate(targetFrameRate: Int) {
        settingsDataSource.updateTargetFrameRate(targetFrameRate)
    }

    override suspend fun updateImageFormat(imageFormat: ImageOutputFormat) {
        settingsDataSource.updateImageFormat(imageFormat)
    }

    override suspend fun updateMirrorMode(mirrorMode: MirrorMode) {
        settingsDataSource.updateMirrorMode(mirrorMode)
    }

    override suspend fun updateMaxVideoDuration(durationMillis: Long) {
        settingsDataSource.updateMaxVideoDuration(durationMillis)
    }

    override suspend fun updateVideoQuality(videoQuality: VideoQuality) {
        settingsDataSource.updateVideoQuality(videoQuality)
    }

    override suspend fun updateAudioEnabled(isAudioEnabled: Boolean) {
        settingsDataSource.updateAudioEnabled(isAudioEnabled)
    }

    override suspend fun updateLocationEnabled(locationEnabled: Boolean) {
        settingsDataSource.updateLocationEnabled(locationEnabled)
    }

    override suspend fun updateGridType(gridType: GridType) {
        settingsDataSource.updateGridType(gridType)
    }

    override suspend fun updateDefaultCaptureSubMode(
        captureMode: CaptureMode,
        captureSubModeId: CaptureSubModeId?
    ) {
        settingsDataSource.updateDefaultCaptureSubMode(captureMode, captureSubModeId)
    }
}
