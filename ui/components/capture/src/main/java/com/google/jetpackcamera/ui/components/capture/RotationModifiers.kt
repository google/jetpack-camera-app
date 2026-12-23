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

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import android.view.Surface
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateMeasurement
import androidx.compose.ui.node.invalidatePlacement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import com.google.jetpackcamera.core.common.findActivity
import com.google.jetpackcamera.core.common.isNaturalLandscapeDisplay
import com.google.jetpackcamera.model.DeviceRotation
import java.util.WeakHashMap
import kotlin.math.roundToInt

private const val UI_ROTATION_DURATION_MS = 250
private const val QUADRANT_DEGREES = 90
private const val FULL_CIRCLE_DEGREES = 360

private val GravitySnapSpec = snap<Float>()
private val GravityRotationTweenSpec = tween<Float>(
    durationMillis = UI_ROTATION_DURATION_MS,
    easing = FastOutSlowInEasing
)

/**
 * Shared zero-degree (`0f`) gravity rotation [State] used as the default for
 * [LocalGravityRotationState] and bound explicitly by adaptive side-rail layouts that stay
 * naturally oriented with the OS window.
 */
internal val DefaultGravityRotationState: State<Float> = object : State<Float> {
    override val value: Float = 0f
}

/**
 * Provides the current physical gravity [DeviceRotation] to descendant composables in the capture
 * screen.
 */
val LocalDeviceRotation: ProvidableCompositionLocal<DeviceRotation> =
    compositionLocalOf { DeviceRotation.Natural }

/**
 * Provides the current OS window/display [DeviceRotation] to descendant composables in the capture
 * screen.
 */
val LocalWindowRotation: ProvidableCompositionLocal<DeviceRotation> =
    compositionLocalOf { DeviceRotation.Natural }

/**
 * Provides the active counter-rotation applied by [CompactPortraitLayout] when rendering in a
 * horizontal (`width > height`) window (`Rotated90` or `Rotated270`), or [DeviceRotation.Natural]
 * when no counter-rotation is active.
 */
internal val LocalCompactCounterRotation: ProvidableCompositionLocal<DeviceRotation> =
    compositionLocalOf { DeviceRotation.Natural }

/**
 * Provides a shared, root-animated [State] holding the continuous clockwise gravity compensation
 * angle in degrees. Reading [State.value] inside [Modifier.graphicsLayer] updates only the draw/
 * RenderNode phase with zero recompositions or layout passes.
 */
val LocalGravityRotationState: ProvidableCompositionLocal<State<Float>> =
    compositionLocalOf { DefaultGravityRotationState }

/**
 * Provides the discrete sticky target clockwise gravity angle (`0`, `90`, or `270`) when owned by
 * a capture layout container, allowing [Modifier.rotateLayoutToGravity] to snap rectangular
 * overlays immediately without observing per-frame animation ticks from [LocalGravityRotationState].
 *
 * When `null` (for standalone callers or tests that provide only [LocalGravityRotationState]),
 * [Modifier.rotateLayoutToGravity] falls back to snapping [LocalGravityRotationState].
 */
internal val LocalTargetGravityDegrees: ProvidableCompositionLocal<Int?> =
    compositionLocalOf { null }

/**
 * Resets [LocalGravityRotationState] and [LocalTargetGravityDegrees] to `0°` for [content] placed
 * inside a container that already rotates to gravity (via [Modifier.rotateLayoutToGravity]), so
 * gravity-aware descendants are not rotated a second time.
 */
@Composable
internal fun UprightGravityScope(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalGravityRotationState provides DefaultGravityRotationState,
        LocalTargetGravityDegrees provides 0,
        content = content
    )
}

/**
 * Remembers a draw-phase provider lambda reading the current [LocalGravityRotationState].
 */
@Composable
internal fun rememberGravityRotationProvider(): () -> Float {
    val gravityRotationState = LocalGravityRotationState.current
    return remember(gravityRotationState) { { gravityRotationState.value } }
}

/**
 * Tracks the current OS display rotation synchronously on configuration changes and via
 * [DisplayManager.DisplayListener] while `STARTED` (catching seamless 180-degree
 * landscape-to-landscape flips that do not trigger configuration changes).
 */
