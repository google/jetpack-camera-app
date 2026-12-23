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
@file:kotlin.OptIn(InternalCameraApi::class)

package com.google.jetpackcamera.core.camera

import android.content.Context
import android.graphics.Rect
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.os.Build
import android.util.Rational
import android.util.Size
import android.view.Surface
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.core.camera.testing.FakeCameraSystem
import com.google.jetpackcamera.model.AspectRatio
import com.google.jetpackcamera.model.DebugSettings
import com.google.jetpackcamera.model.DeviceRotation
import com.google.jetpackcamera.model.FlashMode
import com.google.jetpackcamera.model.Illuminant
import com.google.jetpackcamera.model.LensFacing
import com.google.jetpackcamera.model.TestPattern
import com.google.jetpackcamera.model.VideoQuality
import com.google.jetpackcamera.settings.model.CameraAppSettings
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDisplay

@OptIn(ExperimentalCamera2Interop::class)
@RunWith(RobolectricTestRunner::class)
class CameraSessionTest {

    @Test
    fun isSensorOutputLandscape_landscapeSensor_returnsExpectedOrientation() {
        val landscapeSensorRect = Rect(0, 0, 4000, 3000)

        assertThat(isSensorOutputLandscape(0, landscapeSensorRect)).isTrue()
        assertThat(isSensorOutputLandscape(180, landscapeSensorRect)).isTrue()
        assertThat(isSensorOutputLandscape(90, landscapeSensorRect)).isFalse()
        assertThat(isSensorOutputLandscape(270, landscapeSensorRect)).isFalse()
    }

    @Test
    fun isSensorOutputLandscape_portraitSensor_returnsExpectedOrientation() {
        val portraitSensorRect = Rect(0, 0, 3000, 4000)

        assertThat(isSensorOutputLandscape(0, portraitSensorRect)).isFalse()
        assertThat(isSensorOutputLandscape(180, portraitSensorRect)).isFalse()
        assertThat(isSensorOutputLandscape(90, portraitSensorRect)).isTrue()
        assertThat(isSensorOutputLandscape(270, portraitSensorRect)).isTrue()
    }

    @Test
    fun getViewPortAspectRatio_landscapeSensorRotated90Or270_returnsPortraitAspectRatio() {
        val landscapeSensorRect = Rect(0, 0, 4000, 3000)

        for (rotationDegrees in listOf(90, 270)) {
            assertThat(
                getViewPortAspectRatio(
                    rotationDegrees,
                    landscapeSensorRect,
                    AspectRatio.THREE_FOUR
                )
            ).isEqualTo(Rational(3, 4))
            assertThat(
                getViewPortAspectRatio(
                    rotationDegrees,
                    landscapeSensorRect,
                    AspectRatio.NINE_SIXTEEN
                )
            ).isEqualTo(Rational(9, 16))
            assertThat(
                getViewPortAspectRatio(
                    rotationDegrees,
                    landscapeSensorRect,
                    AspectRatio.ONE_ONE
                )
            ).isEqualTo(Rational(1, 1))
        }
    }

    @Test
    fun getViewPortAspectRatio_landscapeSensorRotated0Or180_returnsLandscapeAspectRatio() {
        val landscapeSensorRect = Rect(0, 0, 4000, 3000)

        for (rotationDegrees in listOf(0, 180)) {
            assertThat(
                getViewPortAspectRatio(
                    rotationDegrees,
                    landscapeSensorRect,
                    AspectRatio.THREE_FOUR
                )
            ).isEqualTo(Rational(4, 3))
            assertThat(
                getViewPortAspectRatio(
                    rotationDegrees,
                    landscapeSensorRect,
                    AspectRatio.NINE_SIXTEEN
                )
            ).isEqualTo(Rational(16, 9))
            assertThat(
                getViewPortAspectRatio(
                    rotationDegrees,
                    landscapeSensorRect,
                    AspectRatio.ONE_ONE
                )
            ).isEqualTo(Rational(1, 1))
        }
    }

    @Test
    fun getViewPortAspectRatio_portraitSensorRotated0Or180_returnsPortraitAspectRatio() {
        val portraitSensorRect = Rect(0, 0, 3000, 4000)

        for (rotationDegrees in listOf(0, 180)) {
            assertThat(
                getViewPortAspectRatio(
                    rotationDegrees,
                    portraitSensorRect,
                    AspectRatio.THREE_FOUR
                )
            ).isEqualTo(Rational(3, 4))
            assertThat(
                getViewPortAspectRatio(
                    rotationDegrees,
                    portraitSensorRect,
                    AspectRatio.NINE_SIXTEEN
                )
            ).isEqualTo(Rational(9, 16))
            assertThat(
                getViewPortAspectRatio(
                    rotationDegrees,
                    portraitSensorRect,
                    AspectRatio.ONE_ONE
                )
            ).isEqualTo(Rational(1, 1))
        }
    }

