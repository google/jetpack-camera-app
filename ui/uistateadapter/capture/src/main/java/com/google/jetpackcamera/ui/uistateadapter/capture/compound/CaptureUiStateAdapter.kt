/*
 * Copyright (C) 2025 The Android Open Source Project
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
package com.google.jetpackcamera.ui.uistateadapter.capture.compound

import com.google.jetpackcamera.core.camera.CameraState
import com.google.jetpackcamera.core.camera.VideoRecordingState
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.model.CaptureSubModeId
import com.google.jetpackcamera.model.CaptureSubModeIndicatorPolicy
import com.google.jetpackcamera.model.ExternalCaptureMode
import com.google.jetpackcamera.model.VideoQuality
import com.google.jetpackcamera.settings.model.CameraAppSettings
import com.google.jetpackcamera.settings.model.CameraFeaturePolicy
import com.google.jetpackcamera.settings.model.CameraSystemConstraints
import com.google.jetpackcamera.settings.model.forCurrentLens
import com.google.jetpackcamera.ui.uistate.SingleSelectableUiState
import com.google.jetpackcamera.ui.uistate.capture.AspectRatioUiState
import com.google.jetpackcamera.ui.uistate.capture.AudioUiState
import com.google.jetpackcamera.ui.uistate.capture.CameraErrorUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureModeToggleUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureModeUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureSubModeIndicatorUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureSubModeUiState
import com.google.jetpackcamera.ui.uistate.capture.ElapsedTimeUiState
import com.google.jetpackcamera.ui.uistate.capture.FlashModeUiState
import com.google.jetpackcamera.ui.uistate.capture.FlipLensUiState
import com.google.jetpackcamera.ui.uistate.capture.FocusMeteringUiState
import com.google.jetpackcamera.ui.uistate.capture.HdrUiState
import com.google.jetpackcamera.ui.uistate.capture.ImageWellUiState
import com.google.jetpackcamera.ui.uistate.capture.ScreenFlashUiState
import com.google.jetpackcamera.ui.uistate.capture.StabilizationUiState
import com.google.jetpackcamera.ui.uistate.capture.TrackedCaptureUiState
import com.google.jetpackcamera.ui.uistate.capture.ZoomControlUiState
import com.google.jetpackcamera.ui.uistate.capture.ZoomUiState
import com.google.jetpackcamera.ui.uistate.capture.compound.CaptureUiState
import com.google.jetpackcamera.ui.uistate.capture.compound.PreviewDisplayUiState
import com.google.jetpackcamera.ui.uistate.capture.compound.QuickSettingsUiState
import com.google.jetpackcamera.ui.uistateadapter.capture.from
import com.google.jetpackcamera.ui.uistateadapter.capture.toCaptureButtonIcon
import com.google.jetpackcamera.ui.uistateadapter.capture.updateFrom
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull

/**
 * Creates a [Flow] of [CaptureUiState] by combining the latest values from various sources.
 *
 * This function acts as a central adapter to transform low-level camera and UI states into a
 * comprehensive [CaptureUiState] that the UI can directly observe and react to.
 *
 * @param currentSettings A [Flow] of the current camera app settings.
 * @param systemConstraints A [StateFlow] of the current camera system constraints.
 * @param currentCameraState A [StateFlow] of the current camera state.
 * @param trackedCaptureUiState A [StateFlow] representing the user-interacted UI state that
 * needs to be tracked across recompositions (e.g., whether quick settings is open).
 * @param externalCaptureMode The [ExternalCaptureMode] influencing UI behavior based on how the
 * camera is launched (e.g., from an external intent).
 * @param timePrecision The precision to use for rounding the elapsed time of video recording.
 * @param cameraFeaturePolicy The optional [CameraFeaturePolicy] providing session restrictions, or null for default behavior.
 * @param captureSubModeIndicatorPolicy Where the app shows the indicators of its capture
 * sub-modes. The default policy uses the default visibility for every sub-mode.
 *
 * @return A [Flow] that emits a new [CaptureUiState] whenever any of its underlying
 * data sources change.
 */
