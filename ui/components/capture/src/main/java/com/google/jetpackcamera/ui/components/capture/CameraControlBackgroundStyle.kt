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

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color

/**
 * Defines the background style variants for camera controls to maintain visual
 * contrast against varying viewfinder brightness levels.
 */
internal enum class CameraControlBackgroundStyle {
    BLACK_60,
    WHITE_20,

    /**
     * The control's position relative to the viewfinder isn't known yet, for example on the first
     * frame of an [OverlapAwareStyleProvider], before it has been positioned. Controls draw no
     * container in this style, so that they don't show a container that the next frame replaces.
     */
    UNRESOLVED
}

/**
 * Container background color corresponding to this control style variant.
 */
internal val CameraControlBackgroundStyle.containerColor: Color
    get() = when (this) {
        CameraControlBackgroundStyle.BLACK_60 -> Color.Black.copy(alpha = 0.6f)
        CameraControlBackgroundStyle.WHITE_20 -> Color.White.copy(alpha = 0.2f)
        CameraControlBackgroundStyle.UNRESOLVED -> Color.Transparent
    }

/**
 * Container background color for disabled controls under this style variant.
 */
internal val CameraControlBackgroundStyle.disabledContainerColor: Color
    get() = when (this) {
        CameraControlBackgroundStyle.BLACK_60 -> Color.Black.copy(alpha = 0.2f)
        CameraControlBackgroundStyle.WHITE_20 -> Color.White.copy(alpha = 0.05f)
        CameraControlBackgroundStyle.UNRESOLVED -> Color.Transparent
    }
private val DefaultOverlapTargetBounds = mutableStateOf(Rect.Zero)

/**
 * Provides the global bounds of the target overlapping region.
 * Elements can read this to determine their overlap with the targeted background (e.g. ViewFinder).
 */
internal val LocalOverlapTargetBounds = compositionLocalOf<MutableState<Rect>> {
    DefaultOverlapTargetBounds
}

/**
 * Current visual style for a control computed from target overlap.
 */
internal val LocalCameraControlBackgroundStyle = compositionLocalOf {
    CameraControlBackgroundStyle.WHITE_20
}

/**
 * Animates a color that follows [LocalCameraControlBackgroundStyle], such as a control's container
 * or track color.
 *
 * While the style is [CameraControlBackgroundStyle.UNRESOLVED], containers are transparent, and
 * the returned state follows [targetValue] without animating. On the first composition with a
 * resolved style, the animation starts at [targetValue], so the container draws on that frame
 * without fading in or waiting an extra frame for an animation to snap. Later style changes, such
 * as the viewfinder moving under the control, animate with [animationSpec], including a return to
 * [CameraControlBackgroundStyle.UNRESOLVED] after a resolved style.
 *
 * @param targetValue The target color to animate to.
 * @param animationSpec The animation spec for changes after the first resolved style.
 * @param label A label for animation tooling.
 */
@Composable
internal fun animateCameraControlColorAsState(
    targetValue: Color,
    animationSpec: AnimationSpec<Color>,
    label: String = "CameraControlColor"
): State<Color> {
    val style = LocalCameraControlBackgroundStyle.current
    // Not snapshot state: it only tracks whether a resolved style has committed, and changing it
    // must not recompose.
    val tracker = remember { ResolvedStyleTracker() }
    val hasResolved = tracker.hasShownResolvedStyle ||
        style != CameraControlBackgroundStyle.UNRESOLVED
    SideEffect {
        if (hasResolved) tracker.hasShownResolvedStyle = true
    }
    return if (hasResolved) {
        animateColorAsState(targetValue, animationSpec, label = label)
    } else {
        rememberUpdatedState(targetValue)
    }
}

/**
 * Records whether a control has shown a resolved background style.
 */
private class ResolvedStyleTracker {
    var hasShownResolvedStyle = false
}
