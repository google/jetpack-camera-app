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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.ui.uistate.SingleSelectableUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonIconUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureModeToggleUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureProgressUiState
import kotlin.math.abs
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Checks how camera controls draw their visual-disable fade and their background style, by reading
 * the rendered pixels frame by frame.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "mdpi")
class CameraControlRenderingTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private var uiState: CaptureButtonUiState by mutableStateOf(IMAGE_ONLY_IDLE)
    private var isVisuallyDisabled by mutableStateOf(false)
    private var isTapping by mutableStateOf(false)
    private var targetBounds = mutableStateOf(Rect.Zero)

    @Test
    fun nucleus_visualDisable_fadesSlowlyAndMonotonically() {
        setNucleusContent()
        val enabled = centerColor()

        isVisuallyDisabled = true
        val samples = sampleCenterEveryFrame(durationMillis = FADE_SAMPLE_MILLIS)

        val disabled = Color.Black.copy(alpha = 0.6f).compositeOver(BACKDROP)
        assertThat(enabled.isCloseTo(Color.White)).isTrue()
        assertThat(samples.last().isCloseTo(disabled)).isTrue()
        assertMonotonic(samples.map { it.luminanceValue() }, decreasing = true)
        assertFadesSlowly(samples, start = enabled, stop = disabled)
    }

    @Test
    fun nucleus_visualEnable_fadesBackMonotonically() {
        isVisuallyDisabled = true
        setNucleusContent()

        isVisuallyDisabled = false
        val samples = sampleCenterEveryFrame(durationMillis = FADE_SAMPLE_MILLIS)

        assertMonotonic(samples.map { it.luminanceValue() }, decreasing = false)
        assertThat(samples.last().isCloseTo(Color.White)).isTrue()
    }

    @Test
    fun nucleus_visualDisable_withAnimationsDisabled_snaps() {
        setNucleusContent(disableAnimations = true)

        val enabled = centerColor()
        isVisuallyDisabled = true
        val samples = sampleCenterEveryFrame(durationMillis = FADE_SAMPLE_MILLIS)

        assertSnaps(samples, start = enabled)
        assertThat(samples.last().isCloseTo(Color.Black.copy(alpha = 0.6f).compositeOver(BACKDROP)))
            .isTrue()
    }

    @Test
    fun nucleus_standardIdle_staysClearThroughFade() {
        uiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD)
        setNucleusContent()

        isVisuallyDisabled = true
        val disableSamples = sampleCenterEveryFrame(durationMillis = FADE_SAMPLE_MILLIS)
        isVisuallyDisabled = false
        val enableSamples = sampleCenterEveryFrame(durationMillis = FADE_SAMPLE_MILLIS)

        for (sample in disableSamples + enableSamples) {
            assertThat(sample.isCloseTo(BACKDROP)).isTrue()
        }
    }

    @Test
    fun nucleus_disabledThenCapturing_keepsCapturingColor() {
        isVisuallyDisabled = true
        setNucleusContent()
        val disabled = centerColor()

        // A capture shows its progress instead of the disabled look; both use the same color.
        uiState = CaptureButtonUiState.Enabled.Capturing(CaptureProgressUiState.Indeterminate)
        isVisuallyDisabled = false
        val samples = sampleCenterEveryFrame(durationMillis = FADE_SAMPLE_MILLIS)

        for (sample in samples) {
            assertThat(sample.isCloseTo(disabled)).isTrue()
        }
    }

    @Test
    fun nucleus_pressPartwayThroughEnableFade_neverDarkens() {
        uiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD)
        isVisuallyDisabled = true
        setNucleusContent()

        isVisuallyDisabled = false
        // Early in the fade, while the disabled color still has most of the weight.
        advanceFrames(durationMillis = EARLY_IN_FADE_MILLIS)
        isTapping = true
        val samples = sampleCenterEveryFrame(durationMillis = FADE_SAMPLE_MILLIS)

        // The pressed standard nucleus is translucent white, and its disabled color stays clear, so
        // a press during the fade only lightens the nucleus, without a gray dip.
        val luminance = samples.map { it.luminanceValue() }
        assertMonotonic(luminance, decreasing = false)
        for (value in luminance) {
            assertThat(value).isAtLeast(BACKDROP.luminanceValue() - MONOTONIC_TOLERANCE)
        }
        assertThat(luminance.last()).isGreaterThan(BACKDROP.luminanceValue())
    }

    @Test
    fun nucleus_modeChangePartwayThroughEnableFade_keepsFading() {
        isVisuallyDisabled = true
        setNucleusContent()

        isVisuallyDisabled = false
        val partway = sampleCenterEveryFrame(durationMillis = PARTWAY_MILLIS).last()
        uiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.VIDEO_ONLY)
        val samples = sampleCenterEveryFrame(durationMillis = FADE_SAMPLE_MILLIS)

        // Both modes have the same enabled and disabled colors, so the fade carries on unbroken.
        val disabled = Color.Black.copy(alpha = 0.6f).compositeOver(BACKDROP)
        assertThat(partway.isCloseTo(disabled)).isFalse()
        assertThat(partway.isCloseTo(Color.White)).isFalse()
        assertMonotonic(
            (listOf(partway) + samples).map { it.luminanceValue() },
            decreasing = false
        )
        assertThat(samples.last().isCloseTo(Color.White)).isTrue()
    }

    @Test
    fun icon_visualDisableFade_staysInSyncWithNucleus() {
        uiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.IMAGE_ONLY, icon = ICON)
        setCaptureButtonContent()

        uiState = CaptureButtonUiState.Enabled.Idle(
            captureMode = CaptureMode.IMAGE_ONLY,
            isEnabled = false,
            debounceVisualDisable = false,
            icon = ICON
        )
        val samples = sampleEveryFrame(durationMillis = FADE_SAMPLE_MILLIS) {
            nucleusEdgeColor().luminanceValue() to iconTint().alpha
        }

        // Both fades are linear in the shared fraction, so their progress must match frame by frame.
        val nucleusProgress = samples.map { (luminance, _) ->
            progress(start = samples.first().first, stop = samples.last().first, value = luminance)
        }
        val iconProgress = samples.map { (_, alpha) ->
            progress(start = samples.first().second, stop = samples.last().second, value = alpha)
        }
        assertThat(nucleusProgress.any { it in 0.2f..0.8f }).isTrue()
        nucleusProgress.zip(iconProgress).forEach { (nucleus, icon) ->
            assertThat(icon).isWithin(SYNC_TOLERANCE).of(nucleus)
        }
    }

    @Test
    fun ring_visualDisable_fadesSlowlyAndMonotonically() {
        uiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD)
        setCaptureButtonContent()
        val enabled = ringColor()

        uiState = CaptureButtonUiState.Enabled.Idle(
            captureMode = CaptureMode.STANDARD,
            isEnabled = false,
            debounceVisualDisable = false
        )
        val samples = sampleEveryFrame(durationMillis = FADE_SAMPLE_MILLIS) { ringColor() }

        val luminance = samples.map { it.luminanceValue() }
        assertMonotonic(luminance, decreasing = true)
        assertFadesSlowly(samples, start = enabled, stop = samples.last())
        // The ring dims to 20% of the content color.
        assertThat(luminance.last()).isLessThan(enabled.luminanceValue() - 0.3f)
    }

    @Test
    fun ring_visualDisable_withAnimationsDisabled_snaps() {
        uiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD)
        setCaptureButtonContent(disableAnimations = true)
        val enabled = ringColor()

        uiState = CaptureButtonUiState.Enabled.Idle(
            captureMode = CaptureMode.STANDARD,
            isEnabled = false,
            debounceVisualDisable = false
        )
        val samples = sampleEveryFrame(durationMillis = FADE_SAMPLE_MILLIS) { ringColor() }

        assertSnaps(samples, start = enabled)
    }

    @Test
    fun background_beforePositionIsKnown_isNotDrawn() {
        targetBounds.value = COVERING_BOUNDS
        composeTestRule.mainClock.autoAdvance = false
        setRingInStyleProviderContent()

        // The first frame precedes layout, so the style is unresolved and draws no background.
        assertThat(centerColor().isCloseTo(BACKDROP)).isTrue()
    }

    @Test
    fun background_firstResolvedStyle_appearsOnFirstMeasuredFrame() {
        targetBounds.value = COVERING_BOUNDS
        composeTestRule.mainClock.autoAdvance = false
        setRingInStyleProviderContent()

        // One frame after layout resolves the bounds, the background draws immediately without
        // fading or waiting an extra frame for an animation to snap.
        composeTestRule.mainClock.advanceTimeBy(FRAME_MILLIS)

        assertThat(centerColor().isCloseTo(Color.Black.copy(alpha = 0.6f).compositeOver(BACKDROP)))
            .isTrue()
    }

    @Test
    fun background_laterStyleChange_fades() {
        targetBounds.value = COVERING_BOUNDS
        setRingInStyleProviderContent()
        composeTestRule.mainClock.autoAdvance = false
        val overViewfinder = centerColor()

        targetBounds.value = Rect(0f, 0f, 1f, 1f)
        val samples = sampleCenterEveryFrame(durationMillis = FADE_SAMPLE_MILLIS)

        val belowViewfinder = Color.White.copy(alpha = 0.2f).compositeOver(BACKDROP)
        assertThat(overViewfinder.isCloseTo(Color.Black.copy(alpha = 0.6f).compositeOver(BACKDROP)))
            .isTrue()
        // The first changed frame is between the two styles, and the new style follows.
        val onset = samples.onsetIndex(start = overViewfinder)
        assertThat(samples[onset].isCloseTo(belowViewfinder)).isFalse()
        assertThat(samples.last().isCloseTo(belowViewfinder)).isTrue()
    }

    @Test
    fun modeToggle_appearingInEmptySlot_showsTrackWithoutFading() {
        // Below the viewfinder, so the track takes the gray style once its position is known.
        targetBounds.value = Rect(0f, 0f, 1f, 1f)
        var showToggle by mutableStateOf(false)
        setTestContent(disableAnimations = false) {
            CompositionLocalProvider(LocalOverlapTargetBounds provides targetBounds) {
                // The slot is empty, and so has no position, until the toggle appears.
                OverlapAwareStyleProvider {
                    if (showToggle) {
                        CaptureModeToggleButton(
                            uiState = CaptureModeToggleUiState.Available(
                                selectedCaptureMode = CaptureMode.IMAGE_ONLY,
                                imageOnlyUiState =
                                SingleSelectableUiState.SelectableUi(CaptureMode.IMAGE_ONLY),
                                videoOnlyUiState =
                                SingleSelectableUiState.SelectableUi(CaptureMode.VIDEO_ONLY)
                            ),
                            onChangeCaptureMode = {}
                        )
                    }
                }
            }
        }

        showToggle = true
        val samples = sampleEveryFrame(durationMillis = FADE_SAMPLE_MILLIS) {
            toggleThumbColor() to toggleTrackColor()
        }
        val thumbSamples = samples.map { it.first }
        val trackSamples = samples.map { it.second }

        // The toggle draws its thumb on the frame it enters composition (while the slot measures);
        // the track must resolve on the very next frame with no extra animation lag and no fade-in.
        val thumbOnset = thumbSamples.onsetIndex(start = BACKDROP)
        val trackOnset = trackSamples.onsetIndex(start = BACKDROP)
        assertThat(trackOnset).isEqualTo(thumbOnset + 1)
        assertThat(trackSamples[trackOnset].isCloseTo(trackSamples.last())).isTrue()
        assertThat(trackSamples.last().isCloseTo(BACKDROP)).isFalse()
    }

    @Test
    fun modeToggle_laterStyleChange_fades() {
        targetBounds.value = Rect(0f, 0f, 1f, 1f)
        setTestContent(disableAnimations = false) {
            CompositionLocalProvider(LocalOverlapTargetBounds provides targetBounds) {
                OverlapAwareStyleProvider {
                    CaptureModeToggleButton(
                        uiState = CaptureModeToggleUiState.Available(
                            selectedCaptureMode = CaptureMode.IMAGE_ONLY,
                            imageOnlyUiState =
                            SingleSelectableUiState.SelectableUi(CaptureMode.IMAGE_ONLY),
                            videoOnlyUiState =
                            SingleSelectableUiState.SelectableUi(CaptureMode.VIDEO_ONLY)
                        ),
                        onChangeCaptureMode = {}
                    )
                }
            }
        }
        val belowViewfinder = toggleTrackColor()

        targetBounds.value = COVERING_BOUNDS
        val samples = sampleEveryFrame(durationMillis = FADE_SAMPLE_MILLIS) { toggleTrackColor() }

        val overViewfinder = Color.Black.copy(alpha = 0.6f).compositeOver(BACKDROP)
        assertThat(
            belowViewfinder.isCloseTo(Color.White.copy(alpha = 0.2f).compositeOver(BACKDROP))
        )
            .isTrue()
        val onset = samples.onsetIndex(start = belowViewfinder)
        assertThat(samples[onset].isCloseTo(overViewfinder)).isFalse()
        assertThat(samples.last().isCloseTo(overViewfinder)).isTrue()
    }

    private fun setNucleusContent(disableAnimations: Boolean = false) {
        setTestContent(disableAnimations) {
            CaptureButtonNucleus(
                captureButtonUiState = uiState,
                isTapping = isTapping,
                captureButtonSize = BUTTON_SIZE,
                visualDisableFraction = animateVisualDisableFraction(isVisuallyDisabled)
            )
        }
    }

    private fun setCaptureButtonContent(disableAnimations: Boolean = false) {
        setTestContent(disableAnimations) {
            CaptureButton(
                onImageCapture = {},
                onStartRecording = {},
                onStopRecording = {},
                onLockVideoRecording = {},
                onIncrementZoom = {},
                captureButtonUiState = uiState,
                captureButtonSize = BUTTON_SIZE
            )
        }
    }

    private fun setRingInStyleProviderContent() {
        setTestContent(disableAnimations = false) {
            CompositionLocalProvider(LocalOverlapTargetBounds provides targetBounds) {
                OverlapAwareStyleProvider {
                    CaptureButtonRing(
                        captureButtonSize = BUTTON_SIZE,
                        color = { Color.Transparent }
                    )
                }
            }
        }
    }

    private fun setTestContent(disableAnimations: Boolean, content: @Composable () -> Unit) {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalDisableAnimations provides disableAnimations,
                LocalContentColor provides Color.White
            ) {
                Box(
                    modifier = Modifier
                        .size(ROOT_SIZE.dp)
                        .background(BACKDROP)
                        .testTag(ROOT_TAG),
                    contentAlignment = Alignment.Center
                ) {
                    content()
                }
            }
        }
        if (composeTestRule.mainClock.autoAdvance) {
            composeTestRule.waitForIdle()
            composeTestRule.mainClock.autoAdvance = false
        }
    }

    /** Advances the clock one frame at a time, so that each frame recomposes and animates. */
    private fun advanceFrames(durationMillis: Long) {
        repeat((durationMillis / FRAME_MILLIS).toInt()) {
            composeTestRule.mainClock.advanceTimeBy(FRAME_MILLIS)
        }
    }

    private fun sampleCenterEveryFrame(durationMillis: Long): List<Color> =
        sampleEveryFrame(durationMillis) { centerColor() }

    private fun <T> sampleEveryFrame(durationMillis: Long, sample: () -> T): List<T> =
        List((durationMillis / FRAME_MILLIS).toInt()) {
            composeTestRule.mainClock.advanceTimeBy(FRAME_MILLIS)
            sample()
        }

    private fun centerColor(): Color = pixel(x = ROOT_SIZE / 2, y = ROOT_SIZE / 2)

    // A pixel inside the idle photo-only nucleus, clear of the icon at its center.
    private fun nucleusEdgeColor(): Color =
        pixel(x = ROOT_SIZE / 2, y = ROOT_SIZE / 2 - NUCLEUS_EDGE_SAMPLE_OFFSET)

    private fun iconTint(): Color =
        composeTestRule.onNodeWithTag(CAPTURE_BUTTON_ICON, useUnmergedTree = true)
            .fetchSemanticsNode()
            .config[CaptureButtonIconTintProviderKey]()

    // A pixel inside the 3 dp ring at the top of the button.
    private fun ringColor(): Color =
        pixel(x = ROOT_SIZE / 2, y = ROOT_SIZE / 2 - BUTTON_SIZE.toInt() / 2 + 1)

    // A pixel inside the unselected end of the mode toggle track, clear of its icon and thumb.
    private fun toggleTrackColor(): Color =
        pixel(x = ROOT_SIZE / 2 + TOGGLE_TRACK_SAMPLE_OFFSET, y = ROOT_SIZE / 2)

    // A pixel inside the selected start thumb of the mode toggle (checked = false), clear of icon.
    private fun toggleThumbColor(): Color =
        pixel(x = ROOT_SIZE / 2 - TOGGLE_THUMB_SAMPLE_OFFSET, y = ROOT_SIZE / 2)

    private fun pixel(x: Int, y: Int): Color =
        composeTestRule.onNodeWithTag(ROOT_TAG).captureToImage().toPixelMap()[x, y]

    private fun Color.isCloseTo(other: Color): Boolean = abs(red - other.red) <= COLOR_TOLERANCE &&
        abs(green - other.green) <= COLOR_TOLERANCE &&
        abs(blue - other.blue) <= COLOR_TOLERANCE

    private fun Color.luminanceValue(): Float = (red + green + blue) / 3f

    private fun progress(start: Float, stop: Float, value: Float): Float =
        (value - start) / (stop - start)

    /** Returns the index of the first sample that differs from [start]. */
    private fun List<Color>.onsetIndex(start: Color): Int {
        val onset = indexOfFirst { !it.isCloseTo(start) }
        assertThat(onset).isAtLeast(0)
        return onset
    }

    /**
     * Asserts that the samples change from [start] to [stop] with a fade slower than the fast
     * effects spring, measured from the first changed frame so that the frames the change takes
     * to reach the screen don't count.
     */
    private fun assertFadesSlowly(samples: List<Color>, start: Color, stop: Color) {
        val onset = samples.onsetIndex(start)
        assertThat(samples[onset].isCloseTo(stop)).isFalse()
        // The fast effects spring would be 80% to 90% done 48 ms to 64 ms in; this fade is slower.
        val progressAfterFrames = progress(
            start = start.luminanceValue(),
            stop = stop.luminanceValue(),
            value = samples[onset + FRAMES_AFTER_ONSET].luminanceValue()
        )
        assertThat(progressAfterFrames).isGreaterThan(0.1f)
        assertThat(progressAfterFrames).isLessThan(0.7f)
    }

    /** Asserts that the samples change from [start] to their final value in a single frame. */
    private fun assertSnaps(samples: List<Color>, start: Color) {
        val onset = samples.onsetIndex(start)
        assertThat(samples[onset].isCloseTo(samples.last())).isTrue()
    }

    private fun assertMonotonic(values: List<Float>, decreasing: Boolean) {
        values.zipWithNext().forEach { (previous, next) ->
            if (decreasing) {
                assertThat(next).isAtMost(previous + MONOTONIC_TOLERANCE)
            } else {
                assertThat(next).isAtLeast(previous - MONOTONIC_TOLERANCE)
            }
        }
    }

    private companion object {
        const val ROOT_TAG = "container_rendering_root"
        const val ROOT_SIZE = 200
        const val BUTTON_SIZE = 100f
        const val FRAME_MILLIS = 16L
        const val FRAMES_AFTER_ONSET = 3
        const val PARTWAY_MILLIS = 80L
        const val EARLY_IN_FADE_MILLIS = 48L

        // The idle photo-only nucleus has a 43 dp radius and the icon a 12 dp radius.
        const val NUCLEUS_EDGE_SAMPLE_OFFSET = 30
        const val SYNC_TOLERANCE = 0.06f

        // The standard horizontal toggle track is 116 dp long; this is 6 dp inside its end.
        const val TOGGLE_TRACK_SAMPLE_OFFSET = 52

        // Inside the selected start thumb (centered at -26 dp, radius 20 dp), clear of the icon.
        const val TOGGLE_THUMB_SAMPLE_OFFSET = 40
        const val FADE_SAMPLE_MILLIS = 800L
        const val COLOR_TOLERANCE = 3f / 255f
        const val MONOTONIC_TOLERANCE = 2f / 255f
        val BACKDROP = Color(0xFF808080)
        val COVERING_BOUNDS = Rect(-10_000f, -10_000f, 10_000f, 10_000f)
        val IMAGE_ONLY_IDLE: CaptureButtonUiState =
            CaptureButtonUiState.Enabled.Idle(CaptureMode.IMAGE_ONLY)
        val ICON = CaptureButtonIconUiState(
            iconResId = R.drawable.ic_nightlight_filled,
            descriptionResId = R.string.quick_settings_text_capture_mode_image_only
        )
    }
}
