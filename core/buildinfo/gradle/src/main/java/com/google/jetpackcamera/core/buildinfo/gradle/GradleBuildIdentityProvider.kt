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
import com.google.jetpackcamera.core.buildinfo.BuildDetail
import com.google.jetpackcamera.core.buildinfo.BuildIdentity
import com.google.jetpackcamera.core.buildinfo.BuildIdentityProvider
import com.google.jetpackcamera.core.buildinfo.BuildInfoFormatter
import com.google.jetpackcamera.core.buildinfo.BuildTypeCodes
import com.google.jetpackcamera.core.buildinfo.EnvironmentCodes
import com.google.jetpackcamera.core.buildinfo.LibraryNames
import com.google.jetpackcamera.core.buildinfo.LibraryVersion
import com.google.jetpackcamera.core.buildinfo.OriginCodes
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** Number of hash characters in the build ID of local builds. */
private const val BUILD_ID_COMMIT_LENGTH = 8

private val PULL_REQUEST_REF = Regex("refs/pull/(\\d+)/merge")

/**
 * [BuildIdentityProvider] for apps built with Gradle from the GitHub repository.
 *
 * The values are generated into `BuildConfig` by this module's build script.
 */
internal class GradleBuildIdentityProvider @Inject constructor(
    @ApplicationContext private val context: Context
) : BuildIdentityProvider {
    override fun getBuildIdentity(): BuildIdentity = createGradleBuildIdentity(
        values = GradleBuildValues(
            versionName = BuildConfig.JCA_VERSION_NAME,
            revisionNumber = BuildConfig.REVISION_NUMBER,
            upstreamCommit = BuildConfig.UPSTREAM_COMMIT,
            hasLocalChanges = BuildConfig.HAS_LOCAL_CHANGES,
            isCi = BuildConfig.IS_CI,
            ciRunId = BuildConfig.CI_RUN_ID,
            ciRef = BuildConfig.CI_REF,
            ciRefName = BuildConfig.CI_REF_NAME,
            buildType = BuildConfig.BUILD_TYPE,
            cameraXVersion = BuildConfig.CAMERAX_VERSION,
            cameraXSnapshotBuildId = BuildConfig.CAMERAX_SNAPSHOT_BUILD_ID
        ),
        labels = GradleBuildLabels(
            originCi = context.getString(R.string.buildinfo_gradle_origin_ci),
            originLocal = context.getString(R.string.buildinfo_gradle_origin_local),
            workflowRun = context.getString(R.string.buildinfo_gradle_workflow_run),
            pullRequest = context.getString(R.string.buildinfo_gradle_pull_request),
            branch = context.getString(R.string.buildinfo_gradle_branch),
            snapshotQualifierFormat =
            context.getString(R.string.buildinfo_gradle_snapshot_qualifier)
        )
    )
}

/** Values that the Gradle build records in `BuildConfig`. */
internal data class GradleBuildValues(
    val versionName: String,
    /** The upstream revision number, or a value less than 1 if it is unknown. */
    val revisionNumber: Long,
    /** The commit hash, or an empty string if it is unknown. */
    val upstreamCommit: String,
    val hasLocalChanges: Boolean,
    val isCi: Boolean,
    val ciRunId: String,
    val ciRef: String,
    val ciRefName: String,
    val buildType: String,
    val cameraXVersion: String,
    val cameraXSnapshotBuildId: String
)

/** Localized labels used in the identity of Gradle builds. */
internal data class GradleBuildLabels(
    val originCi: String,
    val originLocal: String,
    val workflowRun: String,
    val pullRequest: String,
    val branch: String,
    /** Format string for the snapshot qualifier, with the build ID as its only argument. */
    val snapshotQualifierFormat: String
)

/**
 * Creates the [BuildIdentity] of a Gradle build.
 *
 * CI builds are identified by the GitHub Actions run ID (`run:<id>`). Local builds are identified
 * by the commit and a `+dirty` marker for uncommitted changes (`sha:<commit>[+dirty]`).
 */
internal fun createGradleBuildIdentity(
    values: GradleBuildValues,
    labels: GradleBuildLabels
): BuildIdentity {
    val commit = values.upstreamCommit.trim().takeIf { it.isNotEmpty() }
    val isCiBuild = values.isCi && values.ciRunId.isNotBlank()
    val pullRequestNumber = PULL_REQUEST_REF.matchEntire(values.ciRef)?.groupValues?.get(1)

    val buildId = if (isCiBuild) {
        "run:${values.ciRunId}"
    } else {
        val commitPart = commit?.take(BUILD_ID_COMMIT_LENGTH) ?: BuildInfoFormatter.UNKNOWN_VALUE
        val dirtyMarker = if (values.hasLocalChanges) "+dirty" else ""
        "sha:$commitPart$dirtyMarker"
    }

    val details = buildList {
        if (isCiBuild) {
            add(BuildDetail(labels.workflowRun, values.ciRunId, isIdentifier = true))
            when {
                pullRequestNumber != null -> add(
                    BuildDetail(labels.pullRequest, "#$pullRequestNumber")
                )
                values.ciRefName.isNotBlank() -> add(BuildDetail(labels.branch, values.ciRefName))
            }
        }
    }

    val snapshotQualifier = values.cameraXSnapshotBuildId
        .takeIf { it.isNotBlank() && values.cameraXVersion.endsWith("-SNAPSHOT") }
        ?.let { labels.snapshotQualifierFormat.format(it) }

    val formattedVersionName = if (
        values.hasLocalChanges &&
        !values.versionName.endsWith(BuildInfoFormatter.MODIFIED_VERSION_SUFFIX)
    ) {
        values.versionName + BuildInfoFormatter.MODIFIED_VERSION_SUFFIX
    } else {
        values.versionName
    }

    return BuildIdentity(
        versionName = formattedVersionName,
        revisionNumber = values.revisionNumber.takeIf { it > 0 },
        upstreamCommit = commit,
        hasLocalChanges = values.hasLocalChanges,
        originCode = OriginCodes.GITHUB,
        environmentCode = if (isCiBuild) EnvironmentCodes.CI else EnvironmentCodes.LOCAL,
        buildId = buildId,
        buildTypeCode = BuildTypeCodes.fromBuildType(values.buildType),
        originLabel = if (isCiBuild) labels.originCi else labels.originLocal,
        details = details,
        libraryVersions = listOf(
            LibraryVersion(
                name = LibraryNames.CAMERAX,
                version = values.cameraXVersion,
                qualifier = snapshotQualifier
            )
        )
    )
}