@Composable
fun rememberWindowRotation(): DeviceRotation {
    val view = LocalView.current
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val holder = remember(view, context) {
        WindowRotationHolder(
            lastConfiguration = configuration,
            state = mutableStateOf(readCurrentDisplayRotation(view, context))
        )
    }
    // Always read holder.state.value unconditionally so Compose keeps observing DisplayListener
    // updates even across compositions where LocalConfiguration changed.
    val stateValue = holder.state.value
    val configChanged = holder.lastConfiguration !== configuration
    val effectiveRotation = if (configChanged) {
        readCurrentDisplayRotation(view, context)
    } else {
        stateValue
    }
    SideEffect {
        if (configChanged) {
            holder.lastConfiguration = configuration
            if (holder.state.value != effectiveRotation) {
                holder.state.value = effectiveRotation
            }
        }
    }

    LifecycleStartEffect(view, context) {
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                val targetDisplayId = view.display?.displayId ?: Display.DEFAULT_DISPLAY
                if (displayId == targetDisplayId) {
                    val updated = readCurrentDisplayRotation(view, context)
                    val prev = holder.state.value
                    val delta = (
                        updated.toClockwiseRotationDegrees() -
                            prev.toClockwiseRotationDegrees() + 360
                        ) % 360
                    // Only apply 180° flips immediately (they do not trigger Configuration
                    // changes); 90°/270° turns wait for LocalConfiguration so window rotation
                    // stays synchronized with resized layout constraints.
                    if (delta == 180) {
                        holder.state.value = updated
                    }
                }
            }
        }
        val current = readCurrentDisplayRotation(view, context)
        if (current != holder.state.value) {
            holder.state.value = current
        }
        displayManager?.registerDisplayListener(listener, null)
        onStopOrDispose {
            displayManager?.unregisterDisplayListener(listener)
        }
    }

    return effectiveRotation
}

private class WindowRotationHolder(
    var lastConfiguration: Configuration,
    val state: MutableState<DeviceRotation>
)

private fun readCurrentDisplayRotation(view: View, context: Context): DeviceRotation {
    val surfaceRotation = runCatching {
        (view.display ?: ContextCompat.getDisplayOrDefault(context)).rotation
    }.getOrDefault(Surface.ROTATION_0)
    return DeviceRotation.fromUiSurfaceRotation(surfaceRotation)
}

/**
 * Returns whether the physical display hosting the current composition has a natural landscape
 * orientation (`displayWidth > displayHeight` at [Surface.ROTATION_0]).
 */
@Composable
internal fun rememberIsNaturalLandscapeDisplay(): Boolean {
    val view = LocalView.current
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(view, context, configuration) {
        context.isNaturalLandscapeDisplay(
            display = view.display,
            configuration = configuration
        )
    }
}

/**
 * Resolves the fallback counter-rotation direction for a horizontal compact window when
 * [windowRotation] is not itself a landscape rotation (`Natural` or `Rotated180`).
 *
 * On landscape-natural displays, `Natural` (`ROTATION_0`) and `Rotated180` (`ROTATION_180`) are
 * opposite landscape orientations, so flipping `180°` switches between `Rotated270` and
 * `Rotated90` to keep the top bar aligned with the physical camera edge.
 */
internal fun resolveHorizontalCounterRotationFallback(
    windowRotation: DeviceRotation,
    isNaturalLandscape: Boolean
): DeviceRotation = if (isNaturalLandscape && windowRotation == DeviceRotation.Rotated180) {
    DeviceRotation.Rotated90
} else {
    DeviceRotation.Rotated270
}

/**
 * Remembers the target clockwise gravity compensation angle in degrees (`0`, `90`, or `270`),
 * holding the previous non-inverted gravity angle whenever the relative delta between
 * [windowRotation] and [deviceRotation] is `180°` so symbols and overlays never flip upside-down or
 * snap back to `0°` while held at `180°`.
 */
@Composable
internal fun rememberStickyGravityTargetDegrees(
    deviceRotation: DeviceRotation = LocalDeviceRotation.current,
    windowRotation: DeviceRotation = LocalWindowRotation.current
): Int {
    val holder = remember { StickyGravityTargetHolder(previousWindowRotation = windowRotation) }
    val fallbackOn180 = if (holder.previousWindowRotation != windowRotation) {
        0
    } else {
        holder.lastNon180Degrees
    }
    val resolved = deviceRotation.toGravityRotationDegrees(
        windowRotation = windowRotation,
        fallbackOn180Degrees = fallbackOn180
    )
    SideEffect {
        if (holder.previousWindowRotation != windowRotation) {
            holder.previousWindowRotation = windowRotation
        }
        if (holder.lastNon180Degrees != resolved) {
            holder.lastNon180Degrees = resolved
        }
    }
    return resolved
}

