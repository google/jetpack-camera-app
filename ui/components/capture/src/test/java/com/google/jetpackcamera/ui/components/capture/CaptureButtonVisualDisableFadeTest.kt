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
    fun captureButtonRingColor_whenEnabled_isEnabledColor() {
        assertThat(captureButtonRingColor(enabledColor = Color.White, visualDisableFraction = 0f))
            .isEqualTo(Color.White)
    }

    @Test
    fun captureButtonRingColor_whenVisuallyDisabled_isDimmedEnabledColor() {
        assertThat(captureButtonRingColor(enabledColor = Color.White, visualDisableFraction = 1f))
            .isEqualTo(Color.White.copy(alpha = 0.2f))
    }

    @Test
    fun captureButtonRingColor_whenTransparent_staysTransparent() {
        assertThat(
            captureButtonRingColor(enabledColor = Color.Transparent, visualDisableFraction = 1f)
        ).isEqualTo(Color.Transparent)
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
    fun captureButtonBackgroundColorSpec_beforeMeasuredStyle_snaps() {
        assertThat(
            captureButtonBackgroundColorSpec(
                disableAnimations = false,
                hasShownMeasuredStyle = false
            )
        ).isEqualTo(snap<Color>())
    }

    @Test
    fun captureButtonBackgroundColorSpec_afterMeasuredStyle_isFastEffectsSpec() {
        assertThat(
            captureButtonBackgroundColorSpec(
                disableAnimations = false,
                hasShownMeasuredStyle = true
            )
        ).isEqualTo(CaptureTokens.FastEffectsSpec)
    }

    @Test
    fun captureButtonBackgroundColorSpec_withAnimationsDisabled_snaps() {
        assertThat(
            captureButtonBackgroundColorSpec(
                disableAnimations = true,
                hasShownMeasuredStyle = true
            )
        ).isEqualTo(snap<Color>())
    }

    @Test
    fun captureButtonBackgroundColor_forPlaceholderStyle_isTransparent() {
        for (style in CameraControlBackgroundStyle.entries) {
            assertThat(captureButtonBackgroundColor(style = style, isStyleMeasured = false))
                .isEqualTo(Color.Transparent)
        }
    }

    @Test
    fun captureButtonBackgroundColor_forMeasuredStyle_matchesStyle() {
        assertThat(
            captureButtonBackgroundColor(
                style = CameraControlBackgroundStyle.WHITE_20,
                isStyleMeasured = true
            )
        ).isEqualTo(Color.White.copy(alpha = 0.2f))
        assertThat(
            captureButtonBackgroundColor(
                style = CameraControlBackgroundStyle.BLACK_60,
                isStyleMeasured = true
            )
        ).isEqualTo(Color.Black.copy(alpha = 0.6f))
    }

    private companion object {
        val DISABLED_NUCLEUS_COLOR = Color.Black.copy(alpha = 0.6f)
        const val TOLERANCE = 0.01f
    }
}
