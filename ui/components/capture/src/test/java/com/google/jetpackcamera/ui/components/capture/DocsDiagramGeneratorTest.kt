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

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.view.View
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.core.camera.concurrent.R as ConcurrentR
import com.google.jetpackcamera.core.camera.night.R as NightR
import com.google.jetpackcamera.model.AspectRatio
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.model.CaptureSubModeId
import com.google.jetpackcamera.model.DynamicRange
import com.google.jetpackcamera.model.FlashMode
import com.google.jetpackcamera.model.GridType
import com.google.jetpackcamera.model.ImageOutputFormat
import com.google.jetpackcamera.model.LensFacing
import com.google.jetpackcamera.model.MediaDescriptor
import com.google.jetpackcamera.model.StabilizationMode
import com.google.jetpackcamera.model.VideoQuality
import com.google.jetpackcamera.ui.components.capture.quicksettings.NoOpQuickSettingsController
import com.google.jetpackcamera.ui.components.capture.quicksettings.QuickSettingsContent
import com.google.jetpackcamera.ui.components.capture.quicksettings.ui.FlashModeIndicator
import com.google.jetpackcamera.ui.components.capture.quicksettings.ui.HdrIndicator
import com.google.jetpackcamera.ui.components.capture.quicksettings.ui.ToggleQuickSettingsButton
import com.google.jetpackcamera.ui.uistate.SingleSelectableUiState
import com.google.jetpackcamera.ui.uistate.capture.AspectRatioUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureModeToggleUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureModeUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureSubModeOption
import com.google.jetpackcamera.ui.uistate.capture.CaptureSubModeUiState
import com.google.jetpackcamera.ui.uistate.capture.ElapsedTimeUiState
import com.google.jetpackcamera.ui.uistate.capture.FlashModeUiState
import com.google.jetpackcamera.ui.uistate.capture.FlipLensUiState
import com.google.jetpackcamera.ui.uistate.capture.HdrUiState
import com.google.jetpackcamera.ui.uistate.capture.ImageWellUiState
import com.google.jetpackcamera.ui.uistate.capture.StabilizationUiState
import com.google.jetpackcamera.ui.uistate.capture.ZoomControlUiState
import com.google.jetpackcamera.ui.uistate.capture.compound.QuickSettingsUiState
import com.google.jetpackcamera.ui.uistateadapter.capture.R as UiStateAdapterR
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Verifies the Jetpack Compose showcase layouts used in repository documentation and optionally
 * regenerates the PNG diagrams in `docs/images/`.
 *
 * Normal unit test runs compose each showcase screen, assert that every documented control is
 * visible with valid layout bounds, and do not write files to disk.
 *
 * To regenerate the README diagrams from the current Compose implementation:
 * ```
 * JCA_GENERATE_DOCS_IMAGES=true ./gradlew :ui:components:capture:testStableDebugUnitTest \
 *   --tests "*.DocsDiagramGeneratorTest" --rerun-tasks
 * ```
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1280dp-h1000dp-xhdpi")
class DocsDiagramGeneratorTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun renderCaptureUiAnatomyDiagram() {
        val slots = docsCaptureSlots(
            captureButtonUiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.IMAGE_ONLY),
            includeModeCarousel = true,
            includeModeToggle = true,
            includeImageWell = true,
            includeQuickSettingsButton = true,
            includeFlipButton = true
        )
        val requiredTags = listOf(
            INDICATOR_PILL_TAG,
            GRID_OVERLAY_TAG,
            ZOOM_BUTTON_ROW_TAG,
            CaptureSubModeId.DEFAULT.carouselOptionTag,
            CAPTURE_BUTTON,
            IMAGE_WELL_TAG,
            FLIP_CAMERA_BUTTON,
            QUICK_SETTINGS_DROP_DOWN,
            CAPTURE_MODE_TOGGLE_BUTTON
        )
        var boundsByTag: Map<String, RectF> = emptyMap()
        val bitmaps = renderFrames(
            listOf(
                FrameSpec(
                    width = 390.dp,
                    height = 820.dp,
                    onAfterRender = { rendered ->
                        boundsByTag = requiredTags.associateWith { tag ->
                            val node = composeTestRule.onNodeWithTag(tag, useUnmergedTree = true)
                            node.assertIsDisplayed()
                            rendered.relativePxRect(node.getUnclippedBoundsInRoot())
                        }
                    }
                ) {
                    CompactPortraitLayout(
                        slots = slots,
                        viewfinder = { mod ->
                            DocsSyntheticViewfinder(
                                modifier = mod,
                                gridType = GridType.THREE_BY_THREE
                            )
                        }
                    )
                }
            )
        )

        boundsByTag.values.forEach { rect ->
            assertThat(rect.width()).isGreaterThan(0f)
            assertThat(rect.height()).isGreaterThan(0f)
        }

        maybeWriteDiagram("readme-ui-anatomy.png") {
            composeAnatomyDiagram(bitmaps[0], boundsByTag)
        }
        bitmaps.forEach(Bitmap::recycle)
    }

    @Test
    fun renderAdaptiveLayoutsDiagram() {
        val phoneSlots = docsCaptureSlots(
            captureButtonUiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.IMAGE_ONLY),
            includeModeCarousel = true,
            includeModeToggle = true,
            includeImageWell = true,
            includeQuickSettingsButton = true,
            includeFlipButton = true
        )
        val foldableSlots = docsCaptureSlots(
            captureButtonUiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD),
            includeModeCarousel = false,
            includeModeToggle = false,
            includeImageWell = true,
            includeQuickSettingsButton = true,
            includeFlipButton = true,
            isQuickSettingsOpen = true,
            includeQuickSettingsOverlay = true
        )
        val tabletSlots = docsCaptureSlots(
            captureButtonUiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.VIDEO_ONLY),
            selectedToggleCaptureMode = CaptureMode.VIDEO_ONLY,
            includeModeCarousel = true,
            includeModeToggle = true,
            includeImageWell = true,
            includeQuickSettingsButton = true,
            includeFlipButton = true
        )

        val bitmaps = renderFrames(
            listOf(
                FrameSpec(
                    width = 390.dp,
                    height = 820.dp,
                    onAfterRender = {
                        composeTestRule.onNodeWithTag(CAPTURE_BUTTON, useUnmergedTree = true)
                            .assertIsDisplayed()
                    }
                ) {
                    CompactPortraitLayout(
                        slots = phoneSlots,
                        viewfinder = { mod -> DocsSyntheticViewfinder(modifier = mod) }
                    )
                },
                FrameSpec(
                    width = 840.dp,
                    height = 840.dp,
                    onAfterRender = {
                        composeTestRule.onNodeWithTag(
                            QUICK_SETTINGS_BOTTOM_SHEET,
                            useUnmergedTree = true
                        ).assertIsDisplayed()
                    }
                ) {
                    FoldableLayout(
                        slots = foldableSlots,
                        viewfinder = { mod -> DocsSyntheticViewfinder(modifier = mod) },
                        state = rememberCaptureScaffoldState(isInitiallyExpanded = true)
                    )
                },
                FrameSpec(
                    width = 1120.dp,
                    height = 700.dp,
                    onAfterRender = {
                        composeTestRule.onNodeWithTag(START_SIDE_RAIL_TAG, useUnmergedTree = true)
                            .assertIsDisplayed()
                        composeTestRule.onNodeWithTag(END_SIDE_RAIL_TAG, useUnmergedTree = true)
                            .assertIsDisplayed()
                    }
                ) {
                    TabletLandscapeLayout(
                        slots = tabletSlots,
                        viewfinder = { mod -> DocsSyntheticViewfinder(modifier = mod) }
                    )
                }
            )
        )

        maybeWriteDiagram("readme-adaptive-layouts.png") {
            composeAdaptiveLayoutsDiagram(
                phone = bitmaps[0],
                foldable = bitmaps[1],
                tablet = bitmaps[2]
            )
        }
        bitmaps.forEach(Bitmap::recycle)
    }

    @Test
    fun renderVideoCaptureFlowDiagram() {
        val idleSlots = docsCaptureSlots(
            captureButtonUiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD),
            includeModeCarousel = false,
            includeModeToggle = false,
            includeImageWell = true,
            includeQuickSettingsButton = true,
            includeFlipButton = true
        )
        val pressedSlots = docsCaptureSlots(
            captureButtonUiState = CaptureButtonUiState.Enabled.Recording.PressedRecording,
            includeModeCarousel = false,
            includeModeToggle = false,
            includeImageWell = false,
            includeQuickSettingsButton = false,
            includeFlipButton = false,
            elapsedTimeNanos = 4_000_000_000L
        )
        val lockedSlots = docsCaptureSlots(
            captureButtonUiState = CaptureButtonUiState.Enabled.Recording.LockedRecording,
            includeModeCarousel = false,
            includeModeToggle = false,
            includeImageWell = false,
            includeQuickSettingsButton = false,
            includeFlipButton = true,
            elapsedTimeNanos = 12_000_000_000L
        )

        val bitmaps = renderFrames(
            listOf(
                FrameSpec(
                    width = 390.dp,
                    height = 820.dp,
                    onAfterRender = {
                        composeTestRule.onNodeWithTag(CAPTURE_BUTTON, useUnmergedTree = true)
                            .assertIsDisplayed()
                    }
                ) {
                    CompactPortraitLayout(
                        slots = idleSlots,
                        viewfinder = { mod -> DocsSyntheticViewfinder(modifier = mod) }
                    )
                },
                FrameSpec(
                    width = 390.dp,
                    height = 820.dp,
                    onAfterRender = {
                        composeTestRule.onNodeWithTag(ELAPSED_TIME_TAG, useUnmergedTree = true)
                            .assertIsDisplayed()
                    }
                ) {
                    CompactPortraitLayout(
                        slots = pressedSlots,
                        viewfinder = { mod -> DocsSyntheticViewfinder(modifier = mod) }
                    )
                },
                FrameSpec(
                    width = 390.dp,
                    height = 820.dp,
                    onAfterRender = {
                        composeTestRule.onNodeWithTag(ELAPSED_TIME_TAG, useUnmergedTree = true)
                            .assertIsDisplayed()
                        composeTestRule.onNodeWithTag(FLIP_CAMERA_BUTTON, useUnmergedTree = true)
                            .assertIsDisplayed()
                    }
                ) {
                    CompactPortraitLayout(
                        slots = lockedSlots,
                        viewfinder = { mod -> DocsSyntheticViewfinder(modifier = mod) }
                    )
                }
            )
        )

        maybeWriteDiagram("readme-video-capture.png") {
            composeVideoCaptureFlowDiagram(
                idle = bitmaps[0],
                pressed = bitmaps[1],
                locked = bitmaps[2]
            )
        }
        bitmaps.forEach(Bitmap::recycle)
    }

    private data class FrameSpec(
        val width: Dp,
        val height: Dp,
        val onAfterRender: (RenderedFrame) -> Unit = {},
        val content: @Composable () -> Unit
    )

    private data class RenderedFrame(
        val bitmap: Bitmap,
        val rootLeftPx: Float,
        val rootTopPx: Float,
        val density: Float
    ) {
        fun relativePxRect(boundsDp: DpRect): RectF = RectF(
            boundsDp.left.value * density - rootLeftPx,
            boundsDp.top.value * density - rootTopPx,
            boundsDp.right.value * density - rootLeftPx,
            boundsDp.bottom.value * density - rootTopPx
        )
    }

    private fun renderFrames(specs: List<FrameSpec>): List<Bitmap> {
        var hostView: View? = null
        var densityValue = 2f
        var activeIndex by mutableStateOf(0)

        composeTestRule.setContent {
            hostView = LocalView.current
            densityValue = LocalDensity.current.density
            val spec = specs[activeIndex]
            key(activeIndex) {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    CompositionLocalProvider(
                        LocalDisableAnimations provides true,
                        LocalContentColor provides Color.White
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = spec.width, height = spec.height)
                                .background(Color.Black)
                                .testTag(FRAME_ROOT_TAG)
                        ) {
                            spec.content()
                        }
                    }
                }
            }
        }

        val bitmaps = mutableListOf<Bitmap>()
        for (index in specs.indices) {
            composeTestRule.runOnIdle { activeIndex = index }
            composeTestRule.waitForIdle()

            val view = checkNotNull(hostView) { "Compose host view was not attached." }
            val rootBounds = composeTestRule
                .onNodeWithTag(FRAME_ROOT_TAG)
                .getUnclippedBoundsInRoot()
            val leftPx = (rootBounds.left.value * densityValue).roundToInt().coerceAtLeast(0)
            val topPx = (rootBounds.top.value * densityValue).roundToInt().coerceAtLeast(0)
            val widthPx = ((rootBounds.right - rootBounds.left).value * densityValue).roundToInt()
            val heightPx = ((rootBounds.bottom - rootBounds.top).value * densityValue).roundToInt()

            val fullBitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(fullBitmap))
            val cropped = Bitmap.createBitmap(
                fullBitmap,
                leftPx,
                topPx,
                widthPx.coerceAtMost(fullBitmap.width - leftPx),
                heightPx.coerceAtMost(fullBitmap.height - topPx)
            )
            fullBitmap.recycle()

            val rendered = RenderedFrame(
                bitmap = cropped,
                rootLeftPx = leftPx.toFloat(),
                rootTopPx = topPx.toFloat(),
                density = densityValue
            )
            specs[index].onAfterRender(rendered)
            bitmaps += cropped
        }
        return bitmaps
    }

    private fun maybeWriteDiagram(fileName: String, buildBitmap: () -> Bitmap) {
        val enabled = java.lang.Boolean.getBoolean(GENERATE_PROPERTY) ||
            System.getenv(GENERATE_ENV_VAR).equals("true", ignoreCase = true)
        if (!enabled) return
        val outputDir = resolveOutputDir()
        outputDir.mkdirs()
        val bitmap = buildBitmap()
        FileOutputStream(File(outputDir, fileName)).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()
    }

    private fun resolveOutputDir(): File {
        val explicit = System.getProperty(OUTPUT_DIR_PROPERTY)
            ?: System.getenv(OUTPUT_DIR_ENV_VAR)
        if (!explicit.isNullOrBlank()) return File(explicit)
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null) {
            if (File(dir, "settings.gradle.kts").isFile) {
                return File(dir, "docs/images")
            }
            dir = dir.parentFile
        }
        return File("docs/images")
    }

    private fun docsCaptureSlots(
        captureButtonUiState: CaptureButtonUiState,
        selectedToggleCaptureMode: CaptureMode = CaptureMode.IMAGE_ONLY,
        includeModeCarousel: Boolean,
        includeModeToggle: Boolean,
        includeImageWell: Boolean,
        includeQuickSettingsButton: Boolean,
        includeFlipButton: Boolean,
        isQuickSettingsOpen: Boolean = false,
        includeQuickSettingsOverlay: Boolean = false,
        elapsedTimeNanos: Long? = null
    ): CaptureSlots = CaptureSlots(
        topBar = { mod ->
            IndicatorPill(
                modifier = mod.testTag(INDICATOR_PILL_TAG),
                orientation = orientation
            ) {
                FlashModeIndicator(
                    flashModeUiState = FlashModeUiState.Available(
                        selectedFlashMode = FlashMode.AUTO,
                        availableFlashModes = listOf(
                            SingleSelectableUiState.SelectableUi(FlashMode.OFF),
                            SingleSelectableUiState.SelectableUi(FlashMode.AUTO),
                            SingleSelectableUiState.SelectableUi(FlashMode.ON)
                        ),
                        isLowLightBoostActive = false
                    )
                )
                HdrIndicator(
                    hdrUiState = HdrUiState.Available(
                        selectedImageFormat = ImageOutputFormat.JPEG_ULTRA_HDR,
                        selectedDynamicRange = DynamicRange.HLG10
                    )
                )
                VideoQualityIcon(
                    videoQuality = VideoQuality.FHD,
                    modifier = Modifier.testTag(VIDEO_QUALITY_TAG)
                )
                StabilizationIcon(
                    stabilizationUiState = StabilizationUiState.Specific(
                        stabilizationMode = StabilizationMode.ON
                    )
                )
            }
        },
        zoomControls = { mod ->
            ZoomBar(
                zoomControlUiState = ZoomControlUiState.Enabled(
                    zoomLevels = listOf(0.5f, 1f, 2f),
                    primaryLensFacing = LensFacing.BACK,
                    primaryZoomRatio = 1f
                ),
                onChangeZoom = {},
                orientation = orientation,
                modifier = mod
            )
        },
        quickSettingsButton = if (includeQuickSettingsButton) {
            { mod ->
                ToggleQuickSettingsButton(
                    isOpen = isQuickSettingsOpen,
                    enabled = true,
                    onClick = {},
                    modifier = mod
                )
            }
        } else {
            {}
        },
        flipCameraButton = if (includeFlipButton) {
            { mod ->
                FlipCameraButton(
                    flipLensUiState = FlipLensUiState.Available(
                        selectedLensFacing = LensFacing.BACK,
                        availableLensFacings = listOf(
                            SingleSelectableUiState.SelectableUi(LensFacing.BACK),
                            SingleSelectableUiState.SelectableUi(LensFacing.FRONT)
                        )
                    ),
                    onClick = {},
                    modifier = mod.testTag(FLIP_CAMERA_BUTTON)
                )
            }
        } else {
            {}
        },
        captureButton = { mod ->
            CaptureButton(
                captureButtonUiState = captureButtonUiState,
                modifier = mod
            )
        },
        imageWell = if (includeImageWell) {
            { mod ->
                ImageWell(
                    imageWellUiState = ImageWellUiState.Content(
                        mediaDescriptor = MediaDescriptor.Content.Image(
                            uri = Uri.EMPTY,
                            thumbnail = createSyntheticThumbnailBitmap()
                        )
                    ),
                    onClick = {},
                    modifier = mod
                )
            }
        } else {
            {}
        },
        captureModeToggle = if (includeModeToggle) {
            { mod ->
                CaptureModeToggleButton(
                    uiState = CaptureModeToggleUiState.Available(
                        selectedCaptureMode = selectedToggleCaptureMode,
                        imageOnlyUiState =
                        SingleSelectableUiState.SelectableUi(CaptureMode.IMAGE_ONLY),
                        videoOnlyUiState =
                        SingleSelectableUiState.SelectableUi(CaptureMode.VIDEO_ONLY)
                    ),
                    onChangeCaptureMode = {},
                    orientation = orientation,
                    controlSize = controlSize,
                    modifier = mod.testTag(CAPTURE_MODE_TOGGLE_BUTTON)
                )
            }
        } else {
            {}
        },
        captureModeCarousel = if (includeModeCarousel) {
            val (defaultLabelResId, subModeId, subModeLabelResId) =
                if (selectedToggleCaptureMode == CaptureMode.VIDEO_ONLY) {
                    Triple(
                        UiStateAdapterR.string.capture_mode_video_default,
                        "concurrent_dual",
                        ConcurrentR.string.capture_mode_concurrent_dual
                    )
                } else {
                    Triple(
                        UiStateAdapterR.string.capture_mode_photo_default,
                        "night",
                        NightR.string.capture_mode_night
                    )
                }
            { mod ->
                CaptureModeCarousel(
                    uiState = CaptureSubModeUiState.Available(
                        selectedSubMode = CaptureSubModeId.DEFAULT,
                        availableSubModes = listOf(
                            SingleSelectableUiState.SelectableUi(
                                CaptureSubModeOption(
                                    id = CaptureSubModeId.DEFAULT,
                                    labelResId = defaultLabelResId
                                )
                            ),
                            SingleSelectableUiState.SelectableUi(
                                CaptureSubModeOption(
                                    id = CaptureSubModeId(subModeId),
                                    labelResId = subModeLabelResId
                                )
                            )
                        )
                    ),
                    onSelectSubMode = {},
                    modifier = mod
                )
            }
        } else {
            {}
        },
        elapsedTimeDisplay = if (elapsedTimeNanos != null) {
            { mod ->
                ElapsedTimeText(
                    elapsedTimeUiStateProvider = {
                        ElapsedTimeUiState.Enabled(elapsedTimeNanos = elapsedTimeNanos)
                    },
                    modifier = mod.testTag(ELAPSED_TIME_TAG)
                )
            }
        } else {
            {}
        },
        quickSettingsOverlay = if (includeQuickSettingsOverlay) {
            { mod ->
                QuickSettingsContent(
                    quickSettingsUiState = docsQuickSettingsUiState(),
                    quickSettingsController = NoOpQuickSettingsController(),
                    onNavigateToSettings = {},
                    modifier = mod
                )
            }
        } else {
            {}
        }
    )

    private fun docsQuickSettingsUiState(): QuickSettingsUiState.Available =
        QuickSettingsUiState.Available(
            aspectRatioUiState = AspectRatioUiState.Available(
                selectedAspectRatio = AspectRatio.THREE_FOUR,
                availableAspectRatios = listOf(
                    SingleSelectableUiState.SelectableUi(AspectRatio.THREE_FOUR),
                    SingleSelectableUiState.SelectableUi(AspectRatio.NINE_SIXTEEN),
                    SingleSelectableUiState.SelectableUi(AspectRatio.ONE_ONE)
                )
            ),
            captureModeUiState = CaptureModeUiState.Available(
                selectedCaptureMode = CaptureMode.STANDARD,
                availableCaptureModes = listOf(
                    SingleSelectableUiState.SelectableUi(CaptureMode.STANDARD),
                    SingleSelectableUiState.SelectableUi(CaptureMode.VIDEO_ONLY),
                    SingleSelectableUiState.SelectableUi(CaptureMode.IMAGE_ONLY)
                )
            ),
            flashModeUiState = FlashModeUiState.Available(
                selectedFlashMode = FlashMode.AUTO,
                availableFlashModes = listOf(
                    SingleSelectableUiState.SelectableUi(FlashMode.OFF),
                    SingleSelectableUiState.SelectableUi(FlashMode.AUTO),
                    SingleSelectableUiState.SelectableUi(FlashMode.ON)
                ),
                isLowLightBoostActive = false
            ),
            flipLensUiState = FlipLensUiState.Available(
                selectedLensFacing = LensFacing.BACK,
                availableLensFacings = listOf(
                    SingleSelectableUiState.SelectableUi(LensFacing.BACK),
                    SingleSelectableUiState.SelectableUi(LensFacing.FRONT)
                )
            ),
            hdrUiState = HdrUiState.Available(
                selectedImageFormat = ImageOutputFormat.JPEG_ULTRA_HDR,
                selectedDynamicRange = DynamicRange.HLG10
            )
        )

    private data class Callout(
        val tag: String,
        val title: String,
        val subtitle: String,
        val side: Side,
        val preferredYFraction: Float? = null,
        val anchorXFraction: Float? = null
    )

    private enum class Side { LEFT, RIGHT }

    private fun composeAnatomyDiagram(
        phoneBitmap: Bitmap,
        boundsByTag: Map<String, RectF>
    ): Bitmap {
        val outWidth = 1480
        val outHeight = 980
        val result = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        drawDiagramCard(
            canvas = canvas,
            width = outWidth.toFloat(),
            height = outHeight.toFloat(),
            header = "Capture Screen Anatomy",
            subheader = "Rendered directly from :ui:components:capture Jetpack Compose layouts"
        )

        val bezelPadding = 12f
        val phoneHeight = 808f
        val scale = phoneHeight / phoneBitmap.height.toFloat()
        val phoneWidth = phoneBitmap.width * scale
        val phoneLeft = (outWidth - phoneWidth) / 2f
        val phoneTop = 126f
        val screenRect = RectF(phoneLeft, phoneTop, phoneLeft + phoneWidth, phoneTop + phoneHeight)

        drawDeviceFrame(canvas, phoneBitmap, screenRect, bezelPadding, cornerRadius = 34f)

        val leftCallouts = listOf(
            Callout(
                tag = INDICATOR_PILL_TAG,
                title = "Status Indicator Pill",
                subtitle = "Flash · HDR · Video Quality · Stabilization",
                side = Side.LEFT
            ),
            Callout(
                tag = GRID_OVERLAY_TAG,
                title = "Composition Grid",
                subtitle = "3 × 3 · 4 × 4 · Golden Ratio overlay",
                side = Side.LEFT,
                preferredYFraction = 0.38f,
                anchorXFraction = 0.333f
            ),
            Callout(
                tag = IMAGE_WELL_TAG,
                title = "Image Well",
                subtitle = "Opens Post-Capture Viewer",
                side = Side.LEFT
            ),
            Callout(
                tag = CaptureSubModeId.DEFAULT.carouselOptionTag,
                title = "Mode Carousel",
                subtitle = "Pluggable sub-modes (Night · Dual)",
                side = Side.LEFT
            ),
            Callout(
                tag = QUICK_SETTINGS_DROP_DOWN,
                title = "Quick Settings",
                subtitle = "Flash · Mode · Aspect Ratio · HDR · More settings",
                side = Side.LEFT
            )
        )

        val rightCallouts = listOf(
            Callout(
                tag = GRID_OVERLAY_TAG,
                title = "WYSIWYG Viewfinder",
                subtitle = "Tap to focus · Pinch to zoom · Double-tap to flip",
                side = Side.RIGHT,
                preferredYFraction = 0.24f,
                anchorXFraction = 0.72f
            ),
            Callout(
                tag = ZOOM_BUTTON_ROW_TAG,
                title = "Zoom Controls",
                subtitle = "Optical lens stops & continuous zoom",
                side = Side.RIGHT
            ),
            Callout(
                tag = CAPTURE_BUTTON,
                title = "Shutter Button",
                subtitle = "Tap for photo · Hold or drag to lock video",
                side = Side.RIGHT,
                preferredYFraction = 0.22f,
                anchorXFraction = 0.86f
            ),
            Callout(
                tag = FLIP_CAMERA_BUTTON,
                title = "Flip Camera",
                subtitle = "Switches front & rear lenses",
                side = Side.RIGHT
            ),
            Callout(
                tag = CAPTURE_MODE_TOGGLE_BUTTON,
                title = "Photo / Video Toggle",
                subtitle = "Switches dedicated image & video modes",
                side = Side.RIGHT
            )
        )

        drawCalloutColumn(
            canvas = canvas,
            callouts = leftCallouts,
            boundsByTag = boundsByTag,
            screenRect = screenRect,
            scale = scale,
            side = Side.LEFT,
            labelOuterX = 48f,
            labelInnerX = phoneLeft - 68f
        )
        drawCalloutColumn(
            canvas = canvas,
            callouts = rightCallouts,
            boundsByTag = boundsByTag,
            screenRect = screenRect,
            scale = scale,
            side = Side.RIGHT,
            labelOuterX = outWidth - 48f,
            labelInnerX = screenRect.right + 68f
        )

        return result
    }

    private fun drawCalloutColumn(
        canvas: Canvas,
        callouts: List<Callout>,
        boundsByTag: Map<String, RectF>,
        screenRect: RectF,
        scale: Float,
        side: Side,
        labelOuterX: Float,
        labelInnerX: Float
    ) {
        data class AnchorItem(val callout: Callout, val anchorX: Float, val anchorY: Float)

        val items = callouts.mapNotNull { callout ->
            val raw = boundsByTag[callout.tag] ?: return@mapNotNull null
            val mapped = RectF(
                screenRect.left + raw.left * scale,
                screenRect.top + raw.top * scale,
                screenRect.left + raw.right * scale,
                screenRect.top + raw.bottom * scale
            )
            val anchorX = when {
                callout.anchorXFraction != null ->
                    mapped.left + mapped.width() * callout.anchorXFraction
                side == Side.LEFT -> mapped.left - 2f
                else -> mapped.right + 2f
            }
            val anchorY = if (callout.preferredYFraction != null) {
                mapped.top + mapped.height() * callout.preferredYFraction
            } else {
                mapped.centerY()
            }
            AnchorItem(callout, anchorX, anchorY)
        }

        // Resolve vertical label positions so callout labels never collide.
        val minSpacing = 84f
        val labelYs = items.map { it.anchorY }.toMutableList()
        for (i in 1 until labelYs.size) {
            if (labelYs[i] - labelYs[i - 1] < minSpacing) {
                labelYs[i] = labelYs[i - 1] + minSpacing
            }
        }
        val maxY = screenRect.bottom - 18f
        if (labelYs.isNotEmpty() && labelYs.last() > maxY) {
            val overflow = labelYs.last() - maxY
            for (i in labelYs.indices) {
                labelYs[i] -= overflow
            }
            for (i in labelYs.lastIndex - 1 downTo 0) {
                if (labelYs[i + 1] - labelYs[i] < minSpacing) {
                    labelYs[i] = labelYs[i + 1] - minSpacing
                }
            }
        }

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_ACCENT
            strokeWidth = 2.2f
            style = Paint.Style.STROKE
        }
        val dotFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_ACCENT
            style = Paint.Style.FILL
        }
        val dotRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CARD_BG
            strokeWidth = 2.5f
            style = Paint.Style.STROKE
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_PRIMARY
            textSize = 21f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = if (side == Side.LEFT) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_SECONDARY
            textSize = 15.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = if (side == Side.LEFT) Paint.Align.RIGHT else Paint.Align.LEFT
        }

        items.forEachIndexed { index, item ->
            val labelY = labelYs[index]
            val elbowX = if (side == Side.LEFT) screenRect.left - 34f else screenRect.right + 34f
            val path = AndroidPath().apply {
                moveTo(item.anchorX, item.anchorY)
                lineTo(elbowX, item.anchorY)
                lineTo(labelInnerX, labelY)
            }
            canvas.drawPath(path, linePaint)
            canvas.drawCircle(item.anchorX, item.anchorY, 5.5f, dotFill)
            canvas.drawCircle(item.anchorX, item.anchorY, 5.5f, dotRing)

            val textX = if (side == Side.LEFT) {
                (labelInnerX - 14f).coerceAtLeast(labelOuterX)
            } else {
                (labelInnerX + 14f).coerceAtMost(labelOuterX)
            }
            canvas.drawText(item.callout.title, textX, labelY - 3f, titlePaint)
            canvas.drawText(item.callout.subtitle, textX, labelY + 20f, subtitlePaint)
        }
    }

    private fun composeAdaptiveLayoutsDiagram(
        phone: Bitmap,
        foldable: Bitmap,
        tablet: Bitmap
    ): Bitmap {
        val outWidth = 1600
        val outHeight = 690
        val result = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        drawDiagramCard(
            canvas = canvas,
            width = outWidth.toFloat(),
            height = outHeight.toFloat(),
            header = "Adaptive Compose Layouts",
            subheader = "Compact portrait bottom bar · Foldable side sheet · Tablet side rails"
        )

        val targetHeight = 450f
        val phoneWidth = targetHeight * (phone.width.toFloat() / phone.height.toFloat())
        val foldableWidth = targetHeight * (foldable.width.toFloat() / foldable.height.toFloat())
        val tabletHeight = 405f
        val tabletWidth = tabletHeight * (tablet.width.toFloat() / tablet.height.toFloat())

        val gap = 46f
        val totalWidth = phoneWidth + foldableWidth + tabletWidth + gap * 2f
        val startX = (outWidth - totalWidth) / 2f
        val baselineBottom = 576f

        val phoneRect = RectF(
            startX,
            baselineBottom - targetHeight,
            startX + phoneWidth,
            baselineBottom
        )
        val foldableLeft = phoneRect.right + gap
        val foldableRect = RectF(
            foldableLeft,
            baselineBottom - targetHeight,
            foldableLeft + foldableWidth,
            baselineBottom
        )
        val tabletLeft = foldableRect.right + gap
        val tabletRect = RectF(
            tabletLeft,
            baselineBottom - tabletHeight,
            tabletLeft + tabletWidth,
            baselineBottom
        )

        drawDeviceFrame(canvas, phone, phoneRect, bezelPadding = 10f, cornerRadius = 26f)
        drawDeviceFrame(canvas, foldable, foldableRect, bezelPadding = 10f, cornerRadius = 22f)
        drawDeviceFrame(canvas, tablet, tabletRect, bezelPadding = 11f, cornerRadius = 22f)

        drawCenteredCaption(
            canvas,
            phoneRect.centerX(),
            baselineBottom + 42f,
            "Phone Portrait",
            "CompactPortraitLayout"
        )
        drawCenteredCaption(
            canvas,
            foldableRect.centerX(),
            baselineBottom + 42f,
            "Foldable · Quick Settings Side Sheet",
            "FoldableLayout + QuickSettingsSideSheet"
        )
        drawCenteredCaption(
            canvas,
            tabletRect.centerX(),
            baselineBottom + 42f,
            "Tablet Landscape",
            "TabletLandscapeLayout + CaptureSideRails"
        )
        return result
    }

    private fun composeVideoCaptureFlowDiagram(
        idle: Bitmap,
        pressed: Bitmap,
        locked: Bitmap
    ): Bitmap {
        val outWidth = 1480
        val outHeight = 820
        val result = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        drawDiagramCard(
            canvas = canvas,
            width = outWidth.toFloat(),
            height = outHeight.toFloat(),
            header = "Hybrid Video Recording Flow",
            subheader = "Press-and-hold recording with drag-to-lock hands-free capture"
        )

        val phoneHeight = 560f
        val phoneWidth = phoneHeight * (idle.width.toFloat() / idle.height.toFloat())
        val gap = 128f
        val totalWidth = phoneWidth * 3f + gap * 2f
        val startX = (outWidth - totalWidth) / 2f
        val topY = 146f

        val frames = listOf(
            Triple(idle, "1 · Hybrid Capture (Idle)", "Tap for photo · Hold for video"),
            Triple(pressed, "2 · Press & Hold + Lock", "Release to stop · Drag left to lock"),
            Triple(locked, "3 · Locked Recording", "Hands-free · Flip camera · Tap to stop")
        )

        val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_ACCENT
            strokeWidth = 3f
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        val arrowHeadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_ACCENT
            style = Paint.Style.FILL
        }

        frames.forEachIndexed { idx, (bitmap, title, subtitle) ->
            val left = startX + idx * (phoneWidth + gap)
            val rect = RectF(left, topY, left + phoneWidth, topY + phoneHeight)
            drawDeviceFrame(canvas, bitmap, rect, bezelPadding = 10f, cornerRadius = 28f)
            drawCenteredCaption(canvas, rect.centerX(), rect.bottom + 42f, title, subtitle)

            if (idx < frames.lastIndex) {
                val arrowStartX = rect.right + 28f
                val arrowEndX = left + phoneWidth + gap - 28f
                val arrowY = rect.centerY()
                canvas.drawLine(arrowStartX, arrowY, arrowEndX - 10f, arrowY, arrowPaint)
                val head = AndroidPath().apply {
                    moveTo(arrowEndX, arrowY)
                    lineTo(arrowEndX - 14f, arrowY - 9f)
                    lineTo(arrowEndX - 14f, arrowY + 9f)
                    close()
                }
                canvas.drawPath(head, arrowHeadPaint)
            }
        }
        return result
    }

    private fun drawDiagramCard(
        canvas: Canvas,
        width: Float,
        height: Float,
        header: String,
        subheader: String
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CARD_BG
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CARD_BORDER
            strokeWidth = 2f
            style = Paint.Style.STROKE
        }
        val cardRect = RectF(1f, 1f, width - 1f, height - 1f)
        canvas.drawRoundRect(cardRect, 20f, 20f, bgPaint)
        canvas.drawRoundRect(cardRect, 20f, 20f, borderPaint)

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_PRIMARY
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_SECONDARY
            textSize = 17f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(header, width / 2f, 54f, headerPaint)
        canvas.drawText(subheader, width / 2f, 82f, subPaint)
    }

    private fun drawDeviceFrame(
        canvas: Canvas,
        screenBitmap: Bitmap,
        screenRect: RectF,
        bezelPadding: Float,
        cornerRadius: Float
    ) {
        val outerRect = RectF(
            screenRect.left - bezelPadding,
            screenRect.top - bezelPadding,
            screenRect.right + bezelPadding,
            screenRect.bottom + bezelPadding
        )
        val bezelFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_DEVICE_BEZEL
            style = Paint.Style.FILL
        }
        val bezelBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_DEVICE_STROKE
            strokeWidth = 2f
            style = Paint.Style.STROKE
        }
        canvas.drawRoundRect(outerRect, cornerRadius + 6f, cornerRadius + 6f, bezelFill)
        canvas.drawRoundRect(outerRect, cornerRadius + 6f, cornerRadius + 6f, bezelBorder)

        val clipPath = AndroidPath().apply {
            addRoundRect(screenRect, cornerRadius, cornerRadius, AndroidPath.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)
        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(screenBitmap, null, screenRect, bitmapPaint)
        canvas.restore()
    }

    private fun drawCenteredCaption(
        canvas: Canvas,
        centerX: Float,
        y: Float,
        title: String,
        subtitle: String
    ) {
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_PRIMARY
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_SECONDARY
            textSize = 15.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(title, centerX, y, titlePaint)
        canvas.drawText(subtitle, centerX, y + 24f, subtitlePaint)
    }

    private fun createSyntheticThumbnailBitmap(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                0f,
                size.toFloat(),
                intArrayOf(
                    AndroidColor.rgb(24, 38, 72),
                    AndroidColor.rgb(66, 98, 152),
                    AndroidColor.rgb(232, 166, 118)
                ),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)
        val ridgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.rgb(26, 36, 56)
            style = Paint.Style.FILL
        }
        val ridge = AndroidPath().apply {
            moveTo(0f, size.toFloat())
            lineTo(0f, size * 0.72f)
            lineTo(size * 0.34f, size * 0.48f)
            lineTo(size * 0.62f, size * 0.66f)
            lineTo(size * 0.86f, size * 0.44f)
            lineTo(size.toFloat(), size * 0.62f)
            lineTo(size.toFloat(), size.toFloat())
            close()
        }
        canvas.drawPath(ridge, ridgePaint)
        return bmp
    }

    companion object {
        private const val GENERATE_PROPERTY = "jca.generateDocsImages"
        private const val GENERATE_ENV_VAR = "JCA_GENERATE_DOCS_IMAGES"
        private const val OUTPUT_DIR_PROPERTY = "jca.docsOutputDir"
        private const val OUTPUT_DIR_ENV_VAR = "JCA_DOCS_OUTPUT_DIR"
        private const val FRAME_ROOT_TAG = "DocsDiagramFrameRoot"
        private const val INDICATOR_PILL_TAG = "DocsIndicatorPill"

        private val COLOR_CARD_BG = AndroidColor.rgb(17, 22, 29)
        private val COLOR_CARD_BORDER = AndroidColor.rgb(48, 54, 61)
        private val COLOR_DEVICE_BEZEL = AndroidColor.rgb(28, 33, 40)
        private val COLOR_DEVICE_STROKE = AndroidColor.rgb(72, 82, 94)
        private val COLOR_ACCENT = AndroidColor.rgb(88, 166, 255)
        private val COLOR_TEXT_PRIMARY = AndroidColor.rgb(235, 241, 248)
        private val COLOR_TEXT_SECONDARY = AndroidColor.rgb(154, 168, 184)
    }
}

