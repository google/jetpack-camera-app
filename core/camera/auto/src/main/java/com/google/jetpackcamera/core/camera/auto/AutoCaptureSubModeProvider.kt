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
package com.google.jetpackcamera.core.camera.auto

import android.content.Context
import android.util.Log
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.concurrent.futures.await
import androidx.lifecycle.asFlow
import com.google.jetpackcamera.core.camera.submode.CameraSessionBinding
import com.google.jetpackcamera.core.camera.submode.CaptureSubModeProvider
import com.google.jetpackcamera.model.CameraEffectId
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.model.CaptureSubModeDescriptor
import com.google.jetpackcamera.model.CaptureSubModeIndicator
import com.google.jetpackcamera.model.CaptureSubModeVariantId
import com.google.jetpackcamera.model.ExternalCaptureMode
import com.google.jetpackcamera.model.FlashMode
import com.google.jetpackcamera.model.NONE_EFFECT_ID
import com.google.jetpackcamera.model.StabilizationMode
import com.google.jetpackcamera.settings.model.CameraAppSettings
import com.google.jetpackcamera.settings.model.CameraFeaturePolicy
import com.google.jetpackcamera.settings.model.CameraSystemConstraints
import com.google.jetpackcamera.settings.model.OptionVisibility
import com.google.jetpackcamera.settings.model.SettingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val TAG = "AutoSubModeProvider"

// How long the Auto extension must stay in a mode before that mode is reported, so that the
// capture button icon doesn't flicker while the scene is near a threshold.
internal const val VARIANT_STABLE_MILLIS = 500L

/**
 * [CaptureSubModeProvider] for the Auto CameraX extension under [CaptureMode.IMAGE_ONLY].
 * It checks [ExtensionMode.AUTO] support per lens and enables it through the [CameraSelector].
 *
 * @param compatibleCameraEffects Camera effects that the app has verified work with the Auto
 *   extension. Other effects are turned off while the Auto extension is active.
 */
