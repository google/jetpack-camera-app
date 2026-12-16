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

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
 * Returns the animation spec for a color that follows [LocalCameraControlBackgroundStyle], such
 * as an animated container color: [snap] until the control has shown a resolved style, and
 * [animationSpec] after that.
 *
 * While the style is [CameraControlBackgroundStyle.UNRESOLVED], containers are transparent. The
 * first resolved style replaces that at once, so that a control that appears doesn't fade its
 * container in from transparent. Later style changes, such as the viewfinder moving under the
 * control, animate with [animationSpec].
 *
 * @param animationSpec The animation spec for changes after the first resolved style.
 */
@Composable
internal fun rememberCameraControlColorSpec(
    animationSpec: AnimationSpec<Color>
): AnimationSpec<Color> {
    val style = LocalCameraControlBackgroundStyle.current
    // Not snapshot state: it only selects the spec, and changing it must not recompose.
    val tracker = remember { ResolvedStyleTracker() }
    val spec = cameraControlColorSpec(animationSpec, tracker.hasShownResolvedStyle)
    SideEffect {
        if (style != CameraControlBackgroundStyle.UNRESOLVED) tracker.hasShownResolvedStyle = true
    }
    return spec
}

/**
 * Returns [animationSpec] if the control has shown a resolved background style, or [snap] if not.
 * See [rememberCameraControlColorSpec].
 *
 * @param animationSpec The animation spec for changes after the first resolved style.
 * @param hasShownResolvedStyle Whether the control has already shown a resolved style.
 */
internal fun cameraControlColorSpec(
    animationSpec: AnimationSpec<Color>,
    hasShownResolvedStyle: Boolean
): AnimationSpec<Color> = if (hasShownResolvedStyle) animationSpec else snap()

/**
 * Records whether a control has shown a resolved background style.
 */
private class ResolvedStyleTracker {
    var hasShownResolvedStyle = false
}
