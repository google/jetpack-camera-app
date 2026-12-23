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

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Matrix
import android.graphics.Rect as AndroidRect
import android.util.Size
import android.view.KeyEvent as AndroidKeyEvent
import android.view.Surface
import androidx.camera.core.DynamicRange as CXDynamicRange
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.impl.CameraInfoInternal
import androidx.camera.core.impl.CameraInternal
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertRangeInfoEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.isNotFocusable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.model.AspectRatio
import com.google.jetpackcamera.model.DeviceRotation
import com.google.jetpackcamera.model.GridType
import com.google.jetpackcamera.ui.components.capture.layout.CameraLayoutDefaults
import com.google.jetpackcamera.ui.components.capture.layout.CameraLayoutSolution
import com.google.jetpackcamera.ui.components.capture.layout.CameraLayoutSolver
import com.google.jetpackcamera.ui.components.capture.layout.CameraWindow
import com.google.jetpackcamera.ui.components.capture.layout.LocalCameraLayoutSolution
import com.google.jetpackcamera.ui.uistate.SingleSelectableUiState
import com.google.jetpackcamera.ui.uistate.capture.AspectRatioUiState
import com.google.jetpackcamera.ui.uistate.capture.FocusMeteringUiState
import com.google.jetpackcamera.ui.uistate.capture.compound.PreviewDisplayUiState
import java.lang.reflect.Proxy
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Unit and Robolectric Compose UI tests for [calculateViewfinderSize] and [PreviewDisplay].
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w1400dp-h1400dp")
class PreviewDisplayTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val createdSurfaceRequests = mutableListOf<SurfaceRequest>()

    @SuppressLint("RestrictedApi")
    @After
    fun tearDown() {
        createdSurfaceRequests.forEach { request ->
            request.willNotProvideSurface()
            request.deferrableSurface.close()
        }
        createdSurfaceRequests.clear()
    }

    @Test
    fun calculateViewfinderSize_phonePortrait_usesPortraitAspectRatios() {
        val threeFour = calculateViewfinderSize(
            maxWidth = 412.dp,
            maxHeight = 915.dp,
            aspectRatio = AspectRatio.THREE_FOUR,
            useLandscapeAspectRatio = false
        )
        assertThat(threeFour.width.value).isWithin(0.01f).of(412f)
        assertThat(threeFour.height.value).isWithin(0.01f).of(412f * 4f / 3f)

        val nineSixteen = calculateViewfinderSize(
            maxWidth = 412.dp,
            maxHeight = 915.dp,
            aspectRatio = AspectRatio.NINE_SIXTEEN,
            useLandscapeAspectRatio = false
        )
        assertThat(nineSixteen.width.value).isWithin(0.01f).of(412f)
        assertThat(nineSixteen.height.value).isWithin(0.01f).of(412f * 16f / 9f)

        val oneOne = calculateViewfinderSize(
            maxWidth = 412.dp,
            maxHeight = 915.dp,
            aspectRatio = AspectRatio.ONE_ONE,
            useLandscapeAspectRatio = false
        )
        assertThat(oneOne).isEqualTo(DpSize(412.dp, 412.dp))
    }

    @Test
    fun calculateViewfinderSize_phoneRotated_withoutLandscapeFlag_keepsPortraitRatio() {
        val rotatedThreeFour = calculateViewfinderSize(
            maxWidth = 915.dp,
            maxHeight = 412.dp,
            aspectRatio = AspectRatio.THREE_FOUR,
            useLandscapeAspectRatio = false
        )
        assertThat(rotatedThreeFour.width.value).isWithin(0.01f).of(309f)
        assertThat(rotatedThreeFour.height.value).isWithin(0.01f).of(412f)
    }

    @Test
    fun calculateViewfinderSize_tabletHorizontal_withLandscapeFlag_usesLandscapeRatios() {
        val fourThree = calculateViewfinderSize(
            maxWidth = 1280.dp,
            maxHeight = 800.dp,
            aspectRatio = AspectRatio.THREE_FOUR,
            useLandscapeAspectRatio = true
        )
        assertThat(fourThree.width.value).isWithin(0.01f).of(800f * 4f / 3f)
        assertThat(fourThree.height.value).isWithin(0.01f).of(800f)

        val sixteenNine = calculateViewfinderSize(
            maxWidth = 1280.dp,
            maxHeight = 800.dp,
            aspectRatio = AspectRatio.NINE_SIXTEEN,
            useLandscapeAspectRatio = true
        )
        assertThat(sixteenNine.width.value).isWithin(0.01f).of(1280f)
        assertThat(sixteenNine.height.value).isWithin(0.01f).of(720f)

        val oneOne = calculateViewfinderSize(
            maxWidth = 1280.dp,
            maxHeight = 800.dp,
            aspectRatio = AspectRatio.ONE_ONE,
            useLandscapeAspectRatio = true
        )
        assertThat(oneOne).isEqualTo(DpSize(800.dp, 800.dp))
    }

    @Test
    fun calculateViewfinderSize_tabletVertical_withLandscapeFlag_keepsPortraitRatios() {
        val threeFour = calculateViewfinderSize(
            maxWidth = 800.dp,
            maxHeight = 1280.dp,
            aspectRatio = AspectRatio.THREE_FOUR,
            useLandscapeAspectRatio = true
        )
        assertThat(threeFour.width.value).isWithin(0.01f).of(800f)
        assertThat(threeFour.height.value).isWithin(0.01f).of(800f * 4f / 3f)

        val nineSixteen = calculateViewfinderSize(
            maxWidth = 800.dp,
            maxHeight = 1280.dp,
            aspectRatio = AspectRatio.NINE_SIXTEEN,
            useLandscapeAspectRatio = true
        )
        assertThat(nineSixteen.width.value).isWithin(0.01f).of(720f)
        assertThat(nineSixteen.height.value).isWithin(0.01f).of(1280f)
    }

    @Test
    fun calculateViewfinderSize_foldable_handlesNearSquareBounds() {
        val portraitFoldableThreeFour = calculateViewfinderSize(
            maxWidth = 840.dp,
            maxHeight = 900.dp,
            aspectRatio = AspectRatio.THREE_FOUR,
            useLandscapeAspectRatio = true
        )
        assertThat(portraitFoldableThreeFour.width.value).isWithin(0.01f).of(675f)
        assertThat(portraitFoldableThreeFour.height.value).isWithin(0.01f).of(900f)

        val portraitFoldableOneOne = calculateViewfinderSize(
            maxWidth = 840.dp,
            maxHeight = 900.dp,
            aspectRatio = AspectRatio.ONE_ONE,
            useLandscapeAspectRatio = true
        )
        assertThat(portraitFoldableOneOne).isEqualTo(DpSize(840.dp, 840.dp))

        val landscapeFoldableFourThree = calculateViewfinderSize(
            maxWidth = 900.dp,
            maxHeight = 840.dp,
            aspectRatio = AspectRatio.THREE_FOUR,
            useLandscapeAspectRatio = true
        )
        assertThat(landscapeFoldableFourThree.width.value).isWithin(0.01f).of(900f)
        assertThat(landscapeFoldableFourThree.height.value).isWithin(0.01f).of(675f)
    }

    @Test
    fun calculateViewfinderSize_zeroOrNegativeBounds_returnsZero() {
        assertThat(
            calculateViewfinderSize(
                maxWidth = 0.dp,
                maxHeight = 800.dp,
                aspectRatio = AspectRatio.THREE_FOUR,
                useLandscapeAspectRatio = true
            )
        ).isEqualTo(DpSize.Zero)

        assertThat(
            calculateViewfinderSize(
                maxWidth = 412.dp,
                maxHeight = 0.dp,
                aspectRatio = AspectRatio.THREE_FOUR,
                useLandscapeAspectRatio = false
            )
        ).isEqualTo(DpSize.Zero)

        assertThat(
            calculateViewfinderSize(
                maxWidth = (-1).dp,
                maxHeight = 800.dp,
                aspectRatio = AspectRatio.ONE_ONE,
                useLandscapeAspectRatio = false
            )
        ).isEqualTo(DpSize.Zero)
    }

    @Test
    fun previewDisplay_topCenteredDefault_positionsViewfinderAndUpdatesOverlapTargetBounds() {
        val targetBoundsState = mutableStateOf(Rect.Zero)

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalOverlapTargetBounds provides targetBoundsState,
                LocalDisableAnimations provides true
            ) {
                Box(modifier = Modifier.size(width = 300.dp, height = 500.dp)) {
                    PreviewDisplay(
                        previewDisplayUiState = createUiState(AspectRatio.THREE_FOUR),
                        onTapToFocus = { _, _ -> },
                        onFlipCamera = {},
                        onScaleZoom = {},
                        onRequestWindowColorMode = {},
                        surfaceRequest = null,
                        focusMeteringUiState = FocusMeteringUiState.Unspecified
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        val bounds = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getUnclippedBoundsInRoot()
        assertThat(bounds.left).isEqualTo(0.dp)
        assertThat(bounds.top).isEqualTo(0.dp)
        assertThat(bounds.width).isEqualTo(300.dp)
        assertThat(bounds.height).isEqualTo(400.dp)

        assertThat(targetBoundsState.value).isEqualTo(Rect(0f, 0f, 300f, 400f))
    }

    @Test
    fun previewDisplay_centeredLandscapeFraming_updatesBoundsAndOverlapTargetOnRatioChange() {
        val targetBoundsState = mutableStateOf(Rect.Zero)
        var selectedRatio by mutableStateOf(AspectRatio.THREE_FOUR)

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalOverlapTargetBounds provides targetBoundsState,
                LocalDisableAnimations provides true
            ) {
                Box(modifier = Modifier.size(width = 1280.dp, height = 800.dp)) {
                    PreviewDisplay(
                        previewDisplayUiState = createUiState(selectedRatio),
                        onTapToFocus = { _, _ -> },
                        onFlipCamera = {},
                        onScaleZoom = {},
                        onRequestWindowColorMode = {},
                        surfaceRequest = null,
                        focusMeteringUiState = FocusMeteringUiState.Unspecified,
                        contentAlignment = Alignment.Center,
                        useLandscapeAspectRatio = true
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        val pillarboxBounds =
            composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getUnclippedBoundsInRoot()
        assertThat(pillarboxBounds.left.value).isWithin(1f).of(106.5f)
        assertThat(pillarboxBounds.top).isEqualTo(0.dp)
        assertThat(pillarboxBounds.width.value).isWithin(1f).of(1067f)
        assertThat(pillarboxBounds.height).isEqualTo(800.dp)
        assertThat(targetBoundsState.value.left).isWithin(1f).of(106.5f)
        assertThat(targetBoundsState.value.top).isEqualTo(0f)
        assertThat(targetBoundsState.value.width).isWithin(1f).of(1067f)
        assertThat(targetBoundsState.value.height).isEqualTo(800f)

        selectedRatio = AspectRatio.NINE_SIXTEEN
        composeTestRule.waitForIdle()

        val letterboxBounds =
            composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getUnclippedBoundsInRoot()
        assertThat(letterboxBounds.left).isEqualTo(0.dp)
        assertThat(letterboxBounds.top).isEqualTo(40.dp)
        assertThat(letterboxBounds.width).isEqualTo(1280.dp)
        assertThat(letterboxBounds.height).isEqualTo(720.dp)
        assertThat(targetBoundsState.value).isEqualTo(Rect(0f, 40f, 1280f, 760f))
    }

    @Test
    fun previewDisplay_ltrAndRtl_produceIdenticalTapToFocusCoordinatesAndIndicatorBounds() {
        val surfaceRequest = createFakeSurfaceRequest(width = 600, height = 800)
        var layoutDirection by mutableStateOf(LayoutDirection.Ltr)
        var focusMeteringUiState by
            mutableStateOf<FocusMeteringUiState>(FocusMeteringUiState.Unspecified)
        val recordedTaps = mutableListOf<Offset>()
        var flipCount = 0

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides layoutDirection,
                LocalDisableAnimations provides true
            ) {
                Box(modifier = Modifier.size(width = 300.dp, height = 400.dp)) {
                    PreviewDisplay(
                        previewDisplayUiState = createUiState(AspectRatio.THREE_FOUR),
                        onTapToFocus = { x, y -> recordedTaps.add(Offset(x, y)) },
                        onFlipCamera = { flipCount++ },
                        onScaleZoom = {},
                        onRequestWindowColorMode = {},
                        surfaceRequest = surfaceRequest,
                        focusMeteringUiState = focusMeteringUiState
                    )
                }
            }
        }

        composeTestRule.waitForIdle()

        // Tap at an asymmetric physical point (left quarter of the 300x400 viewfinder) in LTR.
        val physicalTapOffset = Offset(75f, 120f)
        composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).performTouchInput {
            click(physicalTapOffset)
        }
        composeTestRule.mainClock.advanceTimeBy(500L)
        composeTestRule.waitForIdle()

        assertThat(recordedTaps).hasSize(1)
        val ltrTap = recordedTaps.single()
        assertThat(ltrTap.x).isLessThan(300f)

        focusMeteringUiState = FocusMeteringUiState.Specified(
            surfaceCoordinates = ltrTap,
            status = FocusMeteringUiState.Status.RUNNING
        )
        composeTestRule.waitForIdle()

        val ltrIndicatorBounds =
            composeTestRule.onNodeWithTag(FOCUS_METERING_INDICATOR_TAG).getUnclippedBoundsInRoot()
        assertThat(ltrIndicatorBounds.left.value).isLessThan(150f)

        // Switch ambient layout direction to RTL and repeat the identical physical tap.
        recordedTaps.clear()
        focusMeteringUiState = FocusMeteringUiState.Unspecified
        layoutDirection = LayoutDirection.Rtl
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).performTouchInput {
            click(physicalTapOffset)
        }
        composeTestRule.mainClock.advanceTimeBy(500L)
        composeTestRule.waitForIdle()

        assertThat(recordedTaps).hasSize(1)
        val rtlTap = recordedTaps.single()
        assertThat(rtlTap.x).isWithin(0.01f).of(ltrTap.x)
        assertThat(rtlTap.y).isWithin(0.01f).of(ltrTap.y)

        focusMeteringUiState = FocusMeteringUiState.Specified(
            surfaceCoordinates = rtlTap,
            status = FocusMeteringUiState.Status.RUNNING
        )
        composeTestRule.waitForIdle()

        val rtlIndicatorBounds =
            composeTestRule.onNodeWithTag(FOCUS_METERING_INDICATOR_TAG).getUnclippedBoundsInRoot()
        assertThat(rtlIndicatorBounds).isEqualTo(ltrIndicatorBounds)

        // Verify double-tap flip callback still dispatches through rememberUpdatedState.
        composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).performTouchInput {
            doubleClick(physicalTapOffset)
        }
        composeTestRule.mainClock.advanceTimeBy(500L)
        composeTestRule.waitForIdle()
        assertThat(flipCount).isEqualTo(1)
    }

    @Test
    fun previewDisplay_updatedCallbacksAndPinchZoom_dispatchLatestHandlers() {
        val surfaceRequest = createFakeSurfaceRequest(width = 600, height = 800)
        val zoomFactors = mutableListOf<Float>()
        var activeGeneration by mutableStateOf(1)
        val flippedGenerations = mutableListOf<Int>()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                Box(modifier = Modifier.size(width = 300.dp, height = 400.dp)) {
                    val capturedGeneration = activeGeneration
                    PreviewDisplay(
                        previewDisplayUiState = createUiState(AspectRatio.THREE_FOUR),
                        onTapToFocus = { _, _ -> },
                        onFlipCamera = { flippedGenerations.add(capturedGeneration) },
                        onScaleZoom = { zoom -> zoomFactors.add(zoom) },
                        onRequestWindowColorMode = {},
                        surfaceRequest = surfaceRequest,
                        focusMeteringUiState = FocusMeteringUiState.Unspecified
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        activeGeneration = 2
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).performTouchInput {
            doubleClick(Offset(150f, 200f))
        }
        composeTestRule.mainClock.advanceTimeBy(500L)
        composeTestRule.waitForIdle()
        assertThat(flippedGenerations).containsExactly(2)

        composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).performTouchInput {
            pinch(
                start0 = Offset(100f, 200f),
                end0 = Offset(50f, 200f),
                start1 = Offset(200f, 200f),
                end1 = Offset(250f, 200f)
            )
        }
        composeTestRule.waitForIdle()
        assertThat(zoomFactors).isNotEmpty()
        assertThat(zoomFactors.any { it > 1f }).isTrue()
    }

    @Test
    fun previewDisplay_loadingState_withAnimationsDisabled_settlesAndExposesLoadingSemantics() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val loadingDescription = context.getString(R.string.camera_not_ready)
        assertThat(loadingDescription).isEqualTo("Camera Loading…")

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                Box(modifier = Modifier.size(width = 300.dp, height = 400.dp)) {
                    PreviewDisplay(
                        previewDisplayUiState = createUiState(AspectRatio.THREE_FOUR),
                        onTapToFocus = { _, _ -> },
                        onFlipCamera = {},
                        onScaleZoom = {},
                        onRequestWindowColorMode = {},
                        surfaceRequest = null,
                        focusMeteringUiState = FocusMeteringUiState.Unspecified
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription(loadingDescription)
            .assertIsDisplayed()
            .assertContentDescriptionEquals("Camera Loading…")
            .assertRangeInfoEquals(ProgressBarRangeInfo.Indeterminate)
    }

    @Test
    fun previewDisplay_viewfinder_exposesCenterFocusSemanticsAndKeyboardActivation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val viewfinderDescription =
            context.getString(R.string.camera_viewfinder_content_description)
        val focusActionLabel = context.getString(R.string.preview_tap_to_focus_action_label)
        assertThat(viewfinderDescription).isEqualTo("Camera viewfinder")
        assertThat(focusActionLabel).isEqualTo("Focus center")

        val surfaceRequest = createFakeSurfaceRequest(width = 300, height = 400)
        val recordedTaps = mutableListOf<Offset>()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                Box(modifier = Modifier.size(width = 300.dp, height = 400.dp)) {
                    PreviewDisplay(
                        previewDisplayUiState = createUiState(AspectRatio.THREE_FOUR),
                        onTapToFocus = { x, y -> recordedTaps.add(Offset(x, y)) },
                        onFlipCamera = {},
                        onScaleZoom = {},
                        onRequestWindowColorMode = {},
                        surfaceRequest = surfaceRequest,
                        focusMeteringUiState = FocusMeteringUiState.Unspecified
                    )
                }
            }
        }

        composeTestRule.waitForIdle()

        val viewfinderNode = composeTestRule.onNodeWithContentDescription("Camera viewfinder")
        viewfinderNode
            .assertIsDisplayed()
            .assertContentDescriptionEquals("Camera viewfinder")
            .assert(isFocusable())
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Role))

        val onClickAction =
            viewfinderNode.fetchSemanticsNode().config.getOrNull(SemanticsActions.OnClick)
        assertThat(onClickAction).isNotNull()
        assertThat(onClickAction?.label).isEqualTo("Focus center")

        viewfinderNode.performSemanticsAction(SemanticsActions.OnClick)
        composeTestRule.waitForIdle()
        assertThat(recordedTaps).hasSize(1)
        assertThat(recordedTaps.single().x).isWithin(0.5f).of(150f)
        assertThat(recordedTaps.single().y).isWithin(0.5f).of(200f)

        viewfinderNode.performSemanticsAction(SemanticsActions.RequestFocus)
        viewfinderNode.assertIsFocused()

        val activationKeyCodes = listOf(
            AndroidKeyEvent.KEYCODE_ENTER,
            AndroidKeyEvent.KEYCODE_NUMPAD_ENTER,
            AndroidKeyEvent.KEYCODE_DPAD_CENTER,
            AndroidKeyEvent.KEYCODE_SPACE
        )
        activationKeyCodes.forEach { keyCode ->
            recordedTaps.clear()
            val downConsumed = viewfinderNode.performKeyPress(
                KeyEvent(AndroidKeyEvent(AndroidKeyEvent.ACTION_DOWN, keyCode))
            )
            assertThat(downConsumed).isTrue()
            assertThat(recordedTaps).isEmpty()

            val upConsumed = viewfinderNode.performKeyPress(
                KeyEvent(AndroidKeyEvent(AndroidKeyEvent.ACTION_UP, keyCode))
            )
            assertThat(upConsumed).isTrue()
            assertThat(recordedTaps).hasSize(1)
            assertThat(recordedTaps.single().x).isWithin(0.5f).of(150f)
            assertThat(recordedTaps.single().y).isWithin(0.5f).of(200f)
        }

        recordedTaps.clear()
        val nonActivationConsumed = viewfinderNode.performKeyPress(
            KeyEvent(AndroidKeyEvent(AndroidKeyEvent.ACTION_UP, AndroidKeyEvent.KEYCODE_A))
        )
        assertThat(nonActivationConsumed).isFalse()
        assertThat(recordedTaps).isEmpty()
    }

    @Test
    fun previewDisplay_viewfinderBelowMinimumTouchTarget_disablesFocusAndClickSemantics() {
        val surfaceRequest = createFakeSurfaceRequest(width = 32, height = 32)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                Box(modifier = Modifier.size(width = 32.dp, height = 32.dp)) {
                    PreviewDisplay(
                        previewDisplayUiState = createUiState(AspectRatio.ONE_ONE),
                        onTapToFocus = { _, _ -> },
                        onFlipCamera = {},
                        onScaleZoom = {},
                        onRequestWindowColorMode = {},
                        surfaceRequest = surfaceRequest,
                        focusMeteringUiState = FocusMeteringUiState.Unspecified
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription("Camera viewfinder")
            .assertIsDisplayed()
            .assert(isNotFocusable())
            .assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
    }

    @Test
    fun previewDisplay_captureBlink_skipsZeroAlphaStrobeWhenAnimationsDisabled() {
        val surfaceRequest = createFakeSurfaceRequest(width = 300, height = 400)
        var lastBlinkTimeStamp by mutableLongStateOf(0L)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                Box(modifier = Modifier.size(width = 300.dp, height = 400.dp)) {
                    PreviewDisplay(
                        previewDisplayUiState = createUiState(
                            aspectRatio = AspectRatio.THREE_FOUR,
                            lastBlinkTimeStamp = lastBlinkTimeStamp
                        ),
                        onTapToFocus = { _, _ -> },
                        onFlipCamera = {},
                        onScaleZoom = {},
                        onRequestWindowColorMode = {},
                        surfaceRequest = surfaceRequest,
                        focusMeteringUiState = FocusMeteringUiState.Unspecified
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        val alphaProvider = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY)
            .fetchSemanticsNode()
            .config[PreviewBlinkAlphaProviderKey]
        assertThat(alphaProvider()).isEqualTo(1f)

        composeTestRule.mainClock.autoAdvance = false
        try {
            lastBlinkTimeStamp = 1_000L
            val observedAlphas = mutableListOf<Float>()
            repeat(15) {
                composeTestRule.mainClock.advanceTimeBy(16L)
                observedAlphas.add(alphaProvider())
            }
            assertThat(observedAlphas).isNotEmpty()
            assertThat(observedAlphas.all { it == 1f }).isTrue()
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun previewDisplay_captureBlink_animatesToZeroAndRecoversWhenAnimationsEnabled() {
        val surfaceRequest = createFakeSurfaceRequest(width = 300, height = 400)
        var lastBlinkTimeStamp by mutableLongStateOf(0L)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides false) {
                Box(modifier = Modifier.size(width = 300.dp, height = 400.dp)) {
                    PreviewDisplay(
                        previewDisplayUiState = createUiState(
                            aspectRatio = AspectRatio.THREE_FOUR,
                            lastBlinkTimeStamp = lastBlinkTimeStamp
                        ),
                        onTapToFocus = { _, _ -> },
                        onFlipCamera = {},
                        onScaleZoom = {},
                        onRequestWindowColorMode = {},
                        surfaceRequest = surfaceRequest,
                        focusMeteringUiState = FocusMeteringUiState.Unspecified
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        val alphaProvider = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY)
            .fetchSemanticsNode()
            .config[PreviewBlinkAlphaProviderKey]
        assertThat(alphaProvider()).isEqualTo(1f)

        composeTestRule.mainClock.autoAdvance = false
        try {
            lastBlinkTimeStamp = 1_000L
            val observedAlphas = mutableListOf<Float>()
            repeat(20) {
                Snapshot.sendApplyNotifications()
                composeTestRule.mainClock.advanceTimeBy(16L)
                observedAlphas.add(alphaProvider())
            }
            assertThat(observedAlphas).contains(0f)
            assertThat(observedAlphas.last()).isEqualTo(1f)
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun previewDisplay_withHdrSurfaceRequest_requestsColorModeHdrAcrossAllPostures() {
        val hdrSurfaceRequest = createFakeSurfaceRequest(
            width = 1920,
            height = 1080,
            dynamicRange = CXDynamicRange.HLG_10_BIT
        )
        var containerSize by mutableStateOf(DpSize(412.dp, 915.dp))
        var windowRotation by mutableStateOf(DeviceRotation.Natural)
        val requestedColorModes = mutableListOf<Int>()

        composeTestRule.setContent {
            CaptureScaffoldLayout(
                modifier = Modifier.size(containerSize),
                deviceRotation = windowRotation,
                windowRotation = windowRotation,
                viewfinder = { vfModifier ->
                    PreviewDisplay(
                        modifier = vfModifier,
                        previewDisplayUiState = createUiState(AspectRatio.THREE_FOUR),
                        onTapToFocus = { _, _ -> },
                        onFlipCamera = {},
                        onScaleZoom = {},
                        onRequestWindowColorMode = { requestedColorModes += it },
                        surfaceRequest = hdrSurfaceRequest,
                        focusMeteringUiState = FocusMeteringUiState.Unspecified,
                        useLandscapeAspectRatio = true
                    )
                }
            )
        }
        composeTestRule.waitForIdle()
        assertThat(requestedColorModes.last()).isEqualTo(ActivityInfo.COLOR_MODE_HDR)

        // Counter-rotated horizontal compact split-screen (800x400dp) preserves EXTERNAL + HDR.
        containerSize = DpSize(800.dp, 400.dp)
        windowRotation = DeviceRotation.Rotated90
        composeTestRule.waitForIdle()
        assertThat(requestedColorModes.last()).isEqualTo(ActivityInfo.COLOR_MODE_HDR)

        // Side-rail tablet landscape (1280x800dp) and round-trip back to compact portrait
        // (412x915dp) preserve EXTERNAL + HDR without resetting to COLOR_MODE_DEFAULT.
        containerSize = DpSize(1280.dp, 800.dp)
        windowRotation = DeviceRotation.Natural
        composeTestRule.waitForIdle()
        assertThat(requestedColorModes.last()).isEqualTo(ActivityInfo.COLOR_MODE_HDR)

        containerSize = DpSize(412.dp, 915.dp)
        composeTestRule.waitForIdle()
        assertThat(requestedColorModes.last()).isEqualTo(ActivityInfo.COLOR_MODE_HDR)
        assertThat(requestedColorModes).doesNotContain(ActivityInfo.COLOR_MODE_DEFAULT)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun previewDisplay_portraitWindow_usesPortraitAspectRatio() {
        var aspectRatio by mutableStateOf(AspectRatio.THREE_FOUR)
        setPreviewContent { aspectRatio }

        var bounds = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getUnclippedBoundsInRoot()
        assertThat(bounds.width.value).isWithin(0.5f).of(360f)
        assertThat(bounds.height.value).isWithin(0.5f).of(480f)

        composeTestRule.runOnIdle { aspectRatio = AspectRatio.NINE_SIXTEEN }
        composeTestRule.waitForIdle()
        bounds = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getUnclippedBoundsInRoot()
        assertThat(bounds.width.value).isWithin(0.5f).of(360f)
        assertThat(bounds.height.value).isWithin(0.5f).of(640f)

        composeTestRule.runOnIdle { aspectRatio = AspectRatio.ONE_ONE }
        composeTestRule.waitForIdle()
        bounds = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getUnclippedBoundsInRoot()
        assertThat(bounds.width.value).isWithin(0.5f).of(360f)
        assertThat(bounds.height.value).isWithin(0.5f).of(360f)
    }

    @Test
    @Config(qualifiers = "w800dp-h360dp-land")
    fun previewDisplay_landscapeWindow_usesLandscapeAspectRatio() {
        var aspectRatio by mutableStateOf(AspectRatio.THREE_FOUR)
        setPreviewContent { aspectRatio }

        var bounds = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getUnclippedBoundsInRoot()
        assertThat(bounds.width.value).isWithin(0.5f).of(480f)
        assertThat(bounds.height.value).isWithin(0.5f).of(360f)

        composeTestRule.runOnIdle { aspectRatio = AspectRatio.NINE_SIXTEEN }
        composeTestRule.waitForIdle()
        bounds = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getUnclippedBoundsInRoot()
        assertThat(bounds.width.value).isWithin(0.5f).of(640f)
        assertThat(bounds.height.value).isWithin(0.5f).of(360f)

        composeTestRule.runOnIdle { aspectRatio = AspectRatio.ONE_ONE }
        composeTestRule.waitForIdle()
        bounds = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getUnclippedBoundsInRoot()
        assertThat(bounds.width.value).isWithin(0.5f).of(360f)
        assertThat(bounds.height.value).isWithin(0.5f).of(360f)
    }

    @Test
    @Config(qualifiers = "w800dp-h360dp-land")
    fun previewDisplay_landscapeWindow_portraitPreview_usesPortraitAspectRatio() {
        var aspectRatio by mutableStateOf(AspectRatio.THREE_FOUR)
        setPreviewContent(isPreviewLandscape = false) { aspectRatio }

        var bounds = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getUnclippedBoundsInRoot()
        assertThat(bounds.width.value).isWithin(0.5f).of(270f)
        assertThat(bounds.height.value).isWithin(0.5f).of(360f)

        composeTestRule.runOnIdle { aspectRatio = AspectRatio.NINE_SIXTEEN }
        composeTestRule.waitForIdle()
        bounds = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getUnclippedBoundsInRoot()
        assertThat(bounds.width.value).isWithin(0.5f).of(202.5f)
        assertThat(bounds.height.value).isWithin(0.5f).of(360f)

        composeTestRule.runOnIdle { aspectRatio = AspectRatio.ONE_ONE }
        composeTestRule.waitForIdle()
        bounds = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getUnclippedBoundsInRoot()
        assertThat(bounds.width.value).isWithin(0.5f).of(360f)
        assertThat(bounds.height.value).isWithin(0.5f).of(360f)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun previewDisplay_portraitWindow_landscapePreview_usesLandscapeAspectRatio() {
        var aspectRatio by mutableStateOf(AspectRatio.THREE_FOUR)
        val solution = CameraLayoutSolver.solve(
            CameraLayoutDefaults.spec(),
            CameraWindow(width = 360.dp, height = 800.dp, topInset = 48.dp, navInset = 24.dp)
        )
        setPreviewContent(isPreviewLandscape = true, layoutSolution = solution) { aspectRatio }

        var bounds = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getUnclippedBoundsInRoot()
        assertThat(bounds.width.value).isWithin(0.5f).of(360f)
        assertThat(bounds.height.value).isWithin(0.5f).of(270f)

        composeTestRule.runOnIdle { aspectRatio = AspectRatio.NINE_SIXTEEN }
        composeTestRule.waitForIdle()
        bounds = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getUnclippedBoundsInRoot()
        assertThat(bounds.width.value).isWithin(0.5f).of(360f)
        assertThat(bounds.height.value).isWithin(0.5f).of(202.5f)

        composeTestRule.runOnIdle { aspectRatio = AspectRatio.ONE_ONE }
        composeTestRule.waitForIdle()
        bounds = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getUnclippedBoundsInRoot()
        assertThat(bounds.width.value).isWithin(0.5f).of(360f)
        assertThat(bounds.height.value).isWithin(0.5f).of(360f)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp")
    fun previewDisplay_withoutSurfaceRequest_doesNotDrawGridOverLoadingIndicator() {
        setPreviewContent(gridTypeProvider = { GridType.THREE_BY_THREE }) { AspectRatio.THREE_FOUR }

        composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).assertIsDisplayed()
        composeTestRule.onNodeWithTag(GRID_OVERLAY_TAG).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w800dp-h360dp-land")
    fun previewDisplay_horizontalCompactWindow_respectsSolvedBandAndPortraitPreviewGuard() {
        var aspectRatio by mutableStateOf(AspectRatio.THREE_FOUR)
        var isPreviewLandscape by mutableStateOf<Boolean?>(true)
        var compactCounterRotation by mutableStateOf(DeviceRotation.Rotated270)
        val solution = CameraLayoutSolver.solve(
            CameraLayoutDefaults.spec(),
            CameraWindow(width = 360.dp, height = 800.dp, topInset = 48.dp, navInset = 24.dp)
        )

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalDisableAnimations provides true,
                LocalOverlapTargetBounds provides remember { mutableStateOf(Rect.Zero) },
                LocalCameraLayoutSolution provides solution,
                LocalCompactCounterRotation provides compactCounterRotation
            ) {
                PreviewDisplay(
                    previewDisplayUiState = createUiState(
                        aspectRatio = aspectRatio,
                        isPreviewLandscape = isPreviewLandscape
                    ),
                    onTapToFocus = { _, _ -> },
                    onFlipCamera = {},
                    onScaleZoom = {},
                    onRequestWindowColorMode = {},
                    surfaceRequest = null,
                    focusMeteringUiState = FocusMeteringUiState.Unspecified
                )
            }
        }
        composeTestRule.waitForIdle()

        val expectedBandTop = solution.viewfinderBandFor(AspectRatio.THREE_FOUR.toFloat())!!.top
        var bounds = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getUnclippedBoundsInRoot()
        assertThat(bounds.width.value).isWithin(0.5f).of(480f)
        assertThat(bounds.height.value).isWithin(0.5f).of(360f)
        assertThat(bounds.left.value).isWithin(0.5f).of(expectedBandTop.value)

        // Flipping counter-rotation to Rotated90 mirrors the solved band to the opposite edge.
        composeTestRule.runOnIdle { compactCounterRotation = DeviceRotation.Rotated90 }
        composeTestRule.waitForIdle()
        bounds = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getUnclippedBoundsInRoot()
        assertThat(bounds.width.value).isWithin(0.5f).of(480f)
        assertThat(bounds.height.value).isWithin(0.5f).of(360f)
        assertThat(bounds.left.value).isWithin(0.5f).of(800f - expectedBandTop.value - 480f)

        // Switching to 9:16 updates the solved horizontal band cleanly.
        composeTestRule.runOnIdle { aspectRatio = AspectRatio.NINE_SIXTEEN }
        composeTestRule.waitForIdle()
        bounds = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getUnclippedBoundsInRoot()
        assertThat(bounds.width.value).isWithin(0.5f).of(640f)
        assertThat(bounds.height.value).isWithin(0.5f).of(360f)

        // When the camera reports a portrait stream (isPreviewLandscape = false), fall back to
        // portrait framing rather than stretching into the horizontal solved band.
        composeTestRule.runOnIdle {
            aspectRatio = AspectRatio.THREE_FOUR
            isPreviewLandscape = false
        }
        composeTestRule.waitForIdle()
        bounds = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getUnclippedBoundsInRoot()
        assertThat(bounds.width.value).isWithin(0.5f).of(270f)
        assertThat(bounds.height.value).isWithin(0.5f).of(360f)
    }

    @Test
    @Config(qualifiers = "w800dp-h800dp")
    fun previewDisplay_syncsPreviewOrientationOnFirstFrameOfWindowRotation() {
        var windowRotation by mutableStateOf(DeviceRotation.Natural)
        var isPreviewLandscape by mutableStateOf<Boolean?>(false)
        var previewWindowRotation by mutableStateOf<DeviceRotation?>(DeviceRotation.Natural)

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalDisableAnimations provides true,
                LocalOverlapTargetBounds provides remember { mutableStateOf(Rect.Zero) },
                LocalWindowRotation provides windowRotation
            ) {
                PreviewDisplay(
                    previewDisplayUiState = createUiState(
                        aspectRatio = AspectRatio.THREE_FOUR,
                        isPreviewLandscape = isPreviewLandscape,
                        previewWindowRotation = previewWindowRotation
                    ),
                    onTapToFocus = { _, _ -> },
                    onFlipCamera = {},
                    onScaleZoom = {},
                    onRequestWindowColorMode = {},
                    surfaceRequest = null,
                    focusMeteringUiState = FocusMeteringUiState.Unspecified
                )
            }
        }
        composeTestRule.waitForIdle()

        // Initially portrait 3:4 (600x800 inside 800x800).
        var bounds = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getUnclippedBoundsInRoot()
        assertThat(bounds.width.value).isWithin(0.5f).of(600f)
        assertThat(bounds.height.value).isWithin(0.5f).of(800f)

        // Simulate Frame 0 of a 90-degree window rotation before CameraState updates:
        // LocalWindowRotation changes immediately while isPreviewLandscape/previewWindowRotation
        // still hold the previous portrait values. PreviewDisplay must flip to 4:3 immediately.
        composeTestRule.runOnIdle { windowRotation = DeviceRotation.Rotated270 }
        composeTestRule.waitForIdle()
        bounds = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getUnclippedBoundsInRoot()
        assertThat(bounds.width.value).isWithin(0.5f).of(800f)
        assertThat(bounds.height.value).isWithin(0.5f).of(600f)

        // When CameraState catches up asynchronously, bounds remain stable at 800x600.
        composeTestRule.runOnIdle {
            isPreviewLandscape = true
            previewWindowRotation = DeviceRotation.Rotated270
        }
        composeTestRule.waitForIdle()
        bounds = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getUnclippedBoundsInRoot()
        assertThat(bounds.width.value).isWithin(0.5f).of(800f)
        assertThat(bounds.height.value).isWithin(0.5f).of(600f)

        // A 180-degree flip preserves landscape parity immediately.
        composeTestRule.runOnIdle { windowRotation = DeviceRotation.Rotated90 }
        composeTestRule.waitForIdle()
        bounds = composeTestRule.onNodeWithTag(PREVIEW_DISPLAY).getUnclippedBoundsInRoot()
        assertThat(bounds.width.value).isWithin(0.5f).of(800f)
        assertThat(bounds.height.value).isWithin(0.5f).of(600f)
    }

    private fun setPreviewContent(
        isPreviewLandscape: Boolean? = null,
        layoutSolution: CameraLayoutSolution? = null,
        gridTypeProvider: () -> GridType = { GridType.NONE },
        selectedAspectRatioProvider: () -> AspectRatio
    ) {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalDisableAnimations provides true,
                LocalOverlapTargetBounds provides remember { mutableStateOf(Rect.Zero) },
                LocalCameraLayoutSolution provides layoutSolution
            ) {
                PreviewDisplay(
                    previewDisplayUiState = createUiState(
                        aspectRatio = selectedAspectRatioProvider(),
                        isPreviewLandscape = isPreviewLandscape,
                        gridType = gridTypeProvider()
                    ),
                    onTapToFocus = { _, _ -> },
                    onFlipCamera = {},
                    onScaleZoom = {},
                    onRequestWindowColorMode = {},
                    surfaceRequest = null,
                    focusMeteringUiState = FocusMeteringUiState.Unspecified
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun createUiState(
        aspectRatio: AspectRatio,
        lastBlinkTimeStamp: Long = 0L,
        isPreviewLandscape: Boolean? = null,
        previewWindowRotation: DeviceRotation? = null,
        gridType: GridType = GridType.NONE
    ): PreviewDisplayUiState = PreviewDisplayUiState(
        lastBlinkTimeStamp = lastBlinkTimeStamp,
        isPreviewLandscape = isPreviewLandscape,
        previewWindowRotation = previewWindowRotation,
        gridType = gridType,
        aspectRatioUiState = AspectRatioUiState.Available(
            selectedAspectRatio = aspectRatio,
            availableAspectRatios = listOf(
                SingleSelectableUiState.SelectableUi(AspectRatio.THREE_FOUR),
                SingleSelectableUiState.SelectableUi(AspectRatio.NINE_SIXTEEN),
                SingleSelectableUiState.SelectableUi(AspectRatio.ONE_ONE)
            )
        )
    )

    @SuppressLint("RestrictedApi")
    private fun createFakeSurfaceRequest(
        width: Int,
        height: Int,
        dynamicRange: CXDynamicRange = CXDynamicRange.SDR
    ): SurfaceRequest {
        val fakeCameraInfo = Proxy.newProxyInstance(
            CameraInfoInternal::class.java.classLoader,
            arrayOf(CameraInfoInternal::class.java)
        ) { proxy, method, args ->
            when (method.name) {
                "equals" -> proxy === args?.firstOrNull()
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> "FakeCameraInfoInternal"
                "getSensorRotationDegrees" -> 0
                else -> when (method.returnType) {
                    Boolean::class.javaPrimitiveType -> false
                    Int::class.javaPrimitiveType -> 0
                    Long::class.javaPrimitiveType -> 0L
                    Float::class.javaPrimitiveType -> 0f
                    Double::class.javaPrimitiveType -> 0.0
                    else -> null
                }
            }
        } as CameraInfoInternal

        val fakeCamera = Proxy.newProxyInstance(
            CameraInternal::class.java.classLoader,
            arrayOf(CameraInternal::class.java)
        ) { proxy, method, args ->
            when (method.name) {
                "equals" -> proxy === args?.firstOrNull()
                "hashCode" -> System.identityHashCode(proxy)
                "toString" -> "FakeCameraInternal"
                "getHasTransform" -> true
                "isFrontFacing" -> false
                "isRemoved" -> false
                "getCameraInfoInternal", "getCameraInfo" -> fakeCameraInfo
                else -> when (method.returnType) {
                    Boolean::class.javaPrimitiveType -> false
                    Int::class.javaPrimitiveType -> 0
                    Long::class.javaPrimitiveType -> 0L
                    Float::class.javaPrimitiveType -> 0f
                    Double::class.javaPrimitiveType -> 0.0
                    else -> null
                }
            }
        } as CameraInternal

        return SurfaceRequest(
            Size(width, height),
            fakeCamera,
            dynamicRange,
            SurfaceRequest.FRAME_RATE_RANGE_UNSPECIFIED
        ) {}.also { request ->
            request.updateTransformationInfo(
                SurfaceRequest.TransformationInfo.of(
                    AndroidRect(0, 0, width, height),
                    0,
                    Surface.ROTATION_0,
                    true,
                    Matrix(),
                    false
                )
            )
            createdSurfaceRequests.add(request)
        }
    }
}
