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

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.takeOrElse
import com.google.jetpackcamera.model.DeviceRotation
import com.google.jetpackcamera.ui.components.capture.layout.CameraLayoutDefaults
import com.google.jetpackcamera.ui.components.capture.layout.CameraLayoutSolution
import com.google.jetpackcamera.ui.components.capture.layout.CameraLayoutSolver
import com.google.jetpackcamera.ui.components.capture.layout.CameraLayoutSpec
import com.google.jetpackcamera.ui.components.capture.layout.CameraRowIds
import com.google.jetpackcamera.ui.components.capture.layout.CameraWindow
import com.google.jetpackcamera.ui.components.capture.layout.LocalCameraLayoutSolution
import kotlinx.coroutines.delay

/**
 * CompositionLocal providing the exact active posture layout composable name rendered by
 * [CaptureScaffoldLayout] (`"CompactPortraitLayout"`, `"CompactShortLayout"`, `"FoldableLayout"`,
 * `"TabletPortraitLayout"`, or `"TabletLandscapeLayout"`).
 */
val LocalActiveCaptureLayout: ProvidableCompositionLocal<String> =
    compositionLocalOf { "CompactPortraitLayout" }

/**
 * Dimension and spacing constants used by [CompactPortraitLayout].
 */
internal object CompactPortraitTokens {
    val DefaultMinTouchTarget = 48.dp
    val ZeroInset = 0.dp

    /** Maximum portrait-space height (landscape width) of the Quick Settings bottom sheet. */
    val LandscapeMaxSheetHeight = 380.dp

    /** Cross-fade duration when rotating the Quick Settings sheet while open. */
    const val QUICK_SETTINGS_FADE_DURATION_MS = 150

    /** Sheet container resize duration when rotating the Quick Settings sheet while open. */
    const val QUICK_SETTINGS_RESIZE_DURATION_MS = 250

    /** Clockwise gravity degrees corresponding to [DeviceRotation.Rotated270]. */
    const val LANDSCAPE_CCW_GRAVITY_DEGREES = 90

    /** Clockwise gravity degrees corresponding to [DeviceRotation.Rotated90]. */
    const val LANDSCAPE_CW_GRAVITY_DEGREES = 270

    /** Top spacing for the elapsed-time pill inside the landscape top-edge banner. */
    val LandscapeElapsedTimeTopPadding = 8.dp

    /**
     * Height of the shutter row (capture button, image well and flip camera button) as specified
     * by the design spec.
     */
    val ShutterStackHeight = 86.dp

    /**
     * Height of the slot reserved between the shutter row and the lower controls row. Reserved
     * unconditionally so optional content can appear without shifting surrounding controls.
     */
    val MiddleSlotHeight = 32.dp

    /**
     * Height of the lower controls row (quick settings and capture mode toggles).
     */
    val LowerSectionHeight = 64.dp

    /** Vertical gap between the zoom bar and the shutter row on standard screens. */
    val ZoomToShutterGap = 32.dp

    /** Minimum safety gap between the zoom bar and the shutter row on short screens. */
    val MinZoomToShutterGap = 16.dp

    /** Maximum target vertical gap above and below the reserved middle slot. */
    val ControlStackMaxGap = 24.dp

    /** Minimum compressed vertical gap above and below the reserved middle slot. */
    val ControlStackMinGap = 12.dp

    /**
     * Target clearance from the bottom of the display to the lower controls row across navigation
     * bar modes.
     */
    val TargetBottomClearance = 56.dp

    /** Minimum safety margin between the lower controls row and the navigation bar. */
    val MinNavMargin = 8.dp

    /** Minimum compressed bottom padding used on short screens. */
    val MinControlsBottomPadding = 12.dp

    /** Available height below which the fallback control stack compresses its gaps. */
    val ShortScreenThreshold = 600.dp

    /** Horizontal inset of the lower controls row and top indicator bar. */
    val LowerSectionHorizontalPadding = 16.dp

    /** Minimum height/width aspect ratio treated as a portrait handheld window (16:9). */
    const val PORTRAIT_ASPECT_RATIO_THRESHOLD = 16f / 9f - 0.01f

    /** Minimum bottom gesture inset floor used when solving the portrait control stack. */
    val MinGestureInset = 32.dp
}

private enum class CaptureSlotId {
    Viewfinder,
    TopStartContent,
    ViewfinderTopEndContent,
    TopBar,
    SnackbarHost,
    ZoomBar,
    CaptureRow,
    ModeSwitcher,
    BottomToolbar
}

private val ConsumeRemainingScrollConnection = object : NestedScrollConnection {
    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource
    ): Offset = available

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available
}

private val EmptyOverlaySlot: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit = {}

private val EmptyBoxSlot: @Composable (Modifier) -> Unit = {}

private val QuickSettingsFadeSpec = tween<Float>(
    durationMillis = CompactPortraitTokens.QUICK_SETTINGS_FADE_DURATION_MS,
    easing = FastOutSlowInEasing
)

private val QuickSettingsResizeSpec = tween<IntSize>(
    durationMillis = CompactPortraitTokens.QUICK_SETTINGS_RESIZE_DURATION_MS,
    easing = FastOutSlowInEasing
)

private fun Int.isLandscapeGravityDegrees(): Boolean =
    this == CompactPortraitTokens.LANDSCAPE_CCW_GRAVITY_DEGREES ||
        this == CompactPortraitTokens.LANDSCAPE_CW_GRAVITY_DEGREES

/**
 * Quick Settings sheet orientation state produced by [rememberQuickSettingsSheetGravityState].
 *
 * @property displayedGravityDegrees Gravity angle (`0`, `90`, or `270`) the sheet is currently laid
 *   out in; lags the target while the sheet content is faded out mid-rotation.
 * @property contentAlpha Sheet content alpha, faded to `0f` while the sheet swaps orientation.
 */
@Immutable
internal data class QuickSettingsSheetGravityState(
    val displayedGravityDegrees: Int,
    val contentAlpha: State<Float>
)

/**
 * Remembers the orientation of the Quick Settings sheet as gravity changes.
 *
 * While [isSheetVisible] and animations are enabled, a gravity change fades the content out, swaps
 * [QuickSettingsSheetGravityState.displayedGravityDegrees] to [targetGravityDegrees], waits for the
 * resize, then fades back in; interrupted transitions recover to full alpha. When the sheet is
 * hidden or [disableAnimations] is `true`, the displayed gravity follows the target immediately.
 */
@Composable
internal fun rememberQuickSettingsSheetGravityState(
    targetGravityDegrees: Int,
    isSheetVisible: Boolean,
    disableAnimations: Boolean
): QuickSettingsSheetGravityState {
    var animatedSheetGravityDegrees by remember { mutableIntStateOf(targetGravityDegrees) }
    val sheetContentAlpha = remember { Animatable(1f) }
    val displayedGravityDegrees = if (!isSheetVisible || disableAnimations) {
        targetGravityDegrees
    } else {
        animatedSheetGravityDegrees
    }

    LaunchedEffect(targetGravityDegrees, isSheetVisible, disableAnimations) {
        if (animatedSheetGravityDegrees != targetGravityDegrees) {
            if (isSheetVisible && !disableAnimations) {
                sheetContentAlpha.animateTo(
                    targetValue = 0f,
                    animationSpec = QuickSettingsFadeSpec
                )
                val needsResizeDelay =
                    animatedSheetGravityDegrees.isLandscapeGravityDegrees() !=
                        targetGravityDegrees.isLandscapeGravityDegrees()
                animatedSheetGravityDegrees = targetGravityDegrees
                if (needsResizeDelay) {
                    delay(CompactPortraitTokens.QUICK_SETTINGS_RESIZE_DURATION_MS.toLong())
                }
                sheetContentAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = QuickSettingsFadeSpec
                )
            } else {
                animatedSheetGravityDegrees = targetGravityDegrees
                sheetContentAlpha.snapTo(1f)
            }
        } else if (sheetContentAlpha.value < 1f) {
            if (isSheetVisible && !disableAnimations) {
                sheetContentAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = QuickSettingsFadeSpec
                )
            } else {
                sheetContentAlpha.snapTo(1f)
            }
        }
    }

    return QuickSettingsSheetGravityState(
        displayedGravityDegrees = displayedGravityDegrees,
        contentAlpha = sheetContentAlpha.asState()
    )
}

