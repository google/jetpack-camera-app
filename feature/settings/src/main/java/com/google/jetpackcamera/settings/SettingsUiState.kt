/*
 * Copyright (C) 2023 The Android Open Source Project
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
import com.google.jetpackcamera.model.DarkMode
import com.google.jetpackcamera.model.FlashMode
import com.google.jetpackcamera.model.GridType
import com.google.jetpackcamera.model.LensFacing
import com.google.jetpackcamera.model.LowLightBoostPriority
import com.google.jetpackcamera.model.MirrorMode
import com.google.jetpackcamera.model.StabilizationMode
import com.google.jetpackcamera.model.UNLIMITED_VIDEO_DURATION
import com.google.jetpackcamera.model.VideoQuality
import com.google.jetpackcamera.settings.DisabledRationale.DeviceUnsupportedRationale
import com.google.jetpackcamera.settings.DisabledRationale.LensUnsupportedRationale
import com.google.jetpackcamera.settings.model.DEFAULT_CAMERA_APP_SETTINGS
import com.google.jetpackcamera.settings.ui.CAPTURE_SUB_MODE_ACTIVE_TAG
import com.google.jetpackcamera.settings.ui.DEVICE_UNSUPPORTED_TAG
import com.google.jetpackcamera.settings.ui.FPS_UNSUPPORTED_TAG
import com.google.jetpackcamera.settings.ui.LENS_UNSUPPORTED_TAG
import com.google.jetpackcamera.settings.ui.PERMISSION_LOCATION_NOT_GRANTED_TAG
import com.google.jetpackcamera.settings.ui.PERMISSION_RECORD_AUDIO_NOT_GRANTED_TAG
import com.google.jetpackcamera.settings.ui.STABILIZATION_UNSUPPORTED_TAG
import com.google.jetpackcamera.settings.ui.ULTRA_HDR_ENABLED_TAG
import com.google.jetpackcamera.settings.ui.VIDEO_QUALITY_UNSUPPORTED_TAG
internal const val FIVE_SECONDS_DURATION = 5_000L
internal const val TEN_SECONDS_DURATION = 10_000L
internal const val THIRTY_SECONDS_DURATION = 30_000L
internal const val SIXTY_SECONDS_DURATION = 60_000L

/**
 * Defines the current state of the [SettingsScreen].
 */
sealed interface SettingsUiState {
    data object Loading : SettingsUiState
    data class Enabled(
        val aspectRatioUiState: AspectRatioUiState,
        val cameraEffectUiState: CameraEffectUiState,
        val darkModeUiState: DarkModeUiState,
        val flashUiState: FlashUiState,
        val fpsUiState: FpsUiState,
        val gridTypeUiState: GridTypeUiState,
        val lensFlipUiState: FlipLensUiState,
        val mirrorModeUiState: MirrorModeUiState,
        val stabilizationUiState: StabilizationUiState,
        val maxVideoDurationUiState: MaxVideoDurationUiState.Enabled,
        val videoQualityUiState: VideoQualityUiState,
        val audioUiState: AudioUiState,
        val locationUiState: LocationUiState,
        val lowLightBoostPriorityUiState: LowLightBoostPriorityUiState,
        val defaultCaptureSubModeUiState: DefaultCaptureSubModeUiState =
            DefaultCaptureSubModeUiState.Hidden
    ) : SettingsUiState
}

/** State for the individual options on Popup dialog settings */
sealed interface SingleSelectableState {
    data object Selectable : SingleSelectableState
    data class Disabled(val disabledRationale: DisabledRationale) : SingleSelectableState
}

/** Contains information on why a setting is disabled */
// TODO(b/360921588): Display information on UI regarding disabled rationale
sealed interface DisabledRationale {
    val affectedSettingNameResId: Int
    val reasonTextResId: Int
    val testTag: String

    data class PermissionRecordAudioNotGrantedRationale(
        override val affectedSettingNameResId: Int
    ) : DisabledRationale {
        override val reasonTextResId: Int = R.string.permission_record_audio_unsupported
        override val testTag = PERMISSION_RECORD_AUDIO_NOT_GRANTED_TAG
    }

    /**
     * Rationale indicating that location geotagging is unavailable because location
     * permissions have not been granted.
     */
    data class PermissionLocationNotGrantedRationale(
        override val affectedSettingNameResId: Int
    ) : DisabledRationale {
        override val reasonTextResId: Int = R.string.permission_location_unsupported
        override val testTag = PERMISSION_LOCATION_NOT_GRANTED_TAG
    }

