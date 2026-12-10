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

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.os.Build
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.core.splashscreen.SplashScreenViewProvider

/**
 * Minimal seam over [SplashScreenViewProvider] so [SplashScreenExitController] can be unit tested
 * with a fake target in Robolectric without constructing platform splash views.
 */
internal interface SplashScreenExitTarget {
    /** The root splash screen view to animate during exit. */
    val view: View

    /** Wall-clock timestamp in milliseconds when the splash icon animation started, or `0L`. */
    val iconAnimationStartMillis: Long

    /** Total duration in milliseconds of the splash icon animation, or `0L`. */
    val iconAnimationDurationMillis: Long

    /** Removes the splash screen view from the window hierarchy. */
    fun remove()
}

private class ProviderSplashScreenExitTarget(
    private val provider: SplashScreenViewProvider
) : SplashScreenExitTarget {
    override val view: View
        get() = provider.view

    override val iconAnimationStartMillis: Long
        get() = provider.iconAnimationStartMillis

    override val iconAnimationDurationMillis: Long
        get() = provider.iconAnimationDurationMillis

    override fun remove() {
        provider.remove()
    }
}

/**
 * Coordinates the splash screen exit fade-out animation and lifecycle cleanup for [MainActivity].
 *
 * When animations are disabled via intent extra or system animator settings (API 26+), the splash
 * screen is removed immediately without scheduling an animator. Otherwise, the exit alpha fade-out
 * waits for any remaining splash icon animation duration before fading the splash view to `0f`
 * over [fadeDurationMs] and removing it.
 *
 * @param fadeDurationMs duration of the exit alpha fade-out in milliseconds.
 * @param sdkInt Android API level used to determine whether [ValueAnimator.areAnimatorsEnabled]
 *   is queried (API 26+).
 * @param areAnimatorsEnabled reports whether system animators are enabled on API 26+.
 * @param currentTimeMillis wall-clock time source in milliseconds matching
 *   [SplashScreenViewProvider.iconAnimationStartMillis].
 */
internal class SplashScreenExitController(
    private val fadeDurationMs: Long = DEFAULT_SPLASH_EXIT_FADE_DURATION_MS,
    private val sdkInt: Int = Build.VERSION.SDK_INT,
    private val areAnimatorsEnabled: () -> Boolean = {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled()
    },
    private val currentTimeMillis: () -> Long = System::currentTimeMillis
) {
    /** Currently active exit fade-out animator, or `null` when idle or cancelled. */
    internal var activeAnimator: ObjectAnimator? = null
        private set

    /**
     * Handles the AndroidX splash screen exit callback for [provider].
     *
     * @param provider the splash screen view provider delivered by the exit listener.
     * @param disableAnimations whether animations are explicitly disabled for this launch.
     */
    fun onSplashScreenExit(provider: SplashScreenViewProvider, disableAnimations: Boolean) {
        onSplashScreenExit(ProviderSplashScreenExitTarget(provider), disableAnimations)
    }

    /**
     * Handles the splash screen exit for [target], starting a delayed fade-out or removing
     * immediately when animations are disabled.
     *
     * @param target the splash screen view and icon animation timing metadata.
     * @param disableAnimations whether animations are explicitly disabled for this launch.
     */
    internal fun onSplashScreenExit(target: SplashScreenExitTarget, disableAnimations: Boolean) {
        cancel()

        if (disableAnimations || (sdkInt >= Build.VERSION_CODES.O && !areAnimatorsEnabled())) {
            target.remove()
            return
        }

        val remainingDuration = calculateRemainingIconDuration(
            iconAnimationStartMillis = target.iconAnimationStartMillis,
            iconAnimationDurationMillis = target.iconAnimationDurationMillis,
            nowMillis = currentTimeMillis()
        )

        var isRemoved = false
        val removeOnce = {
            if (!isRemoved) {
                isRemoved = true
                target.remove()
            }
        }

        activeAnimator = ObjectAnimator.ofFloat(target.view, View.ALPHA, 1f, 0f).apply {
            startDelay = remainingDuration
            duration = fadeDurationMs
            interpolator = AccelerateDecelerateInterpolator()
            addListener(
                object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        if (activeAnimator === animation) {
                            activeAnimator = null
                        }
                        removeOnce()
                    }
                }
            )
            start()
        }
    }

    /**
     * Cancels any in-flight splash exit fade-out animator and clears [activeAnimator].
     */
    fun cancel() {
        val animator = activeAnimator ?: return
        activeAnimator = null
        animator.cancel()
    }

    companion object {
        /** Default duration in milliseconds of the splash screen fade-out transition. */
        internal const val DEFAULT_SPLASH_EXIT_FADE_DURATION_MS = 450L

        /**
         * Computes the remaining splash icon animation time in milliseconds, clamped to
         * `[0, iconAnimationDurationMillis]`, or `0L` when icon animation timing is unavailable.
         */
        internal fun calculateRemainingIconDuration(
            iconAnimationStartMillis: Long,
            iconAnimationDurationMillis: Long,
            nowMillis: Long
        ): Long {
            if (iconAnimationStartMillis <= 0L || iconAnimationDurationMillis <= 0L) {
                return 0L
            }
            val elapsed = nowMillis - iconAnimationStartMillis
            return (iconAnimationDurationMillis - elapsed)
                .coerceIn(0L, iconAnimationDurationMillis)
        }
    }
}
