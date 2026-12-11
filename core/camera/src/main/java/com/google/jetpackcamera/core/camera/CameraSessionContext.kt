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
package com.google.jetpackcamera.core.camera

import android.content.Context
import androidx.camera.core.SurfaceRequest
import androidx.camera.lifecycle.ProcessCameraProvider
import com.google.jetpackcamera.core.camera.effects.CameraEffectFeatureKey
import com.google.jetpackcamera.core.camera.lowlight.LowLightBoostEffectProvider
import com.google.jetpackcamera.core.camera.postprocess.VideoPostProcessor
import com.google.jetpackcamera.core.camera.postprocess.VideoPostProcessorFeatureKey
import com.google.jetpackcamera.core.camera.submode.CameraSessionScope
import com.google.jetpackcamera.core.camera.submode.CaptureSubModeFeatureKey
import com.google.jetpackcamera.core.camera.submode.CaptureSubModeProvider
import com.google.jetpackcamera.core.common.FilePathGenerator
import com.google.jetpackcamera.model.LensFacing
import com.google.jetpackcamera.settings.model.CameraConstraints
import javax.inject.Provider
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Context that can be shared by all functions in a camera session.
 *
 * Can be used to confer context (such as reactive state or session-wide parameters)
 * to extension functions using [with] in a camera session.
 */
@InternalCameraApi
data class CameraSessionContext(
    val context: Context,
    val cameraProvider: ProcessCameraProvider,
    val backgroundContext: CoroutineContext,
    val screenFlashEvents: SendChannel<CameraSystem.ScreenFlashEvent>,
    val filePathGenerator: FilePathGenerator,
    val focusMeteringEvents: Channel<CameraEvent.FocusMeteringEvent>,
    val videoCaptureControlEvents: Channel<VideoCaptureControlEvent>,
    val currentCameraState: MutableStateFlow<CameraState>,
    val surfaceRequests: MutableStateFlow<SurfaceRequest?>,
    val transientSettings: StateFlow<TransientSessionSettings?>,
    val lowLightBoostEffectProvider: LowLightBoostEffectProvider? = null,
    val cameraEffectProviders: Map<CameraEffectFeatureKey, Provider<CameraEffectProvider>> =
        emptyMap(),
    val captureSubModeProviders: Map<CaptureSubModeFeatureKey, CaptureSubModeProvider> =
        emptyMap(),
    val sessionSettings: PerpetualSessionSettings? = null,
    val perLensConstraints: Map<LensFacing, CameraConstraints> = emptyMap(),
    /**
     * The maximum number of still captures the host application allows in flight at once. The
     * effective limit is the lower of this and the active capture sub-mode's
     * [com.google.jetpackcamera.core.camera.submode.CaptureSubModeProvider.maxInFlightCaptures].
     */
    val maxInFlightCaptures: Int = DEFAULT_MAX_IN_FLIGHT_CAPTURES,
    /**
     * The [CoroutineContext] used for blocking I/O work during video finalization and
     * post-processing.
     */
    val ioContext: CoroutineContext = backgroundContext,
    /**
     * A long-lived [CoroutineScope] that outlives individual camera session restarts, used to run
     * video post-processing and publication without cancellation.
     */
    val postProcessScope: CoroutineScope? = null,
    /**
     * Registered [VideoPostProcessor]s invoked after video finalization and before publication.
     */
    val videoPostProcessors:
    Map<VideoPostProcessorFeatureKey, @JvmSuppressWildcards Provider<VideoPostProcessor>> =
        emptyMap()
) : CameraSessionScope
