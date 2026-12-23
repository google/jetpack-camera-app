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
package com.google.jetpackcamera.ui.components.capture

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.net.Uri
import android.util.Range
import android.view.Surface
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.core.camera.AudioStreamState
import com.google.jetpackcamera.core.camera.InitialRecordingSettings
import com.google.jetpackcamera.core.camera.VideoRecordingState
import com.google.jetpackcamera.model.AspectRatio
import com.google.jetpackcamera.model.CameraError
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.model.CaptureSubModeId
import com.google.jetpackcamera.model.DeviceRotation
import com.google.jetpackcamera.model.LensFacing
import com.google.jetpackcamera.model.LensToZoom
import com.google.jetpackcamera.model.MediaDescriptor
import com.google.jetpackcamera.ui.controller.testing.FakeCameraController
import com.google.jetpackcamera.ui.controller.testing.FakeCaptureController
import com.google.jetpackcamera.ui.controller.testing.FakeQuickSettingsController
import com.google.jetpackcamera.ui.controller.testing.FakeSnackBarController
import com.google.jetpackcamera.ui.controller.testing.FakeZoomController
import com.google.jetpackcamera.ui.controller.testing.sampleQuickSettingsUiState
import com.google.jetpackcamera.ui.uistate.DisableRationale
import com.google.jetpackcamera.ui.uistate.SingleSelectableUiState
import com.google.jetpackcamera.ui.uistate.SnackBarUiState
import com.google.jetpackcamera.ui.uistate.SnackbarData
import com.google.jetpackcamera.ui.uistate.capture.AspectRatioUiState
import com.google.jetpackcamera.ui.uistate.capture.CameraErrorUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonIconUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureChromeVisibility
import com.google.jetpackcamera.ui.uistate.capture.CaptureModeToggleUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureModeUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureSubModeIndicatorUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureSubModeOption
import com.google.jetpackcamera.ui.uistate.capture.CaptureSubModeUiState
import com.google.jetpackcamera.ui.uistate.capture.ElapsedTimeUiState
import com.google.jetpackcamera.ui.uistate.capture.FlashModeUiState
import com.google.jetpackcamera.ui.uistate.capture.FlipLensUiState
import com.google.jetpackcamera.ui.uistate.capture.HdrUiState
import com.google.jetpackcamera.ui.uistate.capture.ImageWellUiState
import com.google.jetpackcamera.ui.uistate.capture.ZoomUiState
import com.google.jetpackcamera.ui.uistate.capture.compound.PreviewDisplayUiState
import com.google.jetpackcamera.ui.uistate.capture.compound.QuickSettingsUiState
import java.util.LinkedList
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDisplay

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class CaptureScaffoldTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val availableQuickSettingsUiState = QuickSettingsUiState.Available(
        aspectRatioUiState = AspectRatioUiState.Unavailable,
        captureModeUiState = CaptureModeUiState.Unavailable,
        flashModeUiState = FlashModeUiState.Unavailable,
        flipLensUiState = FlipLensUiState.Unavailable,
        hdrUiState = HdrUiState.Unavailable
    )

    @Test
    fun captureScaffold_updatesCaptureButtonReactivelyWhenUiStateChanges() {
        var captureUiState by mutableStateOf(LOADING_CAPTURE_UI_STATE_SKELETON)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                CaptureScaffold(
                    captureUiState = { captureUiState },
                    surfaceRequest = null
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).assertIsNotEnabled()

        composeTestRule.runOnIdle {
            captureUiState = captureUiState.copy(
                captureButtonUiState = CaptureButtonUiState.Enabled.Idle(
                    captureMode = CaptureMode.STANDARD,
                    isEnabled = true
                )
            )
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).assertIsEnabled()
    }

    @Test
    fun captureScaffold_hidesCaptureModeToggleAndQuickSettingsWhenRecordingActive() {
        var captureUiState by mutableStateOf(
            LOADING_CAPTURE_UI_STATE_SKELETON.copy(
                captureModeToggleUiState = CaptureModeToggleUiState.Available(
                    selectedCaptureMode = CaptureMode.IMAGE_ONLY,
                    imageOnlyUiState = SingleSelectableUiState.SelectableUi(CaptureMode.IMAGE_ONLY),
                    videoOnlyUiState = SingleSelectableUiState.SelectableUi(CaptureMode.VIDEO_ONLY)
                ),
                quickSettingsUiState = availableQuickSettingsUiState
            )
        )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                CaptureScaffold(
                    captureUiState = { captureUiState },
                    surfaceRequest = null,
                    topStartContent = { slotModifier ->
                        if (!isRecording) {
                            Box(slotModifier.size(40.dp).testTag(TOP_START_BUTTON_TAG))
                        }
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(CAPTURE_MODE_TOGGLE_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(QUICK_SETTINGS_DROP_DOWN).assertIsDisplayed()
        composeTestRule.onNodeWithTag(TOP_START_BUTTON_TAG).assertIsDisplayed()

        composeTestRule.runOnIdle {
            captureUiState = captureUiState.copy(
                videoRecordingState = VideoRecordingState.Active.Recording(
                    maxDurationMillis = 0L,
                    audioStreamState = AudioStreamState.Active(0.0),
                    elapsedTimeNanos = 1_000_000_000L
                ),
                elapsedTimeUiState = ElapsedTimeUiState.Enabled(1_000_000_000L)
            )
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(CAPTURE_MODE_TOGGLE_BUTTON).assertDoesNotExist()
        composeTestRule.onNodeWithTag(QUICK_SETTINGS_DROP_DOWN).assertDoesNotExist()
        composeTestRule.onNodeWithTag(TOP_START_BUTTON_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(ELAPSED_TIME_TAG).assertIsDisplayed()
    }

    @Test
    fun captureScaffold_rendersComponentsAndSupportsCustomQuickSettingsSlot() {
        val quickSettingsController = FakeQuickSettingsController()
        val uiState = LOADING_CAPTURE_UI_STATE_SKELETON.copy(
            flipLensUiState = FlipLensUiState.Available(
                selectedLensFacing = LensFacing.BACK,
                availableLensFacings = listOf(
                    SingleSelectableUiState.SelectableUi(LensFacing.BACK),
                    SingleSelectableUiState.SelectableUi(LensFacing.FRONT)
                )
            ),
            quickSettingsUiState = availableQuickSettingsUiState
        )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                val scaffoldState = rememberCaptureScaffoldState(
                    isInitiallyExpanded = true
                )
                CaptureScaffold(
                    captureUiState = { uiState },
                    surfaceRequest = null,
                    state = scaffoldState,
                    quickSettingsController = quickSettingsController,
                    quickSettings = { slotModifier ->
                        CaptureScaffoldDefaults.QuickSettings(
                            uiState = uiState.quickSettingsUiState,
                            controller = quickSettingsController,
                            onNavigateToSettings = {},
                            modifier = slotModifier,
                            showMoreSettingsButton = false
                        )
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(FLIP_CAMERA_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(QUICK_SETTINGS_BOTTOM_SHEET).assertIsDisplayed()
        composeTestRule.onNodeWithTag(SETTINGS_BUTTON).assertDoesNotExist()
    }

    @Test
    fun captureScaffold_rendersTestableSnackbarWhenSnackBarQueueIsNonEmpty() {
        val snackBarController = FakeSnackBarController()
        val snackBarQueue = LinkedList(
            listOf(
                SnackbarData(
                    cookie = "test-cookie",
                    stringResource = R.string.camera_error_dialog_ok,
                    withDismissAction = true
                )
            )
        )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                CaptureScaffold(
                    captureUiState = { LOADING_CAPTURE_UI_STATE_SKELETON },
                    surfaceRequest = null,
                    snackBarUiState = SnackBarUiState.Enabled(snackBarQueue),
                    snackBarController = snackBarController
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(SNACKBAR_NODE_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithText("OK").assertIsDisplayed()
    }

    @Test
    fun captureScaffold_omitsImageWellByDefault_andRendersWhenProvided() {
        val thumbnail = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        val imageWellContent = ImageWellUiState.Content(
            mediaDescriptor = MediaDescriptor.Content.Image(
                uri = Uri.EMPTY,
                thumbnail = thumbnail
            )
        )
        val uiState = LOADING_CAPTURE_UI_STATE_SKELETON.copy(
            imageWellUiState = imageWellContent
        )
        var showImageWell by mutableStateOf(false)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                CaptureScaffold(
                    captureUiState = { uiState },
                    surfaceRequest = null,
                    imageWell = if (showImageWell) {
                        { imageWellModifier ->
                            CaptureScaffoldDefaults.ImageWell(
                                uiState = uiState.imageWellUiState,
                                onClick = {},
                                modifier = imageWellModifier
                            )
                        }
                    } else {
                        null
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(IMAGE_WELL_TAG).assertDoesNotExist()

        composeTestRule.runOnIdle { showImageWell = true }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(IMAGE_WELL_TAG).assertIsDisplayed()
    }

    @Test
    fun captureScaffold_hidesControlsWhenControlsVisibleFalse() {
        var controlsVisible by mutableStateOf(true)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                CaptureScaffold(
                    captureUiState = { LOADING_CAPTURE_UI_STATE_SKELETON },
                    surfaceRequest = null,
                    controlsVisible = controlsVisible
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).assertIsDisplayed()

        composeTestRule.runOnIdle { controlsVisible = false }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).assertDoesNotExist()
        composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).assertIsDisplayed()
    }

    @Test
    fun captureScaffold_errorDialogBlocksPreviewAndSupportsCustomErrorStrings() {
        var dismissed = false
        val uiState = LOADING_CAPTURE_UI_STATE_SKELETON.copy(
            cameraErrorUiState = CameraErrorUiState.Showing(
                error = CameraError.CameraInUse,
                blocksPreview = true
            )
        )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                CaptureScaffold(
                    captureUiState = { uiState },
                    surfaceRequest = null,
                    errorDialog = { error, onDismiss ->
                        CaptureScaffoldDefaults.ErrorDialog(
                            error = error,
                            onDismiss = {
                                onDismiss()
                                dismissed = true
                            },
                            strings = {
                                CameraErrorStrings(
                                    title = "Custom Error Title",
                                    body = "Custom Error Body",
                                    confirmButtonText = "Confirm"
                                )
                            }
                        )
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).assertDoesNotExist()
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).assertDoesNotExist()
        composeTestRule.onNodeWithTag(CAMERA_ERROR_DIALOG_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(CAMERA_ERROR_DIALOG_TITLE_TAG)
            .assertTextEquals("Custom Error Title")
        composeTestRule.onNodeWithTag(CAMERA_ERROR_DIALOG_BODY_TAG)
            .assertTextEquals("Custom Error Body")

        composeTestRule.onNodeWithTag(CAMERA_ERROR_DIALOG_CONFIRM_BUTTON_TAG).performClick()
        assertThat(dismissed).isTrue()
    }

    @Test
    fun captureScaffold_whenErrorDialogIsNull_hidesPreviewAndControlsWithoutShowingDialog() {
        val uiState = LOADING_CAPTURE_UI_STATE_SKELETON.copy(
            cameraErrorUiState = CameraErrorUiState.Showing(
                error = CameraError.CameraInUse,
                blocksPreview = true
            )
        )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                CaptureScaffold(
                    captureUiState = { uiState },
                    surfaceRequest = null,
                    errorDialog = null
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).assertDoesNotExist()
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).assertDoesNotExist()
        composeTestRule.onNodeWithTag(CAMERA_ERROR_DIALOG_TAG).assertDoesNotExist()
    }

    @Test
    fun captureScaffold_quickSettingsButton_togglesQuickSettingsStateAndBottomSheet() {
        val quickSettingsController = FakeQuickSettingsController()
        val uiState = LOADING_CAPTURE_UI_STATE_SKELETON.copy(
            quickSettingsUiState = availableQuickSettingsUiState
        )
        lateinit var scaffoldState: CaptureScaffoldState

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                scaffoldState = rememberCaptureScaffoldState()
                CaptureScaffold(
                    captureUiState = { uiState },
                    surfaceRequest = null,
                    state = scaffoldState,
                    quickSettingsController = quickSettingsController
                )
            }
        }
        composeTestRule.waitForIdle()

        assertThat(scaffoldState.isQuickSettingsOpen).isFalse()

        composeTestRule.onNodeWithTag(QUICK_SETTINGS_DROP_DOWN).performClick()
        composeTestRule.waitForIdle()

        assertThat(scaffoldState.isQuickSettingsOpen).isTrue()
        composeTestRule.onNodeWithTag(QUICK_SETTINGS_BOTTOM_SHEET).assertIsDisplayed()

        composeTestRule.onNodeWithTag(QUICK_SETTINGS_DROP_DOWN)
            .performSemanticsAction(SemanticsActions.OnClick)
        composeTestRule.waitForIdle()

        assertThat(scaffoldState.isQuickSettingsOpen).isFalse()
    }

    @Test
    fun captureScaffold_hiddenChrome_removesControlsUntilShownAgain() {
        var captureUiState by mutableStateOf(
            LOADING_CAPTURE_UI_STATE_SKELETON.copy(
                quickSettingsUiState = availableQuickSettingsUiState
            )
        )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                CaptureScaffold(
                    captureUiState = { captureUiState },
                    surfaceRequest = null,
                    topStartContent = { slotModifier ->
                        Box(slotModifier.size(40.dp).testTag(TOP_START_BUTTON_TAG))
                    }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(QUICK_SETTINGS_DROP_DOWN).assertIsDisplayed()
        composeTestRule.onNodeWithTag(TOP_START_BUTTON_TAG).assertIsDisplayed()

        composeTestRule.runOnIdle {
            captureUiState = captureUiState.copy(
                chromeVisibility = CaptureChromeVisibility.Hidden
            )
        }
        composeTestRule.waitForIdle()

        // Hidden controls leave the semantics tree at once.
        composeTestRule.onNodeWithTag(QUICK_SETTINGS_DROP_DOWN).assertDoesNotExist()
        composeTestRule.onNodeWithTag(TOP_START_BUTTON_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).assertIsDisplayed()

        composeTestRule.runOnIdle {
            captureUiState = captureUiState.copy(chromeVisibility = CaptureChromeVisibility())
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(QUICK_SETTINGS_DROP_DOWN).assertIsDisplayed()
        composeTestRule.onNodeWithTag(TOP_START_BUTTON_TAG).assertIsDisplayed()
    }

    @Test
    fun captureScaffold_hostContentKeptVisible_hidesOnlyOtherControls() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                CaptureScaffold(
                    captureUiState = {
                        LOADING_CAPTURE_UI_STATE_SKELETON.copy(
                            quickSettingsUiState = availableQuickSettingsUiState,
                            chromeVisibility = CaptureChromeVisibility.Hidden.copy(
                                isHostContentVisible = true
                            )
                        )
                    },
                    surfaceRequest = null,
                    topStartContent = { slotModifier ->
                        Box(slotModifier.size(40.dp).testTag(TOP_START_BUTTON_TAG))
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(TOP_START_BUTTON_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(QUICK_SETTINGS_DROP_DOWN).assertDoesNotExist()
    }

    @Test
    fun captureScaffold_hiddenChrome_releasesAndBlocksKeyboardFocus() {
        var captureUiState by mutableStateOf(LOADING_CAPTURE_UI_STATE_SKELETON)
        val hostRequester = FocusRequester()
        var isHostContentFocused = false
        lateinit var focusManager: FocusManager

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                focusManager = LocalFocusManager.current
                CaptureScaffold(
                    captureUiState = { captureUiState },
                    surfaceRequest = null,
                    topStartContent = { slotModifier ->
                        Box(
                            slotModifier
                                .size(40.dp)
                                .testTag(TOP_START_BUTTON_TAG)
                                .onFocusChanged { isHostContentFocused = it.isFocused }
                                .focusRequester(hostRequester)
                                .focusable()
                        )
                    }
                )
            }
        }
        composeTestRule.runOnIdle { hostRequester.requestFocus() }
        composeTestRule.onNodeWithTag(TOP_START_BUTTON_TAG).assertIsFocused()

        composeTestRule.runOnIdle {
            captureUiState = captureUiState.copy(chromeVisibility = CaptureChromeVisibility.Hidden)
        }
        composeTestRule.waitForIdle()

        composeTestRule.runOnIdle {
            assertThat(isHostContentFocused).isFalse()
            assertThat(hostRequester.requestFocus()).isFalse()
        }
        repeat(4) {
            composeTestRule.runOnIdle { focusManager.moveFocus(FocusDirection.Next) }
            composeTestRule.runOnIdle { assertThat(isHostContentFocused).isFalse() }
        }
    }

    @Test
    fun captureScaffold_chromeShownAgain_waitsBeforeRestoringControls() {
        var captureUiState by mutableStateOf(
            LOADING_CAPTURE_UI_STATE_SKELETON.copy(
                quickSettingsUiState = availableQuickSettingsUiState,
                chromeVisibility = CaptureChromeVisibility.Hidden
            )
        )
        composeTestRule.setContent {
            CaptureScaffold(captureUiState = { captureUiState }, surfaceRequest = null)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(QUICK_SETTINGS_DROP_DOWN).assertDoesNotExist()

        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.runOnIdle {
            captureUiState = captureUiState.copy(chromeVisibility = CaptureChromeVisibility())
        }
        composeTestRule.mainClock.advanceTimeBy(CHROME_FADE_IN_DELAY_MS - 100)

        // Controls stay hidden, and out of the semantics tree, until the delay has passed.
        composeTestRule.onNodeWithTag(QUICK_SETTINGS_DROP_DOWN).assertDoesNotExist()

        composeTestRule.mainClock.advanceTimeUntil(timeoutMillis = CHROME_FADE_IN_DELAY_MS * 4) {
            composeTestRule.onAllNodesWithTag(QUICK_SETTINGS_DROP_DOWN)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    @Test
    fun captureScaffold_quickSettingsButtonDisabled_closesQuickSettingsAndDisablesButton() {
        var captureUiState by mutableStateOf(
            LOADING_CAPTURE_UI_STATE_SKELETON.copy(
                quickSettingsUiState = availableQuickSettingsUiState
            )
        )
        lateinit var scaffoldState: CaptureScaffoldState

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                scaffoldState = rememberCaptureScaffoldState(isInitiallyExpanded = true)
                CaptureScaffold(
                    captureUiState = { captureUiState },
                    surfaceRequest = null,
                    state = scaffoldState,
                    quickSettingsController = FakeQuickSettingsController()
                )
            }
        }
        composeTestRule.waitForIdle()
        assertThat(scaffoldState.isQuickSettingsOpen).isTrue()

        composeTestRule.runOnIdle {
            captureUiState = captureUiState.copy(isQuickSettingsButtonEnabled = false)
        }
        composeTestRule.waitForIdle()

        assertThat(scaffoldState.isQuickSettingsOpen).isFalse()
        composeTestRule.onNodeWithTag(QUICK_SETTINGS_DROP_DOWN).assertIsNotEnabled()
    }

    @Test
    fun captureScaffold_flipLensDisabled_ignoresFlipButton() {
        val requestedLenses = mutableListOf<LensFacing>()
        val quickSettingsController = FakeQuickSettingsController(
            setLensFacingAction = { requestedLenses.add(it) }
        )
        val availableFlipLens = FlipLensUiState.Available(
            selectedLensFacing = LensFacing.BACK,
            availableLensFacings = listOf(
                SingleSelectableUiState.SelectableUi(LensFacing.FRONT),
                SingleSelectableUiState.SelectableUi(LensFacing.BACK)
            ),
            isEnabled = false
        )
        val uiState = LOADING_CAPTURE_UI_STATE_SKELETON.copy(flipLensUiState = availableFlipLens)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                CaptureScaffold(
                    captureUiState = { uiState },
                    surfaceRequest = null,
                    quickSettingsController = quickSettingsController
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(FLIP_CAMERA_BUTTON)
            .assertIsNotEnabled()
            .performTouchInput { click() }
        composeTestRule.waitForIdle()

        assertThat(requestedLenses).isEmpty()
    }

    @Test
    fun captureScaffold_captureModeToggleDisabled_ignoresTapsWithoutShowingRationale() {
        val snackBars = mutableListOf<SnackbarData>()
        val requestedModes = mutableListOf<CaptureMode>()
        val unrelatedRationale = object : DisableRationale {
            override val reasonTextResId: Int = 0
        }
        val uiState = LOADING_CAPTURE_UI_STATE_SKELETON.copy(
            captureModeToggleUiState = CaptureModeToggleUiState.Available(
                selectedCaptureMode = CaptureMode.IMAGE_ONLY,
                imageOnlyUiState = SingleSelectableUiState.SelectableUi(CaptureMode.IMAGE_ONLY),
                videoOnlyUiState = SingleSelectableUiState.Disabled(
                    CaptureMode.VIDEO_ONLY,
                    unrelatedRationale
                ),
                isEnabled = false
            )
        )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                CaptureScaffold(
                    captureUiState = { uiState },
                    surfaceRequest = null,
                    quickSettingsController = FakeQuickSettingsController(
                        setCaptureModeAction = { requestedModes.add(it) }
                    ),
                    snackBarController = FakeSnackBarController(
                        addSnackBarDataAction = { snackBars.add(it) }
                    )
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(CAPTURE_MODE_TOGGLE_BUTTON)
            .assertIsNotEnabled()
            .performTouchInput { click() }
        composeTestRule.waitForIdle()

        assertThat(requestedModes).isEmpty()
        assertThat(snackBars).isEmpty()
    }

    @Test
    fun captureScaffoldState_isModeAgnosticWithoutMountedBottomSheet() {
        val state = CaptureScaffoldState(isInitiallyExpanded = false)
        assertThat(state.isQuickSettingsOpen).isFalse()

        state.showQuickSettings()
        assertThat(state.isQuickSettingsOpen).isTrue()

        state.toggleQuickSettings()
        assertThat(state.isQuickSettingsOpen).isFalse()

        state.toggleQuickSettings()
        assertThat(state.isQuickSettingsOpen).isTrue()

        val restored = CaptureScaffoldState.Saver.restore(true)
        assertThat(restored?.isQuickSettingsOpen).isTrue()

        state.dismissQuickSettings()
        assertThat(state.isQuickSettingsOpen).isFalse()
    }

    @Test
    fun captureScaffold_restoresInitialRecordingSettingsAfterRecordingCompletesAcrossTicks() {
        val restoredAudioEnabled = mutableListOf<Boolean>()
        val restoredLensFacings = mutableListOf<LensFacing>()
        val restoredZooms = mutableMapOf<LensToZoom, Float>()

        val captureController = FakeCaptureController(
            setAudioEnabledAction = { restoredAudioEnabled += it }
        )
        val quickSettingsController = FakeQuickSettingsController(
            setLensFacingAction = { restoredLensFacings += it }
        )
        val zoomController = FakeZoomController(
            setZoomRatioAction = { zoomRatio ->
                restoredZooms[zoomRatio.changeType.lensToZoom] = zoomRatio.changeType.value
            }
        )

        var captureUiState by mutableStateOf(
            LOADING_CAPTURE_UI_STATE_SKELETON.copy(
                zoomUiState = ZoomUiState.Enabled(primaryZoomRange = Range(1f, 5f))
            )
        )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                CaptureScaffold(
                    captureUiState = { captureUiState },
                    surfaceRequest = null,
                    captureController = captureController,
                    quickSettingsController = quickSettingsController,
                    zoomController = zoomController
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.runOnIdle {
            captureUiState = captureUiState.copy(
                videoRecordingState = VideoRecordingState.Starting(
                    initialRecordingSettings = InitialRecordingSettings(
                        isAudioEnabled = true,
                        lensFacing = LensFacing.FRONT,
                        zoomRatios = mapOf(
                            LensFacing.FRONT to 1.5f,
                            LensFacing.BACK to 2.5f
                        )
                    )
                )
            )
        }
        composeTestRule.waitForIdle()

        // Multiple active recording ticks (elapsed time + audio amplitude updates) must not clear
        // or prematurely restore the saved initial settings.
        composeTestRule.runOnIdle {
            captureUiState = captureUiState.copy(
                videoRecordingState = VideoRecordingState.Active.Recording(
                    maxDurationMillis = 0L,
                    audioStreamState = AudioStreamState.Active(0.2),
                    elapsedTimeNanos = 1_000_000_000L
                )
            )
        }
        composeTestRule.waitForIdle()

        composeTestRule.runOnIdle {
            captureUiState = captureUiState.copy(
                videoRecordingState = VideoRecordingState.Active.Recording(
                    maxDurationMillis = 0L,
                    audioStreamState = AudioStreamState.Active(0.8),
                    elapsedTimeNanos = 2_000_000_000L
                )
            )
        }
        composeTestRule.waitForIdle()

        assertThat(restoredAudioEnabled).isEmpty()
        assertThat(restoredLensFacings).isEmpty()
        assertThat(restoredZooms).isEmpty()

        composeTestRule.runOnIdle {
            captureUiState = captureUiState.copy(
                videoRecordingState = VideoRecordingState.Inactive()
            )
        }
        composeTestRule.waitForIdle()

        assertThat(restoredAudioEnabled).containsExactly(true)
        assertThat(restoredLensFacings).containsExactly(LensFacing.FRONT)
        assertThat(restoredZooms[LensToZoom.PRIMARY]).isEqualTo(1.5f)
        assertThat(restoredZooms[LensToZoom.SECONDARY]).isEqualTo(2.5f)
    }

    @Test
    fun cameraSessionEffect_startsAndStopsCameraWhenEnabledChanges() {
        var startCount = 0
        var stopCount = 0
        var sessionStartedCalls = 0
        var sessionStoppedCalls = 0
        val cameraController = FakeCameraController(
            startCameraAction = { startCount++ },
            stopCameraAction = { stopCount++ }
        )
        var enabled by mutableStateOf(false)

        composeTestRule.setContent {
            CameraSessionEffect(
                cameraController = cameraController,
                enabled = enabled,
                onSessionStarted = { sessionStartedCalls++ },
                onSessionStopped = { sessionStoppedCalls++ }
            )
        }
        composeTestRule.waitForIdle()

        assertThat(startCount).isEqualTo(0)
        assertThat(sessionStartedCalls).isEqualTo(0)
        assertThat(stopCount).isEqualTo(0)

        composeTestRule.runOnIdle { enabled = true }
        composeTestRule.waitForIdle()

        assertThat(startCount).isEqualTo(1)
        assertThat(sessionStartedCalls).isEqualTo(1)
        assertThat(stopCount).isEqualTo(0)

        composeTestRule.runOnIdle { enabled = false }
        composeTestRule.waitForIdle()

        assertThat(stopCount).isEqualTo(1)
        assertThat(sessionStoppedCalls).isEqualTo(1)
    }

    @Test
    fun cameraSessionEffect_restartsOnLifecycleStopAndStart_andForwardsRotation() {
        var startCount = 0
        var stopCount = 0
        var sessionStartedCalls = 0
        var sessionStoppedCalls = 0
        val reportedRotations = mutableListOf<DeviceRotation>()
        val cameraController = FakeCameraController(
            startCameraAction = { startCount++ },
            stopCameraAction = { stopCount++ },
            setDisplayRotationAction = { reportedRotations += it }
        )
        val lifecycleOwner = object : LifecycleOwner {
            val registry = LifecycleRegistry(this)
            override val lifecycle: Lifecycle = registry
        }
        lifecycleOwner.registry.currentState = Lifecycle.State.STARTED

        val shadowDisplay = shadowOf(ShadowDisplay.getDefaultDisplay())
        shadowDisplay.setRotation(Surface.ROTATION_0)
        try {
            composeTestRule.setContent {
                CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                    CameraSessionEffect(
                        cameraController = cameraController,
                        enabled = true,
                        onSessionStarted = { sessionStartedCalls++ },
                        onSessionStopped = { sessionStoppedCalls++ }
                    )
                }
            }
            composeTestRule.waitForIdle()

            assertThat(startCount).isEqualTo(1)
            assertThat(sessionStartedCalls).isEqualTo(1)
            assertThat(stopCount).isEqualTo(0)
            assertThat(reportedRotations).containsExactly(DeviceRotation.Natural)

            composeTestRule.runOnIdle {
                lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            }
            composeTestRule.waitForIdle()

            assertThat(stopCount).isEqualTo(1)
            assertThat(sessionStoppedCalls).isEqualTo(1)

            // Rotate the display while stopped; restarting must seed from the new display rotation.
            shadowDisplay.setRotation(Surface.ROTATION_270)
            composeTestRule.runOnIdle {
                lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            }
            composeTestRule.waitForIdle()

            assertThat(startCount).isEqualTo(2)
            assertThat(sessionStartedCalls).isEqualTo(2)
            assertThat(reportedRotations.last()).isEqualTo(DeviceRotation.Rotated90)
        } finally {
            shadowDisplay.setRotation(Surface.ROTATION_0)
        }
    }

    @Test
    fun cameraSessionEffect_whileRecording_locksOrientation_andRestoresPreviousOrientation() {
        var isRecording by mutableStateOf(false)
        var hostActivity: Activity? = null
        val cameraController = FakeCameraController()

        composeTestRule.setContent {
            val activity = LocalActivity.current
            if (hostActivity == null && activity != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                hostActivity = activity
            }
            CameraSessionEffect(
                cameraController = cameraController,
                enabled = true,
                isRecording = isRecording
            )
        }
        composeTestRule.waitForIdle()

        val activity = checkNotNull(hostActivity)
        assertThat(activity.requestedOrientation)
            .isEqualTo(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)

        composeTestRule.runOnIdle { isRecording = true }
        composeTestRule.waitForIdle()
        assertThat(activity.requestedOrientation)
            .isEqualTo(ActivityInfo.SCREEN_ORIENTATION_LOCKED)

        // External host activities retain their own requestedOrientation when recording ends.
        composeTestRule.runOnIdle { isRecording = false }
        composeTestRule.waitForIdle()
        assertThat(activity.requestedOrientation)
            .isEqualTo(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
    }

    @Test
    fun cameraSessionEffect_whileRecording_holdsRotationUpdatesAndFlushesLatestWhenStopped() {
        var isRecording by mutableStateOf(false)
        val orientationFlow = MutableStateFlow(DeviceRotation.Natural)
        val forwardedRotations = mutableListOf<DeviceRotation>()
        val callbackRotations = mutableListOf<DeviceRotation>()
        val cameraController = FakeCameraController(
            setDisplayRotationAction = { forwardedRotations += it }
        )

        composeTestRule.setContent {
            CameraSessionEffect(
                cameraController = cameraController,
                enabled = true,
                orientationFlow = orientationFlow,
                isRecording = isRecording,
                onDeviceRotationChanged = { callbackRotations += it }
            )
        }
        composeTestRule.waitForIdle()

        composeTestRule.runOnIdle { orientationFlow.value = DeviceRotation.Rotated90 }
        composeTestRule.waitForIdle()
        assertThat(forwardedRotations)
            .containsExactly(DeviceRotation.Natural, DeviceRotation.Rotated90)
            .inOrder()

        // Rotation changes during recording are held rather than forwarded.
        composeTestRule.runOnIdle { isRecording = true }
        composeTestRule.waitForIdle()
        composeTestRule.runOnIdle { orientationFlow.value = DeviceRotation.Rotated180 }
        composeTestRule.waitForIdle()
        composeTestRule.runOnIdle { orientationFlow.value = DeviceRotation.Rotated270 }
        composeTestRule.waitForIdle()
        assertThat(forwardedRotations)
            .containsExactly(DeviceRotation.Natural, DeviceRotation.Rotated90)
            .inOrder()

        // Only the latest held rotation is forwarded once recording stops.
        composeTestRule.runOnIdle { isRecording = false }
        composeTestRule.waitForIdle()
        assertThat(forwardedRotations)
            .containsExactly(
                DeviceRotation.Natural,
                DeviceRotation.Rotated90,
                DeviceRotation.Rotated270
            )
            .inOrder()

        // Updates resume forwarding immediately after recording.
        composeTestRule.runOnIdle { orientationFlow.value = DeviceRotation.Natural }
        composeTestRule.waitForIdle()
        val expected = listOf(
            DeviceRotation.Natural,
            DeviceRotation.Rotated90,
            DeviceRotation.Rotated270,
            DeviceRotation.Natural
        )
        assertThat(forwardedRotations).containsExactlyElementsIn(expected).inOrder()
        assertThat(callbackRotations).containsExactlyElementsIn(expected).inOrder()
    }

    @Test
    fun cameraSessionEffect_whenRecordingStopsWhileStopped_doesNotFlushUntilRestarted() {
        var isRecording by mutableStateOf(false)
        val orientationFlow = MutableStateFlow(DeviceRotation.Natural)
        val forwardedRotations = mutableListOf<DeviceRotation>()
        val cameraController = FakeCameraController(
            setDisplayRotationAction = { forwardedRotations += it }
        )
        val lifecycleOwner = object : LifecycleOwner {
            val registry = LifecycleRegistry(this)
            override val lifecycle: Lifecycle = registry
        }
        lifecycleOwner.registry.currentState = Lifecycle.State.STARTED

        composeTestRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                CameraSessionEffect(
                    cameraController = cameraController,
                    enabled = true,
                    orientationFlow = orientationFlow,
                    isRecording = isRecording
                )
            }
        }
        composeTestRule.waitForIdle()
        assertThat(forwardedRotations).containsExactly(DeviceRotation.Natural)

        composeTestRule.runOnIdle { isRecording = true }
        composeTestRule.waitForIdle()
        composeTestRule.runOnIdle { orientationFlow.value = DeviceRotation.Rotated270 }
        composeTestRule.waitForIdle()

        // Ending recording after the lifecycle stops must not forward a rotation to a stopped camera.
        composeTestRule.runOnIdle {
            lifecycleOwner.registry.currentState = Lifecycle.State.CREATED
            isRecording = false
        }
        composeTestRule.waitForIdle()
        assertThat(forwardedRotations).containsExactly(DeviceRotation.Natural)

        // Resuming the lifecycle resumes collection and forwards the current orientation.
        composeTestRule.runOnIdle {
            lifecycleOwner.registry.currentState = Lifecycle.State.STARTED
        }
        composeTestRule.waitForIdle()
        assertThat(forwardedRotations)
            .containsExactly(DeviceRotation.Natural, DeviceRotation.Rotated270)
            .inOrder()
    }

    @Test
    fun cameraSessionEffect_deliversWindowRotationBeforeStartCameraAndContinuesWhileRecording() {
        var isRecording by mutableStateOf(false)
        var windowRotation by mutableStateOf(DeviceRotation.Rotated90)
        val events = mutableListOf<String>()
        val deliveredWindowRotations = mutableListOf<DeviceRotation>()
        val cameraController = FakeCameraController(
            startCameraAction = { events += "startCamera" },
            setWindowRotationAction = {
                events += "setWindowRotation:$it"
                deliveredWindowRotations += it
            }
        )

        composeTestRule.setContent {
            CameraSessionEffect(
                cameraController = cameraController,
                enabled = true,
                isRecording = isRecording,
                windowRotation = windowRotation
            )
        }
        composeTestRule.waitForIdle()
        assertThat(events)
            .containsExactly("setWindowRotation:Rotated90", "startCamera")
            .inOrder()
        assertThat(deliveredWindowRotations).containsExactly(DeviceRotation.Rotated90)

        composeTestRule.runOnIdle { windowRotation = DeviceRotation.Natural }
        composeTestRule.waitForIdle()
        assertThat(deliveredWindowRotations)
            .containsExactly(DeviceRotation.Rotated90, DeviceRotation.Natural)
            .inOrder()

        // While recording, window rotation still updates immediately so the preview stays aligned
        // if the OS rotates a multi-window or large-screen window mid-recording.
        composeTestRule.runOnIdle { isRecording = true }
        composeTestRule.waitForIdle()
        composeTestRule.runOnIdle { windowRotation = DeviceRotation.Rotated270 }
        composeTestRule.waitForIdle()
        assertThat(deliveredWindowRotations)
            .containsExactly(
                DeviceRotation.Rotated90,
                DeviceRotation.Natural,
                DeviceRotation.Rotated270
            )
            .inOrder()

        // Ending recording does not re-emit the already-delivered window rotation.
        composeTestRule.runOnIdle { isRecording = false }
        composeTestRule.waitForIdle()
        assertThat(deliveredWindowRotations)
            .containsExactly(
                DeviceRotation.Rotated90,
                DeviceRotation.Natural,
                DeviceRotation.Rotated270
            )
            .inOrder()
    }

    @Test
    fun cameraSessionEffect_windowRotationUpdates_skipRestartAndPauseWhenStopped() {
        var windowRotation by mutableStateOf(DeviceRotation.Natural)
        val events = mutableListOf<String>()
        val deliveredDisplayRotations = mutableListOf<DeviceRotation>()
        val deliveredWindowRotations = mutableListOf<DeviceRotation>()
        val cameraController = FakeCameraController(
            startCameraAction = { events += "startCamera" },
            setDisplayRotationAction = { deliveredDisplayRotations += it },
            setWindowRotationAction = {
                events += "setWindowRotation:$it"
                deliveredWindowRotations += it
            }
        )
        val lifecycleOwner = object : LifecycleOwner {
            val registry = LifecycleRegistry(this)
            override val lifecycle: Lifecycle = registry
        }
        lifecycleOwner.registry.currentState = Lifecycle.State.STARTED

        composeTestRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                CameraSessionEffect(
                    cameraController = cameraController,
                    enabled = true,
                    windowRotation = windowRotation
                )
            }
        }
        composeTestRule.waitForIdle()
        val initialDisplayDeliveries = deliveredDisplayRotations.size
        assertThat(initialDisplayDeliveries).isEqualTo(1)
        assertThat(deliveredWindowRotations).containsExactly(DeviceRotation.Natural)

        // Updating windowRotation while STARTED delivers via snapshotFlow without restarting
        // repeatOnLifecycle or re-emitting debouncedOrientationFlow.
        composeTestRule.runOnIdle { windowRotation = DeviceRotation.Rotated90 }
        composeTestRule.waitForIdle()
        assertThat(deliveredWindowRotations)
            .containsExactly(DeviceRotation.Natural, DeviceRotation.Rotated90)
            .inOrder()
        assertThat(deliveredDisplayRotations).hasSize(initialDisplayDeliveries)

        // While STOPPED, windowRotation updates are not delivered until ON_START, where the latest
        // rotation is seeded before startCamera().
        composeTestRule.runOnIdle {
            lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            windowRotation = DeviceRotation.Rotated270
        }
        composeTestRule.waitForIdle()
        assertThat(deliveredWindowRotations)
            .containsExactly(DeviceRotation.Natural, DeviceRotation.Rotated90)
            .inOrder()

        events.clear()
        composeTestRule.runOnIdle {
            lifecycleOwner.registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        }
        composeTestRule.waitForIdle()
        assertThat(events)
            .containsExactly("setWindowRotation:Rotated270", "startCamera")
            .inOrder()
        assertThat(deliveredWindowRotations)
            .containsExactly(
                DeviceRotation.Natural,
                DeviceRotation.Rotated90,
                DeviceRotation.Rotated270
            )
            .inOrder()
    }

    @Test
    @Config(qualifiers = "sw800dp-w800dp-h1280dp")
    fun cameraSessionEffect_whileRecording_invokesHostUnlockCallbackWhenProvided() {
        var isRecording by mutableStateOf(false)
        var hostActivity: Activity? = null
        val cameraController = FakeCameraController()

        composeTestRule.setContent {
            val activity = LocalActivity.current
            if (hostActivity == null && activity != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_NOSENSOR
                hostActivity = activity
            }
            CompositionLocalProvider(
                LocalRestoreRequestedOrientation provides { targetActivity ->
                    targetActivity.requestedOrientation =
                        ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
            ) {
                CameraSessionEffect(
                    cameraController = cameraController,
                    enabled = true,
                    isRecording = isRecording
                )
            }
        }
        composeTestRule.waitForIdle()

        val activity = checkNotNull(hostActivity)
        assertThat(activity.requestedOrientation)
            .isEqualTo(ActivityInfo.SCREEN_ORIENTATION_NOSENSOR)

        composeTestRule.runOnIdle { isRecording = true }
        composeTestRule.waitForIdle()
        assertThat(activity.requestedOrientation)
            .isEqualTo(ActivityInfo.SCREEN_ORIENTATION_LOCKED)

        // Host posture restore callback overrides the pre-recording orientation after unlocking.
        composeTestRule.runOnIdle { isRecording = false }
        composeTestRule.waitForIdle()
        assertThat(activity.requestedOrientation)
            .isEqualTo(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)
    }

    @Test
    fun cameraSessionEffect_inMultiWindowMode_doesNotLockOrientationAndUnlocksOnEntry() {
        var isRecording by mutableStateOf(false)
        var hostActivity: ComponentActivity? = null
        val cameraController = FakeCameraController()

        composeTestRule.setContent {
            val activity = LocalActivity.current as? ComponentActivity
            if (hostActivity == null && activity != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                hostActivity = activity
            }
            CameraSessionEffect(
                cameraController = cameraController,
                enabled = true,
                isRecording = isRecording
            )
        }
        composeTestRule.waitForIdle()

        val activity = checkNotNull(hostActivity)

        // Already in multi-window mode before recording starts: requestedOrientation is never
        // locked (avoids fixed-orientation letterboxing on split-screen rotation).
        composeTestRule.runOnIdle {
            activity.onMultiWindowModeChanged(true, Configuration())
        }
        composeTestRule.waitForIdle()

        composeTestRule.runOnIdle { isRecording = true }
        composeTestRule.waitForIdle()
        assertThat(activity.requestedOrientation)
            .isEqualTo(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)

        // Leaving multi-window mode while still recording applies the lock.
        composeTestRule.runOnIdle {
            activity.onMultiWindowModeChanged(false, Configuration())
        }
        composeTestRule.waitForIdle()
        assertThat(activity.requestedOrientation)
            .isEqualTo(ActivityInfo.SCREEN_ORIENTATION_LOCKED)

        // Re-entering multi-window mode mid-recording releases the lock immediately.
        composeTestRule.runOnIdle {
            activity.onMultiWindowModeChanged(true, Configuration())
        }
        composeTestRule.waitForIdle()
        assertThat(activity.requestedOrientation)
            .isEqualTo(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)

        composeTestRule.runOnIdle { isRecording = false }
        composeTestRule.waitForIdle()
        assertThat(activity.requestedOrientation)
            .isEqualTo(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)
    }

    @Test
    fun cameraControlIconButton_rendersAndInvokesOnClick() {
        var clicked = false

        composeTestRule.setContent {
            CameraControlIconButton(
                onClick = { clicked = true },
                modifier = Modifier.testTag(ICON_BUTTON_TAG)
            ) {
                Text("X")
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ICON_BUTTON_TAG).assertIsDisplayed().performClick()
        assertThat(clicked).isTrue()
    }

    @Test
    fun captureScaffold_rendersTopBarLeadingContentWhenProvided() {
        var showLeading by mutableStateOf(false)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                CaptureScaffold(
                    captureUiState = { LOADING_CAPTURE_UI_STATE_SKELETON },
                    surfaceRequest = null,
                    topBarLeadingContent = if (showLeading) {
                        { slotModifier ->
                            Box(slotModifier.size(48.dp).testTag(TOP_BAR_LEADING_TAG))
                        }
                    } else {
                        null
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(TOP_BAR_LEADING_TAG).assertDoesNotExist()

        composeTestRule.runOnIdle { showLeading = true }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(TOP_BAR_LEADING_TAG).assertIsDisplayed()
    }

    @Test
    fun captureScaffold_rendersCaptureSubModeIndicatorInTopBar() {
        val icon = CaptureButtonIconUiState(
            iconResId = R.drawable.ic_nightlight_filled,
            descriptionResId = R.string.quick_settings_text_capture_mode_image_only
        )
        val idle = CaptureButtonUiState.Enabled.Idle(captureMode = CaptureMode.IMAGE_ONLY)
        var captureUiState by mutableStateOf(
            LOADING_CAPTURE_UI_STATE_SKELETON.copy(
                captureButtonUiState = idle,
                captureSubModeIndicatorUiState = CaptureSubModeIndicatorUiState.Shown(
                    iconResId = icon.iconResId,
                    contentDescriptionResId = icon.descriptionResId
                )
            )
        )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                CaptureScaffold(
                    captureUiState = { captureUiState },
                    surfaceRequest = null
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(CAPTURE_SUB_MODE_INDICATOR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON_ICON, useUnmergedTree = true)
            .assertDoesNotExist()

        composeTestRule.runOnIdle {
            captureUiState = captureUiState.copy(
                captureSubModeIndicatorUiState = CaptureSubModeIndicatorUiState.Hidden
            )
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(CAPTURE_SUB_MODE_INDICATOR).assertDoesNotExist()
    }

    private fun idleUiStateForMode(
        mode: CaptureMode,
        subModes: CaptureSubModeUiState,
        includeQuickSettingsCaptureMode: Boolean = true,
        finalElapsedTimeNanos: Long = 0L
    ) = LOADING_CAPTURE_UI_STATE_SKELETON.copy(
        videoRecordingState = VideoRecordingState.Inactive(
            finalElapsedTimeNanos = finalElapsedTimeNanos
        ),
        elapsedTimeUiState = ElapsedTimeUiState.Enabled(finalElapsedTimeNanos),
        captureButtonUiState = CaptureButtonUiState.Enabled.Idle(
            captureMode = mode,
            isEnabled = true
        ),
        captureModeToggleUiState = CaptureModeToggleUiState.Available(
            selectedCaptureMode = mode,
            imageOnlyUiState = SingleSelectableUiState.SelectableUi(CaptureMode.IMAGE_ONLY),
            videoOnlyUiState = SingleSelectableUiState.SelectableUi(CaptureMode.VIDEO_ONLY)
        ),
        quickSettingsUiState = availableQuickSettingsUiState.copy(
            captureModeUiState = if (includeQuickSettingsCaptureMode) {
                CaptureModeUiState.Available(
                    selectedCaptureMode = mode,
                    availableCaptureModes = listOf(
                        SingleSelectableUiState.SelectableUi(CaptureMode.IMAGE_ONLY),
                        SingleSelectableUiState.SelectableUi(CaptureMode.VIDEO_ONLY)
                    )
                )
            } else {
                CaptureModeUiState.Unavailable
            }
        ),
        captureSubModeUiState = subModes
    )

    private fun recordingUiState(
        mode: CaptureMode = CaptureMode.VIDEO_ONLY,
        elapsedTimeNanos: Long = 5_000_000_000L,
        includeQuickSettingsCaptureMode: Boolean = true
    ) = LOADING_CAPTURE_UI_STATE_SKELETON.copy(
        videoRecordingState = VideoRecordingState.Active.Recording(
            maxDurationMillis = 0L,
            audioStreamState = AudioStreamState.Active(0.0),
            elapsedTimeNanos = elapsedTimeNanos
        ),
        elapsedTimeUiState = ElapsedTimeUiState.Enabled(elapsedTimeNanos),
        captureButtonUiState = CaptureButtonUiState.Enabled.Recording.LockedRecording,
        captureModeToggleUiState = CaptureModeToggleUiState.Unavailable,
        quickSettingsUiState = availableQuickSettingsUiState.copy(
            captureModeUiState = if (includeQuickSettingsCaptureMode) {
                CaptureModeUiState.Available(
                    selectedCaptureMode = mode,
                    availableCaptureModes = listOf(
                        SingleSelectableUiState.SelectableUi(CaptureMode.IMAGE_ONLY),
                        SingleSelectableUiState.SelectableUi(CaptureMode.VIDEO_ONLY)
                    )
                )
            } else {
                CaptureModeUiState.Unavailable
            }
        ),
        captureSubModeUiState = CaptureSubModeUiState.Unavailable
    )

    private val videoCarouselState = CaptureSubModeUiState.Available(
        selectedSubMode = CaptureSubModeId.DEFAULT,
        availableSubModes = listOf(
            SingleSelectableUiState.SelectableUi(
                CaptureSubModeOption(
                    id = CaptureSubModeId.DEFAULT,
                    labelResId = R.string.quick_settings_text_capture_mode_video_only
                )
            ),
            SingleSelectableUiState.SelectableUi(
                CaptureSubModeOption(
                    id = DUAL_SUB_MODE_ID,
                    labelResId = R.string.quick_settings_text_capture_mode_standard
                )
            )
        )
    )

    private val photoCarouselState = CaptureSubModeUiState.Available(
        selectedSubMode = CaptureSubModeId.DEFAULT,
        availableSubModes = listOf(
            SingleSelectableUiState.SelectableUi(
                CaptureSubModeOption(
                    id = CaptureSubModeId.DEFAULT,
                    labelResId = R.string.quick_settings_text_capture_mode_image_only
                )
            ),
            SingleSelectableUiState.SelectableUi(
                CaptureSubModeOption(
                    id = NIGHT_SUB_MODE_ID,
                    labelResId = R.string.quick_settings_text_capture_mode_standard
                )
            )
        )
    )

    @Test
    fun captureScaffold_startingRecording_hidesCarouselBeforeElapsedTimeFadesIn() {
        var captureUiState by mutableStateOf(
            idleUiStateForMode(CaptureMode.VIDEO_ONLY, videoCarouselState)
        )
        composeTestRule.mainClock.autoAdvance = false

        composeTestRule.setContent {
            MaterialTheme {
                CaptureScaffold(
                    captureUiState = { captureUiState },
                    surfaceRequest = null
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()

        composeTestRule.onNodeWithTag(CAPTURE_MODE_CAROUSEL).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ELAPSED_TIME_TAG).assertDoesNotExist()

        // Starting: carousel disappears immediately, elapsed time not yet visible.
        captureUiState = captureUiState.copy(
            videoRecordingState = VideoRecordingState.Starting(),
            elapsedTimeUiState = ElapsedTimeUiState.Enabled(0L),
            captureSubModeUiState = CaptureSubModeUiState.Unavailable
        )
        composeTestRule.mainClock.advanceTimeByFrame()

        composeTestRule.onNodeWithTag(CAPTURE_MODE_CAROUSEL).assertDoesNotExist()
        composeTestRule.onNodeWithTag(ELAPSED_TIME_TAG).assertDoesNotExist()

        // Active: elapsed time fades in while carousel remains absent.
        captureUiState = recordingUiState(elapsedTimeNanos = 0L)
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.mainClock.advanceTimeByFrame()

        composeTestRule.onNodeWithTag(CAPTURE_MODE_CAROUSEL).assertDoesNotExist()
        composeTestRule.onNodeWithTag(ELAPSED_TIME_TAG).assertIsDisplayed()
    }

    @Test
    fun captureScaffold_stoppingRecording_holdsElapsedTimeDuringExitDelay_thenShowsCarousel() {
        var captureUiState by mutableStateOf(
            idleUiStateForMode(CaptureMode.VIDEO_ONLY, videoCarouselState)
        )
        composeTestRule.mainClock.autoAdvance = false

        composeTestRule.setContent {
            MaterialTheme {
                CaptureScaffold(
                    captureUiState = { captureUiState },
                    surfaceRequest = null
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithTag(CAPTURE_MODE_CAROUSEL).assertIsDisplayed()

        // Start recording and settle fade-in.
        captureUiState = recordingUiState(elapsedTimeNanos = FIVE_SECONDS_NANOS)
        composeTestRule.mainClock.advanceTimeBy(ENTER_SETTLE_MS)
        composeTestRule.onNodeWithTag(ELAPSED_TIME_TAG)
            .assertIsDisplayed()
            .assertTextEquals("0:05")
        composeTestRule.onNodeWithTag(CAPTURE_MODE_CAROUSEL).assertDoesNotExist()

        // Stop recording while staying in VIDEO_ONLY (carousel UI state becomes Available at once).
        captureUiState = idleUiStateForMode(
            mode = CaptureMode.VIDEO_ONLY,
            subModes = videoCarouselState,
            finalElapsedTimeNanos = FIVE_SECONDS_NANOS
        )
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.mainClock.advanceTimeByFrame()

        // Immediately after stop, elapsed time stays visible and carousel is deferred.
        composeTestRule.onNodeWithTag(ELAPSED_TIME_TAG)
            .assertIsDisplayed()
            .assertTextEquals("0:05")
        composeTestRule.onNodeWithTag(CAPTURE_MODE_CAROUSEL).assertDoesNotExist()

        // Still inside the 1,500ms hold window.
        composeTestRule.mainClock.advanceTimeBy(1_400L)
        composeTestRule.onNodeWithTag(ELAPSED_TIME_TAG)
            .assertIsDisplayed()
            .assertTextEquals("0:05")
        composeTestRule.onNodeWithTag(CAPTURE_MODE_CAROUSEL).assertDoesNotExist()

        // Mid-fadeOut (~1,650ms after stop): still no overlap with carousel.
        composeTestRule.mainClock.advanceTimeBy(250L)
        composeTestRule.onNodeWithTag(ELAPSED_TIME_TAG).assertExists()
        composeTestRule.onNodeWithTag(CAPTURE_MODE_CAROUSEL).assertDoesNotExist()

        // After the 1,500ms delay + 300ms fade-out completes, elapsed time unmounts and carousel
        // appears.
        composeTestRule.mainClock.advanceTimeBy(400L)
        composeTestRule.onNodeWithTag(ELAPSED_TIME_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(CAPTURE_MODE_CAROUSEL).assertIsDisplayed()
        composeTestRule.onNodeWithTag(DUAL_SUB_MODE_ID.carouselOptionTag).assertIsDisplayed()
    }

    @Test
    fun captureScaffold_stoppingRecordingAndSwitchingMode_cancelsExitAndShowsNewCarousel() {
        var captureUiState by mutableStateOf(
            idleUiStateForMode(CaptureMode.VIDEO_ONLY, videoCarouselState)
        )
        composeTestRule.mainClock.autoAdvance = false

        composeTestRule.setContent {
            MaterialTheme {
                CaptureScaffold(
                    captureUiState = { captureUiState },
                    surfaceRequest = null
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()

        // Record and settle fade-in.
        captureUiState = recordingUiState(elapsedTimeNanos = FIVE_SECONDS_NANOS)
        composeTestRule.mainClock.advanceTimeBy(ENTER_SETTLE_MS)
        composeTestRule.onNodeWithTag(ELAPSED_TIME_TAG).assertIsDisplayed()

        // Stop recording and verify exit hold is active at 500ms.
        captureUiState = idleUiStateForMode(
            mode = CaptureMode.VIDEO_ONLY,
            subModes = videoCarouselState,
            finalElapsedTimeNanos = FIVE_SECONDS_NANOS
        )
        composeTestRule.mainClock.advanceTimeBy(500L)
        composeTestRule.onNodeWithTag(ELAPSED_TIME_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(CAPTURE_MODE_CAROUSEL).assertDoesNotExist()

        // Rapidly switch from VIDEO_ONLY to IMAGE_ONLY during the 1,500ms hold window.
        captureUiState = idleUiStateForMode(
            mode = CaptureMode.IMAGE_ONLY,
            subModes = photoCarouselState,
            finalElapsedTimeNanos = FIVE_SECONDS_NANOS
        )
        composeTestRule.mainClock.advanceTimeBy(MODE_SWITCH_SETTLE_MS)

        // Exit animation must cancel immediately and show the photo carousel without waiting 1.8s.
        composeTestRule.onNodeWithTag(ELAPSED_TIME_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(CAPTURE_MODE_CAROUSEL).assertIsDisplayed()
        composeTestRule.onNodeWithTag(NIGHT_SUB_MODE_ID.carouselOptionTag).assertIsDisplayed()

        // Switching back to VIDEO_ONLY must not resurrect the cancelled elapsed time readout.
        captureUiState = idleUiStateForMode(
            mode = CaptureMode.VIDEO_ONLY,
            subModes = videoCarouselState,
            finalElapsedTimeNanos = FIVE_SECONDS_NANOS
        )
        composeTestRule.mainClock.advanceTimeBy(MODE_SWITCH_SETTLE_MS)

        composeTestRule.onNodeWithTag(ELAPSED_TIME_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(CAPTURE_MODE_CAROUSEL).assertIsDisplayed()
        composeTestRule.onNodeWithTag(DUAL_SUB_MODE_ID.carouselOptionTag).assertIsDisplayed()
    }

    @Test
    fun captureScaffold_interruptedShortRecording_neverOverlapsCarouselWhileExiting() {
        var captureUiState by mutableStateOf(
            idleUiStateForMode(CaptureMode.VIDEO_ONLY, videoCarouselState)
        )
        composeTestRule.mainClock.autoAdvance = false

        composeTestRule.setContent {
            MaterialTheme {
                CaptureScaffold(
                    captureUiState = { captureUiState },
                    surfaceRequest = null
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()

        // Start recording and interrupt after only 64ms (mid-fadeIn before currentState == true).
        captureUiState = recordingUiState(elapsedTimeNanos = 1_000_000_000L)
        composeTestRule.mainClock.advanceTimeBy(64L)

        // Stop recording before fade-in settles.
        captureUiState = idleUiStateForMode(
            mode = CaptureMode.VIDEO_ONLY,
            subModes = videoCarouselState,
            finalElapsedTimeNanos = 1_000_000_000L
        )
        repeat(130) {
            composeTestRule.mainClock.advanceTimeByFrame()
            val hasElapsed = composeTestRule
                .onAllNodes(hasTestTag(ELAPSED_TIME_TAG))
                .fetchSemanticsNodes().isNotEmpty()
            val hasCarousel = composeTestRule
                .onAllNodes(hasTestTag(CAPTURE_MODE_CAROUSEL))
                .fetchSemanticsNodes().isNotEmpty()
            assertThat(hasElapsed && hasCarousel).isFalse()
        }

        // After advancing > 2 seconds, exit has completed and carousel is visible.
        composeTestRule.onNodeWithTag(ELAPSED_TIME_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(CAPTURE_MODE_CAROUSEL).assertIsDisplayed()
    }

    @Test
    fun captureScaffold_reRecordingDuringExitDelay_keepsElapsedTimeWithoutCarouselFlash() {
        var captureUiState by mutableStateOf(
            idleUiStateForMode(CaptureMode.VIDEO_ONLY, videoCarouselState)
        )
        composeTestRule.mainClock.autoAdvance = false

        composeTestRule.setContent {
            MaterialTheme {
                CaptureScaffold(
                    captureUiState = { captureUiState },
                    surfaceRequest = null
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()

        captureUiState = recordingUiState(elapsedTimeNanos = FIVE_SECONDS_NANOS)
        composeTestRule.mainClock.advanceTimeBy(ENTER_SETTLE_MS)

        // Stop first recording and wait 500ms into exit delay.
        captureUiState = idleUiStateForMode(
            mode = CaptureMode.VIDEO_ONLY,
            subModes = videoCarouselState,
            finalElapsedTimeNanos = FIVE_SECONDS_NANOS
        )
        composeTestRule.mainClock.advanceTimeBy(500L)
        composeTestRule.onNodeWithTag(ELAPSED_TIME_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(CAPTURE_MODE_CAROUSEL).assertDoesNotExist()

        // Start second recording mid-cooldown.
        captureUiState = captureUiState.copy(
            videoRecordingState = VideoRecordingState.Starting(),
            elapsedTimeUiState = ElapsedTimeUiState.Enabled(0L),
            captureSubModeUiState = CaptureSubModeUiState.Unavailable
        )
        composeTestRule.mainClock.advanceTimeBy(100L)
        composeTestRule.onNodeWithTag(CAPTURE_MODE_CAROUSEL).assertDoesNotExist()

        captureUiState = recordingUiState(elapsedTimeNanos = 1_000_000_000L)
        composeTestRule.mainClock.advanceTimeBy(1_500L)
        composeTestRule.onNodeWithTag(CAPTURE_MODE_CAROUSEL).assertDoesNotExist()
        composeTestRule.onNodeWithTag(ELAPSED_TIME_TAG)
            .assertIsDisplayed()
            .assertTextEquals("0:01")
    }

    @Test
    fun captureScaffold_stoppingRecordingWhenQuickSettingsModeUnavailable_preservesExitDelay() {
        var captureUiState by mutableStateOf(
            idleUiStateForMode(
                mode = CaptureMode.VIDEO_ONLY,
                subModes = videoCarouselState,
                includeQuickSettingsCaptureMode = false
            )
        )
        composeTestRule.mainClock.autoAdvance = false

        composeTestRule.setContent {
            MaterialTheme {
                CaptureScaffold(
                    captureUiState = { captureUiState },
                    surfaceRequest = null
                )
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()

        // During recording with quickSettings.captureModeUiState Unavailable, activeCaptureMode
        // drops to null; returning to VIDEO_ONLY must NOT falsely trigger a mode change.
        captureUiState = recordingUiState(
            elapsedTimeNanos = FIVE_SECONDS_NANOS,
            includeQuickSettingsCaptureMode = false
        )
        composeTestRule.mainClock.advanceTimeBy(ENTER_SETTLE_MS)

        captureUiState = idleUiStateForMode(
            mode = CaptureMode.VIDEO_ONLY,
            subModes = videoCarouselState,
            includeQuickSettingsCaptureMode = false,
            finalElapsedTimeNanos = FIVE_SECONDS_NANOS
        )
        composeTestRule.mainClock.advanceTimeBy(500L)
        composeTestRule.onNodeWithTag(ELAPSED_TIME_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(CAPTURE_MODE_CAROUSEL).assertDoesNotExist()

        composeTestRule.mainClock.advanceTimeBy(1_600L)
        composeTestRule.onNodeWithTag(ELAPSED_TIME_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(CAPTURE_MODE_CAROUSEL).assertIsDisplayed()
    }

    @Test
    fun captureScaffold_whenAnimationsDisabled_swapsElapsedTimeAndCarouselImmediately() {
        var captureUiState by mutableStateOf(
            idleUiStateForMode(CaptureMode.VIDEO_ONLY, videoCarouselState)
        )
        composeTestRule.mainClock.autoAdvance = false

        composeTestRule.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalDisableAnimations provides true) {
                    CaptureScaffold(
                        captureUiState = { captureUiState },
                        surfaceRequest = null
                    )
                }
            }
        }
        composeTestRule.mainClock.advanceTimeByFrame()
        composeTestRule.onNodeWithTag(CAPTURE_MODE_CAROUSEL).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ELAPSED_TIME_TAG).assertDoesNotExist()

        captureUiState = recordingUiState(elapsedTimeNanos = FIVE_SECONDS_NANOS)
        // With animations disabled nothing on screen keeps requesting frames, so apply the state
        // change before advancing the paused clock.
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.advanceTimeBy(MODE_SWITCH_SETTLE_MS)
        composeTestRule.onNodeWithTag(ELAPSED_TIME_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(CAPTURE_MODE_CAROUSEL).assertDoesNotExist()

        captureUiState = idleUiStateForMode(
            mode = CaptureMode.VIDEO_ONLY,
            subModes = videoCarouselState,
            finalElapsedTimeNanos = FIVE_SECONDS_NANOS
        )
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.advanceTimeBy(MODE_SWITCH_SETTLE_MS)
        composeTestRule.onNodeWithTag(ELAPSED_TIME_TAG).assertDoesNotExist()
        composeTestRule.onNodeWithTag(CAPTURE_MODE_CAROUSEL).assertIsDisplayed()
    }

    @Test
    fun captureScaffoldLayout_quickSettingsOpen_blocksBackgroundFocus() {
        lateinit var scaffoldState: CaptureScaffoldState
        lateinit var focusManager: FocusManager
        val nestedRequester = FocusRequester()
        val directRequester = FocusRequester()
        val nestedTag = "nested_background_focusable"
        val directTag = "direct_background_focusable"
        val sheetFocusableTag = "sheet_focusable"

        composeTestRule.setContent {
            MaterialTheme {
                focusManager = LocalFocusManager.current
                scaffoldState = rememberCaptureScaffoldState(isInitiallyExpanded = false)
                CaptureScaffoldLayout(
                    state = scaffoldState,
                    viewfinder = { Box(Modifier.fillMaxSize()) },
                    captureButton = { modifier ->
                        // A focusable nested inside its own focus group, which
                        // `focusProperties { canFocus = false }` alone would not block.
                        Box(modifier = modifier.focusGroup()) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag(nestedTag)
                                    .focusRequester(nestedRequester)
                                    .focusable()
                            )
                        }
                    },
                    flipCameraButton = { modifier ->
                        Box(
                            modifier = modifier
                                .size(48.dp)
                                .testTag(directTag)
                                .focusRequester(directRequester)
                                .focusable()
                        )
                    },
                    quickSettingsOverlay = { modifier ->
                        Box(
                            modifier = modifier
                                .fillMaxWidth()
                                .height(280.dp)
                                .testTag(QUICK_SETTINGS_BOTTOM_SHEET)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag(sheetFocusableTag)
                                    .focusable()
                            )
                        }
                    }
                )
            }
        }

        // Background controls are reachable while Quick Settings is closed.
        composeTestRule.runOnIdle { nestedRequester.requestFocus() }
        composeTestRule.onNodeWithTag(nestedTag).assertIsFocused()

        // Opening Quick Settings while a background control holds focus (as after a keyboard
        // press on the Quick Settings button) moves focus into the sheet.
        composeTestRule.runOnIdle { scaffoldState.showQuickSettings() }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(QUICK_SETTINGS_BOTTOM_SHEET).assertIsDisplayed()
        composeTestRule.onNodeWithTag(sheetFocusableTag).assertIsFocused()
        composeTestRule.onNodeWithTag(nestedTag).assertIsNotFocused()

        composeTestRule.runOnIdle {
            assertThat(nestedRequester.requestFocus()).isFalse()
            assertThat(directRequester.requestFocus()).isFalse()
        }
        composeTestRule.onNodeWithTag(nestedTag).assertIsNotFocused()
        composeTestRule.onNodeWithTag(directTag).assertIsNotFocused()

        repeat(4) {
            composeTestRule.runOnIdle { focusManager.moveFocus(FocusDirection.Next) }
            composeTestRule.onNodeWithTag(nestedTag).assertIsNotFocused()
            composeTestRule.onNodeWithTag(directTag).assertIsNotFocused()
        }
    }

    @Test
    fun captureScaffoldLayout_initialHiddenAndOpen_doesNotSpuriouslyInvokeDismissCallback() {
        var dismissCount = 0
        lateinit var scaffoldState: CaptureScaffoldState

        composeTestRule.setContent {
            MaterialTheme {
                scaffoldState = rememberCaptureScaffoldState(isInitiallyExpanded = false)
                CaptureScaffoldLayout(
                    state = scaffoldState,
                    onDismissQuickSettings = { dismissCount++ },
                    viewfinder = { Box(Modifier.fillMaxSize()) },
                    quickSettingsOverlay = { modifier ->
                        Box(
                            modifier = modifier
                                .fillMaxWidth()
                                .height(280.dp)
                                .testTag(QUICK_SETTINGS_BOTTOM_SHEET)
                        )
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        assertThat(scaffoldState.isQuickSettingsOpen).isFalse()
        assertThat(dismissCount).isEqualTo(0)

        composeTestRule.runOnIdle {
            scaffoldState.showQuickSettings()
        }
        composeTestRule.waitForIdle()

        assertThat(scaffoldState.isQuickSettingsOpen).isTrue()
        composeTestRule.onNodeWithTag(QUICK_SETTINGS_BOTTOM_SHEET).assertIsDisplayed()
        assertThat(dismissCount).isEqualTo(0)

        composeTestRule.onNodeWithTag(QUICK_SETTINGS_DRAG_HANDLE).performClick()
        composeTestRule.waitForIdle()

        assertThat(scaffoldState.isQuickSettingsOpen).isFalse()
        composeTestRule.onNodeWithTag(QUICK_SETTINGS_SCRIM).assertDoesNotExist()
        assertThat(dismissCount).isEqualTo(1)

        composeTestRule.runOnIdle {
            scaffoldState.showQuickSettings()
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(QUICK_SETTINGS_DRAG_HANDLE)
            .performSemanticsAction(SemanticsActions.Dismiss)
        composeTestRule.waitForIdle()

        assertThat(scaffoldState.isQuickSettingsOpen).isFalse()
        composeTestRule.onNodeWithTag(QUICK_SETTINGS_SCRIM).assertDoesNotExist()
        assertThat(dismissCount).isEqualTo(2)
    }

    @Test
    fun captureScaffoldLayout_partialDownwardDrag_settlesBackToExpandedWithoutOrphanedScrim() {
        var dismissCount = 0
        lateinit var scaffoldState: CaptureScaffoldState
        val populatedQuickSettings = sampleQuickSettingsUiState()

        composeTestRule.setContent {
            MaterialTheme {
                scaffoldState = rememberCaptureScaffoldState(isInitiallyExpanded = true)
                CaptureScaffoldLayout(
                    state = scaffoldState,
                    onDismissQuickSettings = { dismissCount++ },
                    viewfinder = { Box(Modifier.fillMaxSize()) },
                    quickSettingsOverlay = { modifier ->
                        CaptureScaffoldDefaults.QuickSettings(
                            uiState = populatedQuickSettings,
                            controller = FakeQuickSettingsController(),
                            onNavigateToSettings = {},
                            modifier = modifier
                        )
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        val initialSheetTop = composeTestRule
            .onNodeWithTag(QUICK_SETTINGS_BOTTOM_SHEET)
            .getUnclippedBoundsInRoot()
            .top
        val rootBottom = composeTestRule.onRoot().getUnclippedBoundsInRoot().bottom
        assertThat(initialSheetTop).isLessThan(rootBottom - 100.dp)

        // Drag downward slightly (well below positional/velocity threshold) and release.
        composeTestRule.onNodeWithTag(QUICK_SETTINGS_DRAG_HANDLE)
            .performTouchInput {
                down(center)
                moveBy(Offset(0f, 16f))
                up()
            }
        composeTestRule.waitForIdle()

        val settledSheetTop = composeTestRule
            .onNodeWithTag(QUICK_SETTINGS_BOTTOM_SHEET)
            .getUnclippedBoundsInRoot()
            .top
        assertThat(settledSheetTop).isEqualTo(initialSheetTop)
        assertThat(scaffoldState.isQuickSettingsOpen).isTrue()
        composeTestRule.onNodeWithTag(QUICK_SETTINGS_BOTTOM_SHEET).assertIsDisplayed()
        composeTestRule.onNodeWithTag(QUICK_SETTINGS_SCRIM).assertIsDisplayed()
        assertThat(dismissCount).isEqualTo(0)
    }

    @Test
    fun captureScaffoldLayout_swipeDownToHidden_dismissesQuickSettingsAndInvokesCallbackOnce() {
        var dismissCount = 0
        lateinit var scaffoldState: CaptureScaffoldState

        composeTestRule.setContent {
            MaterialTheme {
                scaffoldState = rememberCaptureScaffoldState(isInitiallyExpanded = true)
                CaptureScaffoldLayout(
                    state = scaffoldState,
                    onDismissQuickSettings = { dismissCount++ },
                    viewfinder = { Box(Modifier.fillMaxSize()) },
                    quickSettingsOverlay = { modifier ->
                        Box(
                            modifier = modifier
                                .fillMaxWidth()
                                .height(280.dp)
                                .testTag(QUICK_SETTINGS_BOTTOM_SHEET)
                        )
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        assertThat(scaffoldState.isQuickSettingsOpen).isTrue()
        composeTestRule.onNodeWithTag(QUICK_SETTINGS_BOTTOM_SHEET).assertIsDisplayed()
        composeTestRule.onNodeWithTag(QUICK_SETTINGS_SCRIM).assertIsDisplayed()

        val rootHeightPx = with(composeTestRule.density) {
            composeTestRule.onRoot().getUnclippedBoundsInRoot().bottom.toPx()
        }
        composeTestRule.onNodeWithTag(QUICK_SETTINGS_DRAG_HANDLE)
            .performTouchInput {
                swipeDown(
                    startY = centerY,
                    endY = centerY + rootHeightPx,
                    durationMillis = 150L
                )
            }
        composeTestRule.waitForIdle()

        assertThat(scaffoldState.isQuickSettingsOpen).isFalse()
        composeTestRule.onNodeWithTag(QUICK_SETTINGS_SCRIM).assertDoesNotExist()
        assertThat(dismissCount).isEqualTo(1)
    }

    @Test
    fun rememberCaptureScaffoldState_restoresQuickSettingsStateAcrossSavedInstanceState() {
        val restorationTester = StateRestorationTester(composeTestRule)
        var scaffoldState: CaptureScaffoldState? = null

        restorationTester.setContent {
            scaffoldState = rememberCaptureScaffoldState()
        }

        assertThat(scaffoldState!!.isQuickSettingsOpen).isFalse()

        composeTestRule.runOnIdle {
            scaffoldState!!.showQuickSettings()
        }
        assertThat(scaffoldState!!.isQuickSettingsOpen).isTrue()

        scaffoldState = null
        restorationTester.emulateSavedInstanceStateRestore()
        assertThat(scaffoldState!!.isQuickSettingsOpen).isTrue()

        composeTestRule.runOnIdle {
            scaffoldState!!.dismissQuickSettings()
        }
        scaffoldState = null
        restorationTester.emulateSavedInstanceStateRestore()
        assertThat(scaffoldState!!.isQuickSettingsOpen).isFalse()
    }

    @Test
    fun captureScaffold_resetsLockedRecordingOnStartingActiveInactive_andRestoresInitialSettings() {
        val lockUpdates = mutableListOf<Boolean>()
        val restoredAudioEnabled = mutableListOf<Boolean>()
        val restoredLensFacings = mutableListOf<LensFacing>()
        val restoredZooms = mutableMapOf<LensToZoom, Float>()

        val captureController = FakeCaptureController(
            setLockedRecordingAction = { lockUpdates += it },
            setAudioEnabledAction = { restoredAudioEnabled += it }
        )
        val quickSettingsController = FakeQuickSettingsController(
            setLensFacingAction = { restoredLensFacings += it }
        )
        val zoomController = FakeZoomController(
            setZoomRatioAction = { zoomRatio ->
                restoredZooms[zoomRatio.changeType.lensToZoom] = zoomRatio.changeType.value
            }
        )

        var captureUiState by mutableStateOf(
            LOADING_CAPTURE_UI_STATE_SKELETON.copy(
                zoomUiState = ZoomUiState.Enabled(primaryZoomRange = Range(1f, 5f))
            )
        )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                CaptureScaffold(
                    captureUiState = { captureUiState },
                    surfaceRequest = null,
                    captureController = captureController,
                    quickSettingsController = quickSettingsController,
                    zoomController = zoomController
                )
            }
        }
        composeTestRule.waitForIdle()
        assertThat(lockUpdates).isEmpty()

        composeTestRule.runOnIdle {
            captureUiState = captureUiState.copy(
                videoRecordingState = VideoRecordingState.Starting(
                    initialRecordingSettings = InitialRecordingSettings(
                        isAudioEnabled = false,
                        lensFacing = LensFacing.BACK,
                        zoomRatios = mapOf(LensFacing.BACK to 2.0f)
                    )
                ),
                captureButtonUiState = CaptureButtonUiState.Enabled.Recording.Starting
            )
        }
        composeTestRule.waitForIdle()
        assertThat(lockUpdates).isEmpty()

        composeTestRule.runOnIdle {
            captureUiState = captureUiState.copy(
                videoRecordingState = VideoRecordingState.Active.Recording(
                    maxDurationMillis = 0L,
                    audioStreamState = AudioStreamState.Active(0.0),
                    elapsedTimeNanos = 1_000_000_000L
                ),
                captureButtonUiState = CaptureButtonUiState.Enabled.Recording.LockedRecording
            )
        }
        composeTestRule.waitForIdle()
        assertThat(lockUpdates).isEmpty()

        composeTestRule.runOnIdle {
            captureUiState = captureUiState.copy(
                videoRecordingState = VideoRecordingState.Inactive(),
                captureButtonUiState = CaptureButtonUiState.Enabled.Idle(
                    captureMode = CaptureMode.STANDARD,
                    isEnabled = true
                )
            )
        }
        composeTestRule.waitForIdle()

        assertThat(lockUpdates).contains(false)
        assertThat(restoredAudioEnabled).containsExactly(false)
        assertThat(restoredLensFacings).containsExactly(LensFacing.BACK)
        assertThat(restoredZooms[LensToZoom.PRIMARY]).isEqualTo(2.0f)
    }

    @Test
    fun captureScaffold_resetsLockedRecordingOnDirectActiveToInactive_whenControlsHidden() {
        val lockUpdates = mutableListOf<Boolean>()
        val captureController = FakeCaptureController(
            setLockedRecordingAction = { lockUpdates += it }
        )

        var controlsVisible by mutableStateOf(false)
        var captureUiState by mutableStateOf(
            LOADING_CAPTURE_UI_STATE_SKELETON.copy(
                videoRecordingState = VideoRecordingState.Active.Recording(
                    maxDurationMillis = 0L,
                    audioStreamState = AudioStreamState.Active(0.0),
                    elapsedTimeNanos = 1_000_000_000L
                ),
                captureButtonUiState = CaptureButtonUiState.Enabled.Recording.LockedRecording
            )
        )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                CaptureScaffold(
                    captureUiState = { captureUiState },
                    surfaceRequest = null,
                    controlsVisible = controlsVisible,
                    captureController = captureController
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).assertDoesNotExist()
        assertThat(lockUpdates).isEmpty()

        // Active -> Inactive while controls are hidden still resets locked state via scaffold.
        composeTestRule.runOnIdle {
            captureUiState = captureUiState.copy(
                videoRecordingState = VideoRecordingState.Inactive(),
                captureButtonUiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD)
            )
        }
        composeTestRule.waitForIdle()
        assertThat(lockUpdates).containsExactly(false)

        // Repeat with blocksPreview = true where CaptureButton is not composed either.
        lockUpdates.clear()
        composeTestRule.runOnIdle {
            controlsVisible = true
            captureUiState = captureUiState.copy(
                videoRecordingState = VideoRecordingState.Active.Recording(
                    maxDurationMillis = 0L,
                    audioStreamState = AudioStreamState.Active(0.0),
                    elapsedTimeNanos = 2_000_000_000L
                ),
                captureButtonUiState = CaptureButtonUiState.Enabled.Recording.LockedRecording,
                cameraErrorUiState = CameraErrorUiState.Showing(
                    error = CameraError.CameraInUse,
                    blocksPreview = true
                )
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON).assertDoesNotExist()
        assertThat(lockUpdates).isEmpty()

        composeTestRule.runOnIdle {
            captureUiState = captureUiState.copy(
                videoRecordingState = VideoRecordingState.Inactive(),
                captureButtonUiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD)
            )
        }
        composeTestRule.waitForIdle()
        assertThat(lockUpdates).containsExactly(false)
    }

    @Test
    fun captureScaffold_doesNotResetLockedRecordingOnInitialIdleOrSkeleton() {
        val lockUpdates = mutableListOf<Boolean>()
        val captureController = FakeCaptureController(
            setLockedRecordingAction = { lockUpdates += it }
        )

        var captureUiState by mutableStateOf(LOADING_CAPTURE_UI_STATE_SKELETON)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                CaptureScaffold(
                    captureUiState = { captureUiState },
                    surfaceRequest = null,
                    captureController = captureController
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.runOnIdle {
            captureUiState = captureUiState.copy(
                captureButtonUiState = CaptureButtonUiState.Enabled.Idle(
                    captureMode = CaptureMode.VIDEO_ONLY,
                    isEnabled = true
                )
            )
        }
        composeTestRule.waitForIdle()

        composeTestRule.runOnIdle {
            captureUiState = LOADING_CAPTURE_UI_STATE_SKELETON
        }
        composeTestRule.waitForIdle()

        assertThat(lockUpdates).isEmpty()
    }

    @Config(qualifiers = "sw800dp-w1400dp-h1400dp-mdpi")
    @Test
    fun captureScaffold_centersPreviewDisplayVerticallyInSideRailPostures() {
        var containerSize by mutableStateOf(DpSize(1280.dp, 800.dp))
        val previewUiState = LOADING_CAPTURE_UI_STATE_SKELETON.copy(
            previewDisplayUiState = PreviewDisplayUiState(
                lastBlinkTimeStamp = 0L,
                aspectRatioUiState = AspectRatioUiState.Available(
                    selectedAspectRatio = AspectRatio.NINE_SIXTEEN,
                    availableAspectRatios = listOf(
                        SingleSelectableUiState.SelectableUi(AspectRatio.NINE_SIXTEEN)
                    )
                )
            )
        )

        composeTestRule.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalDensity provides Density(1f),
                    LocalDisableAnimations provides true
                ) {
                    CaptureScaffold(
                        modifier = Modifier.size(containerSize),
                        captureUiState = { previewUiState },
                        surfaceRequest = null
                    )
                }
            }
        }

        // Tablet landscape (1280x800, 16:9 -> 1280x720 centered at y = [40, 760]).
        composeTestRule.waitForIdle()
        val tabletBounds = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getBoundsInRoot()
        assertThat(tabletBounds.width.value).isWithin(1f).of(1280f)
        assertThat(tabletBounds.height.value).isWithin(1f).of(720f)
        assertThat(tabletBounds.top.value).isWithin(1f).of(40f)
        assertThat(tabletBounds.bottom.value).isWithin(1f).of(760f)

        // Unfolded foldable (883x852, 16:9 -> 883x496.7 centered vertically).
        containerSize = DpSize(883.dp, 852.dp)
        composeTestRule.waitForIdle()
        val foldableBounds = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getBoundsInRoot()
        assertThat(foldableBounds.width.value).isWithin(1f).of(883f)
        assertThat(foldableBounds.top.value)
            .isWithin(1f)
            .of((852f - foldableBounds.height.value) / 2f)

        // Compact short (360x360, 9:16 portrait -> 202.5x360 or 16:9; verify centered on both axes).
        containerSize = DpSize(360.dp, 360.dp)
        composeTestRule.waitForIdle()
        val shortBounds = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getBoundsInRoot()
        assertThat(shortBounds.top.value)
            .isWithin(1f)
            .of((360f - shortBounds.height.value) / 2f)
        assertThat(shortBounds.left.value)
            .isWithin(1f)
            .of((360f - shortBounds.width.value) / 2f)
    }

    private companion object {
        const val TOP_START_BUTTON_TAG = "test_top_start_button"
        const val TOP_BAR_LEADING_TAG = "test_top_bar_leading"
        const val ICON_BUTTON_TAG = "test_icon_button"
        val SHORT_QUICK_SETTINGS_HEIGHT = 120.dp
        val DUAL_SUB_MODE_ID = CaptureSubModeId("concurrent_dual")
        val NIGHT_SUB_MODE_ID = CaptureSubModeId("night_mode")
        const val FIVE_SECONDS_NANOS = 5_000_000_000L
        const val ENTER_SETTLE_MS = 1_000L
        const val MODE_SWITCH_SETTLE_MS = 64L
    }
}