private class StickyGravityTargetHolder(
    var previousWindowRotation: DeviceRotation,
    var lastNon180Degrees: Int = 0
)

/**
 * Remembers a single continuous clockwise rotation [State] in degrees that keeps UI elements
 * oriented upright against gravity inside the current window:
 * - Holds the previous non-`180°` gravity target while the device is at `180°` relative to the
 *   window so icons never flip upside-down or snap back to `0°`.
 * - Uses shortest-path angle interpolation (`±90°`) and routes `180°` landscape-to-landscape
 *   transitions (`90° <-> 270°`) across `0°` upright (`-90f <-> +90f`) rather than `180°`.
 * - Animates `90°` quarter-turns smoothly by default ([animateQuarterTurns] = `true`), while
 *   snapping immediately on a `180°` half-turn flip (`90° <-> 270°`), when [windowRotation] changes
 *   (since the OS is already animating the window rotation), when [LocalDisableAnimations] is
 *   `true`, or when [animateQuarterTurns] is `false`.
 */
@Composable
fun rememberGravityRotationState(
    deviceRotation: DeviceRotation = LocalDeviceRotation.current,
    windowRotation: DeviceRotation = LocalWindowRotation.current,
    animateQuarterTurns: Boolean = true
): State<Float> {
    val targetClockwiseDegrees = rememberStickyGravityTargetDegrees(
        deviceRotation = deviceRotation,
        windowRotation = windowRotation
    )
    return rememberGravityRotationStateForTarget(
        targetClockwiseDegrees = targetClockwiseDegrees,
        windowRotation = windowRotation,
        animateQuarterTurns = animateQuarterTurns
    )
}

/**
 * Animates a precomputed sticky gravity target angle ([targetClockwiseDegrees]) inside
 * [windowRotation] without duplicating sticky-180° state tracking.
 */
@Composable
internal fun rememberGravityRotationStateForTarget(
    targetClockwiseDegrees: Int,
    windowRotation: DeviceRotation = LocalWindowRotation.current,
    animateQuarterTurns: Boolean = true
): State<Float> {
    val holder = remember {
        GravityRotationStateHolder(
            continuousTarget = targetClockwiseDegrees.toFloat(),
            previousWindowRotation = windowRotation
        )
    }

    val windowRotationChanged = holder.previousWindowRotation != windowRotation
    val currentMod = ((holder.continuousTarget % 360f) + 360f) % 360f
    val rawDelta = ((targetClockwiseDegrees - currentMod + 540f) % 360f) - 180f
    val isHalfTurnFlip = rawDelta == -180f || rawDelta == 180f
    val delta = if (isHalfTurnFlip) {
        if (currentMod >= 180f) 180f else -180f
    } else {
        rawDelta
    }
    val nextTarget = holder.continuousTarget + delta
    // Latch the snap decision per transition: a same-frame recomposition after SideEffect commits
    // sees rawDelta == 0f and no window change, and must not overwrite snap() with a tween before
    // animateFloatAsState consumes the new target.
    val isNewTransition = nextTarget != holder.continuousTarget || windowRotationChanged
    val snapCurrentTransition = if (isNewTransition) {
        windowRotationChanged || isHalfTurnFlip
    } else {
        holder.lastTransitionShouldSnap
    }
    SideEffect {
        if (windowRotationChanged) {
            holder.previousWindowRotation = windowRotation
        }
        holder.continuousTarget = nextTarget
        holder.lastTransitionShouldSnap = snapCurrentTransition
    }

    val disableAnimations = LocalDisableAnimations.current
    if (!animateQuarterTurns || disableAnimations) {
        return rememberUpdatedState(nextTarget)
    }
    return animateFloatAsState(
        targetValue = nextTarget,
        animationSpec = if (snapCurrentTransition) {
            GravitySnapSpec
        } else {
            GravityRotationTweenSpec
        },
        label = "GravityRotationDegrees"
    )
}

private class GravityRotationStateHolder(
    var continuousTarget: Float,
    var previousWindowRotation: DeviceRotation,
    var lastTransitionShouldSnap: Boolean = false
)

/**
 * Rotates a square or circular icon/button in-place around its center in the draw/layer phase so it
 * stays upright relative to physical gravity.
 */
