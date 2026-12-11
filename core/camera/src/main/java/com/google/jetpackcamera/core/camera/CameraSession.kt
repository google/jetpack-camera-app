/*
 * Copyright (C) 2024 The Android Open Source Project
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

import android.Manifest
import android.app.admin.DevicePolicyManager
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Rect
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.location.Location
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import android.util.Range
import android.util.Rational
import android.util.Size
import androidx.annotation.MainThread
import androidx.annotation.OptIn
import androidx.annotation.RequiresApi
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraEffect
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraState as CXCameraState
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.core.TorchState
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.ViewPort
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.video.AudioStats
import androidx.camera.video.ExperimentalPersistentRecording
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileDescriptorOutputOptions
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.video.VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED
import androidx.camera.video.VideoRecordEvent.Finalize.ERROR_NONE
import androidx.core.content.ContextCompat
import androidx.core.content.ContextCompat.checkSelfPermission
import androidx.core.net.toFile
import androidx.lifecycle.asFlow
import com.google.jetpackcamera.core.camera.submode.CameraSessionBinding
import com.google.jetpackcamera.core.common.FilePathGenerator
import com.google.jetpackcamera.core.common.ignoreResult
import com.google.jetpackcamera.model.AspectRatio
import com.google.jetpackcamera.model.CameraError
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.model.CaptureSubModeId
import com.google.jetpackcamera.model.DeviceRotation
import com.google.jetpackcamera.model.DynamicRange
import com.google.jetpackcamera.model.FlashMode
import com.google.jetpackcamera.model.Illuminant
import com.google.jetpackcamera.model.ImageOutputFormat
import com.google.jetpackcamera.model.LensFacing
import com.google.jetpackcamera.model.LowLightBoostState
import com.google.jetpackcamera.model.MirrorMode
import com.google.jetpackcamera.model.SaveLocation
import com.google.jetpackcamera.model.StabilizationMode
import com.google.jetpackcamera.model.TARGET_FPS_AUTO
import com.google.jetpackcamera.model.TestPattern
import com.google.jetpackcamera.model.VideoQuality
import com.google.jetpackcamera.model.VideoQuality.FHD
import com.google.jetpackcamera.model.VideoQuality.HD
import com.google.jetpackcamera.model.VideoQuality.SD
import com.google.jetpackcamera.model.VideoQuality.UHD
import com.google.jetpackcamera.settings.model.CameraConstraints
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.util.concurrent.Executor
import javax.inject.Provider
import kotlin.coroutines.ContinuationInterceptor
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.atomicfu.atomic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "CameraSession"

// Ranges are matched against the short edge of the video resolution (orientation-invariant).
// FHD intentionally extends up to 2159 so intermediate resolutions like 1440p (QHD) map to FHD
// rather than falling into a gap and resolving to UNSPECIFIED.
private val QUALITY_RANGE_MAP = mapOf(
    UHD to Range.create(2160, 4319),
    FHD to Range.create(1080, 2159),
    HD to Range.create(720, 1079),
    SD to Range.create(241, 719)
)

@ExperimentalCamera2Interop
internal suspend fun CameraSessionContext.runSingleCameraSession(
    sessionSettings: PerpetualSessionSettings.SingleCamera,
    // TODO(tm): ImageCapture should go through an event channel like VideoCapture
    // Called before the session unbinds its use cases to restart (for example, when the lens
    // changes). Suspends until it is safe to stop the session, such as when no still captures are
    // in flight, and returns the restart to pass to onImageCaptureBound.
    awaitCapturesBeforeRestart: suspend () -> CaptureSessionGate.Restart,
    // Called from the session's coroutine once the camera is bound after the given restart, with
    // the session's ImageCapture. The ImageCapture is null if the session cannot take still
    // captures, for example in video-only capture mode or because the session failed to start.
    onImageCaptureBound: suspend (CaptureSessionGate.Restart, ImageCapture?, LensFacing) -> Unit
) = coroutineScope {
    Log.d(TAG, "Starting new single camera session")
    val initialLensFacing = transientSettings.filterNotNull().first().primaryLensFacing
    val initialCameraSelector = initialLensFacing.toCameraSelector()

    // only create video use case in standard or video_only
    val videoCaptureUseCase = try {
        when (sessionSettings.captureMode) {
            CaptureMode.STANDARD, CaptureMode.VIDEO_ONLY -> withContext(backgroundContext) {
                createVideoUseCase(
                    cameraProvider.getCameraInfo(initialCameraSelector),
                    sessionSettings.aspectRatio,
                    sessionSettings.targetFrameRate,
                    sessionSettings.stabilizationMode,
                    sessionSettings.dynamicRange,
                    sessionSettings.videoQuality,
                    sessionSettings.mirrorMode
                )
            }

            else -> {
                null
            }
        }
    } catch (e: IllegalArgumentException) {
        Log.e(TAG, "Failed to create video use case (stream config error)", e)
        currentCameraState.update { old ->
            old.copy(
                isCameraRunning = false,
                cameraError = if (cameraProvider.availableCameraInfos.isEmpty()) {
                    CameraError.CameraRemoved
                } else {
                    CameraError.StreamConfigError
                }
            )
        }
        // The session cannot start. Fail still captures instead of leaving them to wait for it.
        onImageCaptureBound(awaitCapturesBeforeRestart(), null, initialLensFacing)
        kotlinx.coroutines.awaitCancellation()
    }

    launch {
        processVideoControlEvents(
            videoCaptureUseCase,
            captureTypeSuffix = if (sessionSettings.activeCameraEffect != null) {
                "SingleStream"
            } else {
                "MultiStream"
            }
        )
    }

    transientSettings
        .filterNotNull()
        .distinctUntilChanged { old, new ->
            (
                old.primaryLensFacing == new.primaryLensFacing &&
                    !(
                        (old.flashMode == FlashMode.LOW_LIGHT_BOOST) xor
                            (new.flashMode == FlashMode.LOW_LIGHT_BOOST)
                        )
                )
        }
        // Rebinding below stops the camera, which aborts any still capture in flight, so wait for
        // in-flight captures to finish before each rebind.
        .map { it to awaitCapturesBeforeRestart() }
        .collectLatest { (currentTransientSettings, restart) ->
            coroutineScope sessionScope@{
                cameraProvider.unbindAll()
                val baseSelector = currentTransientSettings.primaryLensFacing
                    .toCameraSelector()
                // Set when the camera is bound through a sub-mode's transformed selector, so that a
                // failure to bind it can fall back to the default sub-mode.
                var boundSubModeId: CaptureSubModeId? = null

                try {
                    // Resolving the selector (e.g. querying extension availability) and its
                    // CameraInfo can issue blocking camera metadata queries, so this is kept off
                    // the calling (typically main) thread.
                    val (currentCameraSelector, cameraInfo) = withContext(backgroundContext) {
                        val activeSubModeKey = sessionSettings.activeCaptureSubMode
                        val activeProvider = activeSubModeKey?.let { captureSubModeProviders[it] }
                        val activeBinding = activeProvider?.sessionBinding
                            as? CameraSessionBinding.SingleCamera
                        if (activeBinding != null) {
                            try {
                                val selector = activeBinding.transformCameraSelector(
                                    cameraProvider,
                                    baseSelector
                                )
                                val resolvedInfo = cameraProvider.getCameraInfo(selector)
                                boundSubModeId = activeSubModeKey.id
                                currentCameraState.update { old ->
                                    old.copy(
                                        maxInFlightCaptures = minOf(
                                            maxInFlightCaptures,
                                            activeProvider.maxInFlightCaptures
                                        )
                                    )
                                }
                                selector to resolvedInfo
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Log.w(
                                    TAG,
                                    "Failed to resolve camera selector for sub-mode " +
                                        "${activeSubModeKey.id}; falling back to base camera",
                                    e
                                )
                                reportCaptureSubModeBindFailure(activeSubModeKey.id, e)
                                kotlinx.coroutines.awaitCancellation()
                            }
                        } else {
                            currentCameraState.update { old ->
                                old.copy(maxInFlightCaptures = maxInFlightCaptures)
                            }
                            baseSelector to cameraProvider.getCameraInfo(baseSelector)
                        }
                    }
                    val camera2Info = Camera2CameraInfo.from(cameraInfo)
                    val cameraId = camera2Info.cameraId
                    val cameraConstraints =
                        perLensConstraints[currentTransientSettings.primaryLensFacing]

                    var cameraEffect: CameraEffect? = null
                    val captureResults = MutableStateFlow<TotalCaptureResult?>(null)
                    if (currentTransientSettings.flashMode == FlashMode.LOW_LIGHT_BOOST) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                            cameraConstraints?.supportedIlluminants?.contains(
                                Illuminant.LOW_LIGHT_BOOST_CAMERA_EFFECT
                            ) == true && lowLightBoostEffectProvider != null
                        ) {
                            cameraEffect = lowLightBoostEffectProvider.create(
                                cameraId = cameraId,
                                captureResults = captureResults,
                                coroutineScope = this@sessionScope,
                                onSceneBrightnessChanged = { boostStrength ->
                                    val strength =
                                        LowLightBoostState.Active(strength = boostStrength)
                                    currentCameraState.update { old ->
                                        if (old.lowLightBoostState != strength) {
                                            old.copy(lowLightBoostState = strength)
                                        } else {
                                            old
                                        }
                                    }
                                },
                                onLowLightBoostError = { e ->
                                    Log.w(TAG, "Emitting LLB Error", e)
                                    currentCameraState.update { old ->
                                        old.copy(lowLightBoostState = LowLightBoostState.Error(e))
                                    }
                                }
                            )
                        }
                    }
                    if (cameraEffect == null) {
                        sessionSettings.activeCameraEffect?.let { key ->
                            cameraEffect =
                                cameraEffectProviders[key]?.createEffect(this@sessionScope)
                        }
                    }
                    val effect = cameraEffect
                    val useCaseGroup = withContext(backgroundContext) {
                        createUseCaseGroup(
                            cameraInfo = cameraInfo,
                            videoCaptureUseCase = videoCaptureUseCase,
                            initialTransientSettings = currentTransientSettings,
                            stabilizationMode = sessionSettings.stabilizationMode,
                            aspectRatio = sessionSettings.aspectRatio,
                            imageFormat = sessionSettings.imageFormat,
                            captureMode = sessionSettings.captureMode,
                            effect = effect,
                            captureResults = captureResults
                        )
                    }.apply {
                        attachPreviewSurfaceProvider(useCaseGroup = this)
                    }

                    cameraProvider.runWith(
                        currentCameraSelector,
                        useCaseGroup
                    ) { camera ->
                        Log.d(TAG, "Camera session started")
                        updatePreviewOrientation(camera.cameraInfo, useCaseGroup)

                        // The use cases are bound now, so captures can be sent to this session.
                        onImageCaptureBound(
                            restart,
                            useCaseGroup.getImageCapture(),
                            cameraInfo.appLensFacing
                        )

                        launch {
                            processFocusMeteringEvents(
                                camera.cameraInfo,
                                camera.cameraControl,
                                captureResults = captureResults
                            )
                        }

                        launch {
                            camera.cameraInfo.torchState.asFlow().collectLatest { torchState ->
                                currentCameraState.update { old ->
                                    old.copy(isTorchEnabled = torchState == TorchState.ON)
                                }
                            }
                        }

                        applyDeviceRotation(currentTransientSettings.deviceRotation, useCaseGroup)

                        if (videoCaptureUseCase != null) {
                            val resolutionInfo = videoCaptureUseCase.resolutionInfo
                            val videoQuality = getVideoQualityFromResolution(
                                resolutionInfo?.resolution
                            )
                            if (resolutionInfo != null &&
                                sessionSettings.videoQuality != VideoQuality.UNSPECIFIED &&
                                videoQuality != sessionSettings.videoQuality
                            ) {
                                Log.w(
                                    TAG,
                                    "Requested video quality ${sessionSettings.videoQuality} " +
                                        "unavailable. Fallback: $videoQuality"
                                )
                            }
                            val rotationDegrees = resolutionInfo?.rotationDegrees ?: 0
                            launch {
                                currentCameraState.update { old ->
                                    old.copy(
                                        videoQualityInfo = VideoQualityInfo(
                                            videoQuality,
                                            getWidthFromCropRect(
                                                resolutionInfo?.cropRect,
                                                rotationDegrees
                                            ),
                                            getHeightFromCropRect(
                                                resolutionInfo?.cropRect,
                                                rotationDegrees
                                            )
                                        )
                                    )
                                }
                            }
                        }

                        // Update CameraState to reflect when camera is running and any camera errors
                        launch {
                            camera.cameraInfo.cameraState
                                .asFlow()
                                .filterNotNull()
                                .distinctUntilChanged()
                                .onCompletion {
                                    currentCameraState.update { old ->
                                        old.copy(
                                            isCameraRunning = false
                                        )
                                    }
                                }
                                .collectLatest { cameraState ->
                                    val mappedError = cameraState.error?.toCameraError(context)
                                    val failedSubModeId = boundSubModeId
                                    if (failedSubModeId != null &&
                                        mappedError == CameraError.StreamConfigError
                                    ) {
                                        reportCaptureSubModeBindFailure(
                                            failedSubModeId,
                                            IllegalStateException(
                                                "Stream configuration failed for $failedSubModeId"
                                            )
                                        )
                                        return@collectLatest
                                    }
                                    currentCameraState.update { old ->
                                        old.copy(
                                            isCameraRunning =
                                            cameraState.type == CXCameraState.Type.OPEN,
                                            cameraError = when {
                                                mappedError != null -> mappedError
                                                cameraState.type == CXCameraState.Type.OPEN -> null
                                                else -> old.cameraError
                                            },
                                            captureSubModeState = if (
                                                cameraState.type == CXCameraState.Type.OPEN
                                            ) {
                                                CaptureSubModeState.Idle
                                            } else {
                                                old.captureSubModeState
                                            }
                                        )
                                    }
                                }
                        }

                        // Update CameraState to mirror current ZoomState
                        launch {
                            camera.cameraInfo.zoomState
                                .asFlow()
                                .filterNotNull()
                                .distinctUntilChanged()
                                .onCompletion {
                                    // reset current camera state when changing cameras.
                                    currentCameraState.update { old ->
                                        old.copy(
                                            zoomRatios = emptyMap(),
                                            linearZoomScales = emptyMap()
                                        )
                                    }
                                }
                                .collectLatest { zoomState ->
                                    // TODO(b/405987189): remove checks after buggy zoomState is fixed
                                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                                        // Ignore the initial 1.0f zoomState emitted on camera bind
                                        // unless 1.0f is the actual target zoom for this lens.
                                        val targetZoomRatio =
                                            (transientSettings.value ?: currentTransientSettings)
                                                .zoomRatios[camera.cameraInfo.appLensFacing]
                                                ?: 1.0f
                                        if (zoomState.zoomRatio != 1.0f ||
                                            zoomState.zoomRatio == targetZoomRatio
                                        ) {
                                            currentCameraState.update { old ->
                                                old.copy(
                                                    zoomRatios = old.zoomRatios
                                                        .toMutableMap()
                                                        .apply {
                                                            put(
                                                                camera.cameraInfo.appLensFacing,
                                                                zoomState.zoomRatio
                                                            )
                                                        }.toMap(),
                                                    linearZoomScales = old.linearZoomScales
                                                        .toMutableMap()
                                                        .apply {
                                                            put(
                                                                camera.cameraInfo.appLensFacing,
                                                                zoomState.linearZoom
                                                            )
                                                        }.toMap()
                                                )
                                            }
                                        }
                                    }
                                }
                        }

                        processTransientSettingEvents(
                            camera,
                            cameraConstraints,
                            useCaseGroup,
                            currentTransientSettings,
                            transientSettings,
                            sessionSettings
                        )
                    }
                } catch (e: IllegalArgumentException) {
                    val failedSubModeId = boundSubModeId
                    if (failedSubModeId != null &&
                        cameraProvider.availableCameraInfos.isNotEmpty()
                    ) {
                        Log.w(TAG, "Failed to bind sub-mode $failedSubModeId; falling back", e)
                        reportCaptureSubModeBindFailure(failedSubModeId, e)
                        kotlinx.coroutines.awaitCancellation()
                    }
                    Log.e(TAG, "Failed to bind use cases to lifecycle (stream config error)", e)
                    currentCameraState.update { old ->
                        old.copy(
                            isCameraRunning = false,
                            cameraError = if (cameraProvider.availableCameraInfos.isEmpty()) {
                                CameraError.CameraRemoved
                            } else {
                                CameraError.StreamConfigError
                            }
                        )
                    }
                    // The session cannot start. Fail still captures instead of leaving them to
                    // wait for it.
                    onImageCaptureBound(restart, null, currentTransientSettings.primaryLensFacing)
                    kotlinx.coroutines.awaitCancellation()
                }
            }
        }
}

/**
 * Reports that the camera could not be bound for [subModeId]. [CameraXCameraSystem] then switches
 * back to the default sub-mode, which rebinds the base camera.
 */
