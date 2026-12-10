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
package com.google.jetpackcamera.settings.model

import android.util.Range
import com.google.jetpackcamera.model.CameraEffectId
import com.google.jetpackcamera.model.CameraEffectTarget
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.model.CaptureSubModeDescriptor
import com.google.jetpackcamera.model.CaptureSubModeId
import com.google.jetpackcamera.model.DynamicRange
import com.google.jetpackcamera.model.FlashMode
import com.google.jetpackcamera.model.Illuminant
import com.google.jetpackcamera.model.ImageOutputFormat
import com.google.jetpackcamera.model.LensFacing
import com.google.jetpackcamera.model.StabilizationMode
import com.google.jetpackcamera.model.TARGET_FPS_15
import com.google.jetpackcamera.model.TARGET_FPS_30
import com.google.jetpackcamera.model.TestPattern
import com.google.jetpackcamera.model.VideoQuality

/**
 * Represents the overall constraints and capabilities of the camera system on the device.
 *
 * This data class aggregates information about available lenses, support for concurrent
 * camera usage, and detailed constraints for each individual camera lens. It serves as a
 * central point for querying what features and settings are supported by the device's
 * camera hardware and software stack.
 *
 * @property availableLenses A list of [com.google.jetpackcamera.model.LensFacing] values indicating which camera lenses
 *                           (e.g., front, back) are available on the device.
 * @property perLensConstraints A map where each key is a [com.google.jetpackcamera.model.LensFacing] value and the
 *                              corresponding value is a [CameraConstraints] object
 *                              detailing the specific capabilities and limitations of that lens.
 * @property captureSubModeDescriptors A map of [CaptureSubModeId] to [CaptureSubModeDescriptor]
 *                                     for all registered capture sub-modes.
 * @property captureSubModePolicies A map of [CaptureSubModeId] to the [CameraFeaturePolicy]
 *                                  enforced when that sub-mode is active.
 */
data class CameraSystemConstraints(
    val availableLenses: List<LensFacing> = emptyList(),
    val perLensConstraints: Map<LensFacing, CameraConstraints> = emptyMap(),
    val captureSubModeDescriptors: Map<CaptureSubModeId, CaptureSubModeDescriptor> = emptyMap(),
    val captureSubModePolicies: Map<CaptureSubModeId, CameraFeaturePolicy> = emptyMap()
) {
    init {
        for ((id, policy) in captureSubModePolicies) {
            require(policy.captureMode == null) {
                "Sub-mode policy for $id must not specify captureMode; the active capture mode " +
                    "is governed by CaptureSubModeDescriptor.parentCaptureMode."
            }
        }
    }
}

inline fun <reified T> CameraSystemConstraints.forDevice(
    crossinline constraintSelector: (CameraConstraints) -> Iterable<T>
): Set<T> = perLensConstraints.values.asSequence().flatMap { constraintSelector(it) }.toSet()

/**
 * Analyzes the camera system constraints to determine supported MIME types for each lens.
 *
 * This function iterates through all available lenses and checks their specific [CameraConstraints]
 * to identify support for common media formats.
 *
 * Currently, it identifies:
 * - `"image/jpeg"`: If the lens supports [ImageOutputFormat.JPEG] in a [StreamConfig.SINGLE_STREAM] setup.
 * - `"video/mp4"`: If the lens supports at least one [DynamicRange] for video recording.
 *
 * @return A [Map] where each key is a [LensFacing] and the value is a [Set] of MIME type strings
 *         supported by that lens. If a lens has no constraints defined, its set will be empty.
 */
fun CameraSystemConstraints.getSupportedMimeTypes(): Map<LensFacing, Set<String>> {
    val result = mutableMapOf<LensFacing, Set<String>>()
    for (lensFacing in availableLenses) {
        val mimeTypes = mutableSetOf<String>()
        result.put(lensFacing, mimeTypes)
        val constraints = perLensConstraints[lensFacing] ?: continue
        constraints.supportedImageFormatsMap[true]?.let {
            if (it.contains(
                    ImageOutputFormat.JPEG
                )
            ) {
                mimeTypes.add("image/jpeg")
            }
            if (constraints.supportedDynamicRanges.isNotEmpty()) {
                mimeTypes.add("video/mp4")
            }
        }
    }
    return result
}

/**
 * Defines the capabilities and limitations for a single camera lens.
 *
 * Encapsulates constraints for video and image capture, including stabilization,
 * frame rates, dynamic ranges, formats, flash, zoom, and test patterns.
 *
 * @property supportedStabilizationModes Set of [StabilizationMode] values supported by this lens.
 * @property supportedFixedFrameRates A set of integers representing fixed frame rates supported for video recording with this lens.
 * @property supportedDynamicRanges Set of [DynamicRange] values (e.g., SDR, HLG10) this lens can capture.
 * @property supportedVideoQualitiesMap Map of [DynamicRange] to a list of supported [VideoQuality] settings.
 * @property supportedImageFormatsMap Map of [StreamConfig] to a set of supported [ImageOutputFormat]s.
 * @property supportedIlluminants Set of supported [Illuminant] types (e.g., flash unit).
 * @property supportedFlashModes Set of [FlashMode] values (e.g., ON, OFF, AUTO) supported by this lens.
 * @property supportedZoomRange Optional [Range] of floats for zoom ratios. Null if zoom is not supported.
 * @property unsupportedStabilizationFpsMap Map of [StabilizationMode] to a set of frame rates (FPS) that are unsupported with that mode.
 * @property supportedTestPatterns Set of [TestPattern] values supported by this lens, used for debugging.
 * @property supportedCaptureSubModes Set of [CaptureSubModeId] values supported on this lens.
 * @property defaultCaptureSubModes Map of [CaptureMode] to default [CaptureSubModeId] on this lens.
 * @property supportedImageFormatsBySubMode Map of [CaptureSubModeId] to supported [ImageOutputFormat]s when that sub-mode is active.
 */
