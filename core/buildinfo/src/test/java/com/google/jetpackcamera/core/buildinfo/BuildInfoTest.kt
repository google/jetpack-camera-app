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

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class BuildInfoTest {
    private val device = DeviceInfo(
        manufacturer = "Google",
        model = "Pixel 9 Pro",
        device = "caiman",
        androidRelease = "16",
        sdkInt = 36,
        securityPatch = "2026-09-05",
        fingerprint = "google/caiman/caiman:16/BP3A.250905.014/13873947:user/release-keys"
    )

    @Test
    fun displayName_combinesManufacturerModelAndDevice() {
        assertThat(device.displayName).isEqualTo("Google Pixel 9 Pro (caiman)")
        assertThat(
            device.copy(manufacturer = "samsung", model = "SM-S928B", device = "e3q").displayName
        )
            .isEqualTo("Samsung SM-S928B (e3q)")
        assertThat(device.copy(manufacturer = "Google", model = "Google Pixel 9").displayName)
            .isEqualTo("Google Pixel 9 (caiman)")
        assertThat(device.copy(device = "").displayName).isEqualTo("Google Pixel 9 Pro")
        assertThat(device.copy(manufacturer = "Google", model = " Google Pixel 9 ").displayName)
            .isEqualTo("Google Pixel 9 (caiman)")
    }

    @Test
    fun displayName_skipsBlankValues() {
        assertThat(device.copy(model = "").displayName).isEqualTo("Google (caiman)")
        assertThat(device.copy(manufacturer = "").displayName).isEqualTo("Pixel 9 Pro (caiman)")
        assertThat(device.copy(manufacturer = "", model = "").displayName).isEqualTo("(caiman)")
        assertThat(device.copy(manufacturer = "", model = "", device = "").displayName).isEmpty()
    }

    @Test
    fun canonicalId_isDerivedFromIdentity() {
        val identity = BuildIdentity(
            versionName = "1.0.393",
            revisionNumber = 393,
            upstreamCommit = null,
            hasLocalChanges = false,
            originCode = OriginCodes.GITHUB,
            environmentCode = EnvironmentCodes.CI,
            buildId = "run:12345678901",
            buildTypeCode = BuildTypeCodes.DEBUG,
            originLabel = ""
        )
        val buildInfo = BuildInfo(identity = identity, cameraX = null, device = device)

        assertThat(buildInfo.canonicalId).isEqualTo("1.0.393-GH-CI-run:12345678901-dbg")
        assertThat(buildInfo.copy(identity = identity.copy(versionName = "1.0.394")).canonicalId)
            .isEqualTo("1.0.394-GH-CI-run:12345678901-dbg")
    }

    @Test
    fun fromBuildType_mapsBuildTypeNames() {
        assertThat(BuildTypeCodes.fromBuildType("debug")).isEqualTo(BuildTypeCodes.DEBUG)
        assertThat(BuildTypeCodes.fromBuildType("Release")).isEqualTo(BuildTypeCodes.RELEASE)
        assertThat(BuildTypeCodes.fromBuildType("benchmark")).isEqualTo(BuildTypeCodes.RELEASE)
        assertThat(BuildTypeCodes.fromBuildType(""))
            .isEqualTo(BuildInfoFormatter.UNKNOWN_VALUE)
        assertThat(BuildTypeCodes.fromBuildType("custom")).isEqualTo("custom")
    }
}
