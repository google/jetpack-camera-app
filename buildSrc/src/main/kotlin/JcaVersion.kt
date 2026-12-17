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

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.Serializable
import java.io.StringReader
import java.util.Properties
import javax.inject.Inject
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.provider.ValueSource
import org.gradle.api.provider.ValueSourceParameters
import org.gradle.process.ExecOperations

/**
 * Version information for Jetpack Camera App, derived from `version.properties` and the git
 * history of the checkout.
 *
 * Version names follow Semantic Versioning 2.0.0:
 * - Builds of a commit with known history use `<major>.<minor>.<revision>`, for example `1.0.393`.
 *   The revision is the number of commits in the history of `HEAD` (`git rev-list --count HEAD`),
 *   so it increases with every commit merged into the main branch without requiring a checked-in
 *   counter.
 * - Pull request builds on GitHub Actions use `<major>.<minor>.0-pr.<number>`, for example
 *   `1.0.0-pr.662`. They are built from a merge commit that never exists on the main branch, so
 *   its commit count is not reported as a revision. Their version code is the commit count of the
 *   base branch commit that the pull request merges into: it is at least the version code of any
 *   earlier build of main, and lower than the version code of the commit that merges the pull
 *   request, so installs succeed in both directions.
 * - Builds whose revision is unknown, such as shallow clones and source trees without git
 *   metadata, use `<major>.<minor>.0-unknown`.
 * - Builds with uncommitted changes to tracked files append `+modified`, for example
 *   `1.0.393+modified`.
 *
 * All values are lazy providers. They are resolved when the tasks that consume them run, so a new
 * commit does not invalidate the configuration cache.
 */
class JcaVersion(
    /** The version name, for example `1.0.393`. */
    val versionName: Provider<String>,
    /**
     * The version code. This is the commit count of the built commit, or of the base branch commit
     * for pull request builds, or 1 if it is unknown.
     */
    val versionCode: Provider<Int>,
    /** The revision number, or `-1` if it is unknown or the build is a pull request build. */
    val revisionNumber: Provider<Long>,
    /** The full hash of `HEAD`, or an empty string if it is unknown. */
    val commit: Provider<String>,
    /** Whether tracked files contain uncommitted changes. */
    val hasLocalChanges: Provider<Boolean>
)

/** Suffix of the version name of builds with uncommitted changes. */
private const val MODIFIED_VERSION_SUFFIX = "+modified"

private val PULL_REQUEST_REF = Regex("refs/pull/(\\d+)/merge")

/** Returns the [JcaVersion] for the build that contains this project. */
fun Project.jcaVersion(): JcaVersion {
    val rootDirectory = isolated.rootProject.projectDirectory

    val baseVersion: Provider<String> =
        providers.fileContents(rootDirectory.file("version.properties")).asText.map { text ->
            val properties = Properties().apply { load(StringReader(text)) }
            "${versionNumber(properties, "major")}.${versionNumber(properties, "minor")}"
        }

    // GitHub Actions sets GITHUB_REF to refs/pull/<number>/merge for pull request events.
    val pullRequestNumber: Provider<String> = providers.environmentVariable("GITHUB_REF")
        .map { PULL_REQUEST_REF.matchEntire(it)?.groupValues?.get(1).orEmpty() }
        .orElse("")

    val git: Provider<GitRevision> = providers.of(GitRevisionValueSource::class.java) {
        parameters.rootDirectory.set(rootDirectory)
        parameters.pullRequestBuild.set(pullRequestNumber.map { it.isNotEmpty() })
    }

    return JcaVersion(
        versionName = baseVersion.zip(git) { base, revision -> base to revision }
            .zip(pullRequestNumber) { (base, revision), pullRequest ->
                val version = when {
                    pullRequest.isNotEmpty() -> "$base.0-pr.$pullRequest"
                    revision.commitCount > 0 -> "$base.${revision.commitCount}"
                    else -> "$base.0-unknown"
                }
                if (revision.hasLocalChanges) "$version$MODIFIED_VERSION_SUFFIX" else version
            },
        // For pull request builds, the commit count is that of the base branch commit.
        versionCode = git.map { if (it.commitCount > 0) it.commitCount.toInt() else 1 },
        revisionNumber = git.zip(pullRequestNumber) { revision, pullRequest ->
            if (pullRequest.isEmpty() && revision.commitCount > 0) revision.commitCount else -1L
        },
        commit = git.map { it.commit },
        hasLocalChanges = git.map { it.hasLocalChanges }
    )
}

/** Returns the non-negative integer [key] of `version.properties`, or fails the build. */
private fun versionNumber(properties: Properties, key: String): Int {
    val value = properties.getProperty(key)?.trim()
    return value?.toIntOrNull()?.takeIf { it >= 0 }
        ?: error("version.properties must set $key to a non-negative integer, but it is \"$value\".")
}

