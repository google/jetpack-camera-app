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

import java.io.IOException
import java.io.InputStream

/**
 * Upstream revision values recorded in a downstream copy of the source tree.
 *
 * Builds of the upstream repository derive these values from git. Copies of the source tree in
 * other repositories do not have the upstream git history at build time, so the tooling that
 * imports the source appends them to the root `version.properties` file, which is packaged as the
 * Java resource at [RESOURCE_PATH].
 *
 * The resource is a properties file. This class reads the keys `versionName`, `revisionNumber`,
 * `commit`, and `modified`, which is written as `modified=true` at build time when the source
 * files differ from the stamped `treeHash`. Other keys, such as `major`, `minor`, `treeHash`, and
 * the pull request keys of pull request imports, are ignored.
 *
 * @property versionName The version name, including
 * [BuildInfoFormatter.MODIFIED_VERSION_SUFFIX] when [isModified] is `true`.
 * @property revisionNumber The upstream revision number, or `null` if it was not stamped.
 * @property commit The upstream commit hash, or `null` if it was not stamped.
 * @property isModified Whether the source files differ from the stamped revision.
 */
data class UpstreamRevisionStamp(
    val versionName: String,
    val revisionNumber: Long?,
    val commit: String?,
    val isModified: Boolean = false
) {
    companion object {
        /** Location of the resource, relative to the class loader root. */
        private const val RESOURCE_PATH =
            "com/google/jetpackcamera/core/buildinfo/version.properties"

        /** Reads the stamp from [classLoader], or returns `null` if it is absent or invalid. */
        fun read(classLoader: ClassLoader?): UpstreamRevisionStamp? = try {
            classLoader?.getResourceAsStream(RESOURCE_PATH)?.use { parse(it) }
        } catch (e: IOException) {
            null
        }

        /** Parses a stamp, or returns `null` if it does not contain a version name. */
        fun parse(input: InputStream): UpstreamRevisionStamp? {
            var rawVersionName = ""
            var revisionNumber: Long? = null
            var commit: String? = null
            var modifiedFlag = false

            input.bufferedReader().forEachLine { rawLine ->
                val line = rawLine.trim()
                if (line.isEmpty() || line.startsWith("#")) return@forEachLine
                val separator = line.indexOf('=')
                if (separator <= 0) return@forEachLine
                val key = line.substring(0, separator).trim()
                val value = line.substring(separator + 1).trim()
                when (key) {
                    "versionName" -> rawVersionName = value
                    "revisionNumber" -> revisionNumber = value.toLongOrNull()?.takeIf { it > 0 }
                    "commit" -> commit = value.takeIf { it.isNotEmpty() }
                    "modified" -> {
                        if (value.equals("true", ignoreCase = true)) {
                            modifiedFlag = true
                        }
                    }
                }
            }

            val suffix = BuildInfoFormatter.MODIFIED_VERSION_SUFFIX
            val baseVersionName = rawVersionName.removeSuffix(suffix)
            if (baseVersionName.isEmpty()) return null
            val isModified = modifiedFlag || rawVersionName.endsWith(suffix)
            val formattedVersionName = if (isModified) baseVersionName + suffix else baseVersionName

            return UpstreamRevisionStamp(
                versionName = formattedVersionName,
                revisionNumber = revisionNumber,
                commit = commit,
                isModified = isModified
            )
        }
    }
}