fun captureUiState(
    currentSettings: Flow<CameraAppSettings?>,
    systemConstraints: StateFlow<CameraSystemConstraints?>,
    currentCameraState: StateFlow<CameraState>,
    trackedCaptureUiState: StateFlow<TrackedCaptureUiState>,
    externalCaptureMode: ExternalCaptureMode,
    timePrecision: TimeUnit = TimeUnit.SECONDS,
    cameraFeaturePolicy: CameraFeaturePolicy? = null,
    captureSubModeIndicatorPolicy: CaptureSubModeIndicatorPolicy = CaptureSubModeIndicatorPolicy()
): Flow<CaptureUiState> {
    var flashModeUiState: FlashModeUiState? = null
    var focusMeteringUiState: FocusMeteringUiState? = null

    return combine(
        currentSettings.filterNotNull(),
        systemConstraints.filterNotNull(),
        currentCameraState,
        trackedCaptureUiState,
        longCaptureInProgress(currentCameraState)
    ) { cameraAppSettings, systemConstraints, cameraState, trackedUiState, isLongCapture ->
        val videoRecordingState = cameraState.videoRecordingState
        val roundedVideoRecordingState =
            roundVideoRecordingState(videoRecordingState, timePrecision)
        val roundedCameraState = cameraState.copy(videoRecordingState = roundedVideoRecordingState)

        val activeSubModeId = cameraAppSettings.activeCaptureSubModeId
            .takeIf { it != CaptureSubModeId.DEFAULT }
        val subModePolicy = activeSubModeId?.let { systemConstraints.captureSubModePolicies[it] }
        // The Quick Settings title intentionally follows the user's explicit selection, not the
        // active sub-mode. When a default sub-mode override is active, the user still selected the
        // parent capture mode, so the parent title is kept. The feature policy above still uses
        // the active sub-mode so that the controls match what the camera is running.
        val explicitSubModeId = cameraAppSettings.captureSubModeId
            .takeIf { it != CaptureSubModeId.DEFAULT }
        val subModeQuickSettingsTitleResId = explicitSubModeId?.let {
            systemConstraints.captureSubModeDescriptors[it]?.quickSettingsTitleResId
        }
        val effectiveFeaturePolicy = when {
            cameraFeaturePolicy != null && subModePolicy != null ->
                cameraFeaturePolicy.intersect(subModePolicy)
            subModePolicy != null -> subModePolicy
            else -> cameraFeaturePolicy
        }

        val captureModeUiState = CaptureModeUiState.from(
            systemConstraints = systemConstraints,
            cameraAppSettings = cameraAppSettings,
            externalCaptureMode = externalCaptureMode,
            optionVisibility = effectiveFeaturePolicy?.captureMode?.visibility
        )
        val flipLensUiState = FlipLensUiState.from(
            cameraAppSettings,
            systemConstraints
        )
        val aspectRatioUiState = AspectRatioUiState.from(
            cameraAppSettings = cameraAppSettings,
            optionVisibility = effectiveFeaturePolicy?.aspectRatio?.visibility
        )
        val previewAspectRatioUiState = when (aspectRatioUiState) {
            is AspectRatioUiState.Available -> aspectRatioUiState
            is AspectRatioUiState.Unavailable -> AspectRatioUiState.Available(
                selectedAspectRatio = cameraAppSettings.aspectRatio,
                availableAspectRatios = listOf(
                    SingleSelectableUiState.SelectableUi(cameraAppSettings.aspectRatio)
                )
            )
        }
        val hdrUiState = HdrUiState.from(
            cameraAppSettings = cameraAppSettings,
            systemConstraints = systemConstraints,
            imageFormatOptionVisibility = effectiveFeaturePolicy?.imageFormat?.visibility,
            dynamicRangeOptionVisibility = effectiveFeaturePolicy?.dynamicRange?.visibility
        )

        flashModeUiState = flashModeUiState?.updateFrom(
            cameraAppSettings = cameraAppSettings,
            systemConstraints = systemConstraints,
            cameraState = roundedCameraState,
            optionVisibility = effectiveFeaturePolicy?.flashMode?.visibility
        ) ?: FlashModeUiState.from(
            cameraAppSettings = cameraAppSettings,
            systemConstraints = systemConstraints,
            optionVisibility = effectiveFeaturePolicy?.flashMode?.visibility
        )
        focusMeteringUiState = focusMeteringUiState?.updateFrom(
            cameraState = roundedCameraState
        ) ?: FocusMeteringUiState.from(roundedCameraState)
        val captureSubModeIndicatorUiState = CaptureSubModeIndicatorUiState.from(
            systemConstraints = systemConstraints,
            cameraAppSettings = cameraAppSettings,
            indicatorPolicy = captureSubModeIndicatorPolicy
        )
        CaptureUiState.Ready(
            externalCaptureMode = externalCaptureMode,
            videoRecordingState = roundedVideoRecordingState,
            flipLensUiState = flipLensUiState,
            aspectRatioUiState = aspectRatioUiState,
            previewDisplayUiState = PreviewDisplayUiState(
                lastBlinkTimeStamp = trackedUiState.lastBlinkTimeStamp,
                aspectRatioUiState = previewAspectRatioUiState,
                isPreviewLandscape = roundedCameraState.isPreviewLandscape,
                gridType = trackedUiState.gridType
            ),
            // TODO: add updateFrom() for all ui states to prevent re-updating if
            // values are the same
            quickSettingsUiState = QuickSettingsUiState.from(
                captureModeUiState = captureModeUiState,
                flashModeUiState = flashModeUiState,
                flipLensUiState = flipLensUiState,
                aspectRatioUiState = aspectRatioUiState,
                hdrUiState = hdrUiState,
                titleResId = subModeQuickSettingsTitleResId
            ),
            sessionFirstFrameTimestamp = roundedCameraState.sessionFirstFrameTimestamp,
            stabilizationUiState = StabilizationUiState.from(
                cameraAppSettings = cameraAppSettings,
                cameraState = roundedCameraState,
                optionVisibility = effectiveFeaturePolicy?.stabilizationMode?.visibility,
                cameraConstraints = systemConstraints.forCurrentLens(cameraAppSettings)
            ),
            flashModeUiState = flashModeUiState,
            videoQuality = if (cameraAppSettings.captureMode != CaptureMode.IMAGE_ONLY) {
                roundedCameraState.videoQualityInfo.quality
            } else {
                VideoQuality.UNSPECIFIED
            },
            audioUiState = AudioUiState.from(
                cameraAppSettings,
                roundedCameraState
            ),
            elapsedTimeUiState = ElapsedTimeUiState.from(roundedCameraState),
            captureButtonUiState = CaptureButtonUiState.from(
                cameraAppSettings = cameraAppSettings,
                cameraState = roundedCameraState,
                lockedState = trackedUiState.isRecordingLocked,
                icon = captureSubModeIndicatorUiState.toCaptureButtonIcon()
            ),
            zoomUiState = ZoomUiState.from(
                systemConstraints,
                cameraAppSettings.cameraLensFacing,
                roundedCameraState
            ),
            zoomControlUiState = ZoomControlUiState.from(
                trackedUiState.zoomAnimationTarget,
                systemConstraints,
                cameraAppSettings,
                roundedCameraState
            ),
            captureModeToggleUiState = CaptureModeToggleUiState.from(
                systemConstraints = systemConstraints,
                cameraAppSettings = cameraAppSettings,
                cameraState = roundedCameraState,
                externalCaptureMode = externalCaptureMode,
                optionVisibility = effectiveFeaturePolicy?.captureMode?.visibility
            ),
            captureSubModeUiState = CaptureSubModeUiState.from(
                systemConstraints = systemConstraints,
                cameraAppSettings = cameraAppSettings,
                videoRecordingState = roundedVideoRecordingState,
                externalCaptureMode = externalCaptureMode,
                cameraFeaturePolicy = cameraFeaturePolicy
            ),
            captureSubModeIndicatorUiState = captureSubModeIndicatorUiState,
            hdrUiState = hdrUiState,
            focusMeteringUiState = focusMeteringUiState,
            imageWellUiState = ImageWellUiState.from(
                trackedUiState.recentCapturedMedia,
                roundedVideoRecordingState
            ),
            screenFlashUiState = ScreenFlashUiState.from(trackedUiState),
            cameraErrorUiState = CameraErrorUiState.from(roundedCameraState)
        ).withCaptureLock(
            captureLock(cameraState, isLongCapture),
            cameraState.stillCaptureProgress
        )
    }
}

/**
 * Rounds down the elapsed time of a [VideoRecordingState] to the given [timePrecision] to reduce UI recomposition frequency.
 */
internal fun roundVideoRecordingState(
    videoRecordingState: VideoRecordingState,
    timePrecision: TimeUnit
): VideoRecordingState {
    if (videoRecordingState !is VideoRecordingState.Active) return videoRecordingState

    val stepNanos = timePrecision.toNanos(1)
    val roundedNanos = (videoRecordingState.elapsedTimeNanos / stepNanos) * stepNanos

    return when (videoRecordingState) {
        is VideoRecordingState.Active.Recording -> videoRecordingState.copy(
            elapsedTimeNanos = roundedNanos
        )

        is VideoRecordingState.Active.Paused -> videoRecordingState.copy(
            elapsedTimeNanos = roundedNanos
        )
    }
}