    @Test
    fun getViewPortAspectRatio_portraitSensorRotated90Or270_returnsLandscapeAspectRatio() {
        val portraitSensorRect = Rect(0, 0, 3000, 4000)

        for (rotationDegrees in listOf(90, 270)) {
            assertThat(
                getViewPortAspectRatio(
                    rotationDegrees,
                    portraitSensorRect,
                    AspectRatio.THREE_FOUR
                )
            ).isEqualTo(Rational(4, 3))
            assertThat(
                getViewPortAspectRatio(
                    rotationDegrees,
                    portraitSensorRect,
                    AspectRatio.NINE_SIXTEEN
                )
            ).isEqualTo(Rational(16, 9))
            assertThat(
                getViewPortAspectRatio(
                    rotationDegrees,
                    portraitSensorRect,
                    AspectRatio.ONE_ONE
                )
            ).isEqualTo(Rational(1, 1))
        }
    }

    @Test
    fun getVideoQualityFromResolution_landscapeResolutions_returnsExpectedQuality() {
        assertThat(getVideoQualityFromResolution(Size(640, 480))).isEqualTo(VideoQuality.SD)
        assertThat(getVideoQualityFromResolution(Size(1280, 720))).isEqualTo(VideoQuality.HD)
        assertThat(getVideoQualityFromResolution(Size(1920, 1080))).isEqualTo(VideoQuality.FHD)
        assertThat(getVideoQualityFromResolution(Size(2560, 1440))).isEqualTo(VideoQuality.FHD)
        assertThat(getVideoQualityFromResolution(Size(3840, 2160))).isEqualTo(VideoQuality.UHD)
    }

    @Test
    fun getVideoQualityFromResolution_portraitResolutions_returnsExpectedQuality() {
        assertThat(getVideoQualityFromResolution(Size(480, 640))).isEqualTo(VideoQuality.SD)
        assertThat(getVideoQualityFromResolution(Size(720, 1280))).isEqualTo(VideoQuality.HD)
        assertThat(getVideoQualityFromResolution(Size(1080, 1920))).isEqualTo(VideoQuality.FHD)
        assertThat(getVideoQualityFromResolution(Size(1440, 2560))).isEqualTo(VideoQuality.FHD)
        assertThat(getVideoQualityFromResolution(Size(2160, 3840))).isEqualTo(VideoQuality.UHD)
    }

    @Test
    fun getVideoQualityFromResolution_rangeBoundaries_returnsExpectedQuality() {
        assertThat(getVideoQualityFromResolution(Size(320, 240)))
            .isEqualTo(VideoQuality.UNSPECIFIED)
        assertThat(getVideoQualityFromResolution(Size(320, 241))).isEqualTo(VideoQuality.SD)
        assertThat(getVideoQualityFromResolution(Size(1280, 719))).isEqualTo(VideoQuality.SD)
        assertThat(getVideoQualityFromResolution(Size(1280, 720))).isEqualTo(VideoQuality.HD)
        assertThat(getVideoQualityFromResolution(Size(1920, 1079))).isEqualTo(VideoQuality.HD)
        assertThat(getVideoQualityFromResolution(Size(1920, 1080))).isEqualTo(VideoQuality.FHD)
        assertThat(getVideoQualityFromResolution(Size(3840, 2159))).isEqualTo(VideoQuality.FHD)
        assertThat(getVideoQualityFromResolution(Size(3840, 2160))).isEqualTo(VideoQuality.UHD)
        assertThat(getVideoQualityFromResolution(Size(7680, 4319))).isEqualTo(VideoQuality.UHD)
        assertThat(getVideoQualityFromResolution(Size(7680, 4320)))
            .isEqualTo(VideoQuality.UNSPECIFIED)
    }

    @Test
    fun getVideoQualityFromResolution_nullResolution_returnsUnspecified() {
        assertThat(getVideoQualityFromResolution(null)).isEqualTo(VideoQuality.UNSPECIFIED)
    }

