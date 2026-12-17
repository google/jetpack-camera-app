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
package com.google.jetpackcamera.settings

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.core.buildinfo.BuildInfo
import com.google.jetpackcamera.core.buildinfo.BuildInfoFormatter
import com.google.jetpackcamera.settings.ui.BTN_COPY_BUILD_INFO_TAG
import com.google.jetpackcamera.settings.ui.BTN_OPEN_BUILD_INFO_TAG
import com.google.jetpackcamera.settings.ui.BuildInfoContent
import com.google.jetpackcamera.settings.ui.BuildInfoPage
import com.google.jetpackcamera.settings.ui.PreviewBuildInfo
import com.google.jetpackcamera.settings.ui.TEXT_BUILD_INFO_CANONICAL_ID_TAG
import com.google.jetpackcamera.settings.ui.TEXT_BUILD_INFO_VERSION_TAG
import com.google.jetpackcamera.settings.ui.TEXT_SETTING_APP_VERSION_TAG
import com.google.jetpackcamera.settings.ui.VersionSetting
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class BuildInfoComponentsTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val copied = mutableListOf<Pair<String, String>>()

    private fun setPageContent(buildInfo: BuildInfo) {
        composeTestRule.setContent {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                BuildInfoContent(
                    buildInfo = buildInfo,
                    onCopy = { label, text -> copied += label to text }
                )
            }
        }
    }

    @Test
    fun versionSetting_showsVersionOriginAndBuildType() {
        var clicked = false
        composeTestRule.setContent {
            VersionSetting(buildInfo = PreviewBuildInfo.gitHubCi, onClick = { clicked = true })
        }

        composeTestRule.onNodeWithTag(TEXT_SETTING_APP_VERSION_TAG, useUnmergedTree = true)
            .assertTextEquals("1.0.393 · GitHub CI · Debug")
        composeTestRule.onNodeWithTag(BTN_OPEN_BUILD_INFO_TAG)
            .assert(
                SemanticsMatcher("has the open action label") {
                    it.config.getOrNull(SemanticsActions.OnClick)?.label ==
                        "Open build information"
                }
            )
            .performClick()
        assertThat(clicked).isTrue()
    }

    @Test
    fun versionSetting_whileLoading_showsNoVersionAndIsNotClickable() {
        composeTestRule.setContent {
            VersionSetting(buildInfo = null, onClick = null)
        }

        composeTestRule.onNodeWithTag(TEXT_SETTING_APP_VERSION_TAG, useUnmergedTree = true)
            .assertDoesNotExist()
        composeTestRule.onNodeWithTag(BTN_OPEN_BUILD_INFO_TAG)
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
    }

    @Test
    fun versionSetting_withoutClickHandler_isNotClickable() {
        composeTestRule.setContent {
            VersionSetting(buildInfo = PreviewBuildInfo.gitHubCi, onClick = null)
        }

        composeTestRule.onNodeWithTag(BTN_OPEN_BUILD_INFO_TAG)
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
    }

    @Test
    fun content_showsSummaryAndSections() {
        setPageContent(PreviewBuildInfo.gitHubCi)

        composeTestRule.onNodeWithTag(TEXT_BUILD_INFO_VERSION_TAG).assertTextEquals("1.0.393")
        composeTestRule.onNodeWithTag(TEXT_BUILD_INFO_CANONICAL_ID_TAG)
            .assertTextEquals("1.0.393-GH-CI-run:12345678901-dbg")
        for (section in listOf("Build", "Source", "Libraries", "Device")) {
            composeTestRule.onNodeWithText(section)
                .performScrollTo()
                .assertIsDisplayed()
                .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        }
        composeTestRule.onNodeWithText("1215633f8d4c").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("1.7.0-SNAPSHOT (androidx.dev build 16438909)")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Google Pixel 9 Pro (caiman)").performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun copyButton_copiesReportText() {
        setPageContent(PreviewBuildInfo.gitHubCi)

        composeTestRule.onNodeWithTag(BTN_COPY_BUILD_INFO_TAG).performClick()

        assertThat(copied.single().second)
            .isEqualTo(BuildInfoFormatter.reportText(PreviewBuildInfo.gitHubCi))
    }

    @Test
    fun commitRow_copiesFullCommit() {
        setPageContent(PreviewBuildInfo.gitHubCi)

        composeTestRule.onNodeWithText("Commit").performScrollTo().performClick()

        assertThat(copied.single())
            .isEqualTo("Commit" to "1215633f8d4cc0264e70ceee5844432c022b0909")
    }

    @Test
    fun nonIdentifierRows_areNotClickable() {
        setPageContent(PreviewBuildInfo.gitHubCi)

        composeTestRule.onNodeWithText("Origin").performScrollTo()
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
        composeTestRule.onNodeWithText("Build type").performScrollTo()
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
    }

    @Test
    fun localChanges_areShownOnlyWhenPresent() {
        setPageContent(PreviewBuildInfo.localWithChanges)

        composeTestRule.onNodeWithText("Modified from upstream revision").performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun localChanges_areHiddenWhenAbsent() {
        setPageContent(PreviewBuildInfo.gitHubCi)

        composeTestRule.onNodeWithText("Source status").assertDoesNotExist()
        composeTestRule.onNodeWithText("Modified from upstream revision").assertDoesNotExist()
    }

    @Test
    fun pullRequestBuild_explainsMissingRevision() {
        val pullRequestBuild = PreviewBuildInfo.gitHubCi.let { buildInfo ->
            buildInfo.copy(
                identity = buildInfo.identity.copy(
                    versionName = "1.0.0-pr.691",
                    revisionNumber = null
                )
            )
        }
        setPageContent(pullRequestBuild)

        composeTestRule.onNodeWithText("None (pull request build)").performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Unknown (repository history unavailable)")
            .assertDoesNotExist()
    }

    @Test
    fun fingerprintRow_copiesFingerprintWithoutLineBreakOpportunities() {
        setPageContent(PreviewBuildInfo.gitHubCi)

        composeTestRule.onNodeWithText("Build fingerprint").performScrollTo().performClick()

        assertThat(copied.single()).isEqualTo(
            "Build fingerprint" to PreviewBuildInfo.gitHubCi.device.fingerprint
        )
        assertThat(copied.single().second).doesNotContain("\u200B")
    }

    @Test
    fun unknownRevision_isExplained() {
        setPageContent(PreviewBuildInfo.revisionUnknown)

        composeTestRule.onNodeWithText("Unknown (repository history unavailable)")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNode(hasText("Commit")).assertDoesNotExist()
    }

    @Test
    fun page_copyButtonWritesToClipboard() {
        composeTestRule.setContent {
            BuildInfoPage(
                buildInfo = PreviewBuildInfo.localRelease,
                snackbarHostState = remember { SnackbarHostState() }
            )
        }

        composeTestRule.onNodeWithTag(BTN_COPY_BUILD_INFO_TAG).performClick()
        composeTestRule.waitForIdle()

        val clipboard = ApplicationProvider.getApplicationContext<Context>()
            .getSystemService(ClipboardManager::class.java)
        assertThat(clipboard.primaryClip?.getItemAt(0)?.text?.toString())
            .isEqualTo(BuildInfoFormatter.reportText(PreviewBuildInfo.localRelease))
    }

    @Test
    fun originUnknown_explainsMissingValues() {
        setPageContent(PreviewBuildInfo.originUnknown)

        composeTestRule.onNodeWithText("Not provided by this build").assertIsDisplayed()
        composeTestRule.onNode(hasText("Revision") and hasText("Unknown"))
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNode(hasText("Commit")).assertDoesNotExist()
    }

    @Test
    @Config(sdk = [32])
    fun page_showsCopiedMessageBeforeAndroid13() {
        composeTestRule.setContent {
            val snackbarHostState = remember { SnackbarHostState() }
            Box {
                BuildInfoPage(
                    buildInfo = PreviewBuildInfo.localRelease,
                    snackbarHostState = snackbarHostState
                )
                SnackbarHost(hostState = snackbarHostState)
            }
        }

        composeTestRule.onNodeWithTag(BTN_COPY_BUILD_INFO_TAG).performClick()

        composeTestRule.onNodeWithText("Copied to clipboard").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [33])
    fun page_reliesOnSystemConfirmationFromAndroid13() {
        composeTestRule.setContent {
            val snackbarHostState = remember { SnackbarHostState() }
            Box {
                BuildInfoPage(
                    buildInfo = PreviewBuildInfo.localRelease,
                    snackbarHostState = snackbarHostState
                )
                SnackbarHost(hostState = snackbarHostState)
            }
        }

        composeTestRule.onNodeWithTag(BTN_COPY_BUILD_INFO_TAG).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Copied to clipboard").assertDoesNotExist()
    }
}
