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

/** Formats [BuildIdentity] and [BuildInfo] values for display, logs, and bug reports. */
object BuildInfoFormatter {
    /** Name of the app used in reports and log lines. */
    const val APP_NAME = "Jetpack Camera App"

    /** Value used for components that are not known. */
    const val UNKNOWN_VALUE = "unknown"

    /** Number of hash characters shown on screen. Reports always contain the full hash. */
    private const val SHORT_COMMIT_LENGTH = 12

    /**
     * Semantic Versioning build metadata appended to the version name of builds whose source tree
     * contains modifications relative to the clean upstream revision, for example
     * `1.0.393+modified`.
     */
    const val MODIFIED_VERSION_SUFFIX = "+modified"

    private const val SEPARATOR = "-"
    private val SEPARATOR_PATTERN = Regex("[\\s-]+")

    /**
     * Returns the canonical build ID,
     * `<versionName>-<originCode>-<environmentCode>-<buildId>-<buildTypeCode>`, for example
     * `1.0.393-GH-CI-run:12345678901-dbg`.
     *
     * `-` separates the components, so whitespace and `-` within a component are replaced with `_`.
     */
    fun canonicalId(identity: BuildIdentity): String = listOf(
        identity.versionName,
        identity.originCode,
        identity.environmentCode,
        identity.buildId,
        identity.buildTypeCode
    ).joinToString(separator = SEPARATOR) { sanitizeComponent(it) }

    /** Returns [component] with characters that conflict with the ID separator replaced. */
    private fun sanitizeComponent(component: String): String =
        component.trim().replace(SEPARATOR_PATTERN, "_").ifEmpty { UNKNOWN_VALUE }

    /** Returns the abbreviated form of a commit hash shown on screen. */
    fun shortCommit(commit: String): String = commit.take(SHORT_COMMIT_LENGTH)

    /**
     * Returns the revision number formatted for display. Modifications relative to the revision are
     * reported separately, so they are not marked here.
     */
    fun revisionText(identity: BuildIdentity): String? = identity.revisionNumber?.toString()

    /** Returns the library version followed by its qualifier, if any. */
    fun libraryVersionText(library: LibraryVersion): String =
        if (library.qualifier.isNullOrBlank()) {
            library.version
        } else {
            "${library.version} (${library.qualifier})"
        }

    /**
     * Returns the Android release, API level, and security patch level, for example
     * `16 (API 36), security patch 2026-09-05`.
     */
    fun androidVersionText(device: DeviceInfo): String = buildString {
        append(device.androidRelease.ifBlank { UNKNOWN_VALUE })
        append(" (API ")
        append(device.sdkInt)
        append(")")
        if (device.securityPatch.isNotBlank()) {
            append(", security patch ")
            append(device.securityPatch)
        }
    }

    /**
     * Returns a plain-text report for bug reports, with one labeled value per line.
     *
     * The labels are not localized, so that reports have the same format regardless of the device
     * language.
     */
    fun reportText(buildInfo: BuildInfo): String {
        val identity = buildInfo.identity
        val lines = buildList {
            add("$APP_NAME ${identity.versionName.ifBlank { UNKNOWN_VALUE }}")
            add("Build ID: ${buildInfo.canonicalId}")
            if (identity.originLabel.isNotBlank()) {
                add("Origin: ${identity.originLabel}")
            }
            for (detail in identity.details) {
                add("${detail.label}: ${detail.value}")
            }
            add("Revision: ${revisionText(identity) ?: UNKNOWN_VALUE}")
            add("Commit: ${identity.upstreamCommit?.ifBlank { null } ?: UNKNOWN_VALUE}")
            if (identity.hasLocalChanges) {
                add("Source status: modified")
            }
            add("CameraX: ${buildInfo.cameraX?.let { libraryVersionText(it) } ?: UNKNOWN_VALUE}")
            add("Device: ${buildInfo.device.displayName.ifBlank { UNKNOWN_VALUE }}")
            add("Android: ${androidVersionText(buildInfo.device)}")
            add("Fingerprint: ${buildInfo.device.fingerprint.ifBlank { UNKNOWN_VALUE }}")
        }
        return lines.joinToString(separator = "\n")
    }

    /** Returns a single line that identifies the build in logs. */
    fun logLine(buildInfo: BuildInfo): String = "$APP_NAME ${buildInfo.canonicalId}, CameraX " +
        (buildInfo.cameraX?.let { libraryVersionText(it) } ?: UNKNOWN_VALUE)
}
