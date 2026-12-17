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
class BuildInfoFormatterTest {
    private val device = DeviceInfo(
        manufacturer = "Google",
        model = "Pixel 9 Pro",
        device = "caiman",
        androidRelease = "16",
        sdkInt = 36,
        securityPatch = "2026-09-05",
        fingerprint = "google/caiman/caiman:16/BP3A.250905.014/13873947:user/release-keys"
    )

    private val ciIdentity = BuildIdentity(
        versionName = "1.0.393",
        revisionNumber = 393,
        upstreamCommit = "1215633f8d4cc0264e70ceee5844432c022b0909",
        hasLocalChanges = false,
        originCode = OriginCodes.GITHUB,
        environmentCode = EnvironmentCodes.CI,
        buildId = "run:12345678901",
        buildTypeCode = BuildTypeCodes.DEBUG,
        originLabel = "GitHub CI",
        details = listOf(BuildDetail("Workflow run", "12345678901", isIdentifier = true))
    )

    @Test
    fun canonicalId_joinsComponentsWithHyphens() {
        assertThat(BuildInfoFormatter.canonicalId(ciIdentity))
            .isEqualTo("1.0.393-GH-CI-run:12345678901-dbg")
    }

    @Test
    fun canonicalId_replacesSeparatorsInsideComponents() {
        val identity = ciIdentity.copy(
            environmentCode = EnvironmentCodes.LOCAL,
            buildId = "sha:1215633f+dirty-custom build"
        )

        assertThat(BuildInfoFormatter.canonicalId(identity))
            .isEqualTo("1.0.393-GH-LOCAL-sha:1215633f+dirty_custom_build-dbg")
    }

    @Test
    fun canonicalId_replacesHyphensInPullRequestAndUnknownVersionNames() {
        assertThat(BuildInfoFormatter.canonicalId(ciIdentity.copy(versionName = "1.0.0-pr.662")))
            .isEqualTo("1.0.0_pr.662-GH-CI-run:12345678901-dbg")
        assertThat(BuildInfoFormatter.canonicalId(ciIdentity.copy(versionName = "1.0.0-unknown")))
            .isEqualTo("1.0.0_unknown-GH-CI-run:12345678901-dbg")
    }

    @Test
    fun canonicalId_usesUnknownForEmptyComponents() {
        assertThat(BuildInfoFormatter.canonicalId(ciIdentity.copy(buildId = " ")))
            .isEqualTo("1.0.393-GH-CI-unknown-dbg")
    }

    @Test
    fun shortCommit_returnsTwelveCharacters() {
        assertThat(BuildInfoFormatter.shortCommit("1215633f8d4cc0264e70ceee5844432c022b0909"))
            .isEqualTo("1215633f8d4c")
    }

    @Test
    fun libraryVersionText_appendsQualifier() {
        assertThat(
            BuildInfoFormatter.libraryVersionText(
                LibraryVersion(
                    LibraryNames.CAMERAX,
                    "1.7.0-SNAPSHOT",
                    "androidx.dev build 16438909"
                )
            )
        ).isEqualTo("1.7.0-SNAPSHOT (androidx.dev build 16438909)")
        assertThat(
            BuildInfoFormatter.libraryVersionText(LibraryVersion(LibraryNames.CAMERAX, "1.5.0"))
        ).isEqualTo("1.5.0")
    }

    @Test
    fun androidVersionText_omitsMissingSecurityPatch() {
        assertThat(BuildInfoFormatter.androidVersionText(device))
            .isEqualTo("16 (API 36), security patch 2026-09-05")
        assertThat(BuildInfoFormatter.androidVersionText(device.copy(securityPatch = "")))
            .isEqualTo("16 (API 36)")
    }

    @Test
    fun reportText_listsOneValuePerLine() {
        val buildInfo = BuildInfo(
            identity = ciIdentity,
            cameraX = LibraryVersion(
                LibraryNames.CAMERAX,
                "1.7.0-SNAPSHOT",
                "androidx.dev build 16438909"
            ),
            device = device
        )

        assertThat(BuildInfoFormatter.reportText(buildInfo)).isEqualTo(
            """
            Jetpack Camera App 1.0.393
            Build ID: 1.0.393-GH-CI-run:12345678901-dbg
            Origin: GitHub CI
            Workflow run: 12345678901
            Revision: 393
            Commit: 1215633f8d4cc0264e70ceee5844432c022b0909
            CameraX: 1.7.0-SNAPSHOT (androidx.dev build 16438909)
            Device: Google Pixel 9 Pro (caiman)
            Android: 16 (API 36), security patch 2026-09-05
            Fingerprint: google/caiman/caiman:16/BP3A.250905.014/13873947:user/release-keys
            """.trimIndent()
        )
    }

    @Test
    fun reportText_reportsUnknownValuesAndLocalChanges() {
        val identity = ciIdentity.copy(
            revisionNumber = null,
            upstreamCommit = null,
            hasLocalChanges = true,
            originLabel = "",
            details = emptyList()
        )
        val report = BuildInfoFormatter.reportText(
            BuildInfo(
                identity = identity,
                cameraX = null,
                device = device.copy(manufacturer = "", model = "", device = "")
            )
        )

        assertThat(report).contains("Revision: unknown\nCommit: unknown\nSource status: modified")
        assertThat(report).contains("CameraX: unknown")
        assertThat(report).contains("Device: unknown")
        assertThat(report).doesNotContain("Origin:")
    }

    @Test
    fun reportText_reportsBlankVersionAndCommitAsUnknown() {
        val identity = ciIdentity.copy(versionName = " ", upstreamCommit = "")
        val report = BuildInfoFormatter.reportText(
            BuildInfo(identity = identity, cameraX = null, device = device)
        )

        assertThat(report).startsWith("Jetpack Camera App unknown\n")
        assertThat(report).contains("Commit: unknown\n")
    }

    @Test
    fun revisionText_isRevisionNumberOnly() {
        assertThat(BuildInfoFormatter.revisionText(ciIdentity)).isEqualTo("393")
        assertThat(BuildInfoFormatter.revisionText(ciIdentity.copy(hasLocalChanges = true)))
            .isEqualTo("393")
        assertThat(BuildInfoFormatter.revisionText(ciIdentity.copy(revisionNumber = null))).isNull()
    }

    @Test
    fun logLine_containsCanonicalIdAndCameraXVersion() {
        val buildInfo = BuildInfo(
            identity = ciIdentity,
            cameraX = LibraryVersion(LibraryNames.CAMERAX, "1.5.0"),
            device = device
        )

        assertThat(BuildInfoFormatter.logLine(buildInfo))
            .isEqualTo("Jetpack Camera App 1.0.393-GH-CI-run:12345678901-dbg, CameraX 1.5.0")
    }
}
