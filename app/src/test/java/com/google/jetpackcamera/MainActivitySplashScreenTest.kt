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
package com.google.jetpackcamera

import android.os.Build
import android.os.Looper
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.activity.ComponentActivity
import com.google.common.truth.Truth.assertThat
import java.time.Duration
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.shadows.ShadowSystemClock

/**
 * Unit tests for [SplashScreenExitController] covering the splash exit animation and cleanup paths
 * wired into [MainActivity].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class MainActivitySplashScreenTest {

    private lateinit var splashView: View

    @Before
    fun setUp() {
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(FRAME_DELAY_MS))
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        splashView = View(activity)
    }

    @Test
    fun onSplashScreenExit_whenDisableAnimationsTrue_removesImmediatelyWithoutStartingAnimator() {
        var systemAnimatorCheckCalled = false
        val controller = SplashScreenExitController(
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            areAnimatorsEnabled = {
                systemAnimatorCheckCalled = true
                true
            },
            currentTimeMillis = { 1_000L }
        )
        val target = FakeSplashScreenExitTarget(
            view = splashView,
            iconAnimationStartMillis = 800L,
            iconAnimationDurationMillis = 1_350L
        )

        controller.onSplashScreenExit(target = target, disableAnimations = true)

        assertThat(target.removeCount).isEqualTo(1)
        assertThat(controller.activeAnimator).isNull()
        assertThat(splashView.alpha).isEqualTo(1f)
        assertThat(systemAnimatorCheckCalled).isFalse()
    }

    @Test
    fun onSplashScreenExit_whenSystemAnimatorsDisabledOnApi26Plus_removesImmediately() {
        val controller = SplashScreenExitController(
            sdkInt = Build.VERSION_CODES.O,
            areAnimatorsEnabled = { false },
            currentTimeMillis = { 1_000L }
        )
        val target = FakeSplashScreenExitTarget(
            view = splashView,
            iconAnimationStartMillis = 800L,
            iconAnimationDurationMillis = 1_350L
        )

        controller.onSplashScreenExit(target = target, disableAnimations = false)

        assertThat(target.removeCount).isEqualTo(1)
        assertThat(controller.activeAnimator).isNull()
        assertThat(splashView.alpha).isEqualTo(1f)
    }

    @Test
    fun onSplashScreenExit_belowApi26_skipsSystemAnimatorCheckAndRunsFadeOut() {
        var systemAnimatorCheckCalled = false
        val controller = SplashScreenExitController(
            sdkInt = Build.VERSION_CODES.N_MR1,
            areAnimatorsEnabled = {
                systemAnimatorCheckCalled = true
                false
            },
            currentTimeMillis = { 1_000L }
        )
        val target = FakeSplashScreenExitTarget(
            view = splashView,
            iconAnimationStartMillis = 0L,
            iconAnimationDurationMillis = 0L
        )

        controller.onSplashScreenExit(target = target, disableAnimations = false)

        assertThat(systemAnimatorCheckCalled).isFalse()
        val animator = requireNotNull(controller.activeAnimator)
        assertThat(animator.startDelay).isEqualTo(0L)
        assertThat(animator.duration)
            .isEqualTo(SplashScreenExitController.DEFAULT_SPLASH_EXIT_FADE_DURATION_MS)
        assertThat(target.removeCount).isEqualTo(0)

        advanceAnimationClock(
            SplashScreenExitController.DEFAULT_SPLASH_EXIT_FADE_DURATION_MS + FRAME_MARGIN_MS
        )

        assertThat(splashView.alpha).isEqualTo(0f)
        assertThat(target.removeCount).isEqualTo(1)
        assertThat(controller.activeAnimator).isNull()
    }

    @Test
    fun onSplashScreenExit_withRemainingIconDuration_delaysFadeOutAndRemovesOnEnd() {
        val controller = SplashScreenExitController(
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            areAnimatorsEnabled = { true },
            currentTimeMillis = { 1_350L }
        )
        val target = FakeSplashScreenExitTarget(
            view = splashView,
            iconAnimationStartMillis = 1_000L,
            iconAnimationDurationMillis = 1_350L
        )

        controller.onSplashScreenExit(target = target, disableAnimations = false)

        val animator = requireNotNull(controller.activeAnimator)
        assertThat(animator.startDelay).isEqualTo(1_000L)
        assertThat(animator.duration)
            .isEqualTo(SplashScreenExitController.DEFAULT_SPLASH_EXIT_FADE_DURATION_MS)
        assertThat(animator.interpolator).isInstanceOf(AccelerateDecelerateInterpolator::class.java)
        assertThat(target.removeCount).isEqualTo(0)

        // Advance through part of the start delay: splash view must remain visible and attached.
        advanceAnimationClock(900L)
        assertThat(target.removeCount).isEqualTo(0)
        assertThat(splashView.alpha).isEqualTo(1f)
        assertThat(controller.activeAnimator).isSameInstanceAs(animator)

        // Advance into the middle of the fade-out: alpha should be partially faded, not yet removed.
        advanceAnimationClock(300L)
        assertThat(target.removeCount).isEqualTo(0)
        assertThat(splashView.alpha).isLessThan(1f)
        assertThat(splashView.alpha).isGreaterThan(0f)

        // Advance past the end of the fade-out: view reaches alpha 0 and is removed once.
        advanceAnimationClock(
            SplashScreenExitController.DEFAULT_SPLASH_EXIT_FADE_DURATION_MS + FRAME_MARGIN_MS
        )
        assertThat(splashView.alpha).isEqualTo(0f)
        assertThat(target.removeCount).isEqualTo(1)
        assertThat(controller.activeAnimator).isNull()
    }

    @Test
    fun onSplashScreenExit_whenIconAnimationAlreadyElapsed_startsFadeOutWithZeroDelay() {
        val controller = SplashScreenExitController(
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            areAnimatorsEnabled = { true },
            currentTimeMillis = { 3_000L }
        )
        val target = FakeSplashScreenExitTarget(
            view = splashView,
            iconAnimationStartMillis = 1_000L,
            iconAnimationDurationMillis = 1_350L
        )

        controller.onSplashScreenExit(target = target, disableAnimations = false)

        val animator = requireNotNull(controller.activeAnimator)
        assertThat(animator.startDelay).isEqualTo(0L)
    }

    @Test
    fun onSplashScreenExit_whenClockBehindIconStart_clampsDelayToIconDuration() {
        val controller = SplashScreenExitController(
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            areAnimatorsEnabled = { true },
            currentTimeMillis = { 500L }
        )
        val target = FakeSplashScreenExitTarget(
            view = splashView,
            iconAnimationStartMillis = 1_000L,
            iconAnimationDurationMillis = 1_350L
        )

        controller.onSplashScreenExit(target = target, disableAnimations = false)

        val animator = requireNotNull(controller.activeAnimator)
        assertThat(animator.startDelay).isEqualTo(1_350L)
    }

    @Test
    fun calculateRemainingIconDuration_whenStartOrDurationNonPositive_returnsZero() {
        assertThat(
            SplashScreenExitController.calculateRemainingIconDuration(
                iconAnimationStartMillis = 0L,
                iconAnimationDurationMillis = 1_350L,
                nowMillis = 1_000L
            )
        ).isEqualTo(0L)

        assertThat(
            SplashScreenExitController.calculateRemainingIconDuration(
                iconAnimationStartMillis = 1_000L,
                iconAnimationDurationMillis = 0L,
                nowMillis = 1_200L
            )
        ).isEqualTo(0L)

        assertThat(
            SplashScreenExitController.calculateRemainingIconDuration(
                iconAnimationStartMillis = -10L,
                iconAnimationDurationMillis = 1_350L,
                nowMillis = 1_000L
            )
        ).isEqualTo(0L)
    }

    @Test
    fun cancel_withInFlightAnimator_cancelsAnimatorClearsReferenceAndRemovesTargetOnce() {
        val controller = SplashScreenExitController(
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            areAnimatorsEnabled = { true },
            currentTimeMillis = { 1_000L }
        )
        val target = FakeSplashScreenExitTarget(
            view = splashView,
            iconAnimationStartMillis = 1_000L,
            iconAnimationDurationMillis = 1_350L
        )

        controller.onSplashScreenExit(target = target, disableAnimations = false)
        val animator = requireNotNull(controller.activeAnimator)
        assertThat(animator.isStarted).isTrue()

        controller.cancel()

        assertThat(controller.activeAnimator).isNull()
        assertThat(animator.isStarted).isFalse()
        assertThat(animator.isRunning).isFalse()
        assertThat(target.removeCount).isEqualTo(1)

        // Subsequent cancel calls and advancing the clock must remain safe no-ops.
        controller.cancel()
        advanceAnimationClock(2_000L)
        assertThat(target.removeCount).isEqualTo(1)
    }

    @Test
    fun onSplashScreenExit_calledTwice_cancelsFirstAnimatorBeforeStartingSecond() {
        val controller = SplashScreenExitController(
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            areAnimatorsEnabled = { true },
            currentTimeMillis = { 1_000L }
        )
        val firstTarget = FakeSplashScreenExitTarget(
            view = splashView,
            iconAnimationStartMillis = 1_000L,
            iconAnimationDurationMillis = 1_350L
        )
        val secondTarget = FakeSplashScreenExitTarget(
            view = View(splashView.context),
            iconAnimationStartMillis = 0L,
            iconAnimationDurationMillis = 0L
        )

        controller.onSplashScreenExit(target = firstTarget, disableAnimations = false)
        val firstAnimator = requireNotNull(controller.activeAnimator)

        controller.onSplashScreenExit(target = secondTarget, disableAnimations = false)
        val secondAnimator = requireNotNull(controller.activeAnimator)

        assertThat(firstAnimator.isStarted).isFalse()
        assertThat(firstTarget.removeCount).isEqualTo(1)
        assertThat(secondAnimator).isNotSameInstanceAs(firstAnimator)
        assertThat(secondTarget.removeCount).isEqualTo(0)

        advanceAnimationClock(
            SplashScreenExitController.DEFAULT_SPLASH_EXIT_FADE_DURATION_MS + FRAME_MARGIN_MS
        )
        assertThat(secondTarget.removeCount).isEqualTo(1)
        assertThat(controller.activeAnimator).isNull()
    }

    private fun advanceAnimationClock(durationMs: Long) {
        var remaining = durationMs
        while (remaining > 0L) {
            val step = minOf(remaining, FRAME_DELAY_MS)
            ShadowSystemClock.advanceBy(Duration.ofMillis(step))
            shadowOf(Looper.getMainLooper()).idle()
            remaining -= step
        }
    }

    private companion object {
        const val FRAME_DELAY_MS = 16L
        const val FRAME_MARGIN_MS = 64L
    }

    private class FakeSplashScreenExitTarget(
        override val view: View,
        override val iconAnimationStartMillis: Long,
        override val iconAnimationDurationMillis: Long
    ) : SplashScreenExitTarget {
        var removeCount: Int = 0
            private set

        override fun remove() {
            removeCount++
        }
    }
}
