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
import com.google.jetpackcamera.core.camera.DEFAULT_MAX_IN_FLIGHT_CAPTURES
import com.google.jetpackcamera.core.camera.VideoRecordingState
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.model.CaptureSubModeDescriptor
import com.google.jetpackcamera.model.CaptureSubModeId
import com.google.jetpackcamera.model.CaptureSubModeIndicator
import com.google.jetpackcamera.model.CaptureSubModeVariantId
import com.google.jetpackcamera.settings.model.CameraAppSettings
import com.google.jetpackcamera.settings.model.CameraSystemConstraints
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonIconUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class CaptureButtonUiStateAdapterTest {
    private val defaultCameraAppSettings = CameraAppSettings(captureMode = CaptureMode.STANDARD)
    private val defaultCameraState = CameraState(isCameraRunning = true)

    @Test
    fun from_cameraNotRunning_returnsIdleAndDisabled() {
        val cameraState = CameraState(isCameraRunning = false)
        val uiState = CaptureButtonUiState.from(
            defaultCameraAppSettings,
            cameraState,
            lockedState = false
        )

        assertThat(uiState).isInstanceOf(CaptureButtonUiState.Enabled.Idle::class.java)
        assertThat(uiState.isEnabled).isFalse()
        assertThat((uiState as CaptureButtonUiState.Enabled.Idle).captureMode)
            .isEqualTo(CaptureMode.STANDARD)
        // Not running is short-lived, so the button keeps the delayed disabled appearance.
        assertThat(uiState.debounceVisualDisable).isTrue()
    }

    @Test
    fun from_cameraRunning_recordingInactive_returnsIdleAndEnabled() {
        val cameraState = defaultCameraState.copy(
            videoRecordingState = VideoRecordingState.Inactive()
        )
        val uiState = CaptureButtonUiState.from(
            defaultCameraAppSettings,
            cameraState,
            lockedState = false
        )

        assertThat(uiState).isInstanceOf(CaptureButtonUiState.Enabled.Idle::class.java)
        assertThat(uiState.isEnabled).isTrue()
        assertThat((uiState as CaptureButtonUiState.Enabled.Idle).captureMode)
            .isEqualTo(CaptureMode.STANDARD)
    }

    @Test
    fun from_recordingInactive_withoutIcon_returnsIdleWithoutIcon() {
        val uiState = CaptureButtonUiState.from(
            defaultCameraAppSettings,
            defaultCameraState,
            lockedState = false
        )

        assertThat((uiState as CaptureButtonUiState.Enabled.Idle).icon).isNull()
    }

    @Test
    fun from_recordingInactive_withIcon_returnsIdleWithIcon() {
        val icon = CaptureButtonIconUiState(iconResId = 1001, descriptionResId = 1002)

        val uiState = CaptureButtonUiState.from(
            defaultCameraAppSettings,
            defaultCameraState,
            lockedState = false,
            icon = icon
        )

        assertThat((uiState as CaptureButtonUiState.Enabled.Idle).icon).isEqualTo(icon)
    }

    @Test
    fun from_recording_withIcon_returnsRecordingState() {
        val cameraState = defaultCameraState.copy(
            videoRecordingState = VideoRecordingState.Active.Recording(
                0L,
                AudioStreamState.Active(0.0),
                0L
            )
        )

        val uiState = CaptureButtonUiState.from(
            defaultCameraAppSettings,
            cameraState,
            lockedState = true,
            icon = CaptureButtonIconUiState(iconResId = 1001, descriptionResId = 1002)
        )

        assertThat(uiState).isEqualTo(CaptureButtonUiState.Enabled.Recording.LockedRecording)
    }

    @Test
    fun from_cameraRunning_recordingPressed_returnsPressedRecording() {
        val cameraState = defaultCameraState.copy(
            videoRecordingState = VideoRecordingState.Active.Recording(
                0L,
                AudioStreamState.Active(0.0),
                0L
            )
        )
        val uiState = CaptureButtonUiState.from(
            defaultCameraAppSettings,
            cameraState,
            lockedState = false
        )

        assertThat(uiState)
            .isInstanceOf(CaptureButtonUiState.Enabled.Recording.PressedRecording::class.java)
        assertThat(uiState.isEnabled).isTrue()
    }

    @Test
    fun from_cameraRunning_recordingLocked_returnsLockedRecording() {
        val cameraState = defaultCameraState.copy(
            videoRecordingState = VideoRecordingState.Active.Recording(
                0L,
                AudioStreamState.Active(0.0),
                0L
            )
        )
        val uiState = CaptureButtonUiState.from(
            defaultCameraAppSettings,
            cameraState,
            lockedState = true
        )

        assertThat(uiState)
            .isInstanceOf(CaptureButtonUiState.Enabled.Recording.LockedRecording::class.java)
        assertThat(uiState.isEnabled).isTrue()
    }

    @Test
    fun from_cameraRunning_recordingStarting_returnsStartingRecording() {
        val cameraState = defaultCameraState.copy(
            videoRecordingState = VideoRecordingState.Starting(null)
        )
        val uiState = CaptureButtonUiState.from(
            defaultCameraAppSettings,
            cameraState,
            lockedState = false
        )

        assertThat(uiState)
            .isInstanceOf(CaptureButtonUiState.Enabled.Recording.Starting::class.java)
        assertThat(uiState.isEnabled).isTrue()
    }

    @Test
    fun from_cameraRunning_inFlightBelowMax_returnsIdleAndEnabled() {
        val cameraState = defaultCameraState.copy(
            inFlightCapturesCount = 1,
            maxInFlightCaptures = DEFAULT_MAX_IN_FLIGHT_CAPTURES
        )
        val uiState = CaptureButtonUiState.from(
            defaultCameraAppSettings,
            cameraState,
            lockedState = false
        )

        assertThat(uiState).isInstanceOf(CaptureButtonUiState.Enabled.Idle::class.java)
        assertThat(uiState.isEnabled).isTrue()
        assertThat((uiState as CaptureButtonUiState.Enabled.Idle).debounceVisualDisable).isTrue()
    }

    @Test
    fun from_cameraRunning_inFlightAtSingleCaptureMax_returnsIdleAndDisabledImmediately() {
        val cameraState = defaultCameraState.copy(
            inFlightCapturesCount = 1,
            maxInFlightCaptures = 1
        )
        val uiState = CaptureButtonUiState.from(
            defaultCameraAppSettings,
            cameraState,
            lockedState = false
        )

        assertThat(uiState).isInstanceOf(CaptureButtonUiState.Enabled.Idle::class.java)
        assertThat(uiState.isEnabled).isFalse()
        assertThat((uiState as CaptureButtonUiState.Enabled.Idle).debounceVisualDisable).isFalse()
    }

    @Test
    fun from_cameraRunning_inFlightAtDefaultMax_returnsIdleAndDisabledImmediately() {
        val cameraState = defaultCameraState.copy(
            inFlightCapturesCount = DEFAULT_MAX_IN_FLIGHT_CAPTURES,
            maxInFlightCaptures = DEFAULT_MAX_IN_FLIGHT_CAPTURES
        )
        val uiState = CaptureButtonUiState.from(
            defaultCameraAppSettings,
            cameraState,
            lockedState = false
        )

        assertThat(uiState).isInstanceOf(CaptureButtonUiState.Enabled.Idle::class.java)
        assertThat(uiState.isEnabled).isFalse()
        assertThat((uiState as CaptureButtonUiState.Enabled.Idle).debounceVisualDisable).isFalse()
    }

    @Test
    fun from_cameraRunning_sessionRestarting_returnsIdleAndDisabledWithDebounce() {
        // The old session keeps running while a restart waits for captures in flight.
        val cameraState = defaultCameraState.copy(
            inFlightCapturesCount = 1,
            maxInFlightCaptures = DEFAULT_MAX_IN_FLIGHT_CAPTURES,
            isSessionRestarting = true
        )
        val uiState = CaptureButtonUiState.from(
            defaultCameraAppSettings,
            cameraState,
            lockedState = false
        )

        assertThat(uiState).isInstanceOf(CaptureButtonUiState.Enabled.Idle::class.java)
        assertThat(uiState.isEnabled).isFalse()
        // A restart is usually brief, so the button does not dim straight away.
        assertThat((uiState as CaptureButtonUiState.Enabled.Idle).debounceVisualDisable).isTrue()
    }

    @Test
    fun from_cameraNotRunning_recordingActiveLocked_returnsLockedRecording() {
        val cameraState = CameraState(
            isCameraRunning = false,
            videoRecordingState = VideoRecordingState.Active.Recording(
                0L,
                AudioStreamState.Active(0.0),
                0L
            )
        )
        val uiState = CaptureButtonUiState.from(
            defaultCameraAppSettings,
            cameraState,
            lockedState = true
        )

        assertThat(uiState).isEqualTo(CaptureButtonUiState.Enabled.Recording.LockedRecording)
        assertThat(uiState.isEnabled).isTrue()
    }

    @Test
    fun from_cameraNotRunning_recordingPausedLocked_returnsLockedRecording() {
        val cameraState = CameraState(
            isCameraRunning = false,
            videoRecordingState = VideoRecordingState.Active.Paused(
                0L,
                AudioStreamState.Active(0.0),
                0L
            )
        )
        val uiState = CaptureButtonUiState.from(
            defaultCameraAppSettings,
            cameraState,
            lockedState = true
        )

        assertThat(uiState).isEqualTo(CaptureButtonUiState.Enabled.Recording.LockedRecording)
        assertThat(uiState.isEnabled).isTrue()
    }

    @Test
    fun from_cameraNotRunning_recordingActivePressed_returnsPressedRecording() {
        val cameraState = CameraState(
            isCameraRunning = false,
            videoRecordingState = VideoRecordingState.Active.Recording(
                0L,
                AudioStreamState.Active(0.0),
                0L
            )
        )
        val uiState = CaptureButtonUiState.from(
            defaultCameraAppSettings,
            cameraState,
            lockedState = false
        )

        assertThat(uiState).isEqualTo(CaptureButtonUiState.Enabled.Recording.PressedRecording)
        assertThat(uiState.isEnabled).isTrue()
    }

    @Test
    fun from_cameraNotRunning_recordingPausedPressed_returnsPressedRecording() {
        val cameraState = CameraState(
            isCameraRunning = false,
            videoRecordingState = VideoRecordingState.Active.Paused(
                0L,
                AudioStreamState.Active(0.0),
                0L
            )
        )
        val uiState = CaptureButtonUiState.from(
            defaultCameraAppSettings,
            cameraState,
            lockedState = false
        )

        assertThat(uiState).isEqualTo(CaptureButtonUiState.Enabled.Recording.PressedRecording)
        assertThat(uiState.isEnabled).isTrue()
    }

    @Test
    fun from_cameraNotRunning_recordingStarting_returnsStarting() {
        val cameraState = CameraState(
            isCameraRunning = false,
            videoRecordingState = VideoRecordingState.Starting(null)
        )

        val lockedUiState = CaptureButtonUiState.from(
            defaultCameraAppSettings,
            cameraState,
            lockedState = true
        )
        val unlockedUiState = CaptureButtonUiState.from(
            defaultCameraAppSettings,
            cameraState,
            lockedState = false
        )

        assertThat(lockedUiState).isEqualTo(CaptureButtonUiState.Enabled.Recording.Starting)
        assertThat(lockedUiState.isEnabled).isTrue()
        assertThat(unlockedUiState).isEqualTo(CaptureButtonUiState.Enabled.Recording.Starting)
        assertThat(unlockedUiState.isEnabled).isTrue()
    }

    @Test
    fun from_cameraNotRunning_recordingActiveAndSessionRestartingLocked_returnsLockedRecording() {
        val cameraState = CameraState(
            isCameraRunning = false,
            isSessionRestarting = true,
            videoRecordingState = VideoRecordingState.Active.Recording(
                0L,
                AudioStreamState.Active(0.0),
                0L
            )
        )
        val uiState = CaptureButtonUiState.from(
            defaultCameraAppSettings,
            cameraState,
            lockedState = true
        )

        assertThat(uiState).isEqualTo(CaptureButtonUiState.Enabled.Recording.LockedRecording)
        assertThat(uiState.isEnabled).isTrue()
    }

    @Test
    fun from_cameraNotRunning_inactiveAndCaptureAtCapacity_returnsIdleDisabledWithDebounce() {
        val cameraState = CameraState(
            isCameraRunning = false,
            inFlightCapturesCount = DEFAULT_MAX_IN_FLIGHT_CAPTURES,
            maxInFlightCaptures = DEFAULT_MAX_IN_FLIGHT_CAPTURES,
            videoRecordingState = VideoRecordingState.Inactive()
        )
        val uiState = CaptureButtonUiState.from(
            defaultCameraAppSettings,
            cameraState,
            lockedState = false
        )

        assertThat(uiState).isInstanceOf(CaptureButtonUiState.Enabled.Idle::class.java)
        assertThat(uiState.isEnabled).isFalse()
        assertThat((uiState as CaptureButtonUiState.Enabled.Idle).debounceVisualDisable).isTrue()
    }

    @Test
    fun iconFrom_whenNoSubModeActive_returnsNull() {
        val icon = CaptureButtonIconUiState.from(
            systemConstraints = subModeSystemConstraints,
            cameraAppSettings = CameraAppSettings(captureMode = CaptureMode.IMAGE_ONLY)
        )

        assertThat(icon).isNull()
    }

    @Test
    fun iconFrom_whenSelectedSubModeActiveWithIndicator_returnsIcon() {
        val icon = CaptureButtonIconUiState.from(
            systemConstraints = subModeSystemConstraints,
            cameraAppSettings = CameraAppSettings(
                captureMode = CaptureMode.IMAGE_ONLY,
                captureSubModeId = nightModeId,
                activeCaptureSubModeId = nightModeId
            )
        )

        assertThat(icon).isEqualTo(
            CaptureButtonIconUiState(
                iconResId = nightIndicator.iconResId,
                descriptionResId = nightIndicator.contentDescriptionResId
            )
        )
    }

    @Test
    fun iconFrom_whenSelectedSubModeHasNoIndicator_returnsNull() {
        val noIndicatorModeId = CaptureSubModeId("no_indicator_mode")
        val constraints = CameraSystemConstraints(
            captureSubModeDescriptors = mapOf(
                noIndicatorModeId to CaptureSubModeDescriptor(
                    id = noIndicatorModeId,
                    parentCaptureMode = CaptureMode.IMAGE_ONLY,
                    labelResId = 1003
                )
            )
        )

        val icon = CaptureButtonIconUiState.from(
            systemConstraints = constraints,
            cameraAppSettings = CameraAppSettings(
                captureMode = CaptureMode.IMAGE_ONLY,
                captureSubModeId = noIndicatorModeId,
                activeCaptureSubModeId = noIndicatorModeId
            )
        )

        assertThat(icon).isNull()
    }

    @Test
    fun iconFrom_whenSelectedSubModeNotActive_returnsNull() {
        val icon = CaptureButtonIconUiState.from(
            systemConstraints = subModeSystemConstraints,
            cameraAppSettings = CameraAppSettings(
                captureMode = CaptureMode.IMAGE_ONLY,
                captureSubModeId = nightModeId,
                activeCaptureSubModeId = CaptureSubModeId.DEFAULT
            )
        )

        assertThat(icon).isNull()
    }

    @Test
    fun iconFrom_whenDefaultOverrideActive_returnsNull() {
        val icon = CaptureButtonIconUiState.from(
            systemConstraints = subModeSystemConstraints,
            cameraAppSettings = CameraAppSettings(
                captureMode = CaptureMode.IMAGE_ONLY,
                captureSubModeId = CaptureSubModeId.DEFAULT,
                activeCaptureSubModeId = autoModeId
            )
        )

        assertThat(icon).isNull()
    }

    @Test
    fun iconFrom_whenSelectedSubModeFallsBackToDefaultOverride_returnsNull() {
        val icon = CaptureButtonIconUiState.from(
            systemConstraints = subModeSystemConstraints,
            cameraAppSettings = CameraAppSettings(
                captureMode = CaptureMode.IMAGE_ONLY,
                captureSubModeId = nightModeId,
                activeCaptureSubModeId = autoModeId
            )
        )

        assertThat(icon).isNull()
    }

    @Test
    fun iconFrom_whenDefaultOverrideReportsVariantWithIndicator_returnsVariantIcon() {
        val icon = CaptureButtonIconUiState.from(
            systemConstraints = subModeSystemConstraintsWithVariants(),
            cameraAppSettings = CameraAppSettings(
                captureMode = CaptureMode.IMAGE_ONLY,
                captureSubModeId = CaptureSubModeId.DEFAULT,
                activeCaptureSubModeId = autoModeId
            ),
            activeVariant = nightVariantId
        )

        assertThat(icon).isEqualTo(
            CaptureButtonIconUiState(
                iconResId = nightVariantIndicator.iconResId,
                descriptionResId = nightVariantIndicator.contentDescriptionResId
            )
        )
    }

    @Test
    fun iconFrom_whenDefaultOverrideReportsUnknownVariant_returnsNull() {
        val icon = CaptureButtonIconUiState.from(
            systemConstraints = subModeSystemConstraintsWithVariants(),
            cameraAppSettings = CameraAppSettings(
                captureMode = CaptureMode.IMAGE_ONLY,
                captureSubModeId = CaptureSubModeId.DEFAULT,
                activeCaptureSubModeId = autoModeId
            ),
            activeVariant = CaptureSubModeVariantId("unknown")
        )

        assertThat(icon).isNull()
    }

    @Test
    fun iconFrom_whenSelectedSubModeReportsVariantWithIndicator_returnsVariantIcon() {
        val icon = CaptureButtonIconUiState.from(
            systemConstraints = subModeSystemConstraintsWithVariants(),
            cameraAppSettings = CameraAppSettings(
                captureMode = CaptureMode.IMAGE_ONLY,
                captureSubModeId = nightModeId,
                activeCaptureSubModeId = nightModeId
            ),
            activeVariant = nightVariantId
        )

        assertThat(icon).isEqualTo(
            CaptureButtonIconUiState(
                iconResId = nightVariantIndicator.iconResId,
                descriptionResId = nightVariantIndicator.contentDescriptionResId
            )
        )
    }

    @Test
    fun iconFrom_whenSelectedSubModeReportsUnknownVariant_keepsSubModeIcon() {
        val icon = CaptureButtonIconUiState.from(
            systemConstraints = subModeSystemConstraintsWithVariants(),
            cameraAppSettings = CameraAppSettings(
                captureMode = CaptureMode.IMAGE_ONLY,
                captureSubModeId = nightModeId,
                activeCaptureSubModeId = nightModeId
            ),
            activeVariant = CaptureSubModeVariantId("unknown")
        )

        assertThat(icon).isEqualTo(
            CaptureButtonIconUiState(
                iconResId = nightIndicator.iconResId,
                descriptionResId = nightIndicator.contentDescriptionResId
            )
        )
    }

    @Test
    fun iconFrom_whenSelectedSubModeFallsBackToDefaultOverrideWithVariant_returnsNull() {
        val icon = CaptureButtonIconUiState.from(
            systemConstraints = subModeSystemConstraintsWithVariants(),
            cameraAppSettings = CameraAppSettings(
                captureMode = CaptureMode.IMAGE_ONLY,
                captureSubModeId = nightModeId,
                activeCaptureSubModeId = autoModeId
            ),
            activeVariant = nightVariantId
        )

        assertThat(icon).isNull()
    }

    private fun subModeSystemConstraintsWithVariants() = subModeSystemConstraints.copy(
        captureSubModeDescriptors = subModeSystemConstraints.captureSubModeDescriptors
            .mapValues { (_, descriptor) ->
                descriptor.copy(
                    indicator = descriptor.indicator?.copy(
                        variants = mapOf(nightVariantId to nightVariantIndicator)
                    )
                )
            }
    )

    private val nightVariantId = CaptureSubModeVariantId("night")
    private val nightVariantIndicator = CaptureSubModeIndicator(
        iconResId = 2003,
        contentDescriptionResId = 3003
    )

    private val nightModeId = CaptureSubModeId("night_mode")
    private val autoModeId = CaptureSubModeId("auto_mode")
    private val nightIndicator = CaptureSubModeIndicator(
        iconResId = 2001,
        contentDescriptionResId = 3001
    )
    private val autoIndicator = CaptureSubModeIndicator(
        iconResId = 2002,
        contentDescriptionResId = 3002
    )
    private val subModeSystemConstraints = CameraSystemConstraints(
        captureSubModeDescriptors = mapOf(
            nightModeId to CaptureSubModeDescriptor(
                id = nightModeId,
                parentCaptureMode = CaptureMode.IMAGE_ONLY,
                labelResId = 1001,
                indicator = nightIndicator
            ),
            autoModeId to CaptureSubModeDescriptor(
                id = autoModeId,
                parentCaptureMode = CaptureMode.IMAGE_ONLY,
                labelResId = 1002,
                indicator = autoIndicator
            )
        )
    )
}
