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

import android.content.ClipData
import android.content.res.Configuration
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.google.jetpackcamera.core.buildinfo.BuildInfo
import com.google.jetpackcamera.core.buildinfo.BuildInfoFormatter
import com.google.jetpackcamera.core.buildinfo.BuildTypeCodes
import com.google.jetpackcamera.core.buildinfo.DeviceInfo
import com.google.jetpackcamera.core.buildinfo.LibraryNames
import com.google.jetpackcamera.core.buildinfo.OriginCodes
import com.google.jetpackcamera.settings.R
import com.google.jetpackcamera.settings.ui.theme.SettingsPreviewTheme
import kotlinx.coroutines.launch

private const val SUMMARY_SEPARATOR = " · "

/** Matches the version name of pull request builds, for example `1.0.0-pr.662`. */
private val PULL_REQUEST_VERSION_NAME = Regex("""^\d+\.\d+\.0-pr\.\d+""")

/** Dimensions of the build information page. */
private object Tokens {
    /** Padding around the summary at the top of the page. */
    val SummaryPadding = 16.dp

    /** Vertical space between the lines of the summary. */
    val SummarySpacing = 4.dp

    /** Additional space above the copy button. */
    val CopyButtonTopSpacing = 8.dp
}

/**
 * Settings row that shows the version, origin, and build type of the app, and opens the build
 * information page when clicked.
 *
 * @param buildInfo The build information of the running app, or `null` while it is loading.
 * @param onClick Called when the row is clicked, or `null` if the row only shows the version.
 * @param modifier Modifier for the row.
 */
@Composable
internal fun VersionSetting(
    buildInfo: BuildInfo?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val openActionLabel = stringResource(id = R.string.build_info_open_action)
    ListItem(
        modifier = modifier
            .testTag(BTN_OPEN_BUILD_INFO_TAG)
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClickLabel = openActionLabel, onClick = onClick)
                } else {
                    Modifier
                }
            ),
        headlineContent = { Text(text = stringResource(id = R.string.version_info_title)) },
        supportingContent = buildInfo?.let {
            {
                Text(
                    text = listOf(it.identity.versionName, originAndBuildType(it))
                        .filter { part -> part.isNotBlank() }
                        .joinToString(separator = SUMMARY_SEPARATOR),
                    modifier = Modifier.testTag(TEXT_SETTING_APP_VERSION_TAG)
                )
            }
        },
        trailingContent = if (onClick != null) {
            {
                Icon(
                    painter = painterResource(id = R.drawable.ic_chevron_right),
                    contentDescription = null
                )
            }
        } else {
            null
        }
    )
}

/**
 * Page that lists the build, source, library, and device information of the app, with an action
 * that copies the information as plain text for bug reports.
 *
 * The page only draws the scrollable content. The caller provides the top app bar and hosts the
 * snackbar, so that the page can slide in below the app bar of the settings screen.
 *
 * @param buildInfo The build information of the running app.
 * @param snackbarHostState Shows the confirmation after copying, on Android versions where the
 * system doesn't show one.
 * @param modifier Modifier for the page.
 */
@Composable
internal fun BuildInfoPage(
    buildInfo: BuildInfo,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboard.current
    val coroutineScope = rememberCoroutineScope()
    val copiedMessage = stringResource(id = R.string.build_info_copied)

    val copyToClipboard: (String, String) -> Unit =
        remember(clipboard, coroutineScope, copiedMessage, snackbarHostState) {
            { label, text ->
                coroutineScope.launch {
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, text)))
                    // Android 13 and higher show a system confirmation when an app copies to the
                    // clipboard.
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                        snackbarHostState.showSnackbar(copiedMessage)
                    }
                }
            }
        }

    Column(
        modifier = modifier
            .testTag(CONTAINER_BUILD_INFO_PAGE_TAG)
            .fillMaxSize()
            .background(color = MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
    ) {
        BuildInfoContent(buildInfo = buildInfo, onCopy = copyToClipboard)
    }
}

/**
 * The contents of [BuildInfoPage]: a summary with a copy action, followed by the build, source,
 * library, and device sections. The sections and their order are the same for every build system.
 *
 * @param buildInfo The build information of the running app.
 * @param onCopy Called with a label and the text to copy to the clipboard.
 */
