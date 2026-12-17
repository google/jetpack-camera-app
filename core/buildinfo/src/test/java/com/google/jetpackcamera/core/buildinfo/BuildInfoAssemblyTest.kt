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
class BuildInfoAssemblyTest {
    private val device = DeviceInfo(
        manufacturer = "Google",
        model = "Pixel 9 Pro",
        device = "caiman",
        androidRelease = "16",
        sdkInt = 36,
        securityPatch = "2026-09-05",
        fingerprint = "google/caiman/caiman:16/BP3A.250905.014/13873947:user/release-keys"
    )

    private val identity = BuildIdentity(
        versionName = "1.0.393",
        revisionNumber = 393,
        upstreamCommit = "1215633f8d4cc0264e70ceee5844432c022b0909",
        hasLocalChanges = false,
        originCode = OriginCodes.GITHUB,
        environmentCode = EnvironmentCodes.CI,
        buildId = "run:12345678901",
        buildTypeCode = BuildTypeCodes.DEBUG,
        originLabel = "GitHub CI",
        libraryVersions = listOf(
            LibraryVersion(LibraryNames.CAMERAX, "1.7.0-SNAPSHOT", "androidx.dev build 16438909")
        )
    )

    private val fallbackIdentity = BuildIdentity(
        versionName = "unknown",
        revisionNumber = null,
        upstreamCommit = null,
        hasLocalChanges = false,
        originCode = OriginCodes.UNKNOWN,
        environmentCode = EnvironmentCodes.UNKNOWN,
        buildId = "unknown",
        buildTypeCode = BuildTypeCodes.RELEASE,
        originLabel = ""
    )

    @Test
    fun assemble_computesCanonicalId() {
        val buildInfo = assembleBuildInfo(identity, runtimeCameraXVersion = null, device = device)

        assertThat(buildInfo.canonicalId).isEqualTo("1.0.393-GH-CI-run:12345678901-dbg")
        assertThat(buildInfo.device).isEqualTo(device)
    }

    @Test
    fun assemble_keepsBuildTimeQualifierWhenRuntimeVersionMatches() {
        val buildInfo = assembleBuildInfo(identity, "1.7.0-SNAPSHOT", device)

        assertThat(buildInfo.cameraX).isEqualTo(
            LibraryVersion(LibraryNames.CAMERAX, "1.7.0-SNAPSHOT", "androidx.dev build 16438909")
        )
    }

    @Test
    fun assemble_prefersRuntimeVersionAndDropsMismatchedQualifier() {
        val buildInfo = assembleBuildInfo(identity, "1.5.0", device)

        assertThat(buildInfo.cameraX).isEqualTo(LibraryVersion(LibraryNames.CAMERAX, "1.5.0"))
    }

    @Test
    fun assemble_usesBuildTimeVersionWhenRuntimeVersionIsUnavailable() {
        val buildInfo = assembleBuildInfo(identity, runtimeCameraXVersion = null, device = device)

        assertThat(buildInfo.cameraX?.version).isEqualTo("1.7.0-SNAPSHOT")
    }

    @Test
    fun assemble_reportsNoCameraXVersionWhenUnknown() {
        val buildInfo =
            assembleBuildInfo(fallbackIdentity, runtimeCameraXVersion = null, device = device)

        assertThat(buildInfo.cameraX).isNull()
    }

    @Test
    fun readCameraXVersion_readsTrimmedVersionFromResource() {
        val classLoader = FakeResourceClassLoader(
            mapOf(CAMERAX_VERSION_PATH to "  1.8.0-alpha01\n")
        )

        assertThat(readCameraXVersion(classLoader)).isEqualTo("1.8.0-alpha01")
    }

    @Test
    fun readCameraXVersion_returnsNullForBlankResource() {
        val classLoader = FakeResourceClassLoader(mapOf(CAMERAX_VERSION_PATH to " \n"))

        assertThat(readCameraXVersion(classLoader)).isNull()
    }

    @Test
    fun readCameraXVersion_returnsNullWhenResourceIsAbsent() {
        assertThat(readCameraXVersion(FakeResourceClassLoader())).isNull()
        assertThat(readCameraXVersion(null)).isNull()
    }

    @Test
    fun readCameraXVersion_returnsNullWhenReadingFails() {
        val classLoader = FakeResourceClassLoader(failingPath = CAMERAX_VERSION_PATH)

        assertThat(readCameraXVersion(classLoader)).isNull()
    }

    private companion object {
        /** The path that CameraX core uses for its version resource, spelled out independently. */
        const val CAMERAX_VERSION_PATH = "META-INF/androidx.camera_camera-core.version"
    }
}