data class CameraConstraints(
    val supportedStabilizationModes: Set<StabilizationMode>,
    val supportedFixedFrameRates: Set<Int>,
    val supportedDynamicRanges: Set<DynamicRange>,
    val supportedVideoQualitiesMap: Map<DynamicRange, List<VideoQuality>>,
    val supportedImageFormatsMap: Map<Boolean, Set<ImageOutputFormat>>,
    val supportedEffects: Set<CameraEffectId> = emptySet(),
    val effectTargetsMap: Map<CameraEffectId, Set<CameraEffectTarget>> = emptyMap(),
    val supportedIlluminants: Set<Illuminant>,
    val supportedFlashModes: Set<FlashMode>,
    val supportedZoomRange: Range<Float>?,
    val unsupportedStabilizationFpsMap: Map<StabilizationMode, Set<Int>>,
    val supportedTestPatterns: Set<TestPattern>,
    val supportedCaptureSubModes: Set<CaptureSubModeId> = emptySet(),
    val defaultCaptureSubModes: Map<CaptureMode, CaptureSubModeId> = emptyMap(),
    val supportedImageFormatsBySubMode: Map<CaptureSubModeId, Set<ImageOutputFormat>> = emptyMap()
) {
    init {
        for ((mode, subModeId) in defaultCaptureSubModes) {
            require(
                subModeId == CaptureSubModeId.DEFAULT || subModeId in supportedCaptureSubModes
            ) {
                "Default sub-mode $subModeId for $mode must be supported by this lens."
            }
        }
    }

    val StabilizationMode.unsupportedFpsSet: Set<Int>
        get() = unsupportedStabilizationFpsMap[this] ?: emptySet()

    /**
     * Returns the [FlashMode]s supported on this lens for the given [captureMode].
     *
     * [FlashMode.LOW_LIGHT_BOOST] is excluded in [CaptureMode.IMAGE_ONLY] because Low Light Boost
     * is intended for video and preview brightness rather than still image capture.
     */
    fun supportedFlashModesFor(captureMode: CaptureMode): Set<FlashMode> =
        if (captureMode == CaptureMode.IMAGE_ONLY) {
            supportedFlashModes - FlashMode.LOW_LIGHT_BOOST
        } else {
            supportedFlashModes
        }

    /**
     * Returns the [ImageOutputFormat]s supported on this lens for the given [subModeId] and
     * camera effect state.
     *
     * The base set is `supportedImageFormatsMap[affectsImageCapture]`, where
     * [affectsImageCapture] is `true` when an active effect targets image capture. When
     * [supportedImageFormatsBySubMode] has a dedicated entry for [subModeId], the result is
     * narrowed to the formats supported by both: the sub-mode's formats alone when no effect
     * targets image capture, or their intersection with the effect formats otherwise. When
     * [subModeId] is [CaptureSubModeId.DEFAULT] or has no dedicated entry, the base set is
     * returned.
     */
    fun supportedImageFormatsFor(
        subModeId: CaptureSubModeId,
        affectsImageCapture: Boolean
    ): Set<ImageOutputFormat>? {
        val subModeFormats = supportedImageFormatsBySubMode[subModeId]
        return if (affectsImageCapture) {
            val effectFormats = supportedImageFormatsMap[true]
            if (subModeFormats == null) effectFormats else effectFormats?.intersect(subModeFormats)
        } else {
            subModeFormats ?: supportedImageFormatsMap[false]
        }
    }
}

/**
 * Useful set of constraints for testing
 */
val TYPICAL_SYSTEM_CONSTRAINTS =
    CameraSystemConstraints(
        availableLenses = listOf(LensFacing.FRONT, LensFacing.BACK),
        perLensConstraints = buildMap {
            for (lensFacing in listOf(LensFacing.FRONT, LensFacing.BACK)) {
                put(
                    lensFacing,
                    CameraConstraints(
                        supportedFixedFrameRates = setOf(TARGET_FPS_15, TARGET_FPS_30),
                        supportedStabilizationModes = setOf(StabilizationMode.OFF),
                        supportedDynamicRanges = setOf(DynamicRange.SDR),
                        supportedImageFormatsMap = mapOf(
                            Pair(true, setOf(ImageOutputFormat.JPEG)),
                            Pair(false, setOf(ImageOutputFormat.JPEG))
                        ),
                        supportedEffects = emptySet(),
                        supportedVideoQualitiesMap = emptyMap(),
                        supportedIlluminants = setOf(Illuminant.FLASH_UNIT),
                        supportedFlashModes = setOf(FlashMode.OFF, FlashMode.ON, FlashMode.AUTO),
                        supportedZoomRange = Range(.5f, 10f),
                        unsupportedStabilizationFpsMap = emptyMap(),
                        supportedTestPatterns = setOf(TestPattern.Off)
                    )
                )
            }
        }
    )
