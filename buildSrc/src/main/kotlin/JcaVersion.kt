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
import java.io.StringReader
import java.util.Properties
import javax.inject.Inject
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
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

    val gitValues: Provider<Map<String, String>> =
        providers.of(GitRevisionValueSource::class.java) {
            parameters.rootDirectory.set(rootDirectory)
        }.map { parseKeyValues(it) }

    val baseVersion: Provider<String> =
        providers.fileContents(rootDirectory.file("version.properties")).asText.map { text ->
            val properties = Properties().apply { load(StringReader(text)) }
            val major = properties.getProperty("major", "0").trim()
            val minor = properties.getProperty("minor", "0").trim()
            "$major.$minor"
        }

    // GitHub Actions sets GITHUB_REF to refs/pull/<number>/merge for pull request events.
    val pullRequestNumber: Provider<String> = providers.environmentVariable("GITHUB_REF")
        .map { PULL_REQUEST_REF.matchEntire(it)?.groupValues?.get(1).orEmpty() }
        .orElse("")

    val commitCount: Provider<Long> =
        gitValues.map { it[KEY_REVISION_NUMBER]?.toLongOrNull()?.takeIf { n -> n > 0 } ?: -1L }
    val firstParentCommitCount: Provider<Long> = gitValues.map {
        it[KEY_FIRST_PARENT_REVISION_NUMBER]?.toLongOrNull()?.takeIf { n -> n > 0 } ?: -1L
    }
    val hasLocalChanges: Provider<Boolean> =
        gitValues.map { it[KEY_HAS_LOCAL_CHANGES] == "true" }

    return JcaVersion(
        versionName = baseVersion.zip(commitCount) { base, count -> base to count }
            .zip(pullRequestNumber) { (base, count), pullRequest ->
                when {
                    pullRequest.isNotEmpty() -> "$base.0-pr.$pullRequest"
                    count > 0 -> "$base.$count"
                    else -> "$base.0-unknown"
                }
            }.zip(hasLocalChanges) { version, dirty ->
                if (dirty) "$version$MODIFIED_VERSION_SUFFIX" else version
            },
        versionCode = commitCount.zip(firstParentCommitCount) { count, baseCount -> count to baseCount }
            .zip(pullRequestNumber) { (count, baseCount), pullRequest ->
                // The first parent of a pull request merge commit is the base branch commit.
                val code = if (pullRequest.isNotEmpty() && baseCount > 0) baseCount else count
                if (code > 0) code.toInt() else 1
            },
        revisionNumber = commitCount.zip(pullRequestNumber) { count, pullRequest ->
            if (pullRequest.isEmpty()) count else -1L
        },
        commit = gitValues.map { it[KEY_COMMIT].orEmpty() },
        hasLocalChanges = hasLocalChanges
    )
}

private const val KEY_COMMIT = "commit"
private const val KEY_REVISION_NUMBER = "revisionNumber"
private const val KEY_FIRST_PARENT_REVISION_NUMBER = "firstParentRevisionNumber"
private const val KEY_HAS_LOCAL_CHANGES = "hasLocalChanges"

/**
 * Returns the value as a quoted and escaped Java string literal, for use in generated `BuildConfig`
 * fields.
 */
fun Provider<String>.asJavaStringLiteral(): Provider<String> = map { value ->
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
}

private fun parseKeyValues(text: String): Map<String, String> = text.lineSequence()
    .mapNotNull { line ->
        val separator = line.indexOf('=')
        if (separator <= 0) null else line.substring(0, separator) to line.substring(separator + 1)
    }
    .toMap()

/**
 * Reads the commit, revision number, first-parent revision number, and local modification state of
 * the git checkout.
 *
 * The first-parent revision number is the commit count of `HEAD^1`. For a pull request build, which
 * is built from a merge commit, that is the `main` commit the pull request merges into, and it is
 * used as the versionCode.
 *
 * The result is a list of `key=value` lines. Values that cannot be determined are omitted, which
 * happens when git is unavailable, when the root directory is not the top level of a git checkout
 * (for example, a source archive unpacked inside another repository), or, for the revision numbers,
 * when the checkout is shallow.
 */
abstract class GitRevisionValueSource : ValueSource<String, GitRevisionValueSource.Parameters> {
    /** Parameters for [GitRevisionValueSource]. */
    interface Parameters : ValueSourceParameters {
        /** The root directory of the git checkout. */
        val rootDirectory: DirectoryProperty
    }

    /** Runs the git commands. Injected by Gradle. */
    @get:Inject
    abstract val execOperations: ExecOperations

    override fun obtain(): String {
        val values = mutableMapOf<String, String>()
        val rootDirectory = parameters.rootDirectory.get().asFile.canonicalFile
        val topLevel = git("rev-parse", "--show-toplevel")?.let { java.io.File(it).canonicalFile }
        if (topLevel != rootDirectory) return ""
        git("rev-parse", "HEAD")?.let { values[KEY_COMMIT] = it }
        if (git("rev-parse", "--is-shallow-repository") == "false") {
            git("rev-list", "--count", "HEAD")?.let { values[KEY_REVISION_NUMBER] = it }
            git("rev-list", "--count", "HEAD^1")?.let {
                values[KEY_FIRST_PARENT_REVISION_NUMBER] = it
            }
        }
        // --no-optional-locks keeps git status from refreshing the index, so that it doesn't hold
        // the index lock while a commit or rebase runs at the same time.
        git("--no-optional-locks", "status", "--porcelain", "--untracked-files=no")?.let {
            values[KEY_HAS_LOCAL_CHANGES] = it.isNotEmpty().toString()
        }
        return values.entries.joinToString(separator = "\n") { "${it.key}=${it.value}" }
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