    @Test
    fun cropRectDimensions_rotatedLandscapeCropRect_swapsToPortrait() {
        val landscapeCropRect = Rect(0, 0, 1280, 720)
        assertThat(getWidthFromCropRect(landscapeCropRect, rotationDegrees = 90)).isEqualTo(720)
        assertThat(getHeightFromCropRect(landscapeCropRect, rotationDegrees = 90)).isEqualTo(1280)
        assertThat(getWidthFromCropRect(landscapeCropRect, rotationDegrees = 270)).isEqualTo(720)
        assertThat(getHeightFromCropRect(landscapeCropRect, rotationDegrees = 270)).isEqualTo(1280)
    }

    @Test
    fun cropRectDimensions_unrotatedPortraitCropRect_preservesPortrait() {
        val portraitCropRect = Rect(0, 0, 720, 1280)
        assertThat(getWidthFromCropRect(portraitCropRect, rotationDegrees = 0)).isEqualTo(720)
        assertThat(getHeightFromCropRect(portraitCropRect, rotationDegrees = 0)).isEqualTo(1280)
        assertThat(getWidthFromCropRect(portraitCropRect, rotationDegrees = 180)).isEqualTo(720)
        assertThat(getHeightFromCropRect(portraitCropRect, rotationDegrees = 180)).isEqualTo(1280)
    }

    @Test
    fun cropRectDimensions_unrotatedLandscapeCropRect_preservesLandscape() {
        val landscapeCropRect = Rect(0, 0, 1280, 720)
        assertThat(getWidthFromCropRect(landscapeCropRect, rotationDegrees = 0)).isEqualTo(1280)
        assertThat(getHeightFromCropRect(landscapeCropRect, rotationDegrees = 0)).isEqualTo(720)
        assertThat(getWidthFromCropRect(landscapeCropRect, rotationDegrees = 180)).isEqualTo(1280)
        assertThat(getHeightFromCropRect(landscapeCropRect, rotationDegrees = 180)).isEqualTo(720)
    }

    @Test
    fun cropRectDimensions_nullCropRect_returnsZero() {
        assertThat(getWidthFromCropRect(null, rotationDegrees = 0)).isEqualTo(0)
        assertThat(getHeightFromCropRect(null, rotationDegrees = 0)).isEqualTo(0)
        assertThat(getWidthFromCropRect(null, rotationDegrees = 90)).isEqualTo(0)
        assertThat(getHeightFromCropRect(null, rotationDegrees = 90)).isEqualTo(0)
    }

    @Test
    fun previewTargetRotation_syncsWithWindowRotationInPlace_independentlyOfDeviceRotation() {
        val expectedSurfaceRotations = mapOf(
            DeviceRotation.Natural to Surface.ROTATION_0,
            DeviceRotation.Rotated270 to Surface.ROTATION_90,
            DeviceRotation.Rotated180 to Surface.ROTATION_180,
            DeviceRotation.Rotated90 to Surface.ROTATION_270
        )

        for (initialWindowRot in DeviceRotation.entries) {
            val preview = Preview.Builder().applyWindowRotation(initialWindowRot).build()
            val imageCapture = ImageCapture.Builder()
                .setTargetRotation(DeviceRotation.Natural.toUiSurfaceRotation())
                .build()
            val group = UseCaseGroup.Builder()
                .addUseCase(preview)
                .addUseCase(imageCapture)
                .build()

            assertThat(preview.targetRotation)
                .isEqualTo(expectedSurfaceRotations.getValue(initialWindowRot))

            for (updatedWindowRot in DeviceRotation.entries) {
                for (deviceRot in DeviceRotation.entries) {
                    imageCapture.targetRotation = deviceRot.toUiSurfaceRotation()
                    applyWindowRotation(updatedWindowRot, group)

                    assertThat(preview.targetRotation)
                        .isEqualTo(expectedSurfaceRotations.getValue(updatedWindowRot))
                    assertThat(imageCapture.targetRotation)
                        .isEqualTo(deviceRot.toUiSurfaceRotation())
                }
            }
        }
    }

    @Test
    fun transientSessionSettingsAndFakeCameraSystem_trackWindowRotation() {
        val baseTransient = TransientSessionSettings(
            isAudioEnabled = true,
            deviceRotation = DeviceRotation.Natural,
            flashMode = FlashMode.OFF,
            primaryLensFacing = LensFacing.BACK,
            zoomRatios = mapOf(LensFacing.BACK to 1f),
            testPattern = TestPattern.Off
        )
        assertThat(baseTransient.windowRotation).isEqualTo(DeviceRotation.Natural)
        assertThat(baseTransient.copy(windowRotation = DeviceRotation.Rotated90))
            .isNotEqualTo(baseTransient)

        val fakeSystem = FakeCameraSystem()
        assertThat(fakeSystem.windowRotation).isEqualTo(DeviceRotation.Natural)
        fakeSystem.setWindowRotation(DeviceRotation.Rotated180)
        assertThat(fakeSystem.windowRotation).isEqualTo(DeviceRotation.Rotated180)
    }

