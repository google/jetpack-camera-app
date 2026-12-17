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
package com.google.jetpackcamera.model.proto

import com.google.jetpackcamera.model.AspectRatio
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
import com.google.jetpackcamera.model.proto.AspectRatio as AspectRatioProto
import com.google.jetpackcamera.model.proto.DarkMode as DarkModeProto
import com.google.jetpackcamera.model.proto.DynamicRange as DynamicRangeProto
import com.google.jetpackcamera.model.proto.FlashMode as FlashModeProto
import com.google.jetpackcamera.model.proto.GridType as GridTypeProto
import com.google.jetpackcamera.model.proto.ImageOutputFormat as ImageOutputFormatProto
import com.google.jetpackcamera.model.proto.LensFacing as LensFacingProto
import com.google.jetpackcamera.model.proto.LowLightBoostPriority as LowLightBoostPriorityProto
import com.google.jetpackcamera.model.proto.MirrorMode as MirrorModeProto
import com.google.jetpackcamera.model.proto.StabilizationMode as StabilizationModeProto
import com.google.jetpackcamera.model.proto.VideoQuality as VideoQualityProto

/**
 * Maps a Proto model to a Domain model.
 */
fun AspectRatioProto.toModel(): AspectRatio {
    return when (this) {
        AspectRatioProto.ASPECT_RATIO_NINE_SIXTEEN -> AspectRatio.NINE_SIXTEEN
        AspectRatioProto.ASPECT_RATIO_ONE_ONE -> AspectRatio.ONE_ONE
        AspectRatioProto.ASPECT_RATIO_THREE_FOUR,
        AspectRatioProto.ASPECT_RATIO_UNSPECIFIED,
        AspectRatioProto.UNRECOGNIZED -> AspectRatio.THREE_FOUR
    }
}

/**
 * Maps a Domain model to a Proto model.
 */
fun AspectRatio.toProto(): AspectRatioProto {
    return when (this) {
        AspectRatio.NINE_SIXTEEN -> AspectRatioProto.ASPECT_RATIO_NINE_SIXTEEN
        AspectRatio.ONE_ONE -> AspectRatioProto.ASPECT_RATIO_ONE_ONE
        AspectRatio.THREE_FOUR -> AspectRatioProto.ASPECT_RATIO_THREE_FOUR
    }
}

/**
 * Maps a Proto model to a Domain model.
 */
fun DarkModeProto.toModel(): DarkMode {
    return when (this) {
        DarkModeProto.DARK_MODE_DARK -> DarkMode.DARK
        DarkModeProto.DARK_MODE_LIGHT -> DarkMode.LIGHT
        DarkModeProto.DARK_MODE_SYSTEM,
        DarkModeProto.DARK_MODE_UNSPECIFIED,
        DarkModeProto.UNRECOGNIZED -> DarkMode.SYSTEM
    }
}

/**
 * Maps a Domain model to a Proto model.
 */
fun DarkMode.toProto(): DarkModeProto {
    return when (this) {
        DarkMode.DARK -> DarkModeProto.DARK_MODE_DARK
        DarkMode.LIGHT -> DarkModeProto.DARK_MODE_LIGHT
        DarkMode.SYSTEM -> DarkModeProto.DARK_MODE_SYSTEM
    }
}

/**
 * Maps a Proto model to a Domain model.
 */
fun DynamicRangeProto.toModel(): DynamicRange {
    return when (this) {
        DynamicRangeProto.DYNAMIC_RANGE_HLG10 -> DynamicRange.HLG10
        DynamicRangeProto.DYNAMIC_RANGE_SDR,
        DynamicRangeProto.DYNAMIC_RANGE_UNSPECIFIED,
        DynamicRangeProto.UNRECOGNIZED -> DynamicRange.SDR
    }
}

/**
 * Maps a Domain model to a Proto model.
 */
fun DynamicRange.toProto(): DynamicRangeProto {
    return when (this) {
        DynamicRange.HLG10 -> DynamicRangeProto.DYNAMIC_RANGE_HLG10
        DynamicRange.SDR -> DynamicRangeProto.DYNAMIC_RANGE_SDR
    }
}

/**
 * Maps a Proto model to a Domain model.
 */
fun FlashModeProto.toModel(): FlashMode {
    return when (this) {
        FlashModeProto.FLASH_MODE_ON -> FlashMode.ON
        FlashModeProto.FLASH_MODE_AUTO -> FlashMode.AUTO
        FlashModeProto.FLASH_MODE_LOW_LIGHT_BOOST -> FlashMode.LOW_LIGHT_BOOST
        FlashModeProto.FLASH_MODE_OFF,
        FlashModeProto.FLASH_MODE_UNSPECIFIED,
        FlashModeProto.UNRECOGNIZED -> FlashMode.OFF
    }
}