private fun CameraSessionContext.reportCaptureSubModeBindFailure(
    subModeId: CaptureSubModeId,
    error: Throwable
) {
    currentCameraState.update { old ->
        old.copy(
            isCameraRunning = false,
            maxInFlightCaptures = maxInFlightCaptures,
            captureSubModeState = CaptureSubModeState.Error(subModeId = subModeId, error = error)
        )
    }
}

@InternalCameraApi
@OptIn(ExperimentalCamera2Interop::class)
suspend fun CameraSessionContext.processTransientSettingEvents(
    camera: Camera,
    cameraConstraints: CameraConstraints?,
    useCaseGroup: UseCaseGroup,
    initialTransientSettings: TransientSessionSettings,
    transientSettings: StateFlow<TransientSessionSettings?>,
    sessionSettings: PerpetualSessionSettings.SingleCamera?
) {
    // Immediately Apply camera zoom from current settings when opening a new camera
    camera.cameraControl.setZoomRatio(
        initialTransientSettings.zoomRatios[camera.cameraInfo.appLensFacing] ?: 1f
    ).ignoreResult()

    val camera2OptionsBuilder = CaptureRequestOptions.Builder()
    updateCamera2RequestOptions(
        camera,
        cameraConstraints,
        null,
        initialTransientSettings,
        sessionSettings,
        camera2OptionsBuilder
    )

    var prevTransientSettings = initialTransientSettings
    val isFrontFacing = camera.cameraInfo.appLensFacing == LensFacing.FRONT
    var torchOn = false
    fun setTorch(newTorchOn: Boolean) {
        if (newTorchOn != torchOn) {
            camera.cameraControl.enableTorch(newTorchOn).ignoreResult()
            torchOn = newTorchOn
        }
    }
    combine(
        transientSettings.filterNotNull(),
        currentCameraState.asStateFlow().transform { emit(it.videoRecordingState) }
    ) { newTransientSettings, videoRecordingState ->
        return@combine Pair(newTransientSettings, videoRecordingState)
    }.collect { transientPair ->
        val newTransientSettings = transientPair.first
        val videoRecordingState = transientPair.second

        // todo(): handle torch on Auto FlashMode
        // enable torch only while recording is starting or actively in progress
        if ((
                videoRecordingState is VideoRecordingState.Starting ||
                    videoRecordingState is VideoRecordingState.Active
                ) &&
            newTransientSettings.flashMode == FlashMode.ON &&
            !isFrontFacing
        ) {
            setTorch(true)
        } else {
            setTorch(false)
        }

        // apply camera torch mode to image capture
        useCaseGroup.getImageCapture()?.let { imageCapture ->
            if (prevTransientSettings.flashMode != newTransientSettings.flashMode) {
                setFlashModeInternal(
                    imageCapture = imageCapture,
                    flashMode = newTransientSettings.flashMode,
                    isFrontFacing = camera.cameraInfo.appLensFacing == LensFacing.FRONT
                )
            }
        }

        if (prevTransientSettings.deviceRotation
            != newTransientSettings.deviceRotation
        ) {
            Log.d(
                TAG,
                "Updating device rotation from " +
                    "${prevTransientSettings.deviceRotation} -> " +
                    "${newTransientSettings.deviceRotation}"
            )
            applyDeviceRotation(newTransientSettings.deviceRotation, useCaseGroup)
            if (sessionSettings != null) {
                useCaseGroup.getVideoCapture()?.let { videoCapture ->
                    val resolutionInfo = videoCapture.resolutionInfo
                    val rotationDegrees = resolutionInfo?.rotationDegrees ?: 0
                    currentCameraState.update { old ->
                        old.copy(
                            videoQualityInfo = VideoQualityInfo(
                                getVideoQualityFromResolution(resolutionInfo?.resolution),
                                getWidthFromCropRect(resolutionInfo?.cropRect, rotationDegrees),
                                getHeightFromCropRect(resolutionInfo?.cropRect, rotationDegrees)
                            )
                        )
                    }
                }
            }
        }

        // setzoomratio when the primary zoom value changes.
        if (prevTransientSettings.primaryLensFacing == newTransientSettings.primaryLensFacing &&
            prevTransientSettings.zoomRatios[prevTransientSettings.primaryLensFacing] !=
            newTransientSettings.zoomRatios[newTransientSettings.primaryLensFacing]
        ) {
            newTransientSettings.primaryLensFacing.let {
                camera.cameraControl.setZoomRatio(newTransientSettings.zoomRatios[it] ?: 1f)
                    .ignoreResult()
            }
        }

        updateCamera2RequestOptions(
            camera,
            cameraConstraints,
            prevTransientSettings,
            newTransientSettings,
            sessionSettings,
            camera2OptionsBuilder
        )

        prevTransientSettings = newTransientSettings
    }
}