/**
 * Returns the value as a quoted Java string literal, for use in generated `BuildConfig` fields.
 * Backslashes, quotes, and control characters are escaped, so that any value compiles.
 */
fun Provider<String>.asJavaStringLiteral(): Provider<String> = map(::javaStringLiteral)

/** Returns [value] as a quoted Java string literal. See [asJavaStringLiteral]. */
internal fun javaStringLiteral(value: String): String = buildString {
    append('"')
    for (c in value) {
        when {
            c == '\\' -> append("\\\\")
            c == '"' -> append("\\\"")
            c == '\n' -> append("\\n")
            c == '\r' -> append("\\r")
            c == '\t' -> append("\\t")
            c < ' ' -> append("\\u%04x".format(c.code))
            else -> append(c)
        }
    }
    append('"')
}

/**
 * Revision values of the git checkout.
 *
 * @property commit The full hash of `HEAD`, or an empty string if it is unknown.
 * @property commitCount The number of commits in the history of `HEAD`, or of its first parent for
 * pull request builds. `-1` if it is unknown.
 * @property hasLocalChanges Whether tracked files contain uncommitted changes.
 */
data class GitRevision(
    val commit: String,
    val commitCount: Long,
    val hasLocalChanges: Boolean
) : Serializable {
    companion object {
        private const val serialVersionUID = 1L

        /** The revision of a source tree without usable git metadata. */
        val UNKNOWN = GitRevision(commit = "", commitCount = -1L, hasLocalChanges = false)
    }
}

/**
 * Reads the [GitRevision] of the git checkout.
 *
 * For a pull request build, which is built from a merge commit, the commit count is that of the
 * first parent (`HEAD^1`), the base branch commit that the pull request merges into. If the first
 * parent is unavailable, the commit count of `HEAD` is used.
 *
 * Values that cannot be determined are unknown. That happens when git is unavailable, when the root
 * directory is not the top level of a git checkout (for example, a source archive unpacked inside
 * another repository), or, for the commit count, when the checkout is shallow.
 */
abstract class GitRevisionValueSource :
    ValueSource<GitRevision, GitRevisionValueSource.Parameters> {
    /** Parameters for [GitRevisionValueSource]. */
    interface Parameters : ValueSourceParameters {
        /** The root directory of the git checkout. */
        val rootDirectory: DirectoryProperty

        /** Whether the build is a pull request build, which counts the commits of `HEAD^1`. */
        val pullRequestBuild: Property<Boolean>
    }

    /** Runs the git commands. Injected by Gradle. */
    @get:Inject
    abstract val execOperations: ExecOperations

    override fun obtain(): GitRevision {
        val rootDirectory = parameters.rootDirectory.get().asFile
        // One process reports the top level, the commit, and whether the checkout is shallow, in
        // the order of the arguments.
        val (topLevel, commit, isShallow) =
            git("rev-parse", "--show-toplevel", "HEAD", "--is-shallow-repository")
                ?.lines()
                ?.takeIf { it.size == 3 }
                ?: return GitRevision.UNKNOWN
        if (!isSameDirectory(File(topLevel), rootDirectory)) return GitRevision.UNKNOWN

        val commitCount = if (isShallow == "false") {
            val count = if (parameters.pullRequestBuild.getOrElse(false)) {
                git("rev-list", "--count", "HEAD^1") ?: git("rev-list", "--count", "HEAD")
            } else {
                git("rev-list", "--count", "HEAD")
            }
            count?.toLongOrNull()?.takeIf { it > 0 } ?: -1L
        } else {
            -1L
        }
        // --no-optional-locks keeps git status from refreshing the index, so that it doesn't hold
        // the index lock while a commit or rebase runs at the same time.
        val status = git("--no-optional-locks", "status", "--porcelain", "--untracked-files=no")
        return GitRevision(
            commit = commit,
            commitCount = commitCount,
            hasLocalChanges = !status.isNullOrEmpty()
        )
    }

    private fun isSameDirectory(a: File, b: File): Boolean = try {
        a.canonicalFile == b.canonicalFile
    } catch (e: IOException) {
        false
    }

    private fun git(vararg args: String): String? = try {
        val output = ByteArrayOutputStream()
        val result = execOperations.exec {
            workingDir = parameters.rootDirectory.get().asFile
            commandLine(listOf("git") + args)
            standardOutput = output
            errorOutput = ByteArrayOutputStream()
            isIgnoreExitValue = true
        }
        if (result.exitValue == 0) output.toString(Charsets.UTF_8).trim() else null
    } catch (e: Exception) {
        null
    }
}
