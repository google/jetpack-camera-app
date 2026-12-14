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
package com.google.jetpackcamera.data.camera

import com.google.jetpackcamera.model.CaptureMode
import dagger.MapKey

/**
 * Dagger [MapKey] for binding a registered
 * [com.google.jetpackcamera.core.camera.submode.CaptureSubModeFeatureKey] as the default capture
 * sub-mode for a parent [CaptureMode].
 *
 * Example usage in a Hilt module:
 * ```
 * @Binds
 * @IntoMap
 * @DefaultCaptureSubModeFor(CaptureMode.IMAGE_ONLY)
 * abstract fun bindDefaultPhotoSubMode(key: NightCaptureSubModeKey): CaptureSubModeFeatureKey
 * ```
 *
 * The same key can bind a [com.google.jetpackcamera.model.CaptureSubModeIndicatorVisibility] to
 * control where the default sub-mode's indicator is shown when it is applied:
 * ```
 * @Provides
 * @IntoMap
 * @DefaultCaptureSubModeFor(CaptureMode.IMAGE_ONLY)
 * fun provideDefaultPhotoSubModeIndicator() = CaptureSubModeIndicatorVisibility.HIDDEN
 * ```
 */
@MapKey
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class DefaultCaptureSubModeFor(val value: CaptureMode)