@ExperimentalCamera2Interop
private suspend fun updateCamera2RequestOptions(
    camera: Camera,
    cameraConstraints: CameraConstraints?,
    prevTransientSettings: TransientSessionSettings?,
    newTransientSettings: TransientSessionSettings,
    sessionSettings: PerpetualSessionSettings.SingleCamera?,
    optionsBuilder: CaptureRequestOptions.Builder
) {
    var needsUpdate = false

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM &&
        prevTransientSettings?.flashMode != newTransientSettings.flashMode
    ) {
        // The AE mode is set on the shared builder rather than through a separate
        // addCaptureRequestOptions() call, since setCaptureRequestOptions() below replaces all
        // options previously applied through Camera2CameraControl.
        optionsBuilder.updateLowLightBoostAeMode(
            flashMode = newTransientSettings.flashMode,
            supportedIlluminants = cameraConstraints?.supportedIlluminants.orEmpty()
        )
        needsUpdate = true
    }

    val newTestPattern = newTransientSettings.testPattern
    if (prevTransientSettings?.testPattern != newTestPattern) {
        val (mode: Int?, data: IntArray?) = when (newTestPattern) {
            TestPattern.Off -> Pair(null, null)
            TestPattern.ColorBars -> Pair(CameraMetadata.SENSOR_TEST_PATTERN_MODE_COLOR_BARS, null)
            TestPattern.ColorBarsFadeToGray -> Pair(
                CameraMetadata.SENSOR_TEST_PATTERN_MODE_COLOR_BARS_FADE_TO_GRAY,
                null
            )

            TestPattern.PN9 -> Pair(CameraMetadata.SENSOR_TEST_PATTERN_MODE_PN9, null)
            TestPattern.Custom1 -> Pair(CameraMetadata.SENSOR_TEST_PATTERN_MODE_CUSTOM1, null)
            is TestPattern.SolidColor -> {
                Pair(
                    CameraMetadata.SENSOR_TEST_PATTERN_MODE_SOLID_COLOR,
                    intArrayOf(
                        newTestPattern.red.toInt(),
                        newTestPattern.greenEven.toInt(),
                        newTestPattern.greenOdd.toInt(),
                        newTestPattern.blue.toInt()
                    )
                )
            }
        }
        if (mode != null) {
            optionsBuilder.setCaptureRequestOption(
                CaptureRequest.SENSOR_TEST_PATTERN_MODE,
                mode
            )
        } else {
            optionsBuilder.clearCaptureRequestOption(CaptureRequest.SENSOR_TEST_PATTERN_MODE)
        }

        if (data != null) {
            optionsBuilder.setCaptureRequestOption(
                CaptureRequest.SENSOR_TEST_PATTERN_DATA,
                data
            )
        } else {
            optionsBuilder.clearCaptureRequestOption(CaptureRequest.SENSOR_TEST_PATTERN_DATA)
        }
        needsUpdate = true
    }

    if (needsUpdate) {
        Camera2CameraControl.from(camera.cameraControl)
            .setCaptureRequestOptions(optionsBuilder.build())
            .ignoreResult()
    }
}

/**
 * Updates the low light boost AE mode in this builder for [flashMode].
 *
 * For [FlashMode.LOW_LIGHT_BOOST], when [supportedIlluminants] contains
 * [Illuminant.LOW_LIGHT_BOOST_AE_MODE], this sets [CaptureRequest.CONTROL_AE_MODE] to
 * [CameraMetadata.CONTROL_AE_MODE_ON_LOW_LIGHT_BOOST_BRIGHTNESS_PRIORITY]. Otherwise, this clears
 * [CaptureRequest.CONTROL_AE_MODE] so that CameraX controls the AE mode.
 */
@RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
@ExperimentalCamera2Interop
internal fun CaptureRequestOptions.Builder.updateLowLightBoostAeMode(
    flashMode: FlashMode,
    supportedIlluminants: Set<Illuminant>
) {
    if (flashMode == FlashMode.LOW_LIGHT_BOOST &&
        Illuminant.LOW_LIGHT_BOOST_AE_MODE in supportedIlluminants
    ) {
        Log.d(TAG, "Setting LLB with CONTROL_AE_MODE_ON_LOW_LIGHT_BOOST_BRIGHTNESS_PRIORITY")
        setCaptureRequestOption(
            CaptureRequest.CONTROL_AE_MODE,
            CameraMetadata.CONTROL_AE_MODE_ON_LOW_LIGHT_BOOST_BRIGHTNESS_PRIORITY
        )
    } else {
        clearCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE)
    }
}

@InternalCameraApi
fun CameraSessionContext.applyDeviceRotation(
    deviceRotation: DeviceRotation,
    useCaseGroup: UseCaseGroup
) {
    val targetRotation = deviceRotation.toUiSurfaceRotation()
    useCaseGroup.useCases.forEach {
        when (it) {
            is Preview -> {
                // Preview's target rotation should not be updated with device rotation.
                // Instead, preview rotation should match the display rotation.
                // When Preview is created, it is initialized with the display rotation.
                // This will need to be updated separately if the display rotation is not
                // locked. Currently the app is locked to portrait orientation.
            }

            is ImageCapture -> {
                it.targetRotation = targetRotation
            }

            is VideoCapture<*> -> {
                it.targetRotation = targetRotation
            }
        }
    }
}

