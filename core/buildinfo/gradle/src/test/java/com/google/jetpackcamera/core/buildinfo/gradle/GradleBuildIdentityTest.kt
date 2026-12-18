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

import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.core.buildinfo.BuildDetail
import com.google.jetpackcamera.core.buildinfo.BuildInfoFormatter
import com.google.jetpackcamera.core.buildinfo.BuildTypeCodes
import com.google.jetpackcamera.core.buildinfo.EnvironmentCodes
import com.google.jetpackcamera.core.buildinfo.LibraryNames
import com.google.jetpackcamera.core.buildinfo.LibraryVersion
import com.google.jetpackcamera.core.buildinfo.OriginCodes
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class GradleBuildIdentityTest {
    private val labels = GradleBuildLabels(
        originCi = "GitHub CI",
        originLocal = "Local build",
        workflowRun = "Workflow run",
        pullRequest = "Pull request",
        branch = "Branch",
        snapshotQualifierFormat = "androidx.dev build %1\$s"
    )

    private val mainBranchCiValues = GradleBuildValues(
        versionName = "1.0.393",
        revisionNumber = 393,
        upstreamCommit = "1215633f8d4cc0264e70ceee5844432c022b0909",
        hasLocalChanges = false,
        isCi = true,
        ciRunId = "12345678901",
        ciRef = "refs/heads/main",
        ciRefName = "main",
        buildType = "debug",
        cameraXVersion = "1.7.0-SNAPSHOT",
        cameraXSnapshotBuildId = "16438909"
    )

    private val localValues = mainBranchCiValues.copy(
        isCi = false,
        ciRunId = "",
        ciRef = "",
        ciRefName = ""
    )

    @Test
    fun ciBuild_isIdentifiedByWorkflowRun() {
        val identity = createGradleBuildIdentity(mainBranchCiValues, labels)

        assertThat(BuildInfoFormatter.canonicalId(identity))
            .isEqualTo("1.0.393-GH-CI-run:12345678901-dbg")
        assertThat(identity.originCode).isEqualTo(OriginCodes.GITHUB)
        assertThat(identity.environmentCode).isEqualTo(EnvironmentCodes.CI)
        assertThat(identity.originLabel).isEqualTo("GitHub CI")
        assertThat(identity.revisionNumber).isEqualTo(393)
        assertThat(identity.details).containsExactly(
            BuildDetail("Workflow run", "12345678901", isIdentifier = true),
            BuildDetail("Branch", "main")
        ).inOrder()
    }

    @Test
    fun pullRequestBuild_reportsPullRequestNumber() {
        val identity = createGradleBuildIdentity(
            mainBranchCiValues.copy(ciRef = "refs/pull/612/merge", ciRefName = "612/merge"),
            labels
        )

        assertThat(identity.details).containsExactly(
            BuildDetail("Workflow run", "12345678901", isIdentifier = true),
            BuildDetail("Pull request", "#612")
        ).inOrder()
    }

    @Test
    fun localBuild_isIdentifiedByCommit() {
        val identity = createGradleBuildIdentity(localValues, labels)

        assertThat(BuildInfoFormatter.canonicalId(identity))
            .isEqualTo("1.0.393-GH-LOCAL-sha:1215633f-dbg")
        assertThat(identity.originLabel).isEqualTo("Local build")
        assertThat(identity.details).isEmpty()
    }

    @Test
    fun localBuildWithChanges_isMarkedDirty() {
        val identity = createGradleBuildIdentity(localValues.copy(hasLocalChanges = true), labels)

        assertThat(identity.versionName).isEqualTo("1.0.393+modified")
        assertThat(identity.buildId).isEqualTo("sha:1215633f+dirty")
        assertThat(identity.hasLocalChanges).isTrue()
    }

    @Test
    fun localBuildWithChanges_doesNotRepeatModifiedSuffix() {
        // The version name from the build script already ends with the suffix when the source
        // tree has local changes.
        val identity = createGradleBuildIdentity(
            localValues.copy(versionName = "1.0.393+modified", hasLocalChanges = true),
            labels
        )

        assertThat(identity.versionName).isEqualTo("1.0.393+modified")
    }

    @Test
    fun ciFlagWithoutRunId_isTreatedAsLocalBuild() {
        val identity = createGradleBuildIdentity(mainBranchCiValues.copy(ciRunId = ""), labels)

        assertThat(identity.environmentCode).isEqualTo(EnvironmentCodes.LOCAL)
    }

    @Test
    fun checkoutWithoutHistory_reportsUnknownRevisionAndCommit() {
        val identity = createGradleBuildIdentity(
            localValues.copy(versionName = "1.0.0", revisionNumber = -1, upstreamCommit = ""),
            labels
        )

        assertThat(identity.revisionNumber).isNull()
        assertThat(identity.upstreamCommit).isNull()
        assertThat(identity.buildId).isEqualTo("sha:unknown")
    }

    @Test
    fun releaseBuildType_mapsToReleaseCode() {
        val identity =
            createGradleBuildIdentity(mainBranchCiValues.copy(buildType = "release"), labels)

        assertThat(identity.buildTypeCode).isEqualTo(BuildTypeCodes.RELEASE)
    }

    @Test
    fun snapshotQualifier_appliesOnlyToSnapshotVersions() {
        val snapshot = createGradleBuildIdentity(mainBranchCiValues, labels)
        val release = createGradleBuildIdentity(
            mainBranchCiValues.copy(cameraXVersion = "1.5.0"),
            labels
        )

        assertThat(snapshot.libraryVersions).containsExactly(
            LibraryVersion(LibraryNames.CAMERAX, "1.7.0-SNAPSHOT", "androidx.dev build 16438909")
        )
        assertThat(release.libraryVersions)
            .containsExactly(LibraryVersion(LibraryNames.CAMERAX, "1.5.0", null))
    }

    @Test
    fun snapshotVersionWithoutBuildId_hasNoQualifier() {
        val identity = createGradleBuildIdentity(
            mainBranchCiValues.copy(cameraXSnapshotBuildId = " "),
            labels
        )

        assertThat(identity.libraryVersions)
            .containsExactly(LibraryVersion(LibraryNames.CAMERAX, "1.7.0-SNAPSHOT", null))
    }
}
