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

/**
 * Facts that identify how, and from which source revision, a build of Jetpack Camera App was
 * produced.
 *
 * A [BuildIdentityProvider] for the build system that produced the app supplies these values.
 * [BuildInfoFormatter.canonicalId] combines [versionName], [originCode], [environmentCode],
 * [buildId], and [buildTypeCode] into the canonical build ID.
 */
data class BuildIdentity(
    /**
     * The short version, `<major>.<minor>.<revision>`, for example `1.0.393`, followed by
     * [BuildInfoFormatter.MODIFIED_VERSION_SUFFIX] if the source tree was modified.
     *
     * Pull request builds use `<major>.<minor>.0-pr.<number>`, for example `1.0.0-pr.662`, and
     * builds with an unknown revision use `<major>.<minor>.0-unknown`. [BuildInfoFormatter.canonicalId]
     * replaces the `-` in these forms with `_`, for example `1.0.0_pr.662`, so that `-` only
     * separates the components of the canonical build ID.
     */
    val versionName: String,
    /**
     * The upstream revision number, which is the number of commits in the history of
     * [upstreamCommit]. `null` if it is unknown.
     */
    val revisionNumber: Long?,
    /** The full hash of the upstream commit the build was produced from. `null` if unknown. */
    val upstreamCommit: String?,
    /** Whether the source tree contained uncommitted changes when the build was produced. */
    val hasLocalChanges: Boolean,
    /** Code for the repository that provided the source, for example [OriginCodes.GITHUB]. */
    val originCode: String,
    /** Code for the build environment, for example [EnvironmentCodes.CI]. */
    val environmentCode: String,
    /**
     * Identifier of the individual build, for example `run:12345678901` or
     * `sha:1215633f`.
     */
    val buildId: String,
    /** Code for the build type, for example [BuildTypeCodes.DEBUG]. */
    val buildTypeCode: String,
    /**
     * Human-readable description of the origin and environment, for example "GitHub CI". Empty if
     * the build does not provide one.
     */
    val originLabel: String,
    /** Additional labeled values that are specific to the build system. */
    val details: List<BuildDetail> = emptyList(),
    /** Library versions known when the app was built. Runtime detection takes precedence. */
    val libraryVersions: List<LibraryVersion> = emptyList()
)

/**
 * A labeled value that describes a build.
 *
 * @param isIdentifier whether [value] is an identifier, such as a hash or a build number, that
 * users may need to copy exactly.
 */
data class BuildDetail(val label: String, val value: String, val isIdentifier: Boolean = false)

/**
 * The version of a library included in the app.
 *
 * @param qualifier additional information that identifies the exact library build, for example a
 * snapshot build ID.
 */
data class LibraryVersion(val name: String, val version: String, val qualifier: String? = null)

/** Library names used in [LibraryVersion.name]. */
object LibraryNames {
    /** The CameraX library. */
    const val CAMERAX = "CameraX"
}

/** Values for [BuildIdentity.originCode]. Downstream build systems define their own origin codes. */
object OriginCodes {
    /** The source came from the GitHub repository. */
    const val GITHUB = "GH"

    /** No [BuildIdentityProvider] was available. */
    const val UNKNOWN = "UNKNOWN"
}

/** Values for [BuildIdentity.environmentCode]. */
object EnvironmentCodes {
    /** The app was built by a continuous integration or build service. */
    const val CI = "CI"

    /** The app was built on a developer machine. */
    const val LOCAL = "LOCAL"

    /** The build environment is unknown. */
    const val UNKNOWN = "UNKNOWN"
}

/** Values for [BuildIdentity.buildTypeCode]. */
object BuildTypeCodes {
    /** A debuggable development build. */
    const val DEBUG = "dbg"

    /** An optimized build without debugging. */
    const val RELEASE = "rel"

    /** Returns the code for a build type name such as `debug` or `release`. */
    fun fromBuildType(buildType: String): String =
        when (val normalized = buildType.trim().lowercase()) {
            "debug" -> DEBUG
            "release", "benchmark" -> RELEASE
            "" -> BuildInfoFormatter.UNKNOWN_VALUE
            else -> normalized
        }
}
