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

import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.model.CaptureSubModeId
import com.google.jetpackcamera.model.CaptureSubModeIndicatorPolicy
import com.google.jetpackcamera.model.CaptureSubModeIndicatorVisibility
import dagger.Component
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoMap
import dagger.multibindings.IntoSet
import java.util.AbstractMap
import javax.inject.Singleton
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class CaptureSubModeModuleTest {

    @Test
    fun provideCaptureSubModeIndicatorPolicy_withoutBindings_usesDefaultVisibility() {
        val policy = CaptureSubModeModule.provideCaptureSubModeIndicatorPolicy(
            selectedVisibilityEntries = emptySet(),
            defaultVisibility = emptyMap()
        )

        assertThat(policy).isEqualTo(CaptureSubModeIndicatorPolicy())
    }

    @Test
    fun provideCaptureSubModeIndicatorPolicy_collectsBoundVisibility() {
        val policy = CaptureSubModeModule.provideCaptureSubModeIndicatorPolicy(
            selectedVisibilityEntries = setOf(
                AbstractMap.SimpleImmutableEntry(TEST_SUB_MODE_ID, TOP_BAR_ONLY)
            ),
            defaultVisibility = mapOf(
                CaptureMode.IMAGE_ONLY to CaptureSubModeIndicatorVisibility.HIDDEN
            )
        )

        assertThat(policy.visibilityWhenSelected(TEST_SUB_MODE_ID)).isEqualTo(TOP_BAR_ONLY)
        assertThat(policy.visibilityWhenDefault(CaptureMode.IMAGE_ONLY))
            .isEqualTo(CaptureSubModeIndicatorVisibility.HIDDEN)
    }

    @Test
    fun component_withoutContributions_injectsDefaultIndicatorPolicy() {
        val policy = DaggerCaptureSubModeModuleTest_DefaultComponent.create().indicatorPolicy()

        assertThat(policy).isEqualTo(CaptureSubModeIndicatorPolicy())
    }

    @Test
    fun component_withContributedVisibility_injectsItIntoIndicatorPolicy() {
        val policy = DaggerCaptureSubModeModuleTest_ContributedVisibilityComponent.create()
            .indicatorPolicy()

        assertThat(policy.visibilityWhenSelected(TEST_SUB_MODE_ID)).isEqualTo(TOP_BAR_ONLY)
        assertThat(policy.visibilityWhenDefault(CaptureMode.IMAGE_ONLY))
            .isEqualTo(CaptureSubModeIndicatorVisibility.HIDDEN)
        // Sub-modes and capture modes without a contribution keep the default visibility.
        assertThat(policy.visibilityWhenSelected(CaptureSubModeId("other_sub_mode")))
            .isEqualTo(CaptureSubModeIndicatorVisibility.SELECTED)
        assertThat(policy.visibilityWhenDefault(CaptureMode.STANDARD))
            .isEqualTo(CaptureSubModeIndicatorVisibility.DEFAULT_OVERRIDE)
    }

    /** Contributes indicator visibility the way an app would, as documented on the module. */
    @Module
    @InstallIn(SingletonComponent::class)
    internal object ContributedVisibilityModule {
        @Provides
        @IntoSet
        fun provideSelectedIndicatorVisibility():
            Map.Entry<CaptureSubModeId, @JvmSuppressWildcards CaptureSubModeIndicatorVisibility> =
            AbstractMap.SimpleImmutableEntry(TEST_SUB_MODE_ID, TOP_BAR_ONLY)

        @Provides
        @IntoMap
        @DefaultCaptureSubModeFor(CaptureMode.IMAGE_ONLY)
        fun provideDefaultIndicatorVisibility(): CaptureSubModeIndicatorVisibility =
            CaptureSubModeIndicatorVisibility.HIDDEN
    }

    internal interface TestComponent {
        fun indicatorPolicy(): CaptureSubModeIndicatorPolicy
    }

    @Singleton
    @Component(modules = [CaptureSubModeModule::class])
    internal interface DefaultComponent : TestComponent

    @Singleton
    @Component(modules = [CaptureSubModeModule::class, ContributedVisibilityModule::class])
    internal interface ContributedVisibilityComponent : TestComponent

    private companion object {
        val TEST_SUB_MODE_ID = CaptureSubModeId("test_sub_mode")
        val TOP_BAR_ONLY = CaptureSubModeIndicatorVisibility(topBar = true, captureButton = false)
    }
}