/**
 * Prunes keyboard/rotary focus and Android accessibility traversal on background camera chrome
 * while an in-hierarchy modal surface (such as Quick Settings or an error dialog) is open above it,
 * without stripping Compose test tags or semantic actions inside [PreviewOverlaySlotScope] slots.
 */
internal fun Modifier.suppressBackgroundForModal(isModalOpen: Boolean): Modifier =
    if (isModalOpen) {
        this
            .focusProperties { onEnter = { cancelFocusChange() } }
            .focusGroup()
            .semantics { hideFromAccessibility() }
    } else {
        this
    }

/**
 * Compact capture layout driven by a [CaptureSlots] slot table.
 *
 * Hosts the camera viewfinder, top status/indicator bar, bottom control stack, and an in-hierarchy
 * [QuickSettingsBottomSheetScaffold] for Quick Settings controlled by [state] without spawning
 * secondary windows. Tags its root container with [COMPACT_CONTROLS_TAG], provides
 * [LocalActiveCaptureLayout] = `"CompactPortraitLayout"`, counter-rotates into canonical portrait
 * coordinates when `windowWidth > windowHeight` (`COMPACT` / `COMPACT_SLIM` horizontal postures),
 * and scopes [LocalCaptureRtlPolicy] (`mirrorCompactBottomBar`) exclusively to the horizontal
 * capture and bottom-toolbar rows while restoring the active locale's `LayoutDirection` inside
 * every child slot.
 *
 * @param slots [CaptureSlots] supplying the capture screen UI controls and overlays.
 * @param viewfinder Composable rendering the camera preview frame.
 * @param modifier [Modifier] applied to the outer layout container.
 * @param state Mode-agnostic [CaptureScaffoldState] controlling the Quick Settings bottom sheet and
 *   snackbar host.
 * @param deviceRotation Physical gravity orientation of the device.
 * @param windowRotation Display/window rotation reported by Android.
 * @param controlsVisible Whether the camera control slots should be composed and visible.
 * @param isErrorDialogShowing Whether a modal camera error dialog is currently visible above the
 *   capture chrome.
 * @param includeStatusBarsInTopBar Whether live visible `WindowInsets.statusBars` top padding is
 *   included in the top indicator bar so multi-window status bars never overlap status indicators.
 * @param isSlim Whether the window is classified as a slim compact posture
 *   ([com.google.jetpackcamera.ui.components.capture.layout.CameraLayoutMode.COMPACT_SLIM]), in
 *   which case the lower controls row requests mini control sizes so they fit the narrow width.
 * @param onDismissQuickSettings Callback invoked when Quick Settings is dismissed via the drag
 *   handle or scrim.
 * @param onRequiresImmersiveChange Callback notified when the portrait layout solver requires or
 *   releases immersive navigation-bar hiding.
 * @param overlay Optional overlay composable drawn above the viewfinder and controls.
 * @param screenFlashOverlay Full-bleed screen flash composable drawn above all chrome and system
 *   bar areas.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CompactPortraitLayout(
    slots: CaptureSlots,
    viewfinder: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    state: CaptureScaffoldState = rememberCaptureScaffoldState(),
    deviceRotation: DeviceRotation = LocalDeviceRotation.current,
    windowRotation: DeviceRotation = LocalWindowRotation.current,
    controlsVisible: Boolean = true,
    isErrorDialogShowing: Boolean = false,
    includeStatusBarsInTopBar: Boolean = true,
    isSlim: Boolean = false,
    onDismissQuickSettings: () -> Unit = {},
    onRequiresImmersiveChange: (Boolean) -> Unit = {},
    overlay: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit = {},
    screenFlashOverlay: @Composable (Modifier) -> Unit = {}
) {
    val captureButton = slots.captureButton
    val imageWell = slots.imageWell
    val flipCameraButton = slots.flipCameraButton
    val zoomLevelDisplay = slots.zoomControls
    val elapsedTimeDisplay = slots.elapsedTimeDisplay
    val quickSettingsButton = slots.quickSettingsButton
    val indicatorRow = slots.topBar
    val captureModeToggle = slots.captureModeToggle
    val captureModeCarousel = slots.captureModeCarousel
    val snackBar = slots.snackBar
    val topStartContent = slots.topStartContent
    val viewfinderTopEndContent = slots.viewfinderTopEndContent
    val topBarLeadingContent = slots.topBarLeadingContent
    val errorDialog = slots.errorDialog

    val overlapTargetBounds = remember { mutableStateOf(Rect.Zero) }
    val localeDirection = LocalLayoutDirection.current
    val disableAnimations = LocalDisableAnimations.current
    val handleDismissQuickSettings = {
        state.dismissQuickSettings()
        onDismissQuickSettings()
    }

    val currentWindowInsets = rememberCurrentWindowInsets(windowRotation)
    val isNaturalLandscape = rememberIsNaturalLandscapeDisplay()
    val externalVfMetrics = remember { ExternalViewfinderMetrics() }
    val portraitViewfinderProxy = remember(externalVfMetrics) {
        @Composable { proxyMod: Modifier ->
            ExternalViewfinderProxy(
                metrics = externalVfMetrics,
                modifier = proxyMod
            )
        }
    }
    var isErrorDialogPlaced by remember { mutableStateOf(false) }
    var isSheetVisibleFromScaffold by remember { mutableStateOf(state.isQuickSettingsOpen) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag(COMPACT_CONTROLS_TAG)
    ) {
        val windowWidth = maxWidth
        val windowHeight = maxHeight
        val shouldCounterRotate = windowWidth > windowHeight
        val windowGravityDeg = rememberStickyGravityTargetDegrees(
            deviceRotation = deviceRotation,
            windowRotation = windowRotation
        )
        val effectiveWindowRotation = when {
            !shouldCounterRotate -> DeviceRotation.Natural
            windowRotation.isLandscape -> windowRotation
            windowGravityDeg == 90 -> DeviceRotation.Rotated90
            windowGravityDeg == 270 -> DeviceRotation.Rotated270
            else -> resolveHorizontalCounterRotationFallback(
                windowRotation = windowRotation,
                isNaturalLandscape = isNaturalLandscape
            )
        }
        val containerCounterDeg = effectiveWindowRotation.toWindowCounterRotationDegrees()
        val containerFrameRotation = DeviceRotation.snapFrom(
            ((windowRotation.toClockwiseRotationDegrees() - containerCounterDeg) % 360 + 360) % 360
        )
        val portraitFrameGravityDeg = rememberStickyGravityTargetDegrees(
            deviceRotation = deviceRotation,
            windowRotation = DeviceRotation.Natural
        )
        val targetGravityDegrees = when {
            containerFrameRotation == windowRotation -> windowGravityDeg
            windowRotation.isLandscape -> portraitFrameGravityDeg
            else -> ((windowGravityDeg - containerCounterDeg) % 360 + 360) % 360
        }
        val gravityRotationState = rememberGravityRotationStateForTarget(
            targetClockwiseDegrees = targetGravityDegrees,
            windowRotation = containerFrameRotation
        )
        val unrotatedGravityRotationState = if (shouldCounterRotate) {
            rememberGravityRotationStateForTarget(
                targetClockwiseDegrees = windowGravityDeg,
                windowRotation = windowRotation
            )
        } else {
            gravityRotationState
        }
        val isLandscapeGravity = targetGravityDegrees.isLandscapeGravityDegrees()

        val isSheetCurrentlyVisible = state.isQuickSettingsOpen || isSheetVisibleFromScaffold
        val sheetGravityState = rememberQuickSettingsSheetGravityState(
            targetGravityDegrees = targetGravityDegrees,
            isSheetVisible = isSheetCurrentlyVisible,
            disableAnimations = disableAnimations
        )
        val displayedSheetGravityDegrees = sheetGravityState.displayedGravityDegrees
        val sheetContentAlpha = sheetGravityState.contentAlpha

        val portraitWidth = if (shouldCounterRotate) windowHeight else windowWidth
        val portraitHeight = if (shouldCounterRotate) windowWidth else windowHeight
        val portraitAspectRatio = portraitHeight.value / portraitWidth.value
        val isHandheldPortrait =
            portraitAspectRatio >= CompactPortraitTokens.PORTRAIT_ASPECT_RATIO_THRESHOLD
        val minTouchTarget = LocalMinimumInteractiveComponentSize.current
            .takeOrElse { CompactPortraitTokens.DefaultMinTouchTarget }
        val topBarMetrics = computeTopBarMetrics(
            includeStatusBarsInTopBar = includeStatusBarsInTopBar,
            minTouchTarget = minTouchTarget,
            windowRotation = effectiveWindowRotation,
            currentWindowInsets = currentWindowInsets
        )
        val topBarHeight = topBarMetrics.height
        val topBarTopPadding = topBarMetrics.topPadding
        val density = LocalDensity.current
        val navInset = with(density) {
            currentWindowInsets.navigationBarsIgnoringVisibility
                .maxEdgePx(density)
                .toDp()
        }
        val rawGestureInset = with(density) {
            currentWindowInsets.systemGestures
                .portraitBottomPx(effectiveWindowRotation, density)
                .toDp()
        }
        val effectiveGestureInset = max(CompactPortraitTokens.MinGestureInset, rawGestureInset)
        val spec = remember(minTouchTarget) {
            CameraLayoutDefaults.spec(minInteractiveTouchTarget = minTouchTarget)
        }
        val portraitSolution = if (isHandheldPortrait) {
            val cameraWindow = remember(
                portraitWidth,
                portraitHeight,
                topBarHeight,
                navInset,
                effectiveGestureInset
            ) {
                CameraWindow(
                    width = portraitWidth,
                    height = portraitHeight,
                    topInset = topBarHeight,
                    navInset = navInset,
                    gestureInset = effectiveGestureInset
                )
            }
            remember(spec, cameraWindow) { CameraLayoutSolver.solve(spec, cameraWindow) }
        } else {
            null
        }
        val isOuterModalOpen =
            state.isQuickSettingsOpen ||
                isSheetVisibleFromScaffold ||
                isErrorDialogShowing ||
                isErrorDialogPlaced

        CompositionLocalProvider(
            LocalOverlapTargetBounds provides overlapTargetBounds,
            LocalActiveCaptureLayout provides "CompactPortraitLayout",
            LocalDeviceRotation provides deviceRotation,
            LocalWindowRotation provides windowRotation,
            LocalCompactCounterRotation provides effectiveWindowRotation,
            LocalGravityRotationState provides unrotatedGravityRotationState,
            LocalTargetGravityDegrees provides windowGravityDeg,
            LocalCameraLayoutSolution provides portraitSolution,
            LocalLayoutDirection provides localeDirection
        ) {
            OuterViewfinderHost(
                viewfinder = viewfinder,
                solution = portraitSolution,
                spec = spec,
                topBarHeight = topBarHeight,
                shouldCounterRotate = shouldCounterRotate,
                counterRotation = effectiveWindowRotation,
                metrics = externalVfMetrics,
                modifier = Modifier
                    .fillMaxSize()
                    .suppressBackgroundForModal(isOuterModalOpen)
            )
        }

        CompositionLocalProvider(
            LocalOverlapTargetBounds provides overlapTargetBounds,
            LocalActiveCaptureLayout provides "CompactPortraitLayout",
            LocalDeviceRotation provides deviceRotation,
            LocalWindowRotation provides windowRotation,
            LocalCompactCounterRotation provides effectiveWindowRotation,
            LocalGravityRotationState provides gravityRotationState,
            LocalTargetGravityDegrees provides targetGravityDegrees,
            LocalCurrentWindowInsets provides currentWindowInsets
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .counterRotateToPortrait(effectiveWindowRotation)
            ) {
                QuickSettingsBottomSheetScaffold(
                    modifier = Modifier.fillMaxSize(),
                    state = state,
                    onDismissQuickSettings = onDismissQuickSettings,
                    sheetContent = {
                        val isDisplayedSheetLandscape =
                            displayedSheetGravityDegrees.isLandscapeGravityDegrees()
                        // The sheet container itself rotates via rotateLayoutToGravity, so content
                        // inside it must see 0° gravity to avoid rotating twice.
                        CompositionLocalProvider(
                            LocalLayoutDirection provides localeDirection,
                            LocalGravityRotationState provides DefaultGravityRotationState,
                            LocalTargetGravityDegrees provides 0
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (disableAnimations || !isSheetCurrentlyVisible) {
                                            Modifier
                                        } else {
                                            Modifier.animateContentSize(
                                                animationSpec = QuickSettingsResizeSpec
                                            )
                                        }
                                    )
                                    .graphicsLayer {
                                        alpha = sheetContentAlpha.value
                                    }
                            ) {
                                if (isDisplayedSheetLandscape) {
                                    val landscapeScrollState = rememberScrollState()
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(
                                                max = CompactPortraitTokens.LandscapeMaxSheetHeight
                                            )
                                            .nestedScroll(ConsumeRemainingScrollConnection)
                                            .rotateLayoutToGravity(displayedSheetGravityDegrees),
                                        contentAlignment = Alignment.TopStart
                                    ) {
                                        Box(
                                            modifier = Modifier.verticalScroll(
                                                landscapeScrollState
                                            ),
                                            contentAlignment = Alignment.TopStart
                                        ) {
                                            OverlapAwareCaptureSlot(
                                                orientation = Orientation.Vertical,
                                                controlSize = ControlSize.Standard,
                                                content = slots.quickSettingsOverlay
                                            )
                                        }
                                    }
                                } else {
                                    OverlapAwareCaptureSlot(
                                        orientation = Orientation.Vertical,
                                        controlSize = ControlSize.Standard,
                                        content = slots.quickSettingsOverlay
                                    )
                                }
                            }
                        }
                    }
                ) { isSheetVisible ->
                    SideEffect {
                        if (isSheetVisibleFromScaffold != isSheetVisible) {
                            isSheetVisibleFromScaffold = isSheetVisible
                        }
                    }
                    val isErrorModalActive = isErrorDialogShowing || isErrorDialogPlaced
                    val isModalOpen = isSheetVisible || isErrorModalActive
                    BoxWithConstraints(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        val bottomElapsedTimeDisplay:
                            @Composable PreviewOverlaySlotScope.(Modifier) -> Unit =
                            if (isLandscapeGravity) {
                                EmptyOverlaySlot
                            } else {
                                elapsedTimeDisplay
                            }
                        val bottomSnackbarHost: @Composable (Modifier) -> Unit =
                            if (isLandscapeGravity) {
                                EmptyBoxSlot
                            } else {
                                { hostModifier ->
                                    PillSnackbarHost(
                                        snackbarHostState = state.snackbarHostState,
                                        modifier = hostModifier
                                    )
                                }
                            }
                        if (isHandheldPortrait) {
                            AdaptivePortraitCaptureLayout(
                                windowWidth = maxWidth,
                                windowHeight = maxHeight,
                                windowRotation = effectiveWindowRotation,
                                includeStatusBarsInTopBar = includeStatusBarsInTopBar,
                                isSlim = isSlim,
                                controlsVisible = controlsVisible,
                                precomputedSolution = portraitSolution,
                                precomputedTopBarMetrics = topBarMetrics,
                                precomputedSpec = spec,
                                modifier = Modifier.suppressBackgroundForModal(isModalOpen),
                                viewfinder = portraitViewfinderProxy,
                                topStartContent = topStartContent,
                                viewfinderTopEndContent = viewfinderTopEndContent,
                                onRequiresImmersiveChange = onRequiresImmersiveChange,
                                indicatorRow = indicatorRow,
                                topBarLeadingContent = topBarLeadingContent,
                                elapsedTimeDisplay = bottomElapsedTimeDisplay,
                                zoomControls = zoomLevelDisplay,
                                imageWell = imageWell,
                                captureButton = captureButton,
                                flipCameraButton = flipCameraButton,
                                captureModeCarousel = captureModeCarousel,
                                quickSettingsToggleButton = quickSettingsButton,
                                captureModeToggleSwitch = captureModeToggle,
                                snackbarHost = bottomSnackbarHost
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .suppressBackgroundForModal(isModalOpen)
                                    .windowInsetsPadding(
                                        currentWindowInsets.systemBarsIgnoringVisibility
                                            .union(currentWindowInsets.displayCutout)
                                            .toPortraitWindowInsets(effectiveWindowRotation)
                                    )
                            ) {
                                if (isLandscapeGravity && controlsVisible) {
                                    LandscapeTopEdgeBanner(
                                        targetGravityDegrees = targetGravityDegrees,
                                        localeDirection = localeDirection,
                                        snackbarHostState = state.snackbarHostState,
                                        elapsedTimeDisplay = elapsedTimeDisplay
                                    )
                                }
                                CompositionLocalProvider(
                                    LocalLayoutDirection provides localeDirection
                                ) {
                                    snackBar(Modifier, state.snackbarHostState)
                                }
                            }
                        } else {
                            Column(modifier = Modifier.suppressBackgroundForModal(isModalOpen)) {
                                CompactTopBarBox(
                                    topBarHeight = topBarHeight,
                                    topBarTopPadding = topBarTopPadding,
                                    windowRotation = effectiveWindowRotation,
                                    indicatorRow = indicatorRow,
                                    topBarLeadingContent = topBarLeadingContent
                                )
                                Box {
                                    portraitViewfinderProxy(Modifier)
                                    OverlapAwareStyleProvider(Modifier.align(Alignment.TopStart)) {
                                        topStartContent(Modifier)
                                    }
                                    OverlapAwareStyleProvider(Modifier.align(Alignment.TopEnd)) {
                                        viewfinderTopEndContent(Modifier)
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .suppressBackgroundForModal(isModalOpen)
                                    .windowInsetsPadding(
                                        currentWindowInsets.systemBarsIgnoringVisibility
                                            .union(currentWindowInsets.displayCutout)
                                            .toPortraitWindowInsets(effectiveWindowRotation)
                                    )
                            ) {
                                if (controlsVisible) {
                                    VerticalMaterialControls(
                                        windowRotation = effectiveWindowRotation,
                                        isSlim = isSlim,
                                        captureButton = captureButton,
                                        imageWell = imageWell,
                                        flipCameraButton = flipCameraButton,
                                        quickSettingsToggleButton = quickSettingsButton,
                                        captureModeToggleSwitch = captureModeToggle,
                                        captureModeCarousel = captureModeCarousel,
                                        zoomControls = zoomLevelDisplay,
                                        elapsedTimeDisplay = bottomElapsedTimeDisplay,
                                        snackbarHost = bottomSnackbarHost
                                    )
                                }
                                if (isLandscapeGravity && controlsVisible) {
                                    LandscapeTopEdgeBanner(
                                        targetGravityDegrees = targetGravityDegrees,
                                        localeDirection = localeDirection,
                                        snackbarHostState = state.snackbarHostState,
                                        elapsedTimeDisplay = elapsedTimeDisplay
                                    )
                                }
                                CompositionLocalProvider(
                                    LocalLayoutDirection provides localeDirection
                                ) {
                                    snackBar(Modifier, state.snackbarHostState)
                                }
                            }
                        }

                        // Kept inside QuickSettingsBottomSheetScaffold (and thus
                        // counterRotateToPortrait) so overlays sit above controls with modal
                        // suppression yet below Quick Settings, errorDialog, and
                        // screenFlashOverlay, matching SideRailCaptureScaffold.
                        CompositionLocalProvider(LocalLayoutDirection provides localeDirection) {
                            OverlapAwareStyleProvider(
                                modifier = Modifier.suppressBackgroundForModal(isModalOpen)
                            ) {
                                overlay(Modifier)
                            }
                        }

                        if (isSheetVisible && !isErrorModalActive) {
                            QuickSettingsSheetScrim(onDismiss = handleDismissQuickSettings)
                        }

                        CompositionLocalProvider(LocalLayoutDirection provides localeDirection) {
                            Box(
                                modifier = Modifier.onSizeChanged { size ->
                                    isErrorDialogPlaced = size.width > 0 && size.height > 0
                                }
                            ) {
                                errorDialog(Modifier)
                            }
                        }
                    }
                }
                // Drawn last and outside of both the inset-padded controls and the bottom sheet so
                // the flash covers the entire window, including system bar and cutout areas.
                screenFlashOverlay(Modifier)
            }
        }
    }
}

/**
 * Bridges viewfinder dimensions and [ViewfinderTopLine] across the `BottomSheetScaffold`
 * `SubcomposeLayout` boundary between [OuterViewfinderHost] and [ExternalViewfinderProxy].
 *
 * [OuterViewfinderHost] writes these [mutableIntStateOf] properties directly inside
 * `MeasurePolicy.measure`, relying on sibling order measuring it before
 * `QuickSettingsBottomSheetScaffold` (and therefore [ExternalViewfinderProxy]). If
 * `SubcomposeLayout` measures the proxy first (for example, on an aspect-ratio change), the
 * snapshot state writes schedule a follow-up re-measure with the updated metrics.
 */