@Composable
internal fun BuildInfoContent(buildInfo: BuildInfo, onCopy: (label: String, text: String) -> Unit) {
    val identity = buildInfo.identity
    val reportLabel = stringResource(id = R.string.build_info_title)

    BuildInfoSummary(
        buildInfo = buildInfo,
        onCopyReport = { onCopy(reportLabel, BuildInfoFormatter.reportText(buildInfo)) }
    )

    SectionHeader(title = stringResource(id = R.string.build_info_section_build))
    BuildInfoRow(
        label = stringResource(id = R.string.build_info_origin),
        value = identity.originLabel.ifBlank {
            stringResource(id = R.string.build_info_origin_unavailable)
        }
    )
    for (detail in identity.details) {
        BuildInfoRow(
            label = detail.label,
            value = detail.value,
            isIdentifier = detail.isIdentifier,
            copyText = detail.value.takeIf { detail.isIdentifier },
            onCopy = onCopy
        )
    }
    BuildInfoRow(
        label = stringResource(id = R.string.build_info_build_type),
        value = buildTypeLabel(identity.buildTypeCode)
    )

    SectionHeader(title = stringResource(id = R.string.build_info_section_source))
    val unknownRevision = when {
        identity.originCode == OriginCodes.UNKNOWN -> stringResource(
            id = R.string.build_info_unknown
        )
        // Pull request builds are not part of the main history, so they have no revision number.
        PULL_REQUEST_VERSION_NAME.containsMatchIn(identity.versionName) ->
            stringResource(id = R.string.build_info_revision_pull_request)
        else -> stringResource(id = R.string.build_info_revision_history_unavailable)
    }
    BuildInfoRow(
        label = stringResource(id = R.string.build_info_revision),
        value = BuildInfoFormatter.revisionText(identity) ?: unknownRevision
    )
    identity.upstreamCommit?.let { commit ->
        BuildInfoRow(
            label = stringResource(id = R.string.build_info_commit),
            value = BuildInfoFormatter.shortCommit(commit),
            isIdentifier = true,
            copyText = commit,
            onCopy = onCopy
        )
    }
    if (identity.hasLocalChanges) {
        BuildInfoRow(
            label = stringResource(id = R.string.build_info_local_changes),
            value = stringResource(id = R.string.build_info_local_changes_present)
        )
    }

    SectionHeader(title = stringResource(id = R.string.build_info_section_libraries))
    BuildInfoRow(
        label = LibraryNames.CAMERAX,
        value = buildInfo.cameraX?.let { BuildInfoFormatter.libraryVersionText(it) }
            ?: stringResource(id = R.string.build_info_unknown)
    )

    SectionHeader(title = stringResource(id = R.string.build_info_section_device))
    BuildInfoRow(
        label = stringResource(id = R.string.build_info_device_model),
        value = buildInfo.device.displayName
    )
    BuildInfoRow(
        label = stringResource(id = R.string.build_info_android_version),
        value = androidVersionText(buildInfo.device)
    )
    if (buildInfo.device.fingerprint.isNotBlank()) {
        BuildInfoRow(
            label = stringResource(id = R.string.build_info_fingerprint),
            value = buildInfo.device.fingerprint,
            isIdentifier = true,
            wrapAtSeparators = true,
            copyText = buildInfo.device.fingerprint,
            onCopy = onCopy
        )
    }
}

@Composable
private fun BuildInfoSummary(buildInfo: BuildInfo, onCopyReport: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(Tokens.SummaryPadding),
        verticalArrangement = Arrangement.spacedBy(Tokens.SummarySpacing)
    ) {
        Text(
            text = buildInfo.identity.versionName,
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.testTag(TEXT_BUILD_INFO_VERSION_TAG)
        )
        Text(
            text = originAndBuildType(buildInfo),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = buildInfo.canonicalId,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag(TEXT_BUILD_INFO_CANONICAL_ID_TAG)
        )
        Spacer(modifier = Modifier.height(Tokens.CopyButtonTopSpacing))
        FilledTonalButton(
            onClick = onCopyReport,
            contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
            modifier = Modifier.testTag(BTN_COPY_BUILD_INFO_TAG)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_content_copy),
                contentDescription = null,
                modifier = Modifier.size(ButtonDefaults.IconSize)
            )
            Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
            Text(text = stringResource(id = R.string.build_info_copy))
        }
    }
}

/**
 * A row with a label and a value, consistent with the other settings rows.
 *
 * @param isIdentifier Whether to show the value in a monospace font, which makes characters such
 * as `0` and `O` easier to tell apart when a person reads or types the value.
 * @param wrapAtSeparators Whether long values may wrap after `/` and `:`.
 * @param copyText If not `null`, clicking the row copies this text.
 */
