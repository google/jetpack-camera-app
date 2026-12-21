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
package com.google.jetpackcamera.core.buildinfo.gradle

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.core.buildinfo.BuildTypeCodes
import com.google.jetpackcamera.core.buildinfo.LibraryNames
import com.google.jetpackcamera.core.buildinfo.OriginCodes
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Tests that [GradleBuildIdentityProvider] reads the generated `BuildConfig` and resources. */
@RunWith(RobolectricTestRunner::class)
class GradleBuildIdentityProviderTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun getBuildIdentity_usesBuildConfigValues() {
        val identity = GradleBuildIdentityProvider(context).getBuildIdentity()

        assertThat(identity.originCode).isEqualTo(OriginCodes.GITHUB)
        assertThat(identity.versionName).startsWith(BuildConfig.JCA_VERSION_NAME)
        assertThat(identity.hasLocalChanges).isEqualTo(BuildConfig.HAS_LOCAL_CHANGES)
        assertThat(identity.buildTypeCode)
            .isEqualTo(BuildTypeCodes.fromBuildType(BuildConfig.BUILD_TYPE))
        assertThat(identity.libraryVersions.single { it.name == LibraryNames.CAMERAX }.version)
            .isEqualTo(BuildConfig.CAMERAX_VERSION)
    }

    @Test
    fun getBuildIdentity_usesLabelsFromResources() {
        val identity = GradleBuildIdentityProvider(context).getBuildIdentity()

        assertThat(identity.originLabel).isAnyOf(
            context.getString(R.string.buildinfo_gradle_origin_ci),
            context.getString(R.string.buildinfo_gradle_origin_local)
        )
    }

    @Test
    fun snapshotQualifier_isAFormatStringForTheBuildId() {
        assertThat(context.getString(R.string.buildinfo_gradle_snapshot_qualifier, "16438909"))
            .contains("16438909")
    }
}
