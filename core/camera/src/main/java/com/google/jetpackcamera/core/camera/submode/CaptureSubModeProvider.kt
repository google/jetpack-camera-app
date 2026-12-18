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
package com.google.jetpackcamera.core.camera.submode

import android.content.Context
import androidx.camera.core.CameraInfo
import androidx.camera.lifecycle.ProcessCameraProvider
import com.google.jetpackcamera.core.camera.DEFAULT_MAX_IN_FLIGHT_CAPTURES
import com.google.jetpackcamera.model.CaptureSubModeDescriptor
import com.google.jetpackcamera.model.CaptureSubModeVariantId
import com.google.jetpackcamera.model.ExternalCaptureMode
import com.google.jetpackcamera.settings.model.CameraAppSettings
import com.google.jetpackcamera.settings.model.CameraFeaturePolicy
import com.google.jetpackcamera.settings.model.CameraSystemConstraints
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * SPI implemented by optional capture sub-mode modules (such as Night Mode or Concurrent Camera).
 *
 * Implementations are instantiated during camera system initialization to read [descriptor] and
 * [featurePolicy]. Constructors must stay lightweight and avoid blocking or heavy initialization;
 * defer expensive work (such as querying CameraX `ExtensionsManager`) to [isSupported] and
 * [sessionBinding].
 */
interface CaptureSubModeProvider {
    /**
     * Metadata descriptor (ID, parent [com.google.jetpackcamera.model.CaptureMode], label resource, sort order).
     */
    val descriptor: CaptureSubModeDescriptor

    /**
     * Maximum number of image captures that may be in flight concurrently while this sub-mode is
     * active.
     *
     * Standard single-camera sessions allow up to [DEFAULT_MAX_IN_FLIGHT_CAPTURES] concurrent
     * captures so post-processing and disk saves do not block rapid shutter taps. Multi-frame
     * extension sub-modes (such as Night Mode or Auto) process a single capture sequence at a time
     * and override this to `1`.
     */
    val maxInFlightCaptures: Int
        get() = DEFAULT_MAX_IN_FLIGHT_CAPTURES

    /**
     * Declarative [CameraFeaturePolicy] enforced while this sub-mode is active.
     *
     * - When this sub-mode is selected, [com.google.jetpackcamera.core.camera.CameraXCameraSystem]
     *   clamps `CameraAppSettings` using [CameraFeaturePolicy.enforceRestrictions] and
     *   `CaptureUiStateAdapter` intersects this policy with the host application's
     *   [CameraFeaturePolicy] to hide or restrict incompatible quick-settings controls
     *   (such as HDR or Flash).
     * - If the host application's [CameraFeaturePolicy] is incompatible with [featurePolicy]
     *   ([CameraFeaturePolicy.isCompatibleWith] returns `false`), this sub-mode is excluded from
     *   the available sub-modes in the UI.
     */
    val featurePolicy: CameraFeaturePolicy
        get() = CameraFeaturePolicy()

    /**
     * Reports the variant that this sub-mode is running in, for sub-modes that switch between
     * variants on their own, such as the Auto camera extension switching to Night in low light.
     *
     * The camera session collects the returned flow while it runs with this sub-mode and exposes
     * the latest value as `CameraState.activeCaptureSubModeVariant`. Emit `null` while no specific
     * variant is reported. The default implementation never reports a variant.
     *
     * @param cameraInfo The [CameraInfo] of the camera bound for this sub-mode.
     */
    fun activeVariant(cameraInfo: CameraInfo): Flow<CaptureSubModeVariantId?> = flowOf(null)

    /**
     * Returns true if this sub-mode is supported on the given [cameraInfo] / [cameraProvider].
     */
    suspend fun isSupported(
        context: Context,
        cameraProvider: ProcessCameraProvider,
        cameraInfo: CameraInfo
    ): Boolean

    /**
     * Returns true if this sub-mode can remain active under the given [settings],
     * [systemConstraints], and [externalCaptureMode]. When false, the camera system reverts
     * `captureSubModeId` to [com.google.jetpackcamera.model.CaptureSubModeId.DEFAULT].
     *
     * This may be called more than once for a single settings change, so it must not have side
     * effects.
     */
    fun isCompatibleWith(
        settings: CameraAppSettings,
        systemConstraints: CameraSystemConstraints,
        externalCaptureMode: ExternalCaptureMode = ExternalCaptureMode.Standard
    ): Boolean = settings.captureMode == descriptor.parentCaptureMode

    /**
     * Provides the [CameraSessionBinding] that executes when this sub-mode is active.
     */
    val sessionBinding: CameraSessionBinding
}
