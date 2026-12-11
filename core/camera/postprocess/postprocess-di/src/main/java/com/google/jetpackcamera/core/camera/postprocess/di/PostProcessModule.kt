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
package com.google.jetpackcamera.core.camera.postprocess.di

import com.google.jetpackcamera.core.camera.postprocess.ImagePostProcessor
import com.google.jetpackcamera.core.camera.postprocess.ImagePostProcessorFeatureKey
import com.google.jetpackcamera.core.camera.postprocess.VideoPostProcessor
import com.google.jetpackcamera.core.camera.postprocess.VideoPostProcessorFeatureKey
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds
import javax.inject.Provider
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
interface PostProcessModule {
    @Multibinds
    fun imagePostProcessorEntries(): Set<
        Map.Entry<
            ImagePostProcessorFeatureKey,
            @JvmSuppressWildcards Provider<ImagePostProcessor>
            >
        >

    @Multibinds
    fun videoPostProcessorEntries(): Set<
        Map.Entry<
            VideoPostProcessorFeatureKey,
            @JvmSuppressWildcards Provider<VideoPostProcessor>
            >
        >

    companion object {
        @Provides
        @Singleton
        fun provideImagePostProcessorMap(
            entries: @JvmSuppressWildcards Set<
                Map.Entry<
                    ImagePostProcessorFeatureKey,
                    @JvmSuppressWildcards Provider<ImagePostProcessor>
                    >
                >
        ): Map<
            ImagePostProcessorFeatureKey,
            @JvmSuppressWildcards Provider<ImagePostProcessor>
            > =
            entries.associate { it.key to it.value }

        @Provides
        @Singleton
        fun provideVideoPostProcessorMap(
            entries: @JvmSuppressWildcards Set<
                Map.Entry<
                    VideoPostProcessorFeatureKey,
                    @JvmSuppressWildcards Provider<VideoPostProcessor>
                    >
                >
        ): Map<
            VideoPostProcessorFeatureKey,
            @JvmSuppressWildcards Provider<VideoPostProcessor>
            > =
            entries.associate { it.key to it.value }
    }
}
