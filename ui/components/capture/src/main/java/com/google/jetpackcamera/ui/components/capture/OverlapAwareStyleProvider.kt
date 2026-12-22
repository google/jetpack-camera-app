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

import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * Receiver scope for [CaptureScaffoldLayout] slots whose content can be drawn either over the
 * viewfinder or over the background around it.
 *
 * Content can use [isOverViewfinder] to choose its own colors, or use
 * [cameraControlContainerColor] to match the built-in camera controls. Adaptive containers such as
 * side rails and condensed panes also expose [orientation] and [controlSize] so controls can adapt
 * their axis and dimensions to the hosting slot.
 */
@Stable
interface PreviewOverlaySlotScope {
    /**
     * Whether the slot's content currently overlaps the viewfinder. Reading this value recomposes
     * the reader when the viewfinder moves under or away from the slot, for example after an
     * aspect ratio change. It is `false` until the slot's position is known.
     */
    val isOverViewfinder: Boolean

    /**
     * The container color that the built-in camera controls use at the slot's current position: a
     * translucent black over the viewfinder and a translucent white over the background around
     * it. It is transparent until the slot's position is known, such as on its first frame, so
     * that content using it doesn't show a container that the next frame replaces. Using this
     * color is optional.
     */
    val cameraControlContainerColor: Color

    /**
     * Primary axis along which the hosting container arranges its controls (for example,
     * [Orientation.Vertical] in a side rail or [Orientation.Horizontal] in a top or bottom bar).
     */
    val orientation: Orientation
        get() = Orientation.Horizontal

    /**
     * Control size variant requested by the hosting container: [ControlSize.Standard] by default,
     * or a smaller size such as [ControlSize.Mini] when the container is height- or
     * space-constrained.
     */
    val controlSize: ControlSize
        get() = ControlSize.Standard
}

/**
 * Creates a standalone [PreviewOverlaySlotScope] backed by fixed values for non-overlapping
 * surfaces, Compose previews, and unit tests.
 */
internal fun PreviewOverlaySlotScope(
    isOverViewfinder: Boolean = true,
    orientation: Orientation = Orientation.Horizontal,
    controlSize: ControlSize = ControlSize.Standard
): PreviewOverlaySlotScope = StaticPreviewOverlaySlotScope(
    isOverViewfinder = isOverViewfinder,
    orientation = orientation,
    controlSize = controlSize
)

private class StaticPreviewOverlaySlotScope(
    override val isOverViewfinder: Boolean,
    override val orientation: Orientation,
    override val controlSize: ControlSize
) : PreviewOverlaySlotScope {
    override val cameraControlContainerColor: Color
        get() = backgroundStyleFor(isOverViewfinder).containerColor
}

private class PreviewOverlaySlotScopeImpl(
    private val styleState: State<CameraControlBackgroundStyle>,
    override val orientation: Orientation = Orientation.Horizontal,
    override val controlSize: ControlSize = ControlSize.Standard
) : PreviewOverlaySlotScope {
    override val isOverViewfinder: Boolean
        get() = styleState.value == CameraControlBackgroundStyle.BLACK_60

    override val cameraControlContainerColor: Color
        get() = styleState.value.containerColor
}

internal fun backgroundStyleFor(isOverlapping: Boolean): CameraControlBackgroundStyle =
    if (isOverlapping) {
        CameraControlBackgroundStyle.BLACK_60
    } else {
        CameraControlBackgroundStyle.WHITE_20
    }

/**
 * Returns the [CameraControlBackgroundStyle] for a control at [controlBounds], given the
 * [targetBounds] of the viewfinder.
 *
 * The style is [CameraControlBackgroundStyle.UNRESOLVED] while [controlBounds] is empty: before
 * the control has been positioned, or while it has no size. Otherwise it is
 * [CameraControlBackgroundStyle.BLACK_60] if at least [overlapThreshold] of the control overlaps
 * the viewfinder, and [CameraControlBackgroundStyle.WHITE_20] if not.
 *
 * @param controlBounds The bounds of the control in the window.
 * @param targetBounds The bounds of the viewfinder in the window.
 * @param overlapThreshold The ratio of overlap (between 0.0 and 1.0) required for
 *   [CameraControlBackgroundStyle.BLACK_60].
 */
@VisibleForTesting
internal fun backgroundStyleFor(
    controlBounds: Rect,
    targetBounds: Rect,
    overlapThreshold: Float
): CameraControlBackgroundStyle {
    if (controlBounds.isEmpty) return CameraControlBackgroundStyle.UNRESOLVED
    val intersect = targetBounds.intersect(controlBounds)
    val intersectArea = if (intersect.isEmpty) 0f else intersect.width * intersect.height
    val controlArea = controlBounds.width * controlBounds.height
    return backgroundStyleFor(isOverlapping = intersectArea / controlArea >= overlapThreshold)
}

/**
 * CompositionLocal providing the active [ControlSize] of the enclosing [OverlapAwareStyleProvider]
 * slot so controls that do not receive [PreviewOverlaySlotScope.controlSize] explicitly still adapt
 * their dimensions to the hosting container.
 */
internal val LocalControlSize: ProvidableCompositionLocal<ControlSize> =
    compositionLocalOf { ControlSize.Standard }

/**
 * Applies [LocalCameraControlBackgroundStyle] based on whether this
 * component's spatial bounds overlap with the [LocalOverlapTargetBounds].
 *
 * Until this component has been positioned, and while it has no size, its position relative to
 * the viewfinder is unknown, so the style is [CameraControlBackgroundStyle.UNRESOLVED] and
 * controls draw no container. See [backgroundStyleFor].
 *
 * The [content] also receives the overlap result and container layout hints through
 * [PreviewOverlaySlotScope], so that content supplied by callers outside this module can adapt its
 * own styling and axis orientation.
 *
 * @param modifier The [Modifier] to be applied to the outer layout.
 * @param overlapThreshold The ratio of overlap (between 0.0 and 1.0) required to switch the style.
 * @param orientation Primary axis along which the hosting container arranges its controls.
 * @param controlSize Control size variant requested by the hosting container.
 * @param content The composable content that will receive the computed
 *   [LocalCameraControlBackgroundStyle].
 */
@Composable
internal fun OverlapAwareStyleProvider(
    modifier: Modifier = Modifier,
    overlapThreshold: Float = 0.5f,
    orientation: Orientation = Orientation.Horizontal,
    controlSize: ControlSize = ControlSize.Standard,
    content: @Composable PreviewOverlaySlotScope.() -> Unit
) {
    val targetBoundsState = LocalOverlapTargetBounds.current
    var myBounds by remember { mutableStateOf(Rect.Zero) }

    val styleState = remember(targetBoundsState, overlapThreshold) {
        derivedStateOf {
            backgroundStyleFor(
                controlBounds = myBounds,
                targetBounds = targetBoundsState.value,
                overlapThreshold = overlapThreshold
            )
        }
    }
    val scope = remember(styleState, orientation, controlSize) {
        PreviewOverlaySlotScopeImpl(
            styleState = styleState,
            orientation = orientation,
            controlSize = controlSize
        )
    }

    Box(
        modifier = modifier.onGloballyPositioned { coordinates ->
            val b = coordinates.boundsInWindow()
            if (myBounds != b) {
                myBounds = b
            }
        }
    ) {
        CompositionLocalProvider(
            LocalCameraControlBackgroundStyle provides styleState.value,
            LocalControlSize provides controlSize
        ) {
            scope.content()
        }
    }
}