private class ExternalViewfinderMetrics {
    var portraitWidthPx by mutableIntStateOf(0)
    var portraitHeightPx by mutableIntStateOf(0)
    var reportedTopPx by mutableIntStateOf(AlignmentLine.Unspecified)
    var cachedTopPx: Int = AlignmentLine.Unspecified
    var cachedAlignmentLines: Map<AlignmentLine, Int> = emptyMap()

    fun alignmentLinesFor(reportedTop: Int): Map<AlignmentLine, Int> {
        if (reportedTop == AlignmentLine.Unspecified) return emptyMap()
        if (reportedTop == 0) return ViewfinderTopZeroLines
        if (cachedTopPx != reportedTop) {
            cachedTopPx = reportedTop
            cachedAlignmentLines = mapOf(ViewfinderTopLine to reportedTop)
        }
        return cachedAlignmentLines
    }
}

@Composable
private fun OuterViewfinderHost(
    viewfinder: @Composable (Modifier) -> Unit,
    solution: CameraLayoutSolution?,
    spec: CameraLayoutSpec,
    topBarHeight: Dp,
    shouldCounterRotate: Boolean,
    counterRotation: DeviceRotation,
    metrics: ExternalViewfinderMetrics,
    modifier: Modifier = Modifier
) {
    Layout(
        modifier = modifier,
        content = { viewfinder(Modifier) }
    ) { measurables, constraints ->
        val measurable = measurables.firstOrNull()
        if (measurable == null) {
            layout(constraints.maxWidth, constraints.maxHeight) {}
        } else if (!shouldCounterRotate) {
            if (solution != null) {
                val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
                val vf = measurable.measure(looseConstraints)
                val reportedTop = vf[ViewfinderTopLine]
                val viewfinderY = if (vf.height in 1 until constraints.maxHeight) {
                    val ratio = vf.width.toFloat() / vf.height.toFloat()
                    solution.viewfinderBandFor(ratio, spec.viewfinders)?.top?.roundToPx()
                } else {
                    null
                } ?: 0
                val vfX = (constraints.maxWidth - vf.width) / 2
                if (metrics.portraitWidthPx != vf.width) metrics.portraitWidthPx = vf.width
                if (metrics.portraitHeightPx != vf.height) metrics.portraitHeightPx = vf.height
                if (metrics.reportedTopPx != reportedTop) metrics.reportedTopPx = reportedTop
                layout(constraints.maxWidth, constraints.maxHeight) {
                    vf.placeRelative(vfX, viewfinderY)
                }
            } else {
                val topBarPx = topBarHeight.roundToPx().coerceIn(0, constraints.maxHeight)
                val availHeight = (constraints.maxHeight - topBarPx).coerceAtLeast(0)
                val vf = measurable.measure(
                    Constraints(
                        minWidth = 0,
                        maxWidth = constraints.maxWidth,
                        minHeight = 0,
                        maxHeight = availHeight
                    )
                )
                if (metrics.portraitWidthPx != vf.width) metrics.portraitWidthPx = vf.width
                if (metrics.portraitHeightPx != vf.height) metrics.portraitHeightPx = vf.height
                if (metrics.reportedTopPx != AlignmentLine.Unspecified) {
                    metrics.reportedTopPx = AlignmentLine.Unspecified
                }
                layout(constraints.maxWidth, constraints.maxHeight) {
                    vf.placeRelative(0, topBarPx)
                }
            }
        } else if (solution != null) {
            val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
            val vf = measurable.measure(looseConstraints)
            val reportedTop = vf[ViewfinderTopLine]
            val xOffset = if (
                reportedTop == AlignmentLine.Unspecified &&
                vf.width in 1 until constraints.maxWidth &&
                vf.height > 0
            ) {
                val portraitRatio = vf.height.toFloat() / vf.width.toFloat()
                val bandTopPx = solution
                    .viewfinderBandFor(portraitRatio, spec.viewfinders)
                    ?.top
                    ?.roundToPx() ?: 0
                if (counterRotation == DeviceRotation.Rotated90) {
                    (constraints.maxWidth - bandTopPx - vf.width).coerceAtLeast(0)
                } else {
                    bandTopPx.coerceIn(0, (constraints.maxWidth - vf.width).coerceAtLeast(0))
                }
            } else {
                0
            }
            val yOffset = (constraints.maxHeight - vf.height) / 2
            if (metrics.portraitWidthPx != vf.height) metrics.portraitWidthPx = vf.height
            if (metrics.portraitHeightPx != vf.width) metrics.portraitHeightPx = vf.width
            if (metrics.reportedTopPx != reportedTop) metrics.reportedTopPx = reportedTop
            layout(constraints.maxWidth, constraints.maxHeight) {
                vf.place(xOffset, yOffset)
            }
        } else {
            val topBarPx = topBarHeight.roundToPx().coerceIn(0, constraints.maxWidth)
            val availWidth = (constraints.maxWidth - topBarPx).coerceAtLeast(0)
            val vf = measurable.measure(
                Constraints(
                    minWidth = 0,
                    maxWidth = availWidth,
                    minHeight = 0,
                    maxHeight = constraints.maxHeight
                )
            )
            val xOffset = if (counterRotation == DeviceRotation.Rotated90) {
                (availWidth - vf.width) / 2
            } else {
                topBarPx + (availWidth - vf.width) / 2
            }
            val yOffset = (constraints.maxHeight - vf.height) / 2
            if (metrics.portraitWidthPx != vf.height) metrics.portraitWidthPx = vf.height
            if (metrics.portraitHeightPx != vf.width) metrics.portraitHeightPx = vf.width
            if (metrics.reportedTopPx != AlignmentLine.Unspecified) {
                metrics.reportedTopPx = AlignmentLine.Unspecified
            }
            layout(constraints.maxWidth, constraints.maxHeight) {
                vf.place(xOffset, yOffset)
            }
        }
    }
}