    /**
     * Text will be [affectedSettingNameResId] is [R.string.device_unsupported]
     */
    data class DeviceUnsupportedRationale(override val affectedSettingNameResId: Int) :
        DisabledRationale {
        override val reasonTextResId: Int = R.string.device_unsupported
        override val testTag = DEVICE_UNSUPPORTED_TAG
    }

    data class FpsUnsupportedRationale(
        override val affectedSettingNameResId: Int,
        val currentFps: Int
    ) : DisabledRationale {
        override val reasonTextResId: Int = R.string.fps_unsupported
        override val testTag = FPS_UNSUPPORTED_TAG
    }

    data class StabilizationUnsupportedRationale(override val affectedSettingNameResId: Int) :
        DisabledRationale {
        override val reasonTextResId = R.string.stabilization_unsupported
        override val testTag = STABILIZATION_UNSUPPORTED_TAG
    }

    data class VideoQualityUnsupportedRationale(
        override val affectedSettingNameResId: Int
    ) : DisabledRationale {
        override val reasonTextResId = R.string.video_quality_unsupported
        override val testTag = VIDEO_QUALITY_UNSUPPORTED_TAG
    }

    /**
     * Text will be [affectedSettingNameResId] is unsupported in [captureSubModeLabelResId] mode.
     */
    data class CaptureSubModeActiveRationale(
        override val affectedSettingNameResId: Int,
        val captureSubModeLabelResId: Int
    ) : DisabledRationale {
        override val reasonTextResId: Int = R.string.capture_sub_mode_active
        override val testTag = CAPTURE_SUB_MODE_ACTIVE_TAG
    }

    data class UltraHdrUnsupportedRationale(override val affectedSettingNameResId: Int) :
        DisabledRationale {
        override val reasonTextResId: Int = R.string.ultra_hdr_enabled
        override val testTag = ULTRA_HDR_ENABLED_TAG
    }

    sealed interface LensUnsupportedRationale : DisabledRationale {
        data class FrontLensUnsupportedRationale(override val affectedSettingNameResId: Int) :
            LensUnsupportedRationale {
            override val reasonTextResId: Int = R.string.front_lens_unsupported
            override val testTag = LENS_UNSUPPORTED_TAG
        }

        data class RearLensUnsupportedRationale(override val affectedSettingNameResId: Int) :
            LensUnsupportedRationale {
            override val reasonTextResId: Int = R.string.rear_lens_unsupported
            override val testTag = LENS_UNSUPPORTED_TAG
        }
    }
}

fun getLensUnsupportedRationale(
    lensFacing: LensFacing,
    affectedSettingNameResId: Int
): LensUnsupportedRationale = when (lensFacing) {
    LensFacing.BACK -> LensUnsupportedRationale.RearLensUnsupportedRationale(
        affectedSettingNameResId
    )

    LensFacing.FRONT -> LensUnsupportedRationale.FrontLensUnsupportedRationale(
        affectedSettingNameResId
    )
}

// ////////////////////////////////////////////////////////////
//
// Settings that currently depend on constraints
//
// ////////////////////////////////////////////////////////////

sealed interface FpsUiState {
    data class Enabled(
        val currentSelection: Int,
        val fpsAutoState: SingleSelectableState,
        val fpsFifteenState: SingleSelectableState,
        val fpsThirtyState: SingleSelectableState,
        val fpsSixtyState: SingleSelectableState,
        // Contains text like "Selected FPS only supported by rear lens"
        val additionalContext: String = ""
    ) : FpsUiState

    // FPS selection completely disabled. Cannot open dialog.
    data class Disabled(val disabledRationale: DisabledRationale) : FpsUiState
}

sealed interface FlipLensUiState {
    val currentLensFacing: LensFacing

    data class Enabled(override val currentLensFacing: LensFacing) : FlipLensUiState

    data class Disabled(
        override val currentLensFacing: LensFacing,
        val disabledRationale: DisabledRationale
    ) : FlipLensUiState
}

sealed interface StabilizationUiState {
    data class Enabled(
        val currentStabilizationMode: StabilizationMode,
        val stabilizationAutoState: SingleSelectableState,
        val stabilizationOnState: SingleSelectableState,
        val stabilizationHighQualityState: SingleSelectableState,
        val stabilizationOpticalState: SingleSelectableState,
        // Contains text like "Selected stabilization mode only supported by rear lens"
        val additionalContext: String = ""
    ) : StabilizationUiState

    // Stabilization selection completely disabled. Cannot open dialog.
    data class Disabled(val disabledRationale: DisabledRationale) : StabilizationUiState
}

sealed interface AudioUiState {

    sealed interface Enabled : AudioUiState {
        val additionalContext: String