/**
 * Maps a Domain model to a Proto model.
 */
fun FlashMode.toProto(): FlashModeProto {
    return when (this) {
        FlashMode.ON -> FlashModeProto.FLASH_MODE_ON
        FlashMode.AUTO -> FlashModeProto.FLASH_MODE_AUTO
        FlashMode.LOW_LIGHT_BOOST -> FlashModeProto.FLASH_MODE_LOW_LIGHT_BOOST
        FlashMode.OFF -> FlashModeProto.FLASH_MODE_OFF
    }
}

/**
 * Maps a Proto model to a Domain model.
 *
 * [GridTypeProto.GRID_TYPE_UNSPECIFIED] and unrecognized values map to [GridType.NONE].
 */
fun GridTypeProto.toModel(): GridType {
    return when (this) {
        GridTypeProto.GRID_TYPE_THREE_BY_THREE -> GridType.THREE_BY_THREE
        GridTypeProto.GRID_TYPE_FOUR_BY_FOUR -> GridType.FOUR_BY_FOUR
        GridTypeProto.GRID_TYPE_GOLDEN_RATIO -> GridType.GOLDEN_RATIO
        GridTypeProto.GRID_TYPE_NONE,
        GridTypeProto.GRID_TYPE_UNSPECIFIED,
        GridTypeProto.UNRECOGNIZED -> GridType.NONE
    }
}

/**
 * Maps a Domain model to a Proto model.
 */
fun GridType.toProto(): GridTypeProto {
    return when (this) {
        GridType.NONE -> GridTypeProto.GRID_TYPE_NONE
        GridType.THREE_BY_THREE -> GridTypeProto.GRID_TYPE_THREE_BY_THREE
        GridType.FOUR_BY_FOUR -> GridTypeProto.GRID_TYPE_FOUR_BY_FOUR
        GridType.GOLDEN_RATIO -> GridTypeProto.GRID_TYPE_GOLDEN_RATIO
    }
}

/**
 * Maps a Proto model to a Domain model.
 *
 * [MirrorModeProto.MIRROR_MODE_UNSPECIFIED] and unrecognized values map to [MirrorMode.OFF].
 * Callers that need a policy-defined default for an unset value should check for
 * [MirrorModeProto.MIRROR_MODE_UNSPECIFIED] before mapping.
 */
fun MirrorModeProto.toModel(): MirrorMode {
    return when (this) {
        MirrorModeProto.MIRROR_MODE_ON_FRONT_ONLY -> MirrorMode.ON_FRONT_ONLY
        MirrorModeProto.MIRROR_MODE_OFF,
        MirrorModeProto.MIRROR_MODE_UNSPECIFIED,
        MirrorModeProto.UNRECOGNIZED -> MirrorMode.OFF
    }
}

/**
 * Maps a Domain model to a Proto model.
 */
fun MirrorMode.toProto(): MirrorModeProto {
    return when (this) {
        MirrorMode.OFF -> MirrorModeProto.MIRROR_MODE_OFF
        MirrorMode.ON_FRONT_ONLY -> MirrorModeProto.MIRROR_MODE_ON_FRONT_ONLY
    }
}

/**
 * Maps a Proto model to a Domain model.
 */
fun ImageOutputFormatProto.toModel(): ImageOutputFormat {
    return when (this) {
        ImageOutputFormatProto.IMAGE_OUTPUT_FORMAT_JPEG_ULTRA_HDR ->
            ImageOutputFormat.JPEG_ULTRA_HDR
        ImageOutputFormatProto.IMAGE_OUTPUT_FORMAT_JPEG,
        ImageOutputFormatProto.IMAGE_OUTPUT_FORMAT_UNSPECIFIED,
        ImageOutputFormatProto.UNRECOGNIZED -> ImageOutputFormat.JPEG
    }
}

/**
 * Maps a Domain model to a Proto model.
 */
fun ImageOutputFormat.toProto(): ImageOutputFormatProto {
    return when (this) {
        ImageOutputFormat.JPEG_ULTRA_HDR ->
            ImageOutputFormatProto.IMAGE_OUTPUT_FORMAT_JPEG_ULTRA_HDR
        ImageOutputFormat.JPEG -> ImageOutputFormatProto.IMAGE_OUTPUT_FORMAT_JPEG
    }
}

/**
 * Maps a Proto model to a Domain model.
 */
fun LensFacingProto.toModel(): LensFacing {
    return when (this) {
        LensFacingProto.LENS_FACING_FRONT -> LensFacing.FRONT
        LensFacingProto.LENS_FACING_BACK,
        LensFacingProto.LENS_FACING_UNSPECIFIED,
        LensFacingProto.UNRECOGNIZED -> LensFacing.BACK
    }
}