@Composable
private fun ExternalViewfinderProxy(
    metrics: ExternalViewfinderMetrics,
    modifier: Modifier = Modifier
) {
    Layout(modifier = modifier) { _, constraints ->
        val w = metrics.portraitWidthPx.coerceIn(0, constraints.maxWidth)
        val h = metrics.portraitHeightPx.coerceIn(0, constraints.maxHeight)
        val lines = metrics.alignmentLinesFor(metrics.reportedTopPx)
        layout(w, h, alignmentLines = lines) {}
    }
}

/**
 * Computed height and top status-bar padding for [CompactTopBarBox]. Kept `internal` because
 * [AdaptivePortraitCaptureLayout] accepts it as an optional precomputed parameter.
 */
@Immutable
internal data class TopBarMetrics(
    val height: Dp,
    val topPadding: Dp
)

private fun WindowInsets.portraitTopPx(windowRotation: DeviceRotation, density: Density): Int =
    when (windowRotation) {
        DeviceRotation.Natural -> getTop(density)
        DeviceRotation.Rotated270 -> getLeft(density, LayoutDirection.Ltr)
        DeviceRotation.Rotated90 -> getRight(density, LayoutDirection.Ltr)
        DeviceRotation.Rotated180 -> getBottom(density)
    }

private fun WindowInsets.portraitBottomPx(windowRotation: DeviceRotation, density: Density): Int =
    when (windowRotation) {
        DeviceRotation.Natural -> getBottom(density)
        DeviceRotation.Rotated270 -> getRight(density, LayoutDirection.Ltr)
        DeviceRotation.Rotated90 -> getLeft(density, LayoutDirection.Ltr)
        DeviceRotation.Rotated180 -> getTop(density)
    }

