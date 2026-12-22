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
package com.google.jetpackcamera.ui.components.capture

import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import com.google.jetpackcamera.model.CaptureSubModeId

const val CAPTURE_BUTTON = "CaptureButton"
internal const val CAPTURE_BUTTON_ICON = "CaptureButtonIcon"
internal const val CAPTURE_BUTTON_RING_BORDER = "CaptureButtonRingBorder"
const val CAPTURE_MODE_TOGGLE_BUTTON = "CaptureModeToggleButton"
const val CAPTURE_MODE_CAROUSEL = "CaptureModeCarousel"
const val CAPTURE_SUB_MODE_INDICATOR = "CaptureSubModeIndicator"

/** Test tag of the [CaptureModeCarousel] option that selects this sub-mode. */
val CaptureSubModeId.carouselOptionTag: String
    get() = "CaptureSubModeOption_$value"

const val FLIP_CAMERA_BUTTON = "FlipCameraButton"
const val SNACKBAR_NODE_TAG = "SnackbarNodeTag"

const val IMAGE_WELL_TAG = "ImageWellTag"

const val PREVIEW_DISPLAY = "PreviewDisplay"
const val SCREEN_FLASH_OVERLAY = "ScreenFlashOverlay"
const val AUDIO_INPUT_TOGGLE = "AudioInputToggle"
const val FOCUS_METERING_INDICATOR_TAG = "FocusMeteringIndicatorTag"

enum class AudioInputState {
    OFF,
    READY,
    INCOMING
}

val AudioStateProperty = SemanticsPropertyKey<AudioInputState>("AudioState")
var SemanticsPropertyReceiver.audioState by AudioStateProperty

const val ZOOM_BUTTON_ROW_TAG = "ZoomButtonRowTag"
const val ZOOM_BUTTON_MIN_TAG = "ZoomButtonMinTag"
const val ZOOM_BUTTON_1_TAG = "ZoomButton1Tag"
const val ZOOM_BUTTON_2_TAG = "ZoomButton2Tag"
const val ZOOM_BUTTON_5_TAG = "ZoomButton5Tag"

/** Test tag for the active zoom stop indicator pill inside [ZoomBar]. */
internal const val ZOOM_BAR_INDICATOR_TAG = "box_zoom_bar_indicator"

/** Returns the test tag for the [ZoomBar] stop button corresponding to [buttonValue]. */
internal fun getZoomButtonTestTag(buttonValue: Float): String = when {
    buttonValue > 0f && buttonValue < 1f -> ZOOM_BUTTON_MIN_TAG
    buttonValue == 1f -> ZOOM_BUTTON_1_TAG
    buttonValue == 2f -> ZOOM_BUTTON_2_TAG
    buttonValue == 5f -> ZOOM_BUTTON_5_TAG
    else -> "ZoomButton_${buttonValue}Tag"
}

// debug component tags

const val ELAPSED_TIME_TAG = "ElapsedTimeTag"
const val VIDEO_QUALITY_TAG = "VideoQualityTag"
const val STABILIZATION_TAG = "StabilizationTag"

// quick settings tags
// todo(kc): rename quick_settings_drop_down to something more appropriate?
const val QUICK_SETTINGS_DROP_DOWN = "QuickSettingsDropDown"
const val SETTINGS_BUTTON = "SettingsButton"

// Note on Quick Settings container vs. content tags:
// - QUICK_SETTINGS_BOTTOM_SHEET is intended for the compact bottom-sheet container.
// - QUICK_SETTINGS_SIDE_SHEET_TAG is reserved for the adaptive side sheet container.
// - A shared QUICK_SETTINGS_CONTENT_TAG will identify QuickSettingsContent across both hosts once
//   downstream UI and CameraITS tests migrate off expecting QUICK_SETTINGS_BOTTOM_SHEET on all
//   form factors. Until then, QuickSettingsContent retains QUICK_SETTINGS_BOTTOM_SHEET.
const val QUICK_SETTINGS_BOTTOM_SHEET = "QuickSettingsBottomSheet"
const val QUICK_SETTINGS_DRAG_HANDLE = "QuickSettingsDragHandle"
const val QUICK_SETTINGS_SCRIM = "QuickSettingsScrim"

const val QUICK_SETTINGS_RATIO_3_4_BUTTON = "QuickSettingsRatio3:4Button"
const val QUICK_SETTINGS_RATIO_9_16_BUTTON = "QuickSettingsRatio9:16Button"
const val QUICK_SETTINGS_RATIO_1_1_BUTTON = "QuickSettingsRatio1:1Button"

// quick settings capture mode
const val BTN_QUICK_SETTINGS_CAPTURE_MODE_OPTION_STANDARD =
    "quick_settings_capture_mode_btn_option_standard"
const val BTN_QUICK_SETTINGS_CAPTURE_MODE_OPTION_VIDEO_ONLY =
    "quick_settings_capture_mode_btn_option_video_only"
const val BTN_QUICK_SETTINGS_CAPTURE_MODE_OPTION_IMAGE_ONLY =
    "quick_settings_capture_mode_btn_option_image_only"

const val BTN_QUICK_SETTINGS_FLASH_OPTION_OFF = "btn_quick_settings_flash_option_off"
const val BTN_QUICK_SETTINGS_FLASH_OPTION_ON = "btn_quick_settings_flash_option_on"
const val BTN_QUICK_SETTINGS_FLASH_OPTION_AUTO = "btn_quick_settings_flash_option_auto"
const val BTN_QUICK_SETTINGS_FLASH_OPTION_LOW_LIGHT_BOOST =
    "btn_quick_settings_flash_option_low_light_boost"

const val BTN_QUICK_SETTINGS_HDR_OPTION_ON = "btn_quick_settings_hdr_option_on"
const val BTN_QUICK_SETTINGS_HDR_OPTION_OFF = "btn_quick_settings_hdr_option_off"

const val ROW_QUICK_SETTINGS_CAPTURE_MODE = "row_quick_settings_capture_mode"
const val ROW_QUICK_SETTINGS_HDR = "row_quick_settings_hdr"
const val ROW_QUICK_SETTINGS_ASPECT_RATIO = "row_quick_settings_aspect_ratio"
const val ROW_QUICK_SETTINGS_FLASH = "row_quick_settings_flash"

const val CAMERA_ERROR_DIALOG_TAG = "dialog_camera_error"
const val CAMERA_ERROR_DIALOG_TITLE_TAG = "text_camera_error_title"
const val CAMERA_ERROR_DIALOG_BODY_TAG = "text_camera_error_body"
const val CAMERA_ERROR_DIALOG_CONFIRM_BUTTON_TAG = "btn_camera_error_confirm"

/** Test tag for the start-aligned adaptive side rail on the capture screen. */
const val START_SIDE_RAIL_TAG = "rail_capture_start"

/** Test tag for the end-aligned adaptive side rail on the capture screen. */
const val END_SIDE_RAIL_TAG = "rail_capture_end"

/** Test tag for the compact controls container on the capture screen. */
const val COMPACT_CONTROLS_TAG = "container_capture_controls_compact"

/** Test tag for the adaptive Quick Settings side sheet surface on medium and expanded layouts. */
const val QUICK_SETTINGS_SIDE_SHEET_TAG = "sheet_quick_settings_side"

/** Test tag for the composition grid drawn over the camera preview. */
const val GRID_OVERLAY_TAG = "overlay_grid"
