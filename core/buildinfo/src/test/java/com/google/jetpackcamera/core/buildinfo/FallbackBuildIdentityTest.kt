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
package com.google.jetpackcamera.core.buildinfo

import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageInfo
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import java.util.Optional
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
class FallbackBuildIdentityTest {
    private val applicationContext: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun fallback_usesUpstreamRevisionStampWhenPresent() {
        val stamp = UpstreamRevisionStamp(
            versionName = "1.0.395+modified",
            revisionNumber = 395,
            commit = "db392dbc4ec79fb3d69784f17adfabb73f52d172",
            isModified = true
        )

        val identity = fallbackBuildIdentity(applicationContext, stamp = stamp)

        assertThat(identity.versionName).isEqualTo("1.0.395+modified")
        assertThat(identity.revisionNumber).isEqualTo(395)
        assertThat(identity.upstreamCommit).isEqualTo("db392dbc4ec79fb3d69784f17adfabb73f52d172")
        assertThat(identity.hasLocalChanges).isTrue()
        assertThat(identity.originCode).isEqualTo(OriginCodes.UNKNOWN)
    }

    @Test
    fun fallback_usesPackageVersionOfStandaloneApp() {
        val context = object : ContextWrapper(applicationContext) {
            override fun getPackageName(): String = JCA_APPLICATION_ID
        }
        shadowOf(applicationContext.packageManager).installPackage(
            PackageInfo().apply {
                packageName = JCA_APPLICATION_ID
                versionName = "1.0.0"
            }
        )

        val identity = fallbackBuildIdentity(context, stamp = null)

        assertThat(identity.versionName).isEqualTo("1.0.0")
        assertThat(identity.originCode).isEqualTo(OriginCodes.UNKNOWN)
        assertThat(identity.revisionNumber).isNull()
        assertThat(identity.upstreamCommit).isNull()
    }

    @Test
    fun fallback_ignoresPackageVersionOfHostApplication() {
        // The test application's package is not the standalone app, as in a host application.
        // Give it a version so that the test fails if the package version were used.
        shadowOf(applicationContext.packageManager).installPackage(
            PackageInfo().apply {
                packageName = applicationContext.packageName
                versionName = "9.9.9"
            }
        )
        assertThat(
            applicationContext.packageManager
                .getPackageInfo(applicationContext.packageName, 0).versionName
        ).isEqualTo("9.9.9")

        val identity = fallbackBuildIdentity(applicationContext, stamp = null)

        assertThat(identity.versionName).isEqualTo(BuildInfoFormatter.UNKNOWN_VALUE)
    }

    @Test
    fun repository_usesBoundProvider() {
        val identity = fallbackBuildIdentity(applicationContext, stamp = null).copy(
            versionName = "1.0.393",
            originCode = OriginCodes.GITHUB,
            environmentCode = EnvironmentCodes.CI,
            buildId = "run:1"
        )
        val repository = BuildInfoRepository(
            applicationContext,
            Optional.of(BuildIdentityProvider { identity })
        )

        assertThat(repository.buildInfo.identity).isEqualTo(identity)
        assertThat(repository.buildInfo.canonicalId).startsWith("1.0.393-GH-CI-run:1-")
    }

    @Test
    fun logBuildInfoAfterStartup_logsBuildIdAfterDelay() = runTest {
        ShadowLog.clear()
        val identity = fallbackBuildIdentity(applicationContext, stamp = null).copy(
            versionName = "1.0.393",
            originCode = OriginCodes.GITHUB,
            environmentCode = EnvironmentCodes.CI,
            buildId = "run:1"
        )
        val repository = BuildInfoRepository(
            applicationContext,
            Optional.of(BuildIdentityProvider { identity })
        )

        val job = launch { repository.logBuildInfoAfterStartup() }
        advanceTimeBy(LOG_DELAY_MILLIS - 1)
        assertThat(ShadowLog.getLogsForTag("BuildInfo")).isEmpty()

        job.join()
        assertThat(currentTime).isEqualTo(LOG_DELAY_MILLIS)
        assertThat(ShadowLog.getLogsForTag("BuildInfo").single().msg)
            .contains("1.0.393-GH-CI-run:1-")
    }

    @Test
    fun repository_usesFallbackWithoutProvider() {
        val repository = BuildInfoRepository(applicationContext, Optional.empty())

        assertThat(repository.buildInfo.identity.originCode).isEqualTo(OriginCodes.UNKNOWN)
    }
}