private fun WindowInsets.maxEdgePx(density: Density): Int = maxOf(
    getLeft(density, LayoutDirection.Ltr),
    getTop(density),
    getRight(density, LayoutDirection.Ltr),
    getBottom(density)
)

@Composable
private fun BoxScope.LandscapeTopEdgeBanner(
    targetGravityDegrees: Int,
    localeDirection: LayoutDirection,
    snackbarHostState: SnackbarHostState,
    elapsedTimeDisplay: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit
) {
    val landscapeTopAlignment =
        if (targetGravityDegrees == CompactPortraitTokens.LANDSCAPE_CCW_GRAVITY_DEGREES) {
            AbsoluteAlignment.CenterRight
        } else {
            AbsoluteAlignment.CenterLeft
        }
    CompositionLocalProvider(LocalLayoutDirection provides localeDirection) {
        Column(
            modifier = Modifier
                .align(landscapeTopAlignment)
                .rotateLayoutToGravity(targetGravityDegrees),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            UprightGravityScope {
                PillSnackbarHost(snackbarHostState = snackbarHostState)
                OverlapAwareStyleProvider(orientation = Orientation.Horizontal) {
                    elapsedTimeDisplay(
                        Modifier.padding(top = CompactPortraitTokens.LandscapeElapsedTimeTopPadding)
                    )
                }
            }
        }
    }
}

@Composable
private fun computeTopBarMetrics(
    includeStatusBarsInTopBar: Boolean,
    minTouchTarget: Dp,
    windowRotation: DeviceRotation = LocalCompactCounterRotation.current,
    currentWindowInsets: CurrentWindowInsets? = LocalCurrentWindowInsets.current
): TopBarMetrics {
    val density = LocalDensity.current
    val displayCutout = currentWindowInsets?.displayCutout ?: WindowInsets.displayCutout
    val cutoutTopPx = displayCutout.portraitTopPx(windowRotation, density)
    return if (includeStatusBarsInTopBar) {
        val statusBars = currentWindowInsets?.statusBars ?: WindowInsets.statusBars
        val statusBarTopPx = statusBars.portraitTopPx(windowRotation, density)
        val combinedTopInset = with(density) { maxOf(statusBarTopPx, cutoutTopPx).toDp() }
        val statusBarTopInset = with(density) { statusBarTopPx.toDp() }
        TopBarMetrics(
            height = max(combinedTopInset, statusBarTopInset + minTouchTarget),
            topPadding = statusBarTopInset
        )
    } else {
        val cutoutTopInset = with(density) { cutoutTopPx.toDp() }
        TopBarMetrics(
            height = max(cutoutTopInset, minTouchTarget),
            topPadding = CompactPortraitTokens.ZeroInset
        )
    }
}

@Composable
private fun CompactTopBarBox(
    topBarHeight: Dp,
    topBarTopPadding: Dp,
    indicatorRow: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit,
    topBarLeadingContent: (@Composable PreviewOverlaySlotScope.(Modifier) -> Unit)?,
    modifier: Modifier = Modifier,
    windowRotation: DeviceRotation = LocalCompactCounterRotation.current
) {
    val localeDirection = LocalLayoutDirection.current
    val displayCutout =
        LocalCurrentWindowInsets.current?.displayCutout ?: WindowInsets.displayCutout
    CompositionLocalProvider(LocalLayoutDirection provides localeDirection) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(topBarHeight)
                .padding(top = topBarTopPadding)
                .windowInsetsPadding(
                    displayCutout
                        .toPortraitWindowInsets(windowRotation)
                        .only(WindowInsetsSides.Horizontal)
                )
                .padding(horizontal = CompactPortraitTokens.LowerSectionHorizontalPadding),
            contentAlignment = Alignment.CenterStart
        ) {
            TopBarLeadingAndIndicatorsRow(
                topBarLeadingContent = topBarLeadingContent,
                indicatorRow = indicatorRow
            )
        }
    }
}

/**
 * Lays out the optional [topBarLeadingContent] directly adjacent to [indicatorRow] inside the top
 * status/indicator bar, flowing the leading content past any overlapping corner display cutout.
 *
 * @param topBarLeadingContent optional leading slot content scoped to [PreviewOverlaySlotScope].
 * @param indicatorRow top status indicator row content scoped to [PreviewOverlaySlotScope].
 * @param modifier [Modifier] applied to the outer row.
 * @param cutoutRectsOverride synthetic cutout rectangles in local coordinates for deterministic
 *   unit testing; when empty, the host window's display cutout is used.
 */