class AutoCaptureSubModeProvider internal constructor(
    private val applicationContext: Context,
    private val isAutoAvailable: (ExtensionsManager, CameraSelector) -> Boolean,
    private val enableAutoSelector: (ExtensionsManager, CameraSelector) -> CameraSelector,
    private val extensionsManagerFactory: suspend (ProcessCameraProvider) -> ExtensionsManager =
        { cameraProvider ->
            ExtensionsManager.getInstanceAsync(applicationContext, cameraProvider).await()
        },
    private val compatibleCameraEffects: Set<CameraEffectId> = emptySet(),
    private val currentExtensionModes: (ExtensionsManager, CameraInfo) -> Flow<Int>? =
        { extensionsManager, cameraInfo ->
            extensionsManager.getCameraExtensionsInfo(cameraInfo)
                .takeIf { it.isCurrentExtensionModeAvailable }
                ?.currentExtensionMode
                ?.asFlow()
        }
) : CaptureSubModeProvider {

    /**
     * Creates an [AutoCaptureSubModeProvider] that queries CameraX extensions for Auto mode.
     *
     * @param applicationContext The application context.
     * @param compatibleCameraEffects Camera effects verified to work with the Auto extension.
     */
    constructor(
        applicationContext: Context,
        compatibleCameraEffects: Set<CameraEffectId> = emptySet()
    ) : this(
        applicationContext = applicationContext,
        compatibleCameraEffects = compatibleCameraEffects,
        isAutoAvailable = { manager, selector ->
            manager.isExtensionAvailable(selector, ExtensionMode.AUTO)
        },
        enableAutoSelector = { manager, selector ->
            @Suppress("DEPRECATION")
            manager.getExtensionEnabledCameraSelector(selector, ExtensionMode.AUTO)
        }
    )

    private val mutex = Mutex()
    private var cachedExtensionsManager: ExtensionsManager? = null

    override val descriptor = CaptureSubModeDescriptor(
        id = AUTO_SUB_MODE_ID,
        parentCaptureMode = CaptureMode.IMAGE_ONLY,
        labelResId = R.string.capture_mode_auto,
        sortOrder = 5,
        quickSettingsTitleResId = R.string.quick_settings_title_auto_settings,
        indicator = CaptureSubModeIndicator(
            iconResId = R.drawable.ic_auto_mode_indicator,
            contentDescriptionResId = R.string.auto_mode_indicator_description,
            variants = mapOf(
                AUTO_NIGHT_VARIANT_ID to CaptureSubModeIndicator(
                    iconResId = R.drawable.ic_auto_mode_night_indicator,
                    contentDescriptionResId = R.string.auto_mode_night_indicator_description
                ),
                AUTO_BOKEH_VARIANT_ID to CaptureSubModeIndicator(
                    iconResId = R.drawable.ic_auto_mode_bokeh_indicator,
                    contentDescriptionResId = R.string.auto_mode_bokeh_indicator_description
                ),
                AUTO_FACE_RETOUCH_VARIANT_ID to CaptureSubModeIndicator(
                    iconResId = R.drawable.ic_auto_mode_face_retouch_indicator,
                    contentDescriptionResId = R.string.auto_mode_face_retouch_indicator_description
                )
            )
        )
    )

    override val maxInFlightCaptures: Int = 1

    override val featurePolicy = CameraFeaturePolicy(
        // Preview stabilization (ON) crops the preview, and the extension's support for it can't
        // be queried, so it isn't offered. In IMAGE_ONLY, AUTO resolves to OPTICAL or OFF.
        stabilizationMode = SettingConfig(
            defaultValue = StabilizationMode.AUTO,
            visibility = OptionVisibility.from(
                StabilizationMode.AUTO,
                StabilizationMode.OPTICAL,
                StabilizationMode.OFF
            )
        ),
        flashMode = SettingConfig(
            defaultValue = FlashMode.OFF,
            visibility = OptionVisibility.from(
                FlashMode.OFF,
                FlashMode.ON,
                FlashMode.AUTO
            )
        ),
        cameraEffect = SettingConfig(
            defaultValue = NONE_EFFECT_ID,
            visibility = OptionVisibility.from(compatibleCameraEffects + NONE_EFFECT_ID)
        )
    )

    private suspend fun getExtensionsManager(
        cameraProvider: ProcessCameraProvider
    ): ExtensionsManager = mutex.withLock {
        cachedExtensionsManager ?: extensionsManagerFactory(cameraProvider).also {
            cachedExtensionsManager = it
        }
    }

    override suspend fun isSupported(
        context: Context,
        cameraProvider: ProcessCameraProvider,
        cameraInfo: CameraInfo
    ): Boolean = try {
        val extensionsManager = getExtensionsManager(cameraProvider)
        isAutoAvailable(extensionsManager, cameraInfo.cameraSelector)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Failed to query Auto extension availability", e)
        false
    }

    override fun isCompatibleWith(
        settings: CameraAppSettings,
        systemConstraints: CameraSystemConstraints,
        externalCaptureMode: ExternalCaptureMode
    ): Boolean = super.isCompatibleWith(settings, systemConstraints, externalCaptureMode) &&
        externalCaptureMode != ExternalCaptureMode.VideoCapture

    /**
     * Reports the mode that the Auto extension uses while it runs, when the device reports it.
     *
     * Night, Bokeh and Face retouch are reported as [AUTO_NIGHT_VARIANT_ID],
     * [AUTO_BOKEH_VARIANT_ID] and [AUTO_FACE_RETOUCH_VARIANT_ID]. HDR is Auto's default
     * processing, so it is reported as `null`, like Auto itself. A mode is reported only after the
     * extension has used it for [VARIANT_STABLE_MILLIS].
     */
    override fun activeVariant(cameraInfo: CameraInfo): Flow<CaptureSubModeVariantId?> = flow {
        val extensionsManager = mutex.withLock { cachedExtensionsManager }
        val modes = try {
            extensionsManager?.let { currentExtensionModes(it, cameraInfo) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to observe the current Auto extension mode", e)
            null
        }
        if (modes == null) {
            emit(null)
        } else {
            emitAll(
                modes.map { it.toAutoVariant() }
                    .distinctUntilChanged()
                    .debounce(VARIANT_STABLE_MILLIS)
            )
        }
    }

    override val sessionBinding =
        CameraSessionBinding.SingleCamera { cameraProvider, baseSelector ->
            val extensionsManager = getExtensionsManager(cameraProvider)
            check(isAutoAvailable(extensionsManager, baseSelector)) {
                "Auto extension is not available for selector $baseSelector"
            }
            enableAutoSelector(extensionsManager, baseSelector)
        }
}

private fun Int?.toAutoVariant(): CaptureSubModeVariantId? = when (this) {
    ExtensionMode.NIGHT -> AUTO_NIGHT_VARIANT_ID
    ExtensionMode.BOKEH -> AUTO_BOKEH_VARIANT_ID
    ExtensionMode.FACE_RETOUCH -> AUTO_FACE_RETOUCH_VARIANT_ID
    else -> null
}