    @Test
    fun computeIsPreviewLandscape_updatesWhenApplyWindowRotationChangesPreviewTargetRotation() {
        val landscapeSensorRect = Rect(0, 0, 4000, 3000)
        // Standard back camera mounted at 90 degrees clockwise relative to natural portrait.
        val backCameraSensorRotation: (Int) -> Int = { surfaceRotation ->
            val targetDegrees = when (surfaceRotation) {
                Surface.ROTATION_0 -> 0
                Surface.ROTATION_90 -> 90
                Surface.ROTATION_180 -> 180
                Surface.ROTATION_270 -> 270
                else -> 0
            }
            (90 - targetDegrees + 360) % 360
        }

        val preview = Preview.Builder().applyWindowRotation(DeviceRotation.Natural).build()
        val group = UseCaseGroup.Builder().addUseCase(preview).build()

        assertThat(
            computeIsPreviewLandscape(group, landscapeSensorRect, backCameraSensorRotation)
        ).isFalse()

        applyWindowRotation(DeviceRotation.Rotated270, group)
        assertThat(
            computeIsPreviewLandscape(group, landscapeSensorRect, backCameraSensorRotation)
        ).isTrue()

        applyWindowRotation(DeviceRotation.Rotated180, group)
        assertThat(
            computeIsPreviewLandscape(group, landscapeSensorRect, backCameraSensorRotation)
        ).isFalse()

        applyWindowRotation(DeviceRotation.Rotated90, group)
        assertThat(
            computeIsPreviewLandscape(group, landscapeSensorRect, backCameraSensorRotation)
        ).isTrue()

        val groupWithoutPreview = UseCaseGroup.Builder()
            .addUseCase(ImageCapture.Builder().build())
            .build()
        assertThat(
            computeIsPreviewLandscape(
                groupWithoutPreview,
                landscapeSensorRect,
                backCameraSensorRotation
            )
        ).isNull()
    }

    @Test
    fun computeIsPreviewLandscape_landscapeNaturalDevice_updatesWithWindowRotation() {
        val landscapeSensorRect = Rect(0, 0, 4000, 3000)
        // Landscape-natural tablet camera mounted at 0 degrees relative to natural landscape.
        val tabletSensorRotation: (Int) -> Int = { surfaceRotation ->
            val targetDegrees = when (surfaceRotation) {
                Surface.ROTATION_0 -> 0
                Surface.ROTATION_90 -> 90
                Surface.ROTATION_180 -> 180
                Surface.ROTATION_270 -> 270
                else -> 0
            }
            (360 - targetDegrees) % 360
        }

        val preview = Preview.Builder().applyWindowRotation(DeviceRotation.Natural).build()
        val group = UseCaseGroup.Builder().addUseCase(preview).build()

        assertThat(
            computeIsPreviewLandscape(group, landscapeSensorRect, tabletSensorRotation)
        ).isTrue()

        applyWindowRotation(DeviceRotation.Rotated270, group)
        assertThat(
            computeIsPreviewLandscape(group, landscapeSensorRect, tabletSensorRotation)
        ).isFalse()

        applyWindowRotation(DeviceRotation.Rotated180, group)
        assertThat(
            computeIsPreviewLandscape(group, landscapeSensorRect, tabletSensorRotation)
        ).isTrue()

        applyWindowRotation(DeviceRotation.Rotated90, group)
        assertThat(
            computeIsPreviewLandscape(group, landscapeSensorRect, tabletSensorRotation)
        ).isFalse()
    }

    @Test
    fun toTransientSessionSettings_mapsAllFieldsAndWindowRotation() {
        val appSettings = CameraAppSettings(
            cameraLensFacing = LensFacing.FRONT,
            audioEnabled = false,
            deviceRotation = DeviceRotation.Rotated90,
            flashMode = FlashMode.ON,
            defaultZoomRatios = mapOf(LensFacing.FRONT to 2.0f),
            debugSettings = DebugSettings(testPattern = TestPattern.ColorBars)
        )

        val transientSettings = appSettings.toTransientSessionSettings(
            windowRotation = DeviceRotation.Rotated270
        )

        assertThat(transientSettings).isEqualTo(
            TransientSessionSettings(
                isAudioEnabled = false,
                deviceRotation = DeviceRotation.Rotated90,
                flashMode = FlashMode.ON,
                primaryLensFacing = LensFacing.FRONT,
                zoomRatios = mapOf(LensFacing.FRONT to 2.0f),
                testPattern = TestPattern.ColorBars,
                windowRotation = DeviceRotation.Rotated270
            )
        )
    }

