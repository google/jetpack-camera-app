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
import java.io.ByteArrayInputStream
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class UpstreamRevisionStampTest {
    private fun parse(text: String) =
        UpstreamRevisionStamp.parse(ByteArrayInputStream(text.toByteArray(Charsets.UTF_8)))

    @Test
    fun parse_readsAllValues() {
        val stamp = parse(
            """
            # Comment lines are ignored.
            versionName=1.0.383
            revisionNumber=383
            commit=7888134bb78ecafa9b928014e99c639cd9b59b41
            """.trimIndent()
        )

        assertThat(stamp).isEqualTo(
            UpstreamRevisionStamp(
                versionName = "1.0.383",
                revisionNumber = 383,
                commit = "7888134bb78ecafa9b928014e99c639cd9b59b41"
            )
        )
    }

    @Test
    fun parse_treatsMissingOrInvalidValuesAsUnknown() {
        val stamp = parse("versionName=1.0.0\nrevisionNumber=\ncommit=")

        assertThat(stamp)
            .isEqualTo(
                UpstreamRevisionStamp(versionName = "1.0.0", revisionNumber = null, commit = null)
            )
        assertThat(parse("versionName=1.0.0\nrevisionNumber=abc")?.revisionNumber).isNull()
    }

    @Test
    fun parse_returnsNullWithoutVersionName() {
        assertThat(parse("major=1\nminor=0\nrevisionNumber=383")).isNull()
    }

    @Test
    fun parse_marksVersionModifiedWhenModifiedFlagIsTrue() {
        val stamp = parse(
            """
            major=1
            minor=0
            versionName=1.0.395
            revisionNumber=395
            commit=db392dbc4ec79fb3d69784f17adfabb73f52d172
            modified=true
            """.trimIndent()
        )

        assertThat(stamp).isEqualTo(
            UpstreamRevisionStamp(
                versionName = "1.0.395+modified",
                revisionNumber = 395,
                commit = "db392dbc4ec79fb3d69784f17adfabb73f52d172",
                isModified = true
            )
        )
    }

    @Test
    fun parse_usesLastModifiedValue() {
        val stamp = parse("versionName=1.0.395\nmodified=true\nmodified=false")

        assertThat(stamp?.isModified).isFalse()
        assertThat(stamp?.versionName).isEqualTo("1.0.395")
    }

    @Test
    fun parse_keepsPullRequestVersionAndAppendsModifiedSuffixOnce() {
        val stamp = parse(
            """
            major=1
            minor=0
            versionName=1.0.0-pr.662+modified
            revisionNumber=
            commit=db392dbc4ec79fb3d69784f17adfabb73f52d172
            pullRequest=662
            modified=true
            """.trimIndent()
        )

        assertThat(stamp).isEqualTo(
            UpstreamRevisionStamp(
                versionName = "1.0.0-pr.662+modified",
                revisionNumber = null,
                commit = "db392dbc4ec79fb3d69784f17adfabb73f52d172",
                isModified = true
            )
        )
    }

    @Test
    fun read_parsesStampFromResource() {
        val classLoader = FakeResourceClassLoader(
            mapOf(
                STAMP_PATH to
                    "major=1\nminor=0\nversionName=1.0.395\nrevisionNumber=395\n" +
                    "commit=db392dbc4ec79fb3d69784f17adfabb73f52d172\n"
            )
        )

        assertThat(UpstreamRevisionStamp.read(classLoader)).isEqualTo(
            UpstreamRevisionStamp(
                versionName = "1.0.395",
                revisionNumber = 395,
                commit = "db392dbc4ec79fb3d69784f17adfabb73f52d172",
                isModified = false
            )
        )
    }

    @Test
    fun read_returnsNullWhenReadingFails() {
        val classLoader = FakeResourceClassLoader(failingPath = STAMP_PATH)

        assertThat(UpstreamRevisionStamp.read(classLoader)).isNull()
    }

    @Test
    fun read_returnsNullWhenResourceIsAbsent() {
        // Downstream copies of the source tree add the resource to the test classpath, so use a
        // class loader that only sees the bootstrap classes.
        val emptyClassLoader = object : ClassLoader(null) {}
        assertThat(UpstreamRevisionStamp.read(emptyClassLoader)).isNull()
    }

    private companion object {
        /** The path of the stamp resource, spelled out independently of the code under test. */
        const val STAMP_PATH = "com/google/jetpackcamera/core/buildinfo/version.properties"
    }
}