        data class On(override val additionalContext: String = "") : Enabled
        data class Mute(override val additionalContext: String = "") : Enabled
    }

    data class Disabled(val disabledRationale: DisabledRationale) : AudioUiState
}

/**
 * Represents the UI state of the location geotagging setting.
 */
sealed interface LocationUiState {
    /** The location setting is not displayed. */
    data object Hidden : LocationUiState

    /** The location setting is enabled and interactive. */
    sealed interface Enabled : LocationUiState {
        /** Location geotagging is enabled. */
        data object On : Enabled

        /** Location geotagging is disabled. */
        data object Off : Enabled
    }

    /** The location setting is disabled due to missing permissions. */
    data class Disabled(val disabledRationale: DisabledRationale) : LocationUiState
}

sealed interface FlashUiState {
    data class Enabled(
        val currentFlashMode: FlashMode,
        val onSelectableState: SingleSelectableState,
        val autoSelectableState: SingleSelectableState,
        val lowLightSelectableState: SingleSelectableState,
        val additionalContext: String = ""
    ) : FlashUiState

    data class Disabled(val disabledRationale: DisabledRationale) : FlashUiState
}

sealed interface LowLightBoostPriorityUiState {
    data class Enabled(
        val currentLowLightBoostPriority: LowLightBoostPriority,
        val additionalContext: String = ""
    ) : LowLightBoostPriorityUiState

    data class Disabled(val disabledRationale: DisabledRationale) : LowLightBoostPriorityUiState
}

/**
 * Represents the UI state of the default capture sub-mode setting.
 */
sealed interface DefaultCaptureSubModeUiState {
    /** No default capture sub-mode is registered in the application. */
    data object Hidden : DefaultCaptureSubModeUiState

    /**
     * A default capture sub-mode is registered, so the setting is shown.
     *
     * @property isEnabled The value shown by the switch.
     * @property subModeLabelResId The string resource ID for the sub-mode's display label.
     */
    sealed interface Visible : DefaultCaptureSubModeUiState {
        val isEnabled: Boolean
        val subModeLabelResId: Int
    }

    /**
     * A default capture sub-mode is registered and supported on at least one lens.
     *
     * The selection applies to every lens that supports the sub-mode, so the switch stays
     * interactive even when the saved default lens doesn't support it.
     *
     * @property isEnabled Whether the default capture sub-mode is enabled.
     * @property subModeLabelResId The string resource ID for the sub-mode's display label.
     * @property unsupportedLensRationale Set when the saved default lens doesn't support the
     *   sub-mode, to note that the selection applies only to the other lens.
     */
    data class Enabled(
        override val isEnabled: Boolean,
        override val subModeLabelResId: Int,
        val unsupportedLensRationale: LensUnsupportedRationale? = null
    ) : Visible

    /**
     * A default capture sub-mode is registered but no lens on the device supports it.
     *
     * @property isEnabled The value shown by the disabled switch, which is `false`.
     * @property subModeLabelResId The string resource ID for the sub-mode's display label.
     * @property disabledRationale The reason the setting is disabled.
     */
    data class Disabled(
        override val isEnabled: Boolean,
        override val subModeLabelResId: Int,
        val disabledRationale: DisabledRationale
    ) : Visible
}

// ////////////////////////////////////////////////////////////
//
// Settings that DON'T currently depend on constraints
//
// ////////////////////////////////////////////////////////////

sealed interface AspectRatioUiState {
    data class Enabled(
        val currentAspectRatio: AspectRatio,
        val additionalContext: String = "",
        val nineSixteenState: SingleSelectableState = SingleSelectableState.Selectable,
        val threeFourState: SingleSelectableState = SingleSelectableState.Selectable,
        val oneOneState: SingleSelectableState = SingleSelectableState.Selectable
    ) : AspectRatioUiState

    data class Disabled(val disabledRationale: DisabledRationale) : AspectRatioUiState
}

sealed interface CameraEffectUiState {
    data class Enabled(
        val currentCameraEffect: CameraEffectId,
        val supportedEffects: Set<CameraEffectId>,
        val additionalContext: String = ""
    ) : CameraEffectUiState

    data class Disabled(val disabledRationale: DisabledRationale) : CameraEffectUiState
}

sealed interface DarkModeUiState {
    data class Enabled(val currentDarkMode: DarkMode, val additionalContext: String = "") :
        DarkModeUiState
}

/**
 * State for the setting that mirrors captured photos and videos from the front camera.
 */
sealed interface MirrorModeUiState {
    /** @property currentMirrorMode The current [MirrorMode]. */
    data class Enabled(val currentMirrorMode: MirrorMode) : MirrorModeUiState
}