@Composable
private fun BuildInfoRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    isIdentifier: Boolean = false,
    wrapAtSeparators: Boolean = false,
    copyText: String? = null,
    onCopy: (label: String, text: String) -> Unit = { _, _ -> }
) {
    val copyActionLabel = stringResource(id = R.string.build_info_copy_value_action, label)
    ListItem(
        modifier = if (copyText != null) {
            modifier.clickable(onClickLabel = copyActionLabel) { onCopy(label, copyText) }
        } else {
            modifier
        },
        headlineContent = { Text(text = label) },
        supportingContent = {
            Text(
                text = if (wrapAtSeparators) value.withSeparatorBreaks() else value,
                fontFamily = if (isIdentifier) FontFamily.Monospace else null
            )
        },
        trailingContent = copyText?.let {
            {
                Icon(
                    painter = painterResource(id = R.drawable.ic_content_copy),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}

/** Returns the origin label and the build type label, separated by a middle dot. */
@Composable
private fun originAndBuildType(buildInfo: BuildInfo): String =
    listOf(buildInfo.identity.originLabel, buildTypeLabel(buildInfo.identity.buildTypeCode))
        .filter { it.isNotBlank() }
        .joinToString(separator = SUMMARY_SEPARATOR)

@Composable
private fun buildTypeLabel(buildTypeCode: String): String = when (buildTypeCode) {
    BuildTypeCodes.DEBUG -> stringResource(id = R.string.build_info_build_type_debug)
    BuildTypeCodes.RELEASE -> stringResource(id = R.string.build_info_build_type_release)
    else -> buildTypeCode
}

@Composable
private fun androidVersionText(device: DeviceInfo): String {
    val release = device.androidRelease.ifBlank { stringResource(id = R.string.build_info_unknown) }
    return if (device.securityPatch.isBlank()) {
        stringResource(id = R.string.build_info_android_version_value, release, device.sdkInt)
    } else {
        stringResource(
            id = R.string.build_info_android_version_value_with_patch,
            release,
            device.sdkInt,
            device.securityPatch
        )
    }
}

/** Adds zero-width spaces after `/` and `:` so that the text wraps at these separators. */
private fun String.withSeparatorBreaks(): String = replace("/", "/\u200B").replace(":", ":\u200B")

@Preview(name = "Light Mode")
@Preview(name = "Dark Mode", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun Preview_VersionSetting() {
    SettingsPreviewTheme {
        VersionSetting(buildInfo = PreviewBuildInfo.gitHubCi, onClick = {})
    }
}

/** Shows [BuildInfoPage] below its app bar, as it appears in the settings screen. */
@Composable
private fun BuildInfoPagePreview(buildInfo: BuildInfo) {
    val snackbarHostState = remember { SnackbarHostState() }
    Scaffold(
        topBar = {
            SettingsPageHeader(title = stringResource(id = R.string.build_info_title), navBack = {})
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        BuildInfoPage(
            buildInfo = buildInfo,
            snackbarHostState = snackbarHostState,
            modifier = Modifier.padding(innerPadding)
        )
    }
}

@Preview(name = "GitHub CI", heightDp = 1200)
@Composable
private fun Preview_BuildInfoPage_GitHubCi() {
    SettingsPreviewTheme {
        BuildInfoPagePreview(buildInfo = PreviewBuildInfo.gitHubCi)
    }
}

@Preview(name = "Local build with changes", heightDp = 1200)
@Composable
private fun Preview_BuildInfoPage_LocalWithChanges() {
    SettingsPreviewTheme {
        BuildInfoPagePreview(buildInfo = PreviewBuildInfo.localWithChanges)
    }
}

@Preview(name = "Local release build", heightDp = 1200)
@Preview(
    name = "Local release build, dark",
    heightDp = 1200,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun Preview_BuildInfoPage_LocalRelease() {
    SettingsPreviewTheme {
        BuildInfoPagePreview(buildInfo = PreviewBuildInfo.localRelease)
    }
}

@Preview(name = "Revision unknown", heightDp = 1200)
@Composable
private fun Preview_BuildInfoPage_RevisionUnknown() {
    SettingsPreviewTheme {
        BuildInfoPagePreview(buildInfo = PreviewBuildInfo.revisionUnknown)
    }
}