@InternalCameraApi
fun CameraSessionContext.createUseCaseGroup(
    cameraInfo: CameraInfo,
    initialTransientSettings: TransientSessionSettings,
    stabilizationMode: StabilizationMode,
    aspectRatio: AspectRatio,
    videoCaptureUseCase: VideoCapture<Recorder>?,
    imageFormat: ImageOutputFormat,
    captureMode: CaptureMode,
    effect: CameraEffect? = null,
    captureResults: MutableStateFlow<TotalCaptureResult?>? = null,
    previewMirrorMode: Int = CX_SINGLE_CAMERA_PREVIEW_MIRROR_MODE
): UseCaseGroup {
    val previewUseCase =
        createPreviewUseCase(
            cameraInfo,
            aspectRatio,
            stabilizationMode,
            previewMirrorMode,
            captureResults
        )

    // only create image use case in image or standard
    val imageCaptureUseCase = if (captureMode != CaptureMode.VIDEO_ONLY) {
        createImageUseCase(cameraInfo, aspectRatio, imageFormat)
    } else {
        null
    }

    imageCaptureUseCase?.let {
        setFlashModeInternal(
            imageCapture = imageCaptureUseCase,
            flashMode = initialTransientSettings.flashMode,
            isFrontFacing = cameraInfo.appLensFacing == LensFacing.FRONT
        )
    }

    return UseCaseGroup.Builder().apply {
        Log.d(
            TAG,
            "Setting initial device rotation to ${initialTransientSettings.deviceRotation}"
        )
        val viewPortAspectRatio = getViewPortAspectRatio(
            sensorRotationDegrees =
            cameraInfo.getSensorRotationDegrees(previewUseCase.targetRotation),
            sensorRect = cameraInfo.sensorRect,
            aspectRatio = aspectRatio
        )
        setViewPort(
            ViewPort.Builder(
                viewPortAspectRatio,
                // Initialize rotation to Preview's rotation, which comes from Display rotation
                previewUseCase.targetRotation
            ).build()
        )
        addUseCase(previewUseCase)

        // image and video use cases are only created if supported by the configuration
        imageCaptureUseCase?.let { addUseCase(imageCaptureUseCase) }
        videoCaptureUseCase?.let { addUseCase(videoCaptureUseCase) }

        effect?.let { addEffect(it) }
    }.build()
}

/**
 * Updates [CameraState.isPreviewLandscape] to match the [Preview] output orientation of
 * [cameraInfo] in [useCaseGroup].
 */
@InternalCameraApi
fun CameraSessionContext.updatePreviewOrientation(
    cameraInfo: CameraInfo,
    useCaseGroup: UseCaseGroup
) {
    val isPreviewLandscape = useCaseGroup.getPreview()?.let { preview ->
        isSensorOutputLandscape(
            sensorRotationDegrees = cameraInfo.getSensorRotationDegrees(preview.targetRotation),
            sensorRect = cameraInfo.sensorRect
        )
    }
    currentCameraState.update { old ->
        old.copy(isPreviewLandscape = isPreviewLandscape)
    }
}

/**
 * Returns whether the camera sensor output is landscape after applying the target rotation
 * ([sensorRotationDegrees]).
 */
internal fun isSensorOutputLandscape(sensorRotationDegrees: Int, sensorRect: Rect): Boolean {
    // If the relative rotation is 0 or 180, the orientation matches the sensor's natural
    // orientation. If the relative rotation is 90 or 270, the orientation is rotated
    // (landscape becomes portrait, and vice versa).
    return (sensorRotationDegrees % 180 == 0) == (sensorRect.width() >= sensorRect.height())
}

/**
 * Computes the [ViewPort] aspect ratio oriented to match the camera sensor output after applying
 * the target rotation ([sensorRotationDegrees]).
 */
internal fun getViewPortAspectRatio(
    sensorRotationDegrees: Int,
    sensorRect: Rect,
    aspectRatio: AspectRatio
): Rational {
    return if (isSensorOutputLandscape(sensorRotationDegrees, sensorRect)) {
        Rational(aspectRatio.denominator, aspectRatio.numerator)
    } else {
        Rational(aspectRatio.numerator, aspectRatio.denominator)
    }
}

/**
 * Maps a given resolution [Size] to its corresponding [VideoQuality] based on the short edge.
 *
 * This classification is orientation-invariant, returning the same quality for both landscape and
 * portrait orientations of the same resolution.
 */
internal fun getVideoQualityFromResolution(resolution: Size?): VideoQuality =
    resolution?.let { res ->
        val shortEdge = minOf(res.width, res.height)
        QUALITY_RANGE_MAP.firstNotNullOfOrNull {
            if (it.value.contains(shortEdge)) it.key else null
        }
    } ?: VideoQuality.UNSPECIFIED

/**
 * Returns the upright width of [cropRect] after applying [rotationDegrees].
 */
internal fun getWidthFromCropRect(cropRect: Rect?, rotationDegrees: Int): Int {
    if (cropRect == null) {
        return 0
    }
    return if (rotationDegrees % 180 != 0) {
        abs(cropRect.height())
    } else {
        abs(cropRect.width())
    }
}

/**
 * Returns the upright height of [cropRect] after applying [rotationDegrees].
 */
internal fun getHeightFromCropRect(cropRect: Rect?, rotationDegrees: Int): Int {
    if (cropRect == null) {
        return 0
    }
    return if (rotationDegrees % 180 != 0) {
        abs(cropRect.width())
    } else {
        abs(cropRect.height())
    }
}

private fun createImageUseCase(
    cameraInfo: CameraInfo,
    aspectRatio: AspectRatio,
    imageFormat: ImageOutputFormat
): ImageCapture {
    val builder = ImageCapture.Builder()
    builder.setResolutionSelector(
        getResolutionSelector(cameraInfo.sensorLandscapeRatio, aspectRatio)
    )
    if (imageFormat == ImageOutputFormat.JPEG_ULTRA_HDR &&
        ImageOutputFormat.JPEG_ULTRA_HDR in cameraInfo.supportedImageFormats
    ) {
        builder.setOutputFormat(ImageCapture.OUTPUT_FORMAT_JPEG_ULTRA_HDR)
    }
    return builder.build()
}

@InternalCameraApi
fun CameraSessionContext.createVideoUseCase(
    cameraInfo: CameraInfo,
    aspectRatio: AspectRatio,
    targetFrameRate: Int,
    stabilizationMode: StabilizationMode,
    dynamicRange: DynamicRange,
    videoQuality: VideoQuality,
    mirrorMode: MirrorMode
): VideoCapture<Recorder> {
    val sensorLandscapeRatio = cameraInfo.sensorLandscapeRatio
    val recorder = Recorder.Builder()
        .setAspectRatio(
            getAspectRatioForUseCase(sensorLandscapeRatio, aspectRatio)
        )
        .apply {
            (backgroundContext[ContinuationInterceptor] as? CoroutineDispatcher)
                ?.let { setExecutor(it.asExecutor()).ignoreResult() }
            videoQuality.toQuality()?.let { quality ->
                // Allow falling back to a lower or higher supported quality rather than crashing
                // if the requested quality cannot be satisfied by the active stream combination.
                setQualitySelector(
                    QualitySelector.from(
                        quality,
                        FallbackStrategy.lowerQualityOrHigherThan(quality)
                    )
                )
            }
        }.build()

    return VideoCapture.Builder(recorder)
        .setMirrorMode(mirrorMode.toCXMirrorMode())
        .apply {
            // set video stabilization
            if (stabilizationMode == StabilizationMode.HIGH_QUALITY) {
                setVideoStabilizationEnabled(true)
            }
            // set target fps
            if (targetFrameRate != TARGET_FPS_AUTO) {
                setTargetFrameRate(Range(targetFrameRate, targetFrameRate))
            }

            setDynamicRange(dynamicRange.toCXDynamicRange())
        }.build()
}

private fun getAspectRatioForUseCase(sensorLandscapeRatio: Float, aspectRatio: AspectRatio): Int =
    when (aspectRatio) {
        AspectRatio.THREE_FOUR -> androidx.camera.core.AspectRatio.RATIO_4_3
        AspectRatio.NINE_SIXTEEN -> androidx.camera.core.AspectRatio.RATIO_16_9
        else -> {
            // Choose the aspect ratio which maximizes FOV by being closest to the sensor ratio
            if (
                abs(sensorLandscapeRatio - AspectRatio.NINE_SIXTEEN.toLandscapeFloat()) <
                abs(sensorLandscapeRatio - AspectRatio.THREE_FOUR.toLandscapeFloat())
            ) {
                androidx.camera.core.AspectRatio.RATIO_16_9
            } else {
                androidx.camera.core.AspectRatio.RATIO_4_3
            }
        }
    }