/**
 * Maps a Domain model to a Proto model.
 */
fun LensFacing.toProto(): LensFacingProto {
    return when (this) {
        LensFacing.FRONT -> LensFacingProto.LENS_FACING_FRONT
        LensFacing.BACK -> LensFacingProto.LENS_FACING_BACK
    }
}

/**
 * Maps a Proto model to a Domain model.
 */
fun LowLightBoostPriorityProto.toModel(): LowLightBoostPriority {
    return when (this) {
        LowLightBoostPriorityProto.LOW_LIGHT_BOOST_PRIORITY_GOOGLE_PLAY_SERVICES ->
            LowLightBoostPriority.PRIORITIZE_GOOGLE_PLAY_SERVICES
        LowLightBoostPriorityProto.LOW_LIGHT_BOOST_PRIORITY_AE_MODE,
        LowLightBoostPriorityProto.LOW_LIGHT_BOOST_PRIORITY_UNSPECIFIED,
        LowLightBoostPriorityProto.UNRECOGNIZED -> LowLightBoostPriority.PRIORITIZE_AE_MODE
    }
}

/**
 * Maps a Domain model to a Proto model.
 */
fun LowLightBoostPriority.toProto(): LowLightBoostPriorityProto {
    return when (this) {
        LowLightBoostPriority.PRIORITIZE_GOOGLE_PLAY_SERVICES ->
            LowLightBoostPriorityProto.LOW_LIGHT_BOOST_PRIORITY_GOOGLE_PLAY_SERVICES
        LowLightBoostPriority.PRIORITIZE_AE_MODE ->
            LowLightBoostPriorityProto.LOW_LIGHT_BOOST_PRIORITY_AE_MODE
    }
}

/**
 * Maps a Proto model to a Domain model.
 */
fun StabilizationModeProto.toModel(): StabilizationMode {
    return when (this) {
        StabilizationModeProto.STABILIZATION_MODE_ON -> StabilizationMode.ON
        StabilizationModeProto.STABILIZATION_MODE_OFF -> StabilizationMode.OFF
        StabilizationModeProto.STABILIZATION_MODE_HIGH_QUALITY -> StabilizationMode.HIGH_QUALITY
        StabilizationModeProto.STABILIZATION_MODE_OPTICAL -> StabilizationMode.OPTICAL
        StabilizationModeProto.STABILIZATION_MODE_AUTO,
        StabilizationModeProto.STABILIZATION_MODE_UNSPECIFIED,
        StabilizationModeProto.UNRECOGNIZED -> StabilizationMode.AUTO
    }
}

/**
 * Maps a Domain model to a Proto model.
 */
fun StabilizationMode.toProto(): StabilizationModeProto {
    return when (this) {
        StabilizationMode.ON -> StabilizationModeProto.STABILIZATION_MODE_ON
        StabilizationMode.OFF -> StabilizationModeProto.STABILIZATION_MODE_OFF
        StabilizationMode.HIGH_QUALITY -> StabilizationModeProto.STABILIZATION_MODE_HIGH_QUALITY
        StabilizationMode.OPTICAL -> StabilizationModeProto.STABILIZATION_MODE_OPTICAL
        StabilizationMode.AUTO -> StabilizationModeProto.STABILIZATION_MODE_AUTO
    }
}

/**
 * Maps a Proto model to a Domain model.
 */
fun VideoQualityProto.toModel(): VideoQuality {
    return when (this) {
        VideoQualityProto.VIDEO_QUALITY_SD -> VideoQuality.SD
        VideoQualityProto.VIDEO_QUALITY_HD -> VideoQuality.HD
        VideoQualityProto.VIDEO_QUALITY_FHD -> VideoQuality.FHD
        VideoQualityProto.VIDEO_QUALITY_UHD -> VideoQuality.UHD
        VideoQualityProto.VIDEO_QUALITY_UNSPECIFIED,
        VideoQualityProto.UNRECOGNIZED -> VideoQuality.UNSPECIFIED
    }
}

/**
 * Maps a Domain model to a Proto model.
 */
fun VideoQuality.toProto(): VideoQualityProto {
    return when (this) {
        VideoQuality.SD -> VideoQualityProto.VIDEO_QUALITY_SD
        VideoQuality.HD -> VideoQualityProto.VIDEO_QUALITY_HD
        VideoQuality.FHD -> VideoQualityProto.VIDEO_QUALITY_FHD
        VideoQuality.UHD -> VideoQualityProto.VIDEO_QUALITY_UHD
        VideoQuality.UNSPECIFIED -> VideoQualityProto.VIDEO_QUALITY_UNSPECIFIED
    }
}