@Composable
internal fun TopBarLeadingAndIndicatorsRow(
    topBarLeadingContent: (@Composable PreviewOverlaySlotScope.(Modifier) -> Unit)?,
    indicatorRow: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit,
    modifier: Modifier = Modifier,
    cutoutRectsOverride: List<IntRect> = emptyList()
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (topBarLeadingContent != null) {
            OverlapAwareStyleProvider(orientation = Orientation.Horizontal) {
                val slotScope = this
                CutoutAwareRow(
                    modifier = Modifier.wrapContentWidth(align = Alignment.Start),
                    horizontalSpacing = 0.dp,
                    cutoutRectsOverride = cutoutRectsOverride.ifEmpty { null }
                ) {
                    slotScope.topBarLeadingContent(Modifier)
                }
            }
        }
        OverlapAwareStyleProvider(orientation = Orientation.Horizontal) {
            indicatorRow(Modifier)
        }
    }
}

@Composable
private fun CompactCaptureRow(
    bottomBarDirection: LayoutDirection,
    localeDirection: LayoutDirection,
    controlSize: ControlSize,
    imageWell: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit,
    captureButton: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit,
    flipCameraButton: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit,
    modifier: Modifier = Modifier
) {
    CompositionLocalProvider(LocalLayoutDirection provides bottomBarDirection) {
        Row(
            modifier = modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides localeDirection) {
                        OverlapAwareStyleProvider(
                            orientation = Orientation.Horizontal,
                            controlSize = controlSize
                        ) {
                            imageWell(Modifier)
                        }
                    }
                }
            }

            CompositionLocalProvider(LocalLayoutDirection provides localeDirection) {
                OverlapAwareStyleProvider(
                    orientation = Orientation.Horizontal,
                    controlSize = controlSize
                ) {
                    captureButton(Modifier)
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides localeDirection) {
                    OverlapAwareStyleProvider(
                        orientation = Orientation.Horizontal,
                        controlSize = controlSize
                    ) {
                        flipCameraButton(Modifier)
                    }
                }
            }
        }
    }
}

/**
 * Lower controls row hosting the Quick Settings toggle at the start and the capture mode toggle
 * switch in the center.
 *
 * The start and end slots are sized to their content (the end slot mirrors the start slot's width
 * so the center stays visually centered), and the center slot receives all remaining width rather
 * than an equal third. This keeps the capture mode toggle from being squeezed in slim panes such
 * as 1/3 split-screen windows.
 */
@Composable
private fun CompactBottomToolbar(
    bottomBarDirection: LayoutDirection,
    localeDirection: LayoutDirection,
    controlSize: ControlSize,
    quickSettingsToggleButton: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit,
    captureModeToggleSwitch: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = CompactPortraitTokens.LowerSectionHorizontalPadding
) {
    CompositionLocalProvider(LocalLayoutDirection provides bottomBarDirection) {
        Layout(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding),
            content = {
                Box(contentAlignment = Alignment.CenterStart) {
                    CompositionLocalProvider(LocalLayoutDirection provides localeDirection) {
                        OverlapAwareStyleProvider(
                            orientation = Orientation.Horizontal,
                            controlSize = controlSize
                        ) {
                            quickSettingsToggleButton(Modifier)
                        }
                    }
                }

                Box(contentAlignment = Alignment.Center) {
                    CompositionLocalProvider(LocalLayoutDirection provides localeDirection) {
                        OverlapAwareStyleProvider(
                            orientation = Orientation.Horizontal,
                            controlSize = controlSize
                        ) {
                            captureModeToggleSwitch(Modifier)
                        }
                    }
                }
            }
        ) { measurables, constraints ->
            val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
            val startPlaceable = measurables[0].measure(looseConstraints)
            // Reserve the start slot's width on both sides so the center slot stays centered.
            val sideWidth = startPlaceable.width
            val centerMaxWidth = (constraints.maxWidth - sideWidth * 2).coerceAtLeast(0)
            val centerPlaceable =
                measurables[1].measure(looseConstraints.copy(maxWidth = centerMaxWidth))

            val contentHeight = maxOf(startPlaceable.height, centerPlaceable.height)
            val layoutHeight = if (constraints.hasBoundedHeight) {
                contentHeight.coerceIn(constraints.minHeight, constraints.maxHeight)
            } else {
                maxOf(contentHeight, constraints.minHeight)
            }
            val layoutWidth = constraints.maxWidth

            layout(layoutWidth, layoutHeight) {
                startPlaceable.placeRelative(
                    x = 0,
                    y = (layoutHeight - startPlaceable.height) / 2
                )
                centerPlaceable.placeRelative(
                    x = (layoutWidth - centerPlaceable.width) / 2,
                    y = (layoutHeight - centerPlaceable.height) / 2
                )
            }
        }
    }
}