private fun CameraSessionContext.createPreviewUseCase(
    cameraInfo: CameraInfo,
    aspectRatio: AspectRatio,
    stabilizationMode: StabilizationMode,
    previewMirrorMode: Int,
    captureResults: MutableStateFlow<TotalCaptureResult?>? = null
): Preview = Preview.Builder().apply {
    updateCameraStateWithCaptureResults(
        targetCameraInfo = cameraInfo,
        currentCameraState = currentCameraState,
        transientSettings = transientSettings,
        captureResults = captureResults
    )

    // set preview stabilization
    val effectiveStabilizationMode = when (stabilizationMode) {
        StabilizationMode.ON ->
            if (cameraInfo.isPreviewStabilizationSupported) {
                StabilizationMode.ON
            } else {
                StabilizationMode.OFF
            }
        StabilizationMode.OPTICAL ->
            if (cameraInfo.isOpticalStabilizationSupported) {
                StabilizationMode.OPTICAL
            } else {
                StabilizationMode.OFF
            }
        else -> stabilizationMode
    }
    when (effectiveStabilizationMode) {
        StabilizationMode.ON -> setPreviewStabilizationEnabled(true)
        StabilizationMode.OPTICAL -> {
            setOpticalStabilizationModeEnabled(true).ignoreResult()
            // Explicitly disable preview and video stabilization. If left unset, the camera's
            //  default applies, which can turn on video stabilization when there isn't a video
            //  capture use case attached, such as in IMAGE_ONLY mode
            setPreviewStabilizationEnabled(false)
        }
        StabilizationMode.OFF -> {
            setOpticalStabilizationModeEnabled(false)
            // Setting this to false in Preview use case will disable video stabilization, even in
            //  IMAGE_ONLY mode where there isn't a video capture use case attached
            setPreviewStabilizationEnabled(false)
        }
        StabilizationMode.HIGH_QUALITY -> {} // No-op. Handled by VideoCapture use case.
        else -> throw UnsupportedOperationException(
            "Unexpected stabilization mode: $stabilizationMode. Stabilization mode should always " +
                "an explicit mode, such as ON, OPTICAL, OFF or HIGH_QUALITY"
        )
    }

    setResolutionSelector(
        getResolutionSelector(cameraInfo.sensorLandscapeRatio, aspectRatio)
    )

    setMirrorMode(previewMirrorMode)
}.build()

/**
 * Routes surface requests from the [Preview] use case in [useCaseGroup] to [surfaceRequests].
 *
 * Use cases may be constructed off the main thread, but [Preview.setSurfaceProvider] must be
 * called on the main thread, so this is applied separately before the group is bound.
 */
@InternalCameraApi
@MainThread
fun CameraSessionContext.attachPreviewSurfaceProvider(useCaseGroup: UseCaseGroup) {
    useCaseGroup.useCases.filterIsInstance<Preview>().forEach { preview ->
        preview.surfaceProvider = Preview.SurfaceProvider { surfaceRequest ->
            surfaceRequests.update { surfaceRequest }
        }
    }
}

@OptIn(ExperimentalCamera2Interop::class)
private fun Preview.Builder.setOpticalStabilizationModeEnabled(enabled: Boolean): Preview.Builder {
    Camera2Interop.Extender(this)
        .setCaptureRequestOption(
            CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,
            if (enabled) {
                CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_ON
            } else {
                CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_OFF
            }
        )
    return this
}

private fun getResolutionSelector(
    sensorLandscapeRatio: Float,
    aspectRatio: AspectRatio
): ResolutionSelector {
    val aspectRatioStrategy = when (aspectRatio) {
        AspectRatio.THREE_FOUR -> AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY
        AspectRatio.NINE_SIXTEEN -> AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY
        else -> {
            // Choose the resolution selector strategy which maximizes FOV by being closest
            // to the sensor aspect ratio
            if (
                abs(sensorLandscapeRatio - AspectRatio.NINE_SIXTEEN.toLandscapeFloat()) <
                abs(sensorLandscapeRatio - AspectRatio.THREE_FOUR.toLandscapeFloat())
            ) {
                AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY
            } else {
                AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY
            }
        }
    }
    return ResolutionSelector.Builder().setAspectRatioStrategy(aspectRatioStrategy).build()
}

private fun CameraSessionContext.setFlashModeInternal(
    imageCapture: ImageCapture,
    flashMode: FlashMode,
    isFrontFacing: Boolean
) {
    val isScreenFlashRequired =
        isFrontFacing && (flashMode == FlashMode.ON || flashMode == FlashMode.AUTO)

    if (isScreenFlashRequired) {
        imageCapture.screenFlash = object : ImageCapture.ScreenFlash {
            override fun apply(
                expirationTimeMillis: Long,
                listener: ImageCapture.ScreenFlashListener
            ) {
                Log.d(TAG, "ImageCapture.ScreenFlash: apply")
                screenFlashEvents.trySend(
                    CameraSystem.ScreenFlashEvent(CameraSystem.ScreenFlashEvent.Type.APPLY_UI) {
                        listener.onCompleted()
                    }
                )
            }

            override fun clear() {
                Log.d(TAG, "ImageCapture.ScreenFlash: clear")
                screenFlashEvents.trySend(
                    CameraSystem.ScreenFlashEvent(CameraSystem.ScreenFlashEvent.Type.CLEAR_UI) {}
                )
            }
        }
    }

    imageCapture.flashMode = when (flashMode) {
        FlashMode.OFF -> ImageCapture.FLASH_MODE_OFF // 2

        FlashMode.ON -> if (isScreenFlashRequired) {
            ImageCapture.FLASH_MODE_SCREEN // 3
        } else {
            ImageCapture.FLASH_MODE_ON // 1
        }

        FlashMode.AUTO -> if (isScreenFlashRequired) {
            ImageCapture.FLASH_MODE_SCREEN // 3
        } else {
            ImageCapture.FLASH_MODE_AUTO // 0
        }

        FlashMode.LOW_LIGHT_BOOST -> ImageCapture.FLASH_MODE_OFF // 2
    }
    Log.d(TAG, "Set flash mode to: ${imageCapture.flashMode}")
}