fun Modifier.animateToUpright(rotationState: State<Float>? = null): Modifier =
    this then AnimateToUprightElement(rotationState)

private data class AnimateToUprightElement(
    val rotationState: State<Float>?
) : ModifierNodeElement<AnimateToUprightNode>() {
    override fun create(): AnimateToUprightNode = AnimateToUprightNode(rotationState)

    override fun update(node: AnimateToUprightNode) {
        if (node.rotationState != rotationState) {
            node.rotationState = rotationState
            node.invalidatePlacement()
        }
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "animateToUpright"
        properties["rotationState"] = rotationState
    }
}

private class AnimateToUprightNode(
    var rotationState: State<Float>?
) : Modifier.Node(), LayoutModifierNode, CompositionLocalConsumerModifierNode {
    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            val effectiveState = rotationState ?: currentValueOf(LocalGravityRotationState)
            if (effectiveState === DefaultGravityRotationState) {
                placeable.place(0, 0)
            } else {
                placeable.placeWithLayer(0, 0) {
                    rotationZ = effectiveState.value
                }
            }
        }
    }
}

/**
 * Snaps an arbitrary continuous clockwise [degrees] angle to the nearest 90-degree quadrant
 * (`0`, `90`, `180`, or `270`).
 */
internal fun snapToQuadrantDegrees(degrees: Float): Int {
    if (!degrees.isFinite()) return 0
    val quadrants = (degrees / QUADRANT_DEGREES.toFloat()).roundToInt()
    return ((quadrants * QUADRANT_DEGREES) % FULL_CIRCLE_DEGREES + FULL_CIRCLE_DEGREES) %
        FULL_CIRCLE_DEGREES
}

/**
 * Measures and places a rectangular composable with swapped width and height constraints when the
 * active gravity target resolves to `90°` or `270°`, centering the rotated layer within the
 * swapped layout box so rectangular overlays orient upright without clipping or misaligned hit
 * targets.
 *
 * Inside capture layouts, this follows the layout's discrete target gravity immediately without
 * waiting for per-frame animation ticks; when used standalone, it falls back to snapping
 * [LocalGravityRotationState] to the nearest quadrant. When gravity resolves to `0°` (such as in
 * portrait or in adaptive side-rail layouts), constraints and placement remain unrotated.
 */
fun Modifier.rotateLayoutToGravity(): Modifier =
    this then RotateLayoutToGravityElement(explicitRotationDegrees = null)

/**
 * Measures and places a rectangular composable with swapped width and height constraints when
 * [rotationDegrees] is `90°` or `270°`, centering the rotated layer within the swapped layout box
 * so rectangular overlays orient upright without clipping or misaligned hit targets.
 */
fun Modifier.rotateLayoutToGravity(rotationDegrees: Int): Modifier =
    this then RotateLayoutToGravityElement(explicitRotationDegrees = rotationDegrees)

private data class RotateLayoutToGravityElement(
    val explicitRotationDegrees: Int?
) : ModifierNodeElement<RotateLayoutToGravityNode>() {
    override fun create(): RotateLayoutToGravityNode =
        RotateLayoutToGravityNode(explicitRotationDegrees)

    override fun update(node: RotateLayoutToGravityNode) {
        if (node.explicitRotationDegrees != explicitRotationDegrees) {
            node.explicitRotationDegrees = explicitRotationDegrees
            node.invalidateMeasurement()
        }
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "rotateLayoutToGravity"
        properties["rotationDegrees"] = explicitRotationDegrees
    }
}