/**
 * Deterministic synthetic landscape backdrop rendered purely in Compose so documentation diagrams
 * showcase the live camera chrome without using real camera frames or external assets.
 */
@Composable
private fun DocsSyntheticViewfinder(
    modifier: Modifier = Modifier,
    gridType: GridType = GridType.NONE
) {
    Box(modifier = modifier.fillMaxSize()) {
        ComposeCanvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to Color(0xFF101B36),
                    0.42f to Color(0xFF2B4678),
                    0.66f to Color(0xFF7B6B8D),
                    0.82f to Color(0xFFD89A76),
                    1.0f to Color(0xFF1B2438)
                )
            )
            // Soft sunset glow on the horizon.
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xCCFFE5B4),
                        Color(0x55F2A66E),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.68f, size.height * 0.62f),
                    radius = size.minDimension * 0.42f
                ),
                center = Offset(size.width * 0.68f, size.height * 0.62f),
                radius = size.minDimension * 0.42f
            )
            // Distant mountain silhouette.
            val backRidge = Path().apply {
                moveTo(0f, size.height)
                lineTo(0f, size.height * 0.72f)
                lineTo(size.width * 0.24f, size.height * 0.58f)
                lineTo(size.width * 0.48f, size.height * 0.67f)
                lineTo(size.width * 0.76f, size.height * 0.56f)
                lineTo(size.width, size.height * 0.66f)
                lineTo(size.width, size.height)
                close()
            }
            drawPath(backRidge, color = Color(0xFF283552))

            // Foreground mountain silhouette.
            val frontRidge = Path().apply {
                moveTo(0f, size.height)
                lineTo(0f, size.height * 0.80f)
                lineTo(size.width * 0.18f, size.height * 0.71f)
                lineTo(size.width * 0.42f, size.height * 0.77f)
                lineTo(size.width * 0.68f, size.height * 0.68f)
                lineTo(size.width, size.height * 0.76f)
                lineTo(size.width, size.height)
                close()
            }
            drawPath(frontRidge, color = Color(0xFF151E30))
        }
        if (gridType != GridType.NONE) {
            GridOverlay(gridType = gridType)
        }
    }
}