/**
 * Constraint-solved portrait handheld layout placing the viewfinder and bottom control bands via
 * [CameraLayoutSolver].
 *
 * When [isSlim] is `true`, the lower controls row requests mini control sizes.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdaptivePortraitCaptureLayout(
    windowWidth: Dp,
    windowHeight: Dp,
    viewfinder: @Composable (Modifier) -> Unit,
    topStartContent: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit,
    viewfinderTopEndContent: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit,
    onRequiresImmersiveChange: (Boolean) -> Unit,
    indicatorRow: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit,
    topBarLeadingContent: (@Composable PreviewOverlaySlotScope.(Modifier) -> Unit)?,
    elapsedTimeDisplay: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit,
    zoomControls: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit,
    imageWell: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit,
    captureButton: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit,
    flipCameraButton: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit,
    captureModeCarousel: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit,
    quickSettingsToggleButton: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit,
    captureModeToggleSwitch: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit,
    controlsVisible: Boolean,
    modifier: Modifier = Modifier,
    windowRotation: DeviceRotation = LocalCompactCounterRotation.current,
    includeStatusBarsInTopBar: Boolean = true,
    precomputedSolution: CameraLayoutSolution? = null,
    precomputedTopBarMetrics: TopBarMetrics? = null,
    precomputedSpec: CameraLayoutSpec? = null,
    isSlim: Boolean = false,
    snackbarHost: @Composable (Modifier) -> Unit = {}
) {
    val localeDirection = LocalLayoutDirection.current
    val rtlPolicy = LocalCaptureRtlPolicy.current
    val bottomBarDirection = if (rtlPolicy.mirrorCompactBottomBar) {
        localeDirection
    } else {
        LayoutDirection.Ltr
    }

    val minTouchTarget = if (precomputedSpec == null || precomputedTopBarMetrics == null) {
        LocalMinimumInteractiveComponentSize.current
            .takeOrElse { CompactPortraitTokens.DefaultMinTouchTarget }
    } else {
        CompactPortraitTokens.DefaultMinTouchTarget
    }
    val topBarMetrics = precomputedTopBarMetrics ?: computeTopBarMetrics(
        includeStatusBarsInTopBar = includeStatusBarsInTopBar,
        minTouchTarget = minTouchTarget,
        windowRotation = windowRotation
    )
    val topBarHeight = topBarMetrics.height
    val topBarTopPadding = topBarMetrics.topPadding
    val spec = precomputedSpec ?: remember(minTouchTarget) {
        CameraLayoutDefaults.spec(minInteractiveTouchTarget = minTouchTarget)
    }
    val density = LocalDensity.current
    val currentWindowInsets = LocalCurrentWindowInsets.current
    val navInsets = currentWindowInsets?.navigationBarsIgnoringVisibility
        ?: WindowInsets.navigationBarsIgnoringVisibility
    val portraitNavInsets = navInsets.toPortraitWindowInsets(windowRotation)
    val bottomToolbarHorizontalPadding = with(density) {
        max(
            CompactPortraitTokens.LowerSectionHorizontalPadding,
            maxOf(
                portraitNavInsets.getLeft(density, LayoutDirection.Ltr),
                portraitNavInsets.getRight(density, LayoutDirection.Ltr)
            ).toDp()
        )
    }
    val solution = precomputedSolution ?: run {
        val gestureInsets = currentWindowInsets?.systemGestures ?: WindowInsets.systemGestures
        val navInset = with(density) {
            navInsets.maxEdgePx(density).toDp()
        }
        val rawGestureInset = with(density) {
            gestureInsets.portraitBottomPx(windowRotation, density).toDp()
        }
        val effectiveGestureInset = max(CompactPortraitTokens.MinGestureInset, rawGestureInset)
        val window = remember(
            windowWidth,
            windowHeight,
            topBarHeight,
            navInset,
            effectiveGestureInset
        ) {
            CameraWindow(
                width = windowWidth,
                height = windowHeight,
                topInset = topBarHeight,
                navInset = navInset,
                gestureInset = effectiveGestureInset
            )
        }
        // The solve depends only on the window geometry, the insets, and the accessibility touch
        // target. Row heights are deliberately *not* measured and fed back in: ControlRow.height is
        // contractually the row's *reserved* height, so that showing or hiding a row's content
        // never moves the rows around it.
        remember(spec, window) {
            CameraLayoutSolver.solve(spec, window)
        }
    }

    val currentOnRequiresImmersiveChange by rememberUpdatedState(onRequiresImmersiveChange)
    DisposableEffect(solution.requiresImmersive) {
        currentOnRequiresImmersiveChange(solution.requiresImmersive)
        onDispose { currentOnRequiresImmersiveChange(false) }
    }

    CompositionLocalProvider(LocalCameraLayoutSolution provides solution) {
        Layout(
            modifier = modifier.fillMaxSize(),
            content = {
                Box(modifier = Modifier.layoutId(CaptureSlotId.Viewfinder)) {
                    viewfinder(Modifier)
                }

                Box(modifier = Modifier.layoutId(CaptureSlotId.TopStartContent)) {
                    OverlapAwareStyleProvider(orientation = Orientation.Horizontal) {
                        topStartContent(Modifier)
                    }
                }

                Box(modifier = Modifier.layoutId(CaptureSlotId.ViewfinderTopEndContent)) {
                    OverlapAwareStyleProvider(orientation = Orientation.Horizontal) {
                        viewfinderTopEndContent(Modifier)
                    }
                }

                CompactTopBarBox(
                    topBarHeight = topBarHeight,
                    topBarTopPadding = topBarTopPadding,
                    windowRotation = windowRotation,
                    modifier = Modifier.layoutId(CaptureSlotId.TopBar),
                    indicatorRow = indicatorRow,
                    topBarLeadingContent = topBarLeadingContent
                )

                if (controlsVisible) {
                    Box(
                        modifier = Modifier.layoutId(CaptureSlotId.SnackbarHost),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        snackbarHost(Modifier)
                    }

                    Box(
                        modifier = Modifier.layoutId(CaptureSlotId.ZoomBar),
                        contentAlignment = Alignment.Center
                    ) {
                        OverlapAwareStyleProvider(orientation = Orientation.Horizontal) {
                            zoomControls(Modifier)
                        }
                    }

                    CompactCaptureRow(
                        bottomBarDirection = bottomBarDirection,
                        localeDirection = localeDirection,
                        controlSize = ControlSize.Standard,
                        imageWell = imageWell,
                        captureButton = captureButton,
                        flipCameraButton = flipCameraButton,
                        modifier = Modifier.layoutId(CaptureSlotId.CaptureRow)
                    )

                    Box(
                        modifier = Modifier
                            .layoutId(CaptureSlotId.ModeSwitcher)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        OverlapAwareStyleProvider(orientation = Orientation.Horizontal) {
                            captureModeCarousel(Modifier)
                        }
                        OverlapAwareStyleProvider(orientation = Orientation.Horizontal) {
                            elapsedTimeDisplay(Modifier)
                        }
                    }

                    CompactBottomToolbar(
                        bottomBarDirection = bottomBarDirection,
                        localeDirection = localeDirection,
                        controlSize = if (isSlim) ControlSize.Mini else ControlSize.Standard,
                        quickSettingsToggleButton = quickSettingsToggleButton,
                        captureModeToggleSwitch = captureModeToggleSwitch,
                        modifier = Modifier.layoutId(CaptureSlotId.BottomToolbar),
                        horizontalPadding = bottomToolbarHorizontalPadding
                    )
                }
            }
        ) { measurables, constraints ->
            val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
            val fullWidthLooseHeight = constraints.copy(minHeight = 0)

            fun bandOf(rowId: String) = solution.rowBands.getValue(rowId)

            fun measureInBand(slot: CaptureSlotId, rowId: String): Pair<Placeable, Int>? {
                val measurable = measurables.firstOrNull { it.layoutId == slot } ?: return null
                val band = bandOf(rowId)
                val placeable = measurable.measure(
                    Constraints.fixed(constraints.maxWidth, band.height.roundToPx())
                )
                return placeable to band.top.roundToPx()
            }

            val topBarPlaceable = measurables
                .firstOrNull { it.layoutId == CaptureSlotId.TopBar }
                ?.measure(fullWidthLooseHeight)
            val topStartPlaceable = measurables
                .firstOrNull { it.layoutId == CaptureSlotId.TopStartContent }
                ?.measure(looseConstraints)
            val snackbarHostPlaceable = measurables
                .firstOrNull { it.layoutId == CaptureSlotId.SnackbarHost }
                ?.measure(looseConstraints)

            val zoomBar = measureInBand(CaptureSlotId.ZoomBar, CameraRowIds.ZOOM_BAR)
            val captureRow = measureInBand(CaptureSlotId.CaptureRow, CameraRowIds.CAPTURE_ROW)
            val modeSwitcher = measurables
                .firstOrNull { it.layoutId == CaptureSlotId.ModeSwitcher }
                ?.let { measurable ->
                    val band = bandOf(CameraRowIds.MODE_SWITCHER)
                    val clearance = min(
                        band.top - bandOf(CameraRowIds.CAPTURE_ROW).bottom,
                        bandOf(CameraRowIds.BOTTOM_TOOLBAR).top - band.bottom
                    ).coerceAtLeast(CompactPortraitTokens.ZeroInset)
                    val bandHeightPx = band.height.roundToPx()
                    val placeable = measurable.measure(
                        Constraints(
                            minWidth = constraints.maxWidth,
                            maxWidth = constraints.maxWidth,
                            minHeight = bandHeightPx,
                            maxHeight = (band.height + clearance * 2).roundToPx()
                        )
                    )
                    placeable to band.top.roundToPx() - (placeable.height - bandHeightPx) / 2
                }
            val bottomToolbar =
                measureInBand(CaptureSlotId.BottomToolbar, CameraRowIds.BOTTOM_TOOLBAR)

            val viewfinderPlaceable = measurables
                .firstOrNull { it.layoutId == CaptureSlotId.Viewfinder }
                ?.measure(looseConstraints)

            val viewfinderY = viewfinderPlaceable?.let { vf ->
                if (vf.height in 1 until constraints.maxHeight) {
                    val ratio = vf.width.toFloat() / vf.height.toFloat()
                    solution.viewfinderBandFor(ratio, spec.viewfinders)?.top?.roundToPx()
                } else {
                    null
                }
            } ?: 0

            val activeVfTopPx = viewfinderPlaceable?.let { vf ->
                val reportedTop = vf[ViewfinderTopLine]
                viewfinderY + if (reportedTop == AlignmentLine.Unspecified) 0 else reportedTop
            }

            val topBarHeightPx = topBarHeight.roundToPx()
            val viewfinderTopEndY = if (
                activeVfTopPx == null ||
                activeVfTopPx <= (topBarHeight + spec.topStartHeight).roundToPx()
            ) {
                topBarHeightPx
            } else {
                activeVfTopPx
            }
            val viewfinderEnd = viewfinderPlaceable?.let { vf ->
                (constraints.maxWidth + vf.width) / 2
            } ?: constraints.maxWidth

            val sharesTopStartRows = topStartPlaceable != null &&
                viewfinderTopEndY < topBarHeightPx + topStartPlaceable.height
            val viewfinderTopEndMaxWidth = if (sharesTopStartRows) {
                viewfinderEnd - topStartPlaceable.width
            } else {
                viewfinderEnd
            }.coerceAtLeast(0)
            val viewfinderTopEndPlaceable = measurables
                .firstOrNull { it.layoutId == CaptureSlotId.ViewfinderTopEndContent }
                ?.measure(looseConstraints.copy(maxWidth = viewfinderTopEndMaxWidth))

            layout(constraints.maxWidth, constraints.maxHeight) {
                viewfinderPlaceable?.let { vf ->
                    val vfX = (constraints.maxWidth - vf.width) / 2
                    vf.placeRelative(vfX, viewfinderY)
                }

                topStartPlaceable?.placeRelative(0, topBarHeightPx)
                viewfinderTopEndPlaceable?.let { topEnd ->
                    topEnd.placeRelative(viewfinderEnd - topEnd.width, viewfinderTopEndY)
                }

                topBarPlaceable?.placeRelative(0, 0)

                // The snackbar host is not a solver row: it hangs above the zoom bar, so it is
                // placed relative to that band rather than reserving a band of its own.
                zoomBar?.let { (_, zoomTop) ->
                    snackbarHostPlaceable?.let { snackbar ->
                        val snackbarX = (constraints.maxWidth - snackbar.width) / 2
                        snackbar.placeRelative(snackbarX, zoomTop - snackbar.height)
                    }
                }

                zoomBar?.let { (placeable, top) -> placeable.placeRelative(0, top) }
                captureRow?.let { (placeable, top) -> placeable.placeRelative(0, top) }
                modeSwitcher?.let { (placeable, top) -> placeable.placeRelative(0, top) }
                bottomToolbar?.let { (placeable, top) -> placeable.placeRelative(0, top) }
            }
        }
    }
}

/**
 * Compressed-capable vertical bottom control stack used for non-handheld compact panes (such as
 * squarer split-screen windows narrower than `600.dp`).
 *
 * The lower controls row requests mini control sizes on short screens or when [isSlim] is
 * `true`.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VerticalMaterialControls(
    modifier: Modifier = Modifier,
    windowRotation: DeviceRotation = LocalCompactCounterRotation.current,
    isSlim: Boolean = false,
    captureButton: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit,
    zoomControls: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit,
    imageWell: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit,
    flipCameraButton: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit,
    quickSettingsToggleButton: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit,
    captureModeToggleSwitch: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit,
    captureModeCarousel: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit = {},
    elapsedTimeDisplay: @Composable PreviewOverlaySlotScope.(Modifier) -> Unit,
    snackbarHost: @Composable (Modifier) -> Unit = {}
) {
    val localeDirection = LocalLayoutDirection.current
    val rtlPolicy = LocalCaptureRtlPolicy.current
    val bottomBarDirection = if (rtlPolicy.mirrorCompactBottomBar) {
        localeDirection
    } else {
        LayoutDirection.Ltr
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter
    ) {
        val density = LocalDensity.current
        val navInsets = LocalCurrentWindowInsets.current?.navigationBarsIgnoringVisibility
            ?: WindowInsets.navigationBarsIgnoringVisibility
        val navBarBottom = with(density) {
            navInsets.portraitBottomPx(windowRotation, density).toDp()
        }
        val isShortScreen = maxHeight < CompactPortraitTokens.ShortScreenThreshold
        val controlSize = if (isShortScreen) ControlSize.Mini else ControlSize.Standard
        val toolbarControlSize =
            if (isShortScreen || isSlim) ControlSize.Mini else ControlSize.Standard
        val maxBottomPad = max(
            CompactPortraitTokens.TargetBottomClearance - navBarBottom,
            CompactPortraitTokens.MinNavMargin
        )
        val bottomPad = if (isShortScreen) {
            min(CompactPortraitTokens.MinControlsBottomPadding, maxBottomPad)
        } else {
            maxBottomPad
        }
        val stackGap = if (isShortScreen) {
            CompactPortraitTokens.ControlStackMinGap
        } else {
            CompactPortraitTokens.ControlStackMaxGap
        }
        val zoomGap = if (isShortScreen) {
            CompactPortraitTokens.MinZoomToShutterGap
        } else {
            CompactPortraitTokens.ZoomToShutterGap
        }

        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Bottom) {
            Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
                snackbarHost(Modifier)

                OverlapAwareStyleProvider(
                    orientation = Orientation.Horizontal,
                    controlSize = controlSize
                ) {
                    zoomControls(Modifier)
                }

                Spacer(modifier = Modifier.height(zoomGap))

                Column {
                    CompactCaptureRow(
                        bottomBarDirection = bottomBarDirection,
                        localeDirection = localeDirection,
                        controlSize = controlSize,
                        imageWell = imageWell,
                        captureButton = captureButton,
                        flipCameraButton = flipCameraButton,
                        modifier = Modifier.height(CompactPortraitTokens.ShutterStackHeight)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CompactPortraitTokens.MiddleSlotHeight + stackGap * 2),
                    contentAlignment = Alignment.Center
                ) {
                    OverlapAwareStyleProvider(
                        orientation = Orientation.Horizontal,
                        controlSize = controlSize
                    ) {
                        captureModeCarousel(Modifier)
                    }
                    OverlapAwareStyleProvider(
                        orientation = Orientation.Horizontal,
                        controlSize = controlSize
                    ) {
                        elapsedTimeDisplay(Modifier)
                    }
                }

                // Parent Box already applies windowInsetsPadding for systemBarsIgnoringVisibility,
                // so keep the default 16.dp horizontal padding to avoid double-padding.
                CompactBottomToolbar(
                    bottomBarDirection = bottomBarDirection,
                    localeDirection = localeDirection,
                    controlSize = toolbarControlSize,
                    quickSettingsToggleButton = quickSettingsToggleButton,
                    captureModeToggleSwitch = captureModeToggleSwitch,
                    modifier = Modifier.height(CompactPortraitTokens.LowerSectionHeight)
                )

                Spacer(modifier = Modifier.height(bottomPad))
            }
        }
    }
}

@Preview(
    name = "CompactPortrait - Phone Portrait (412x915dp)",
    device = "spec:width=412dp,height=915dp",
    showBackground = true
)
@Composable
private fun CompactPortraitStandardPhonePreview() {
    MaterialTheme(colorScheme = darkColorScheme()) {
        CompactPortraitLayout(
            slots = previewSideRailSlots(includeElapsedTime = true),
            viewfinder = { mod -> Box(modifier = mod.fillMaxSize()) }
        )
    }
}

@Preview(
    name = "CompactPortrait - Short Phone (360x640dp)",
    device = "spec:width=360dp,height=640dp",
    showBackground = true
)
@Composable
private fun CompactPortraitShortPhonePreview() {
    MaterialTheme(colorScheme = darkColorScheme()) {
        CompactPortraitLayout(
            slots = previewSideRailSlots(includeElapsedTime = true),
            viewfinder = { mod -> Box(modifier = mod.fillMaxSize()) }
        )
    }
}

@Preview(
    name = "CompactPortrait - RTL Default Policy (Unmirrored Bar)",
    device = "spec:width=412dp,height=915dp",
    locale = "ar",
    showBackground = true
)
@Composable
private fun CompactPortraitRtlDefaultPolicyPreview() {
    MaterialTheme(colorScheme = darkColorScheme()) {
        CompositionLocalProvider(
            LocalCaptureRtlPolicy provides CaptureRtlPolicy(mirrorCompactBottomBar = false)
        ) {
            CompactPortraitLayout(
                slots = previewSideRailSlots(includeElapsedTime = true),
                viewfinder = { mod -> Box(modifier = mod.fillMaxSize()) }
            )
        }
    }
}

@Preview(
    name = "CompactPortrait - RTL Mirrored Policy",
    device = "spec:width=412dp,height=915dp",
    locale = "ar",
    showBackground = true
)
@Composable
private fun CompactPortraitRtlMirroredPolicyPreview() {
    MaterialTheme(colorScheme = darkColorScheme()) {
        CompositionLocalProvider(
            LocalCaptureRtlPolicy provides CaptureRtlPolicy(mirrorCompactBottomBar = true)
        ) {
            CompactPortraitLayout(
                slots = previewSideRailSlots(includeElapsedTime = true),
                viewfinder = { mod -> Box(modifier = mod.fillMaxSize()) }
            )
        }
    }
}