private class RotateLayoutToGravityNode(
    var explicitRotationDegrees: Int?
) : Modifier.Node(), LayoutModifierNode, CompositionLocalConsumerModifierNode {
    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints
    ): MeasureResult {
        val rawDegrees = explicitRotationDegrees
            ?: currentValueOf(LocalTargetGravityDegrees)
            ?: snapToQuadrantDegrees(currentValueOf(LocalGravityRotationState).value)
        val normalized =
            ((rawDegrees % FULL_CIRCLE_DEGREES) + FULL_CIRCLE_DEGREES) % FULL_CIRCLE_DEGREES
        if (normalized == 0) {
            val placeable = measurable.measure(constraints)
            return layout(placeable.width, placeable.height) {
                placeable.place(0, 0)
            }
        }
        val swapAxes =
            normalized == QUADRANT_DEGREES || normalized == QUADRANT_DEGREES * 3
        val childConstraints = if (swapAxes) {
            // Unlike full-window counterRotateToPortrait, this wraps overlays that may sit inside
            // (or host) a scrollable container, so an unbounded axis falls back to the bounded
            // opposite axis rather than Constraints.Infinity to keep scrollable content measurable.
            val swappedMaxWidth = if (constraints.hasBoundedHeight) {
                constraints.maxHeight
            } else {
                constraints.maxWidth
            }
            val swappedMaxHeight = if (constraints.hasBoundedWidth) {
                constraints.maxWidth
            } else {
                constraints.maxHeight
            }
            Constraints(
                minWidth = constraints.minHeight.coerceAtMost(swappedMaxWidth),
                maxWidth = swappedMaxWidth,
                minHeight = constraints.minWidth.coerceAtMost(swappedMaxHeight),
                maxHeight = swappedMaxHeight
            )
        } else {
            constraints
        }
        val placeable = measurable.measure(childConstraints)
        val layoutWidth = if (swapAxes) placeable.height else placeable.width
        val layoutHeight = if (swapAxes) placeable.width else placeable.height
        return layout(layoutWidth, layoutHeight) {
            val offsetX = (layoutWidth - placeable.width) / 2
            val offsetY = (layoutHeight - placeable.height) / 2
            placeable.placeWithLayer(offsetX, offsetY) {
                rotationZ = normalized.toFloat()
            }
        }
    }
}

/**
 * Counter-rotates a compact portrait container back to the device's canonical portrait (`0°`)
 * coordinate frame when [windowRotation] is landscape ([DeviceRotation.Rotated90] or
 * [DeviceRotation.Rotated270]).
 *
 * When [windowRotation] is portrait ([DeviceRotation.Natural] or [DeviceRotation.Rotated180]),
 * measures with [Constraints] unchanged and places at `(0, 0)` with zero layer rotation.
 *
 * @param windowRotation Active OS window [DeviceRotation] to counter-rotate from.
 */
internal fun Modifier.counterRotateToPortrait(windowRotation: DeviceRotation): Modifier =
    layout { measurable, constraints ->
        if (!windowRotation.isLandscape) {
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) {
                placeable.place(0, 0)
            }
        } else {
            val swappedMaxWidth = if (constraints.hasBoundedHeight) {
                constraints.maxHeight
            } else {
                Constraints.Infinity
            }
            val swappedMaxHeight = if (constraints.hasBoundedWidth) {
                constraints.maxWidth
            } else {
                Constraints.Infinity
            }
            val childConstraints = Constraints(
                minWidth = constraints.minHeight.coerceAtMost(swappedMaxWidth),
                maxWidth = swappedMaxWidth,
                minHeight = constraints.minWidth.coerceAtMost(swappedMaxHeight),
                maxHeight = swappedMaxHeight
            )
            val placeable = measurable.measure(childConstraints)
            val layoutWidth = placeable.height
            val layoutHeight = placeable.width
            layout(layoutWidth, layoutHeight) {
                val offsetX = (layoutWidth - placeable.width) / 2
                val offsetY = (layoutHeight - placeable.height) / 2
                placeable.placeWithLayer(offsetX, offsetY) {
                    rotationZ = windowRotation.toWindowCounterRotationDegrees().toFloat()
                }
            }
        }
    }

/**
 * [WindowInsets] wrapper that remaps physical window edges from the host OS window's
 * [windowRotation] coordinate frame into the canonical portrait (`0°`) coordinate frame used inside
 * [counterRotateToPortrait].
 *
 * Intended for physical, layout-direction-independent system [WindowInsets] (such as status bars,
 * navigation bars, system gestures, and display cutouts). In [DeviceRotation.Natural], horizontal
 * lookups preserve the caller's [LayoutDirection].
 *
 * @property baseInsets Underlying host [WindowInsets] in the OS window's coordinate frame.
 * @property windowRotation Effective [DeviceRotation] applied by the enclosing counter-rotated
 *   container.
 */