    @Test
    fun resolveInitialWindowRotation_readsDefaultDisplayRotation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val shadowDisplay = shadowOf(ShadowDisplay.getDefaultDisplay())
        try {
            shadowDisplay.setRotation(Surface.ROTATION_0)
            assertThat(resolveInitialWindowRotation(context)).isEqualTo(DeviceRotation.Natural)

            shadowDisplay.setRotation(Surface.ROTATION_90)
            assertThat(resolveInitialWindowRotation(context)).isEqualTo(DeviceRotation.Rotated270)

            shadowDisplay.setRotation(Surface.ROTATION_180)
            assertThat(resolveInitialWindowRotation(context)).isEqualTo(DeviceRotation.Rotated180)

            shadowDisplay.setRotation(Surface.ROTATION_270)
            assertThat(resolveInitialWindowRotation(context)).isEqualTo(DeviceRotation.Rotated90)
        } finally {
            shadowDisplay.setRotation(Surface.ROTATION_0)
        }
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.VANILLA_ICE_CREAM])
    fun updateLowLightBoostAeMode_lowLightBoostWithAeModeSupport_setsLowLightBoostAeMode() {
        val builder = CaptureRequestOptions.Builder()

        builder.updateLowLightBoostAeMode(
            flashMode = FlashMode.LOW_LIGHT_BOOST,
            supportedIlluminants = setOf(Illuminant.LOW_LIGHT_BOOST_AE_MODE)
        )

        assertThat(builder.build().getCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE))
            .isEqualTo(CameraMetadata.CONTROL_AE_MODE_ON_LOW_LIGHT_BOOST_BRIGHTNESS_PRIORITY)
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.VANILLA_ICE_CREAM])
    fun updateLowLightBoostAeMode_lowLightBoostWithCameraEffect_clearsAeMode() {
        val builder = CaptureRequestOptions.Builder().setCaptureRequestOption(
            CaptureRequest.CONTROL_AE_MODE,
            CameraMetadata.CONTROL_AE_MODE_ON_LOW_LIGHT_BOOST_BRIGHTNESS_PRIORITY
        )

        builder.updateLowLightBoostAeMode(
            flashMode = FlashMode.LOW_LIGHT_BOOST,
            supportedIlluminants = setOf(Illuminant.LOW_LIGHT_BOOST_CAMERA_EFFECT)
        )

        assertThat(builder.build().getCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE))
            .isNull()
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.VANILLA_ICE_CREAM])
    fun updateLowLightBoostAeMode_otherFlashMode_clearsAeMode() {
        val builder = CaptureRequestOptions.Builder()
        builder.updateLowLightBoostAeMode(
            flashMode = FlashMode.LOW_LIGHT_BOOST,
            supportedIlluminants = setOf(Illuminant.LOW_LIGHT_BOOST_AE_MODE)
        )

        builder.updateLowLightBoostAeMode(
            flashMode = FlashMode.OFF,
            supportedIlluminants = setOf(Illuminant.LOW_LIGHT_BOOST_AE_MODE)
        )

        assertThat(builder.build().getCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE))
            .isNull()
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.VANILLA_ICE_CREAM])
    fun updateLowLightBoostAeMode_keepsOtherOptions() {
        val builder = CaptureRequestOptions.Builder().setCaptureRequestOption(
            CaptureRequest.SENSOR_TEST_PATTERN_MODE,
            CameraMetadata.SENSOR_TEST_PATTERN_MODE_COLOR_BARS
        )

        builder.updateLowLightBoostAeMode(
            flashMode = FlashMode.LOW_LIGHT_BOOST,
            supportedIlluminants = setOf(Illuminant.LOW_LIGHT_BOOST_AE_MODE)
        )

        val options = builder.build()
        assertThat(options.getCaptureRequestOption(CaptureRequest.SENSOR_TEST_PATTERN_MODE))
            .isEqualTo(CameraMetadata.SENSOR_TEST_PATTERN_MODE_COLOR_BARS)
        assertThat(options.getCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE))
            .isEqualTo(CameraMetadata.CONTROL_AE_MODE_ON_LOW_LIGHT_BOOST_BRIGHTNESS_PRIORITY)
    }
}
