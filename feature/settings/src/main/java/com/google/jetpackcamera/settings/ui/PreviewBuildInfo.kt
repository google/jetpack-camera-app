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
package com.google.jetpackcamera.settings.ui

import com.google.jetpackcamera.core.buildinfo.BuildDetail
import com.google.jetpackcamera.core.buildinfo.BuildIdentity
import com.google.jetpackcamera.core.buildinfo.BuildInfo
import com.google.jetpackcamera.core.buildinfo.BuildTypeCodes
import com.google.jetpackcamera.core.buildinfo.DeviceInfo
import com.google.jetpackcamera.core.buildinfo.EnvironmentCodes
import com.google.jetpackcamera.core.buildinfo.LibraryNames
import com.google.jetpackcamera.core.buildinfo.LibraryVersion
import com.google.jetpackcamera.core.buildinfo.OriginCodes

/** Sample [BuildInfo] values for previews and tests. */
internal object PreviewBuildInfo {
    private const val COMMIT = "1215633f8d4cc0264e70ceee5844432c022b0909"

    private val device = DeviceInfo(
        manufacturer = "Google",
        model = "Pixel 9 Pro",
        device = "caiman",
        androidRelease = "16",
        sdkInt = 36,
        securityPatch = "2026-09-05",
        fingerprint = "google/caiman/caiman:16/BP3A.250905.014/13873947:user/release-keys"
    )

    private val snapshotCameraX = LibraryVersion(
        name = LibraryNames.CAMERAX,
        version = "1.7.0-SNAPSHOT",
        qualifier = "androidx.dev build 16438909"
    )

    /** A build produced by GitHub CI on the main branch. */
    val gitHubCi: BuildInfo = buildInfo(
        BuildIdentity(
            versionName = "1.0.393",
            revisionNumber = 393,
            upstreamCommit = COMMIT,
            hasLocalChanges = false,
            originCode = OriginCodes.GITHUB,
            environmentCode = EnvironmentCodes.CI,
            buildId = "run:12345678901",
            buildTypeCode = BuildTypeCodes.DEBUG,
            originLabel = "GitHub CI",
            details = listOf(
                BuildDetail("Workflow run", "12345678901", isIdentifier = true),
                BuildDetail("Branch", "main")
            )
        ),
        snapshotCameraX
    )

    /** A local Gradle build with uncommitted changes. */
    val localWithChanges: BuildInfo = buildInfo(
        BuildIdentity(
            versionName = "1.0.393+modified",
            revisionNumber = 393,
            upstreamCommit = COMMIT,
            hasLocalChanges = true,
            originCode = OriginCodes.GITHUB,
            environmentCode = EnvironmentCodes.LOCAL,
            buildId = "sha:1215633f+dirty",
            buildTypeCode = BuildTypeCodes.DEBUG,
            originLabel = "Local build"
        ),
        snapshotCameraX
    )

    /** A clean local release build. */
    val localRelease: BuildInfo = buildInfo(
        BuildIdentity(
            versionName = "1.0.383",
            revisionNumber = 383,
            upstreamCommit = "7888134bb78ecafa9b928014e99c639cd9b59b41",
            hasLocalChanges = false,
            originCode = OriginCodes.GITHUB,
            environmentCode = EnvironmentCodes.LOCAL,
            buildId = "sha:7888134b",
            buildTypeCode = BuildTypeCodes.RELEASE,
            originLabel = "Local build"
        ),
        LibraryVersion(name = LibraryNames.CAMERAX, version = "1.5.0")
    )

    /** A local build from a checkout without full history. */
    val revisionUnknown: BuildInfo = buildInfo(
        BuildIdentity(
            versionName = "1.0.0-unknown",
            revisionNumber = null,
            upstreamCommit = null,
            hasLocalChanges = false,
            originCode = OriginCodes.GITHUB,
            environmentCode = EnvironmentCodes.LOCAL,
            buildId = "sha:unknown",
            buildTypeCode = BuildTypeCodes.DEBUG,
            originLabel = "Local build"
        ),
        snapshotCameraX
    )

    /** A build whose build system doesn't provide build identity. */
    val originUnknown: BuildInfo = buildInfo(
        BuildIdentity(
            versionName = "1.0.393",
            revisionNumber = null,
            upstreamCommit = null,
            hasLocalChanges = false,
            originCode = OriginCodes.UNKNOWN,
            environmentCode = EnvironmentCodes.UNKNOWN,
            buildId = "unknown",
            buildTypeCode = BuildTypeCodes.RELEASE,
            originLabel = ""
        ),
        null
    )

    private fun buildInfo(identity: BuildIdentity, cameraX: LibraryVersion?) = BuildInfo(
        identity = identity,
        cameraX = cameraX,
        device = device
    )
}
