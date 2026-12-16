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

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.snap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CaptureButtonVisualDisableFadeTest {

    @Test
    fun visualDisableFadeSpec_withAnimationsDisabled_snaps() {
        assertThat(visualDisableFadeSpec(disableAnimations = true)).isEqualTo(snap<Float>())
    }

    @Test
    fun visualDisableFadeSpec_withAnimationsEnabled_isSlowEffectsSpec() {
        assertThat(visualDisableFadeSpec(disableAnimations = false))
            .isEqualTo(CaptureTokens.SlowEffectsFloatSpec)
    }

    @Test
    fun visualDisableFadeSpec_withAnimationsEnabled_isSlowerThanFastEffectsSpec() {
        val fadeSpec = visualDisableFadeSpec(disableAnimations = false) as SpringSpec<Float>
        val fastEffectsSpec = CaptureTokens.FastEffectsSpec as SpringSpec<Color>

        assertThat(fadeSpec.stiffness).isLessThan(fastEffectsSpec.stiffness)
    }

    @Test
    fun crossfadeVisualDisable_whenEnabled_isEnabledColor() {
        assertThat(
            crossfadeVisualDisable(
                enabledColor = Color.White,
                disabledColor = DISABLED_NUCLEUS_COLOR,
                visualDisableFraction = 0f
            )
        ).isEqualTo(Color.White)
    }

    @Test
    fun crossfadeVisualDisable_whenVisuallyDisabled_isDisabledColor() {
        assertThat(
            crossfadeVisualDisable(
                enabledColor = Color.White,
                disabledColor = DISABLED_NUCLEUS_COLOR,
                visualDisableFraction = 1f
            )
        ).isEqualTo(DISABLED_NUCLEUS_COLOR)
    }

    @Test
    fun crossfadeVisualDisable_fromTransparentWhite_fadesBlackWithoutGray() {
        // The idle standard nucleus is transparent white. Interpolating it with the disabled
        // translucent black passes through a translucent gray; the crossfade stays black.
        val halfway = crossfadeVisualDisable(
            enabledColor = Color.White.copy(alpha = 0f),
            disabledColor = DISABLED_NUCLEUS_COLOR,
            visualDisableFraction = 0.5f
        )

        assertThat(halfway.red).isEqualTo(0f)
        assertThat(halfway.green).isEqualTo(0f)
        assertThat(halfway.blue).isEqualTo(0f)
        assertThat(halfway.alpha).isWithin(TOLERANCE).of(0.3f)
    }

    @Test
    fun crossfadeVisualDisable_fromTransparentWhite_neverLightensOnDarkBackground() {
        val background = Color(red = 0.1f, green = 0.1f, blue = 0.1f)
        val enabledColor = Color.White.copy(alpha = 0f)
        val lightest = maxOf(
            enabledColor.compositeOver(background).red,
            DISABLED_NUCLEUS_COLOR.compositeOver(background).red
        )

        for (step in 0..10) {
            val shown = crossfadeVisualDisable(
                enabledColor = enabledColor,
                disabledColor = DISABLED_NUCLEUS_COLOR,
                visualDisableFraction = step / 10f
            ).compositeOver(background)

            assertThat(shown.red).isAtMost(lightest + TOLERANCE)
        }
    }

    @Test
    fun crossfadeVisualDisable_whiteToTranslucentBlack_opacityIsLinear() {
        // Compositing the two layers instead would dip to 0.65 here.
        val halfway = crossfadeVisualDisable(
            enabledColor = Color.White,
            disabledColor = DISABLED_NUCLEUS_COLOR,
            visualDisableFraction = 0.5f
        )

        assertThat(halfway.alpha).isWithin(TOLERANCE).of(0.8f)
    }

    @Test
    fun crossfadeVisualDisable_overBackground_isLinearBetweenEnds() {
        val background = Color(red = 0.3f, green = 0.5f, blue = 0.7f)
        val pairs = listOf(
            Color.White to DISABLED_NUCLEUS_COLOR,
            Color.White.copy(alpha = 0f) to DISABLED_NUCLEUS_COLOR,
            CaptureTokens.RecordingRed to DISABLED_NUCLEUS_COLOR,
            Color.White to Color.White.copy(alpha = 0.2f)
        )
        for ((enabledColor, disabledColor) in pairs) {
            val start = enabledColor.compositeOver(background)
            val stop = disabledColor.compositeOver(background)
            for (step in 0..10) {
                val fraction = step / 10f
                val shown = crossfadeVisualDisable(enabledColor, disabledColor, fraction)
                    .compositeOver(background)

                assertThat(shown.red)
                    .isWithin(TOLERANCE).of(start.red + (stop.red - start.red) * fraction)
                assertThat(shown.green)
                    .isWithin(TOLERANCE).of(start.green + (stop.green - start.green) * fraction)
                assertThat(shown.blue)
                    .isWithin(TOLERANCE).of(start.blue + (stop.blue - start.blue) * fraction)
            }
        }
    }

    @Test
    fun crossfadeVisualDisable_equalColors_staysUnchanged() {
        // A visually disabled nucleus that starts capturing keeps the same translucent black.
        for (step in 0..10) {
            assertThat(
                crossfadeVisualDisable(
                    enabledColor = DISABLED_NUCLEUS_COLOR,
                    disabledColor = DISABLED_NUCLEUS_COLOR,
                    visualDisableFraction = step / 10f
                )
            ).isEqualTo(DISABLED_NUCLEUS_COLOR)
        }
    }

    @Test
    fun crossfadeVisualDisable_bothTransparent_isTransparent() {
        assertThat(
            crossfadeVisualDisable(
                enabledColor = Color.White.copy(alpha = 0f),
                disabledColor = Color.Black.copy(alpha = 0f),
                visualDisableFraction = 0.5f
            )
        ).isEqualTo(Color.Transparent)
    }

    @Test
    fun disabledNucleusColor_forVisibleNucleus_isTranslucentBlack() {
        assertThat(disabledNucleusColor(isEnabledNucleusHidden = false))
            .isEqualTo(DISABLED_NUCLEUS_COLOR)
    }

    @Test
    fun disabledNucleusColor_forHiddenNucleus_staysHidden() {
        // The idle standard nucleus is hidden, so the disabled button shows no disc in its ring.
        assertThat(disabledNucleusColor(isEnabledNucleusHidden = true).alpha).isEqualTo(0f)
    }

    @Test
    fun disabledNucleusColor_hiddenAndVisible_differOnlyInAlpha() {
        val hidden = disabledNucleusColor(isEnabledNucleusHidden = true)
        val visible = disabledNucleusColor(isEnabledNucleusHidden = false)

        assertThat(hidden.copy(alpha = 1f)).isEqualTo(visible.copy(alpha = 1f))
    }

    @Test
    fun captureButtonBackgroundColorSpec_beforeResolvedStyle_snaps() {
        assertThat(
            captureButtonBackgroundColorSpec(
                disableAnimations = false,
                hasShownResolvedStyle = false
            )
        ).isEqualTo(snap<Color>())
    }

    @Test
    fun captureButtonBackgroundColorSpec_afterResolvedStyle_isFastEffectsSpec() {
        assertThat(
            captureButtonBackgroundColorSpec(
                disableAnimations = false,
                hasShownResolvedStyle = true
            )
        ).isEqualTo(CaptureTokens.FastEffectsSpec)
    }

    @Test
    fun captureButtonBackgroundColorSpec_withAnimationsDisabled_snaps() {
        assertThat(
            captureButtonBackgroundColorSpec(
                disableAnimations = true,
                hasShownResolvedStyle = true
            )
        ).isEqualTo(snap<Color>())
    }

    private companion object {
        val DISABLED_NUCLEUS_COLOR = Color.Black.copy(alpha = 0.6f)
        const val TOLERANCE = 0.01f
    }
}