@Immutable
internal class PortraitWindowInsets(
    private val baseInsets: WindowInsets,
    private val windowRotation: DeviceRotation
) : WindowInsets {
    override fun getLeft(density: Density, layoutDirection: LayoutDirection): Int =
        when (windowRotation) {
            DeviceRotation.Natural -> baseInsets.getLeft(density, layoutDirection)
            DeviceRotation.Rotated270 -> baseInsets.getBottom(density)
            DeviceRotation.Rotated90 -> baseInsets.getTop(density)
            DeviceRotation.Rotated180 -> baseInsets.getRight(density, LayoutDirection.Ltr)
        }

    override fun getTop(density: Density): Int = when (windowRotation) {
        DeviceRotation.Natural -> baseInsets.getTop(density)
        DeviceRotation.Rotated270 -> baseInsets.getLeft(density, LayoutDirection.Ltr)
        DeviceRotation.Rotated90 -> baseInsets.getRight(density, LayoutDirection.Ltr)
        DeviceRotation.Rotated180 -> baseInsets.getBottom(density)
    }

    override fun getRight(density: Density, layoutDirection: LayoutDirection): Int =
        when (windowRotation) {
            DeviceRotation.Natural -> baseInsets.getRight(density, layoutDirection)
            DeviceRotation.Rotated270 -> baseInsets.getTop(density)
            DeviceRotation.Rotated90 -> baseInsets.getBottom(density)
            DeviceRotation.Rotated180 -> baseInsets.getLeft(density, LayoutDirection.Ltr)
        }

    override fun getBottom(density: Density): Int = when (windowRotation) {
        DeviceRotation.Natural -> baseInsets.getBottom(density)
        DeviceRotation.Rotated270 -> baseInsets.getRight(density, LayoutDirection.Ltr)
        DeviceRotation.Rotated90 -> baseInsets.getLeft(density, LayoutDirection.Ltr)
        DeviceRotation.Rotated180 -> baseInsets.getTop(density)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PortraitWindowInsets) return false
        return baseInsets == other.baseInsets && windowRotation == other.windowRotation
    }

    override fun hashCode(): Int {
        var result = baseInsets.hashCode()
        result = 31 * result + windowRotation.hashCode()
        return result
    }

    override fun toString(): String =
        "PortraitWindowInsets(baseInsets=$baseInsets, windowRotation=$windowRotation)"
}

/**
 * Remaps this [WindowInsets] instance from the host OS window's [windowRotation] coordinate frame
 * into the canonical portrait (`0°`) coordinate frame.
 *
 * @param windowRotation Effective [DeviceRotation] applied by the enclosing counter-rotated
 *   container.
 * @return A [PortraitWindowInsets] remapping all four edges into portrait coordinates.
 */
internal fun WindowInsets.toPortraitWindowInsets(windowRotation: DeviceRotation): WindowInsets =
    PortraitWindowInsets(this, windowRotation)

private class SeamlessRotationWindowEntry(
    val previousAnimation: Int,
    var activeCount: Int = 0
)

private val seamlessRotationWindows = WeakHashMap<Window, SeamlessRotationWindowEntry>()

/**
 * Requests [WindowManager.LayoutParams.ROTATION_ANIMATION_SEAMLESS] on the host [Activity] window
 * on API 26+ while [enabled] is `true`, restoring the previous window rotation animation once the
 * last active owner for that [Window] disposes so camera layouts transition across OS window
 * rotations without a crossfade jump. Skips writing [Window.attributes] on both enter and dispose
 * when the host window is already configured for seamless rotation.
 */
@Composable
internal fun SeamlessRotationAnimationEffect(enabled: Boolean = true) {
    val context = LocalContext.current
    val activity = LocalActivity.current ?: remember(context) { context.findActivity() }
    DisposableEffect(activity, enabled) {
        val window = activity?.window
        if (enabled && window != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val entry = seamlessRotationWindows.getOrPut(window) {
                SeamlessRotationWindowEntry(previousAnimation = window.attributes.rotationAnimation)
            }
            if (entry.activeCount == 0 &&
                entry.previousAnimation != WindowManager.LayoutParams.ROTATION_ANIMATION_SEAMLESS
            ) {
                window.attributes = window.attributes.apply {
                    rotationAnimation = WindowManager.LayoutParams.ROTATION_ANIMATION_SEAMLESS
                }
            }
            entry.activeCount++
            onDispose {
                val activeEntry = seamlessRotationWindows[window]
                if (activeEntry != null) {
                    activeEntry.activeCount--
                    if (activeEntry.activeCount <= 0) {
                        seamlessRotationWindows.remove(window)
                        if (activeEntry.previousAnimation !=
                            WindowManager.LayoutParams.ROTATION_ANIMATION_SEAMLESS
                        ) {
                            window.attributes = window.attributes.apply {
                                rotationAnimation = activeEntry.previousAnimation
                            }
                        }
                    }
                }
            }
        } else {
            onDispose {}
        }
    }
}