private fun getPendingRecording(
    context: Context,
    videoCaptureUseCase: VideoCapture<Recorder>,
    maxDurationMillis: Long,
    filePathGenerator: FilePathGenerator,
    captureTypeSuffix: String,
    saveLocation: SaveLocation,
    location: Location?,
    hasVideoPostProcessors: Boolean,
    onVideoRecord: (OnVideoRecordEvent) -> Unit
): PreparedVideoRecording? {
    Log.d(TAG, "getPendingRecording")
    return when (saveLocation) {
        is SaveLocation.Explicit ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                prepareExplicitVideoRecordingApi26(
                    context = context,
                    videoCaptureUseCase = videoCaptureUseCase,
                    maxDurationMillis = maxDurationMillis,
                    saveLocation = saveLocation,
                    location = location,
                    onVideoRecord = onVideoRecord
                )
            } else {
                if (saveLocation.locationUri.scheme == "file") {
                    saveLocation.locationUri.path?.let { path ->
                        val fileOutputOptions = FileOutputOptions.Builder(File(path))
                            .setDurationLimitMillis(maxDurationMillis)
                            .setLocation(location)
                            .build()
                        PreparedVideoRecording(
                            pendingRecording = videoCaptureUseCase.output.prepareRecording(
                                context,
                                fileOutputOptions
                            ),
                            finalizationTarget = VideoFinalizationTarget(
                                fallbackUri = saveLocation.locationUri
                            )
                        )
                    } ?: run {
                        onVideoRecord(
                            OnVideoRecordEvent.OnVideoRecordError(
                                RuntimeException("Uri path is null for file scheme.")
                            )
                        )
                        null
                    }
                } else {
                    onVideoRecord(
                        OnVideoRecordEvent.OnVideoRecordError(
                            RuntimeException("Uri scheme not supported.")
                        )
                    )
                    null
                }
            }

        is SaveLocation.Default -> {
            val outputFilename =
                filePathGenerator.generateVideoFilename(suffixText = captureTypeSuffix)
            val contentResolver = context.contentResolver

            // When video post-processors are registered on API 29+, create the MediaStore row with
            // IS_PENDING = 1 and record via FileDescriptorOutputOptions so CameraX does not clear
            // IS_PENDING before post-processing finishes.
            if (hasVideoPostProcessors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                try {
                    val pending = createPendingMediaStoreVideo(
                        contentResolver = contentResolver,
                        displayName = outputFilename,
                        relativePath = filePathGenerator.relativeVideoOutputPath
                    )
                    val options = FileDescriptorOutputOptions.Builder(pending.pfd)
                        .setDurationLimitMillis(maxDurationMillis)
                        .setLocation(location)
                        .build()
                    val pendingRecording = try {
                        videoCaptureUseCase.output.prepareRecording(context, options)
                    } catch (e: Exception) {
                        pending.pfd.close()
                        deletePendingMediaStoreVideo(contentResolver, pending.uri)
                        throw e
                    }
                    PreparedVideoRecording(
                        pendingRecording = pendingRecording,
                        fdToCloseOnStart = pending.pfd,
                        finalizationTarget = VideoFinalizationTarget(
                            fallbackUri = pending.uri,
                            pendingMediaStoreUri = pending.uri
                        )
                    )
                } catch (e: Exception) {
                    onVideoRecord(OnVideoRecordEvent.OnVideoRecordError(e))
                    null
                }
            } else {
                val mediaUrl = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                val contentValues =
                    ContentValues().apply {
                        put(MediaStore.Video.Media.DISPLAY_NAME, outputFilename)
                        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")

                        // API 28 fix -- Manually set output directory and final output filename
                        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                            val volumePath = filePathGenerator.absoluteVideoOutputPath
                            if (volumePath.isNotEmpty()) {
                                put(MediaStore.MediaColumns.DATA, "$volumePath/$outputFilename")
                                Log.d(
                                    TAG,
                                    "API 28- Video Fix: Setting _DATA to $volumePath/$outputFilename"
                                )
                            } else {
                                Log.d(
                                    TAG,
                                    "API 28- Fix: Could not determine volume path, cannot set _DATA column"
                                )
                            }
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) { // Android 10+
                            put(
                                MediaStore.Video.Media.RELATIVE_PATH,
                                filePathGenerator.relativeVideoOutputPath
                            )
                        }
                    }
                val mediaStoreOutput =
                    MediaStoreOutputOptions.Builder(
                        contentResolver,
                        mediaUrl
                    )
                        .setDurationLimitMillis(maxDurationMillis)
                        .setContentValues(contentValues)
                        .setLocation(location)
                        .build()
                PreparedVideoRecording(
                    pendingRecording = videoCaptureUseCase.output.prepareRecording(
                        context,
                        mediaStoreOutput
                    )
                )
            }
        }

        is SaveLocation.Cache -> {
            try {
                // 1. Get the app's cache directory
                val cacheDir = saveLocation.cacheDir?.toFile()
                    ?: context.applicationContext.cacheDir

                // 2. Create a unique temporary file for the video
                val tempFile = File.createTempFile(
                    "JCA_VID_CAPTURE_TEMP_", // Prefix
                    ".mp4", // Suffix
                    cacheDir // Directory
                )

                // 3. Build FileOutputOptions with the File object
                val fileOutputOptions = FileOutputOptions.Builder(tempFile)
                    .setDurationLimitMillis(maxDurationMillis)
                    .setLocation(location)
                    .build()

                // 4. Prepare the recording
                PreparedVideoRecording(
                    pendingRecording = videoCaptureUseCase.output.prepareRecording(
                        context,
                        fileOutputOptions
                    ),
                    finalizationTarget = VideoFinalizationTarget(
                        fallbackUri = Uri.fromFile(tempFile)
                    )
                )
            } catch (e: Exception) {
                onVideoRecord(
                    OnVideoRecordEvent.OnVideoRecordError(e)
                )
                null
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.O)
private fun prepareExplicitVideoRecordingApi26(
    context: Context,
    videoCaptureUseCase: VideoCapture<Recorder>,
    maxDurationMillis: Long,
    saveLocation: SaveLocation.Explicit,
    location: Location?,
    onVideoRecord: (OnVideoRecordEvent) -> Unit
): PreparedVideoRecording? {
    return try {
        val pfd = context.applicationContext.contentResolver.openFileDescriptor(
            saveLocation.locationUri,
            "rw"
        )
        if (pfd == null) {
            onVideoRecord(
                OnVideoRecordEvent.OnVideoRecordError(
                    FileNotFoundException(
                        "Failed to open file descriptor for URI: ${saveLocation.locationUri}"
                    )
                )
            )
            return null
        }
        val options = FileDescriptorOutputOptions.Builder(pfd)
            .setDurationLimitMillis(maxDurationMillis)
            .setLocation(location)
            .build()
        val pendingRecording = try {
            videoCaptureUseCase.output.prepareRecording(context, options)
        } catch (e: Exception) {
            pfd.close()
            throw e
        }
        PreparedVideoRecording(
            pendingRecording = pendingRecording,
            fdToCloseOnStart = pfd,
            finalizationTarget = VideoFinalizationTarget(
                fallbackUri = saveLocation.locationUri
            )
        )
    } catch (e: SecurityException) {
        // External callers may grant write-only access; record to a local cache temp file so
        // recording and post-processing can access the file read-write, then stream to the
        // target URI on finalization.
        Log.d(TAG, "Explicit URI does not allow rw access; falling back to cache temp file", e)
        try {
            val tempFile = File.createTempFile(
                "JCA_VID_CAPTURE_EXPLICIT_TEMP_",
                ".mp4",
                context.applicationContext.cacheDir
            )
            val fileOutputOptions = FileOutputOptions.Builder(tempFile)
                .setDurationLimitMillis(maxDurationMillis)
                .setLocation(location)
                .build()
            val pendingRecording = try {
                videoCaptureUseCase.output.prepareRecording(context, fileOutputOptions)
            } catch (prepareError: Exception) {
                tempFile.delete()
                throw prepareError
            }
            PreparedVideoRecording(
                pendingRecording = pendingRecording,
                finalizationTarget = VideoFinalizationTarget(
                    fallbackUri = saveLocation.locationUri,
                    explicitTempFile = tempFile,
                    explicitCopyTargetUri = saveLocation.locationUri
                )
            )
        } catch (fallbackError: Exception) {
            onVideoRecord(OnVideoRecordEvent.OnVideoRecordError(fallbackError))
            null
        }
    } catch (e: Exception) {
        onVideoRecord(OnVideoRecordEvent.OnVideoRecordError(e))
        null
    }
}

@OptIn(ExperimentalPersistentRecording::class)
private suspend fun CameraSessionContext.startVideoRecordingInternal(
    context: Context,
    prepared: PreparedVideoRecording,
    maxDurationMillis: Long,
    initialRecordingSettings: InitialRecordingSettings,
    onVideoRecord: (OnVideoRecordEvent) -> Unit
): Recording {
    val pendingRecord = prepared.pendingRecording
    // set the camerastate to starting
    currentCameraState.update { old ->
        old.copy(videoRecordingState = VideoRecordingState.Starting(initialRecordingSettings))
    }

    // ok. there is a difference between MUTING and ENABLING audio
    // audio must be enabled in order to be muted
    // if the video recording isn't started with audio enabled, you will not be able to un-mute it
    // the toggle should only affect whether or not the audio is muted.
    // the permission will determine whether or not the audio is enabled.
    val isAudioGranted = checkSelfPermission(
        context,
        Manifest.permission.RECORD_AUDIO
    ) == PackageManager.PERMISSION_GRANTED

    pendingRecord.apply {
        if (isAudioGranted) {
            withAudioEnabled(initialMuted = !initialRecordingSettings.isAudioEnabled)
        }
    }
        .asPersistentRecording()

    val callbackExecutor: Executor =
        (
            currentCoroutineContext()[ContinuationInterceptor] as?
                CoroutineDispatcher
            )?.asExecutor() ?: ContextCompat.getMainExecutor(context)
    val finalizationTarget = prepared.finalizationTarget
    val effectivePostProcessScope = postProcessScope ?: CoroutineScope(SupervisorJob() + ioContext)
    val needsAsyncFinalization =
        videoPostProcessors.isNotEmpty() || finalizationTarget.requiresPostFinalization

    return try {
        pendingRecord.start(callbackExecutor) { onVideoRecordEvent ->
            Log.d(TAG, onVideoRecordEvent.toString())
            when (onVideoRecordEvent) {
                is VideoRecordEvent.Start -> {
                    currentCameraState.update { old ->
                        old.copy(
                            videoRecordingState = VideoRecordingState.Active.Recording(
                                audioStreamState = onVideoRecordEvent.recordingStats.audioStats
                                    .toAudioStreamState(),
                                maxDurationMillis = maxDurationMillis,
                                elapsedTimeNanos = onVideoRecordEvent.recordingStats
                                    .recordedDurationNanos
                            )
                        )
                    }
                }

                is VideoRecordEvent.Pause -> {
                    currentCameraState.update { old ->
                        old.copy(
                            videoRecordingState = VideoRecordingState.Active.Paused(
                                audioStreamState = onVideoRecordEvent.recordingStats.audioStats
                                    .toAudioStreamState(),
                                maxDurationMillis = maxDurationMillis,
                                elapsedTimeNanos = onVideoRecordEvent.recordingStats
                                    .recordedDurationNanos
                            )
                        )
                    }
                }

                is VideoRecordEvent.Resume -> {
                    currentCameraState.update { old ->
                        old.copy(
                            videoRecordingState = VideoRecordingState.Active.Recording(
                                audioStreamState = onVideoRecordEvent.recordingStats.audioStats
                                    .toAudioStreamState(),
                                maxDurationMillis = maxDurationMillis,
                                elapsedTimeNanos = onVideoRecordEvent.recordingStats
                                    .recordedDurationNanos
                            )
                        )
                    }
                }

                is VideoRecordEvent.Status -> {
                    currentCameraState.update { old ->
                        // don't want to change state from paused to recording if status changes while paused
                        if (old.videoRecordingState is VideoRecordingState.Active.Paused) {
                            old.copy(
                                videoRecordingState = VideoRecordingState.Active.Paused(
                                    audioStreamState = onVideoRecordEvent.recordingStats.audioStats
                                        .toAudioStreamState(),
                                    maxDurationMillis = maxDurationMillis,
                                    elapsedTimeNanos = onVideoRecordEvent.recordingStats
                                        .recordedDurationNanos
                                )
                            )
                        } else {
                            old.copy(
                                videoRecordingState = VideoRecordingState.Active.Recording(
                                    audioStreamState = onVideoRecordEvent.recordingStats.audioStats
                                        .toAudioStreamState(),
                                    maxDurationMillis = maxDurationMillis,
                                    elapsedTimeNanos = onVideoRecordEvent.recordingStats
                                        .recordedDurationNanos
                                )
                            )
                        }
                    }
                }

                is VideoRecordEvent.Finalize -> {
                    when (onVideoRecordEvent.error) {
                        ERROR_NONE, ERROR_DURATION_LIMIT_REACHED -> {
                            val finalElapsedTimeNanos =
                                if (onVideoRecordEvent.error == ERROR_DURATION_LIMIT_REACHED) {
                                    maxDurationMillis.milliseconds.inWholeNanoseconds
                                } else {
                                    onVideoRecordEvent.recordingStats.recordedDurationNanos
                                }
                            if (needsAsyncFinalization) {
                                currentCameraState.update { old ->
                                    old.copy(
                                        videoRecordingState = VideoRecordingState.Finalizing(
                                            finalElapsedTimeNanos = finalElapsedTimeNanos
                                        )
                                    )
                                }
                                effectivePostProcessScope.launch {
                                    finalizeAndPostProcessVideo(
                                        context = context,
                                        cameraXOutputUri =
                                        onVideoRecordEvent.outputResults.outputUri,
                                        target = finalizationTarget,
                                        videoPostProcessors = videoPostProcessors,
                                        ioContext = ioContext,
                                        finalElapsedTimeNanos = finalElapsedTimeNanos,
                                        currentCameraState = currentCameraState,
                                        onVideoRecord = onVideoRecord
                                    )
                                }
                            } else {
                                val resolvedUri = resolveFinalVideoUri(
                                    resolveVideoProcessingUri(
                                        onVideoRecordEvent.outputResults.outputUri,
                                        finalizationTarget
                                    ),
                                    finalizationTarget
                                )
                                currentCameraState.update { old ->
                                    old.copy(
                                        videoRecordingState = VideoRecordingState.Inactive(
                                            finalElapsedTimeNanos = finalElapsedTimeNanos
                                        )
                                    )
                                }
                                onVideoRecord(OnVideoRecordEvent.OnVideoRecorded(resolvedUri))
                            }
                        }

                        else -> {
                            val error = RuntimeException(
                                "Recording finished with error: ${onVideoRecordEvent.error}",
                                onVideoRecordEvent.cause
                            )
                            val finalElapsedTimeNanos =
                                onVideoRecordEvent.recordingStats.recordedDurationNanos
                            if (finalizationTarget.requiresPostFinalization) {
                                currentCameraState.update { old ->
                                    old.copy(
                                        videoRecordingState = VideoRecordingState.Finalizing(
                                            finalElapsedTimeNanos = finalElapsedTimeNanos
                                        )
                                    )
                                }
                                effectivePostProcessScope.launch {
                                    cleanupFailedVideoRecording(
                                        context = context,
                                        target = finalizationTarget,
                                        ioContext = ioContext,
                                        finalElapsedTimeNanos = finalElapsedTimeNanos,
                                        error = error,
                                        currentCameraState = currentCameraState,
                                        onVideoRecord = onVideoRecord
                                    )
                                }
                            } else {
                                onVideoRecord(OnVideoRecordEvent.OnVideoRecordError(error))
                                currentCameraState.update { old ->
                                    old.copy(
                                        videoRecordingState = VideoRecordingState.Inactive(
                                            finalElapsedTimeNanos = finalElapsedTimeNanos
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    } catch (e: Exception) {
        withContext(ioContext.minusKey(Job) + NonCancellable) {
            finalizationTarget.pendingMediaStoreUri?.let {
                deletePendingMediaStoreVideo(context.contentResolver, it)
            }
            finalizationTarget.explicitTempFile?.delete()
        }
        currentCameraState.update { old ->
            old.copy(videoRecordingState = VideoRecordingState.Inactive())
        }
        throw e
    } finally {
        // Per FileDescriptorOutputOptions docs, the caller owns and may safely close the
        // ParcelFileDescriptor as soon as PendingRecording.start() returns.
        try {
            prepared.fdToCloseOnStart?.close()
        } catch (e: IOException) {
            Log.w(TAG, "Failed to close recording ParcelFileDescriptor", e)
        }
    }
}

private suspend fun CameraSessionContext.runVideoRecording(
    videoCapture: VideoCapture<Recorder>,
    captureTypeSuffix: String,
    context: Context,
    maxDurationMillis: Long,
    transientSettings: StateFlow<TransientSessionSettings?>,
    saveLocation: SaveLocation,
    location: Location?,
    videoControlEvents: Channel<VideoCaptureControlEvent>,
    onVideoRecord: (OnVideoRecordEvent) -> Unit,
    filePathGenerator: FilePathGenerator
) = coroutineScope {
    var currentSettings = transientSettings.filterNotNull().first()

    var prepared: PreparedVideoRecording? = null
    try {
        withContext(ioContext.minusKey(Job)) {
            prepared = getPendingRecording(
                context = context,
                videoCaptureUseCase = videoCapture,
                maxDurationMillis = maxDurationMillis,
                filePathGenerator = filePathGenerator,
                captureTypeSuffix = captureTypeSuffix,
                saveLocation = saveLocation,
                location = location,
                hasVideoPostProcessors = videoPostProcessors.isNotEmpty(),
                onVideoRecord = onVideoRecord
            )
        }
    } catch (e: CancellationException) {
        prepared?.let { cancelledPrepared ->
            discardPreparedVideoRecording(
                context = context,
                fdToClose = cancelledPrepared.fdToCloseOnStart,
                target = cancelledPrepared.finalizationTarget,
                ioContext = ioContext
            )
        }
        throw e
    }

    prepared?.let { preparedRecording ->
        startVideoRecordingInternal(
            context = context,
            prepared = preparedRecording,
            maxDurationMillis = maxDurationMillis,
            onVideoRecord = onVideoRecord,
            initialRecordingSettings = InitialRecordingSettings(
                isAudioEnabled = currentSettings.isAudioEnabled,
                lensFacing = currentSettings.primaryLensFacing,
                zoomRatios = currentSettings.zoomRatios
            )
        ).use { recording ->
            val recordingSettingsUpdater = launch {
                fun TransientSessionSettings.isFlashModeOn() = flashMode == FlashMode.ON

                transientSettings.filterNotNull()
                    .collectLatest { newTransientSettings ->
                        if (currentSettings.isAudioEnabled != newTransientSettings.isAudioEnabled) {
                            // audio mute state will be inverse of if audio is enabled.
                            recording.mute(!newTransientSettings.isAudioEnabled)
                        }
                        currentSettings = newTransientSettings
                    }
            }

            for (event in videoControlEvents) {
                when (event) {
                    is VideoCaptureControlEvent.StartRecordingEvent ->
                        Log.w(
                            TAG,
                            "A recording is already in progress, ignoring extra StartRecordingEvent"
                        )

                    VideoCaptureControlEvent.StopRecordingEvent -> {
                        recordingSettingsUpdater.cancel()
                        break
                    }

                    VideoCaptureControlEvent.PauseRecordingEvent -> recording.pause()
                    VideoCaptureControlEvent.ResumeRecordingEvent -> recording.resume()
                }
            }
        }
    }
}

@InternalCameraApi
suspend fun CameraSessionContext.processVideoControlEvents(
    videoCapture: VideoCapture<Recorder>?,
    captureTypeSuffix: String
): Unit = coroutineScope {
    for (event in videoCaptureControlEvents) {
        when (event) {
            is VideoCaptureControlEvent.StartRecordingEvent -> {
                if (currentCameraState.value.videoRecordingState
                        is VideoRecordingState.Finalizing
                ) {
                    Log.w(
                        TAG,
                        "A recording is still finalizing, ignoring StartRecordingEvent"
                    )
                    continue
                }
                if (videoCapture == null) {
                    throw RuntimeException(
                        "Attempted video recording with null videoCapture"
                    )
                }
                runVideoRecording(
                    videoCapture,
                    captureTypeSuffix,
                    context,
                    event.maxVideoDuration,
                    transientSettings,
                    event.saveLocation,
                    event.location,
                    videoCaptureControlEvents,
                    event.onVideoRecord,
                    filePathGenerator
                )
            }

            else -> {}
        }
    }
}

/**
 * Applies a CaptureCallback to the provided image capture builder
 */
@OptIn(ExperimentalCamera2Interop::class)
private fun Preview.Builder.updateCameraStateWithCaptureResults(
    targetCameraInfo: CameraInfo,
    currentCameraState: MutableStateFlow<CameraState>,
    transientSettings: StateFlow<TransientSessionSettings?>,
    captureResults: MutableStateFlow<TotalCaptureResult?>? = null
) {
    val isFirstFrameTimestampUpdated = atomic(false)
    val targetCameraLogicalId = Camera2CameraInfo.from(targetCameraInfo).cameraId
    // Read once per bound camera, since reading zoomState can be expensive for camera extensions.
    var zoomRange: ClosedFloatingPointRange<Float>? = null
    Camera2Interop.Extender(this).setSessionCaptureCallback(
        object : CameraCaptureSession.CaptureCallback() {
            override fun onCaptureCompleted(
                session: CameraCaptureSession,
                request: CaptureRequest,
                result: TotalCaptureResult
            ) {
                super.onCaptureCompleted(session, request, result)

                captureResults?.update { result }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM &&
                    result.get(CaptureResult.CONTROL_AE_MODE) ==
                    CameraMetadata.CONTROL_AE_MODE_ON_LOW_LIGHT_BOOST_BRIGHTNESS_PRIORITY
                ) {
                    val nativeBoostState = result.get(CaptureResult.CONTROL_LOW_LIGHT_BOOST_STATE)
                    val boostStrength = when (nativeBoostState) {
                        CameraMetadata.CONTROL_LOW_LIGHT_BOOST_STATE_ACTIVE ->
                            LowLightBoostState.Active(LowLightBoostState.MAXIMUM_STRENGTH)

                        else -> LowLightBoostState.Inactive
                    }
                    currentCameraState.update { old ->
                        if (old.lowLightBoostState != boostStrength) {
                            old.copy(lowLightBoostState = boostStrength)
                        } else {
                            old
                        }
                    }
                }
                // CameraDevice.getId() can throw if the device is closing during teardown.
                val logicalCameraId =
                    runCatching { session.device.id }.getOrDefault(targetCameraLogicalId)

                // todo(b/405987189): remove completely after buggy zoomState is fixed
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                    logicalCameraId == targetCameraLogicalId
                ) {
                    // update camerastate with zoom ratio
                    val newZoomRatio = result.get(CaptureResult.CONTROL_ZOOM_RATIO)
                    val targetZoomRatio =
                        transientSettings.value?.zoomRatios?.get(targetCameraInfo.appLensFacing)
                            ?: 1.0f
                    val range = zoomRange
                        ?: targetCameraInfo.zoomState.value
                            ?.let { it.minZoomRatio..it.maxZoomRatio }
                            ?.also { zoomRange = it }
                    val clampedTarget = range?.let { targetZoomRatio.coerceIn(it) } ?: 1.0f
                    val isTargetEssentiallyOne = abs(clampedTarget - 1.0f) < 0.01f
                    currentCameraState.update { old ->
                        val currentZoomRatio = old.zoomRatios[targetCameraInfo.appLensFacing]
                        // When a lens is newly bound, initial capture results emit the hardware
                        // default 1.0f before cameraControl.setZoomRatio(initialZoomRatio) takes
                        // effect in the repeating request. Ignore those initial 1.0f frames if
                        // the lens is restoring a non-1.0f target zoom so the UI doesn't flash 1x.
                        val isInitialDefaultEmission =
                            currentZoomRatio == null &&
                                newZoomRatio != null &&
                                abs(newZoomRatio - 1.0f) < 0.001f &&
                                !isTargetEssentiallyOne
                        if (newZoomRatio != null &&
                            !isInitialDefaultEmission &&
                            currentZoomRatio != newZoomRatio
                        ) {
                            old.copy(
                                zoomRatios = old.zoomRatios
                                    .toMutableMap()
                                    .apply {
                                        put(targetCameraInfo.appLensFacing, newZoomRatio)
                                    }.toMap()
                            )
                        } else {
                            old
                        }
                    }
                }

                if (logicalCameraId != targetCameraLogicalId) return
                try {
                    val physicalCameraId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        result.get(CaptureResult.LOGICAL_MULTI_CAMERA_ACTIVE_PHYSICAL_ID)
                    } else {
                        null
                    }
                    currentCameraState.update { old ->
                        if (old.debugInfo.logicalCameraId != logicalCameraId ||
                            old.debugInfo.physicalCameraId != physicalCameraId
                        ) {
                            old.copy(
                                debugInfo = DebugInfo(logicalCameraId, physicalCameraId)
                            )
                        } else {
                            old
                        }
                    }
                    if (!isFirstFrameTimestampUpdated.value) {
                        currentCameraState.update { old ->
                            old.copy(
                                sessionFirstFrameTimestamp = SystemClock.elapsedRealtimeNanos()
                            )
                        }
                        isFirstFrameTimestampUpdated.value = true
                    }
                    // Publish stabilization state
                    currentCameraState.publishStabilizationMode(result)
                } catch (_: Exception) {
                }
            }
        }
    )
}

private fun MutableStateFlow<CameraState>.publishStabilizationMode(result: TotalCaptureResult) {
    val nativeVideoStabilizationMode = result.get(CaptureResult.CONTROL_VIDEO_STABILIZATION_MODE)
    val stabilizationMode = when (nativeVideoStabilizationMode) {
        CaptureResult.CONTROL_VIDEO_STABILIZATION_MODE_PREVIEW_STABILIZATION ->
            StabilizationMode.ON

        CaptureResult.CONTROL_VIDEO_STABILIZATION_MODE_ON -> StabilizationMode.HIGH_QUALITY
        else -> {
            result.get(CaptureResult.LENS_OPTICAL_STABILIZATION_MODE)?.let {
                if (it == CaptureResult.LENS_OPTICAL_STABILIZATION_MODE_ON) {
                    StabilizationMode.OPTICAL
                } else {
                    StabilizationMode.OFF
                }
            } ?: StabilizationMode.OFF
        }
    }

    update { old ->
        if (old.stabilizationMode != stabilizationMode) {
            old.copy(stabilizationMode = stabilizationMode)
        } else {
            old
        }
    }
}

private fun AudioStats.toAudioStreamState(): AudioStreamState = when (this.audioState) {
    AudioStats.AUDIO_STATE_ACTIVE -> AudioStreamState.Active(this.audioAmplitude)
    AudioStats.AUDIO_STATE_MUTED -> AudioStreamState.Muted
    AudioStats.AUDIO_STATE_ENCODER_ERROR -> AudioStreamState.Error
    AudioStats.AUDIO_STATE_DISABLED -> AudioStreamState.Disabled
    AudioStats.AUDIO_STATE_SOURCE_SILENCED -> AudioStreamState.Silenced
    else -> AudioStreamState.Unknown
}

private fun Provider<CameraEffectProvider>.createEffect(scope: CoroutineScope): CameraEffect =
    get().create(scope)

/**
 * Maps a CameraX [CXCameraState.StateError] to a domain-specific [CameraError].
 *
 * @param context The [Context] used to retrieve system services.
 * @return The mapped [CameraError].
 */
internal fun CXCameraState.StateError.toCameraError(context: Context): CameraError =
    when (this.code) {
        CXCameraState.ERROR_CAMERA_IN_USE -> CameraError.CameraInUse
        CXCameraState.ERROR_MAX_CAMERAS_IN_USE -> CameraError.MaxCamerasInUse
        CXCameraState.ERROR_OTHER_RECOVERABLE_ERROR -> CameraError.OtherRecoverableError
        CXCameraState.ERROR_STREAM_CONFIG -> CameraError.StreamConfigError
        CXCameraState.ERROR_CAMERA_DISABLED -> {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE)
                as? DevicePolicyManager
            if (dpm?.getCameraDisabled(null) == true) {
                CameraError.CameraDisabledByPolicy
            } else {
                CameraError.CameraSensorPrivacyDisabled
            }
        }
        CXCameraState.ERROR_CAMERA_FATAL_ERROR -> CameraError.FatalCameraError
        CXCameraState.ERROR_DO_NOT_DISTURB_MODE_ENABLED -> CameraError.DoNotDisturbEnabled
        CXCameraState.ERROR_CAMERA_REMOVED -> CameraError.CameraRemoved
        else -> CameraError.FatalCameraError
    }

/**
 * Maps a CameraX [CXCameraState.StateError] to a domain-specific [CameraError] using this
 * session's [Context].
 */
@InternalCameraApi
fun CameraSessionContext.mapCameraStateError(error: CXCameraState.StateError): CameraError =
    error.toCameraError(context)
