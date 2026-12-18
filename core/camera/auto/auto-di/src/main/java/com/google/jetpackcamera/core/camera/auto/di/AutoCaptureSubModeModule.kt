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
package com.google.jetpackcamera.core.camera.auto.di

import android.content.Context
import com.google.jetpackcamera.core.camera.auto.AutoCaptureSubModeKey
import com.google.jetpackcamera.core.camera.auto.AutoCaptureSubModeProvider
import com.google.jetpackcamera.core.camera.submode.CaptureSubModeFeatureKey
import com.google.jetpackcamera.core.camera.submode.CaptureSubModeProvider
import com.google.jetpackcamera.data.camera.DefaultCaptureSubModeFor
import com.google.jetpackcamera.model.CameraEffectId
import com.google.jetpackcamera.model.CaptureMode
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoMap
import dagger.multibindings.IntoSet
import dagger.multibindings.Multibinds
import java.util.AbstractMap
import javax.inject.Provider

@Module
@InstallIn(SingletonComponent::class)
internal object AutoCaptureSubModeModule {
    @Provides
    @IntoSet
    fun provideAutoCaptureSubModeEntry(
        @ApplicationContext context: Context,
        @AutoModeCompatibleCameraEffects
        compatibleCameraEffects: Set<@JvmSuppressWildcards CameraEffectId>
    ): Map.Entry<
        CaptureSubModeFeatureKey,
        @JvmSuppressWildcards Provider<CaptureSubModeProvider>
        > =
        AbstractMap.SimpleImmutableEntry(
            AutoCaptureSubModeKey,
            Provider { AutoCaptureSubModeProvider(context, compatibleCameraEffects) }
        )

    @Provides
    @IntoMap
    @DefaultCaptureSubModeFor(CaptureMode.IMAGE_ONLY)
    fun provideDefaultImageCaptureSubMode(): CaptureSubModeFeatureKey = AutoCaptureSubModeKey
}

/** Declares [AutoModeCompatibleCameraEffects] so that it is empty by default. */
@Module
@InstallIn(SingletonComponent::class)
internal interface AutoModeCompatibleCameraEffectsModule {
    @Multibinds
    @AutoModeCompatibleCameraEffects
    fun autoModeCompatibleCameraEffects(): Set<CameraEffectId>
}