/**
 * State for the setting that selects the composition grid drawn over the camera preview.
 */
sealed interface GridTypeUiState {
    /** @property currentGridType The current [GridType]. */
    data class Enabled(val currentGridType: GridType) : GridTypeUiState
}

sealed interface MaxVideoDurationUiState {
    data class Enabled(val currentMaxDurationMillis: Long, val additionalContext: String = "") :
        MaxVideoDurationUiState
}

sealed interface VideoQualityUiState {
    data class Enabled(
        val currentVideoQuality: VideoQuality,
        val videoQualityAutoState: SingleSelectableState,
        val videoQualitySDState: SingleSelectableState,
        val videoQualityHDState: SingleSelectableState,
        val videoQualityFHDState: SingleSelectableState,
        val videoQualityUHDState: SingleSelectableState
    ) : VideoQualityUiState {
        fun getSelectableState(videoQuality: VideoQuality): SingleSelectableState =
            when (videoQuality) {
                VideoQuality.UNSPECIFIED -> this.videoQualityAutoState
                VideoQuality.SD -> this.videoQualitySDState
                VideoQuality.HD -> this.videoQualityHDState
                VideoQuality.FHD -> this.videoQualityFHDState
                VideoQuality.UHD -> this.videoQualityUHDState
            }
    }

    data class Disabled(val disabledRationale: DisabledRationale) : VideoQualityUiState
}

/**
 * Settings Ui State for testing, based on Typical System Constraints.
 * @see[com.google.jetpackcamera.settings.model.CameraSystemConstraints]
 */
val TYPICAL_SETTINGS_UISTATE = SettingsUiState.Enabled(
    aspectRatioUiState = AspectRatioUiState.Enabled(DEFAULT_CAMERA_APP_SETTINGS.aspectRatio),
    cameraEffectUiState = CameraEffectUiState.Enabled(
        currentCameraEffect = DEFAULT_CAMERA_APP_SETTINGS.selectedCameraEffect,
        supportedEffects = emptySet()
    ),
    darkModeUiState = DarkModeUiState.Enabled(DEFAULT_CAMERA_APP_SETTINGS.darkMode),
    audioUiState = if (DEFAULT_CAMERA_APP_SETTINGS.audioEnabled) {
        AudioUiState.Enabled.On()
    } else {
        AudioUiState.Enabled.Mute()
    },
    locationUiState = LocationUiState.Disabled(
        DisabledRationale.PermissionLocationNotGrantedRationale(
            R.string.save_location_rationale_prefix
        )
    ),
    flashUiState =
    FlashUiState.Enabled(
        currentFlashMode = DEFAULT_CAMERA_APP_SETTINGS.flashMode,
        autoSelectableState = SingleSelectableState.Selectable,
        onSelectableState = SingleSelectableState.Selectable,
        lowLightSelectableState = SingleSelectableState.Disabled(
            DeviceUnsupportedRationale(R.string.flash_llb_rationale_prefix)
        )
    ),
    fpsUiState = FpsUiState.Enabled(
        currentSelection = DEFAULT_CAMERA_APP_SETTINGS.targetFrameRate,
        fpsAutoState = SingleSelectableState.Selectable,
        fpsFifteenState = SingleSelectableState.Selectable,
        fpsThirtyState = SingleSelectableState.Selectable,
        fpsSixtyState = SingleSelectableState.Disabled(
            DeviceUnsupportedRationale(R.string.fps_rationale_prefix)
        )
    ),
    lensFlipUiState = FlipLensUiState.Enabled(DEFAULT_CAMERA_APP_SETTINGS.cameraLensFacing),
    mirrorModeUiState = MirrorModeUiState.Enabled(DEFAULT_CAMERA_APP_SETTINGS.mirrorMode),
    gridTypeUiState = GridTypeUiState.Enabled(DEFAULT_CAMERA_APP_SETTINGS.gridType),
    maxVideoDurationUiState = MaxVideoDurationUiState.Enabled(UNLIMITED_VIDEO_DURATION),
    stabilizationUiState =
    StabilizationUiState.Disabled(
        DeviceUnsupportedRationale(R.string.stabilization_rationale_prefix)
    ),
    videoQualityUiState = VideoQualityUiState.Disabled(
        DisabledRationale.VideoQualityUnsupportedRationale(R.string.video_quality_rationale_prefix)
    ),
    lowLightBoostPriorityUiState = LowLightBoostPriorityUiState.Enabled(
        DEFAULT_CAMERA_APP_SETTINGS.lowLightBoostPriority
    )
)
