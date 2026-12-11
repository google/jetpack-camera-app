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
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.AnchoredDraggableDefaults
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.google.jetpackcamera.model.CaptureSubModeId
import com.google.jetpackcamera.ui.uistate.SingleSelectableUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureSubModeUiState
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Height of [CaptureModeCarousel], and of the slot that [CaptureScaffoldLayout] reserves for it so
 * that showing or hiding the carousel does not move the surrounding controls.
 */
internal val CaptureModeCarouselHeight = 50.dp
private val PillHeight = 32.dp
private val ItemHorizontalPadding = 12.dp
private val ItemMinWidth = 72.dp
private val ItemSpacing = 4.dp

/** Shadow behind unselected labels while the carousel is drawn over the viewfinder. */
private val OverViewfinderTextShadowBlur = 4.dp
private val OverViewfinderTextShadowOffsetY = 1.dp

private const val DISABLED_CONTENT_ALPHA = 0.38f
private const val SETTLE_DAMPING_RATIO = 0.8f
private const val SETTLE_STIFFNESS = 380f

/** How far, in pixels, the row can be from an anchor and still be at rest on that item. */
private const val AT_REST_TOLERANCE_PX = 0.5f

/**
 * How long the carousel waits, after committing a sub-mode and once the row stops moving, for the
 * selected sub-mode to change to it before returning to the selected sub-mode.
 */
private const val SELECTION_CONFIRMATION_TIMEOUT_MS = 500L

/**
 * A swipeable and clickable capture sub-mode selector carousel.
 *
 * When [uiState] is [CaptureSubModeUiState.Unavailable], this composable does not render.
 * When [uiState] is [CaptureSubModeUiState.Available], the sub-mode labels are laid out in a
 * horizontal row inside a [CaptureModeCarouselHeight] tall touch container. The row scrolls so
 * that the selected sub-mode is horizontally centered. A pill fixed at the center of the carousel
 * highlights the centered label, and its width interpolates between the widths of neighbouring
 * labels while the row moves.
 *
 * Dragging moves the row with the pointer. On release, the row settles on the nearest enabled
 * item, or on the next enabled item in the swipe direction for a flick. Tapping an item scrolls it
 * to the center. [onSelectSubMode] is invoked as soon as the item that the row moves to is known:
 * when an item is tapped, and when the row is released and the fling towards an item starts. It
 * is not invoked while the user is dragging the row. This lets the camera start switching while
 * the row is still moving, so that a capture started right after the gesture uses the new
 * sub-mode.
 *
 * The row stays on the most recently committed sub-mode until the selected sub-mode in [uiState]
 * changes to it, even if a selection for an earlier commit arrives first. If the selection does
 * not change to it shortly after the row stops moving, the row returns to the selected sub-mode.
 * The row also follows selection changes made outside of the carousel. These corrections never
 * start while the user is dragging the row or while a fling or tap is moving it.
 *
 * When [CaptureSubModeUiState.Available.isEnabled] is `false`, the whole carousel is dimmed and
 * ignores taps and drags.
 *
 * When the carousel is drawn over the viewfinder, as reported by [OverlapAwareStyleProvider], the
 * unselected labels are drawn with a dark shadow so that they stay legible on bright scenes.
 */
@Composable
fun CaptureModeCarousel(
    uiState: CaptureSubModeUiState,
    onSelectSubMode: (CaptureSubModeId) -> Unit,
    modifier: Modifier = Modifier,
    selectedContainerColor: Color = MaterialTheme.colorScheme.secondaryFixed,
    selectedContentColor: Color = MaterialTheme.colorScheme.onSecondaryFixed,
    unselectedContentColor: Color = Color.White
) {
    if (uiState !is CaptureSubModeUiState.Available || uiState.availableSubModes.isEmpty()) {
        return
    }

    val items = uiState.availableSubModes
    val labels = items.map { stringResource(it.value.labelResId) }
    val ids = items.map { it.value.id }

    val baseTextStyle = MaterialTheme.typography.labelLarge
    val unselectedTextStyle = baseTextStyle.copy(fontWeight = FontWeight.Medium)
    val selectedTextStyle = baseTextStyle.copy(fontWeight = FontWeight.SemiBold)

    val density = LocalDensity.current
    val isOverViewfinder =
        LocalCameraControlBackgroundStyle.current == CameraControlBackgroundStyle.BLACK_60
    // The shadow does not affect text size, so it is applied only when drawing. Measuring with
    // the shadow-free style keeps the geometry, and therefore the drag state, unchanged when the
    // overlap changes.
    val unselectedDrawStyle = remember(unselectedTextStyle, isOverViewfinder, density) {
        if (isOverViewfinder) {
            with(density) {
                unselectedTextStyle.copy(
                    shadow = Shadow(
                        color = Color.Black,
                        offset = Offset(0f, OverViewfinderTextShadowOffsetY.toPx()),
                        blurRadius = OverViewfinderTextShadowBlur.toPx()
                    )
                )
            }
        } else {
            unselectedTextStyle
        }
    }

    val textMeasurer = rememberTextMeasurer()
    val geometry = remember(ids, labels, unselectedTextStyle, selectedTextStyle, density) {
        val horizontalPaddingPx = with(density) { ItemHorizontalPadding.toPx() }
        val minWidthPx = with(density) { ItemMinWidth.toPx() }
        CarouselGeometry(
            widths = List(labels.size) { index ->
                val textWidth = max(
                    textMeasurer.measure(
                        text = labels[index],
                        style = unselectedTextStyle,
                        maxLines = 1,
                        softWrap = false
                    ).size.width,
                    textMeasurer.measure(
                        text = labels[index],
                        style = selectedTextStyle,
                        maxLines = 1,
                        softWrap = false
                    ).size.width
                )
                max(textWidth + 2 * horizontalPaddingPx, minWidthPx)
            },
            spacing = with(density) { ItemSpacing.toPx() }
        )
    }

    val selectedIndex = ids.indexOf(uiState.selectedSubMode).coerceAtLeast(0)
    val selectedId = ids[selectedIndex]

    // While the carousel is disabled as a whole, every item is disabled and the row cannot be
    // dragged, so the row stays on the selected item.
    val isCarouselEnabled = uiState.isEnabled
    fun isSelectable(index: Int) = items[index] is SingleSelectableUiState.SelectableUi
    fun isEnabled(index: Int) = isCarouselEnabled && isSelectable(index)

    // Each item is anchored at the offset that centers it. Disabled items are laid out but are not
    // anchors, so the row never comes to rest on them. The selected item is always an anchor so
    // that the row can rest on it.
    val anchoredIndices = remember(items, selectedIndex, isCarouselEnabled) {
        items.indices.filter { isEnabled(it) || it == selectedIndex }
    }
    val anchors = remember(geometry, anchoredIndices) {
        DraggableAnchors {
            for (index in anchoredIndices) {
                ids[index] at -geometry.centers[index]
            }
        }
    }

    // A different set of items replaces the state. This ends any drag or animation of the previous
    // items and centers the new row on the selected item, rather than on whichever new item is
    // nearest to the previous offset.
    val state = remember(ids) {
        AnchoredDraggableState(initialValue = selectedId, anchors = anchors)
    }
    // For the same items, a change to the anchors, for example when an item is disabled or
    // enabled, keeps the state, so that a drag or animation in progress continues. The row
    // keeps its target if that is still an anchor, and otherwise moves to the selected item.
    // Side effects run before the effects below resume, so they always see the current anchors.
    SideEffect {
        val target = state.targetValue.takeIf { anchors.hasPositionFor(it) } ?: selectedId
        state.updateAnchors(anchors, target)
    }

    // Settling, flinging, and tapping snap to the target item when animations are disabled.
    val disableAnimations = LocalDisableAnimations.current
    val settleSpec: AnimationSpec<Float> = remember(disableAnimations) {
        if (disableAnimations) {
            snap()
        } else {
            spring(dampingRatio = SETTLE_DAMPING_RATIO, stiffness = SETTLE_STIFFNESS)
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isDragged by interactionSource.collectIsDraggedAsState()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val pillPath = remember { Path() }

    val currentSelectedId by rememberUpdatedState(selectedId)
    val currentOnSelectSubMode by rememberUpdatedState(onSelectSubMode)
    val currentSettleSpec by rememberUpdatedState(settleSpec)

    // The content coordinate that is aligned with the horizontal center of the carousel.
    val position: () -> Float = { -state.requireOffset() }
    val centeredIndex by remember(state, geometry) {
        derivedStateOf { geometry.nearestIndex(position()) }
    }

    // Movement started by the user: the fling after a drag, and the scroll after a tap. The
    // interaction source reports neither as a drag, and both run at the same mutation priority as
    // the corrections below, so they are counted here to keep corrections from starting, and
    // therefore from interrupting them, while the user is moving the row.
    val userAnimationCount = remember(state) { mutableIntStateOf(0) }
    val isUserMovingRow by remember(state, userAnimationCount) {
        derivedStateOf { isDragged || userAnimationCount.intValue > 0 }
    }

    // The sub-mode that the user committed most recently, until the selected sub-mode changes to
    // it or the wait for that change expires. While it is set, the row stays on it, so that a
    // selection that arrives for an earlier commit does not move the row away from the user's
    // latest choice.
    var pendingCommit by remember(state) { mutableStateOf<PendingCommit?>(null) }

    // Commits a sub-mode unless it is already the latest choice: the pending commit or, when there
    // is none, the selected sub-mode. Committing the selected sub-mode while another commit is
    // pending returns the camera to it.
    val commit: (CaptureSubModeId) -> Unit = remember(state) {
        { id ->
            if (id != (pendingCommit?.id ?: currentSelectedId)) {
                pendingCommit = PendingCommit(
                    id = id,
                    awaitsEarlierSelection = id == currentSelectedId
                )
                currentOnSelectSubMode(id)
            }
        }
    }

    val defaultFlingBehavior =
        AnchoredDraggableDefaults.flingBehavior(state = state, animationSpec = settleSpec)
    val flingBehavior = remember(state, defaultFlingBehavior, userAnimationCount, commit) {
        object : FlingBehavior {
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float =
                userAnimationCount.countWhile {
                    var isTargetCommitted = false
                    with(defaultFlingBehavior) {
                        performFling(initialVelocity) { remainingDistance ->
                            // The first report of a distance left to travel is made once the fling
                            // has chosen the item that it moves to. That item is committed at once,
                            // rather than when the row comes to rest on it.
                            val offset = state.offset
                            if (!isTargetCommitted && remainingDistance != 0f && !offset.isNaN()) {
                                isTargetCommitted = true
                                state.anchors.closestAnchor(offset + remainingDistance)?.let(commit)
                            }
                        }
                    }
                }
        }
    }

    // When the user stops moving the row, or the row comes to rest on a different item, commits
    // that item unless it is already the latest choice. This covers movement whose item was not
    // committed when it started, such as a touch that stops the row. Otherwise, keeps the row on
    // the pending commit or, when there is none, on the selected sub-mode. Both happen only while
    // the user is not moving the row, and in this single coroutine, so that a commit is recorded
    // before the row is corrected.
    LaunchedEffect(state) {
        var lastSettledId = state.settledValue
        var wasUserMovingRow = false
        snapshotFlow {
            CarouselSnapshot(
                settledId = state.settledValue,
                isUserMovingRow = isUserMovingRow,
                selectedId = currentSelectedId,
                pendingCommitId = pendingCommit?.id
            )
        }.collectLatest { snapshot ->
            if (snapshot.isUserMovingRow) {
                wasUserMovingRow = true
                return@collectLatest
            }
            val settledId = snapshot.settledId
            if (settledId != lastSettledId || wasUserMovingRow) {
                lastSettledId = settledId
                wasUserMovingRow = false
                // The item is read from the offset rather than from the settled value, which is
                // updated only after the fling that ends the movement returns.
                val restingId = state.itemAtRest()
                if (restingId != null &&
                    restingId != (snapshot.pendingCommitId ?: snapshot.selectedId)
                ) {
                    commit(restingId)
                    return@collectLatest
                }
            }
            // A pending commit that is no longer an anchor, for example because it was disabled,
            // cannot be shown, so the row returns to the selected sub-mode instead.
            val targetId = snapshot.pendingCommitId?.takeIf { state.anchors.hasPositionFor(it) }
                ?: snapshot.selectedId
            if (settledId != targetId) {
                // A drag, fling, or tap that starts during this animation takes over from it.
                state.animateTo(targetId, currentSettleSpec)
            }
        }
    }

    // Ends the pending commit once the selected sub-mode changes to it, or when the wait expires
    // because the selection did not follow, for example because the camera rejected the sub-mode.
    // The wait starts when the row stops moving, so that it does not expire during the animation
    // that follows a tap or a fling.
    LaunchedEffect(state) {
        snapshotFlow { pendingCommit }.collectLatest { pending ->
            if (pending == null) return@collectLatest
            coroutineScope {
                val selections = snapshotFlow { currentSelectedId }
                val confirmation = async {
                    // The selected sub-mode was committed again while an earlier commit was
                    // pending, so the selection for the earlier commit can still arrive first.
                    if (pending.awaitsEarlierSelection) selections.first { it != pending.id }
                    selections.first { it == pending.id }
                }
                snapshotFlow { isUserMovingRow }.first { !it }
                withTimeoutOrNull(SELECTION_CONFIRMATION_TIMEOUT_MS) { confirmation.await() }
                confirmation.cancel()
            }
            pendingCommit = null
        }
    }

    // Tick as each item crosses the center while the user drags the row.
    LaunchedEffect(state, geometry) {
        snapshotFlow { geometry.nearestIndex(position()) }
            .drop(1)
            .collect {
                if (isDragged) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(CaptureModeCarouselHeight)
            // Dims both layers together, so that the pill stays opaque over the base layer.
            .alpha(if (isCarouselEnabled) 1f else DISABLED_CONTENT_ALPHA)
            .testTag(CAPTURE_MODE_CAROUSEL)
            .selectableGroup()
            // In right-to-left layouts, the drag direction is reversed to match the mirrored row.
            .anchoredDraggable(
                state = state,
                orientation = Orientation.Horizontal,
                enabled = isCarouselEnabled,
                interactionSource = interactionSource,
                flingBehavior = flingBehavior
            )
    ) {
        // Base layer: interactive, unselected-styled labels.
        CarouselRow(
            labels = labels,
            geometry = geometry,
            position = position,
            textStyle = unselectedDrawStyle,
            // Items that cannot be selected are dimmed on their own. The whole carousel is
            // already dimmed while it is disabled, so they are not dimmed twice.
            contentColor = { index ->
                if (isSelectable(index)) {
                    unselectedContentColor
                } else {
                    unselectedContentColor.copy(alpha = DISABLED_CONTENT_ALPHA)
                }
            },
            modifier = Modifier.fillMaxSize(),
            itemModifier = { index ->
                Modifier
                    .testTag(ids[index].carouselOptionTag)
                    .selectable(
                        selected = index == centeredIndex,
                        enabled = isEnabled(index),
                        role = Role.Tab,
                        interactionSource = null,
                        indication = null
                    ) {
                        // Started undispatched so that the tap counts as user movement at once.
                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                            userAnimationCount.countWhile {
                                state.animateTo(ids[index], currentSettleSpec)
                            }
                        }
                        // The tapped item is known, so it is committed without waiting for the
                        // row to reach it.
                        commit(ids[index])
                    }
            }
        )

        // Highlight layer: selected-styled labels, visible only through the center pill.
        CarouselRow(
            labels = labels,
            geometry = geometry,
            position = position,
            textStyle = selectedTextStyle,
            contentColor = { selectedContentColor },
            modifier = Modifier
                .fillMaxSize()
                .clearAndSetSemantics {}
                .drawWithContent {
                    val pillWidth = geometry.pillWidth(position())
                    val pillHeight = PillHeight.toPx()
                    val left = (size.width - pillWidth) / 2f
                    val top = (size.height - pillHeight) / 2f
                    pillPath.reset()
                    pillPath.addRoundRect(
                        RoundRect(
                            left = left,
                            top = top,
                            right = left + pillWidth,
                            bottom = top + pillHeight,
                            cornerRadius = CornerRadius(pillHeight / 2f)
                        )
                    )
                    clipPath(pillPath) {
                        drawRect(selectedContainerColor)
                        this@drawWithContent.drawContent()
                    }
                }
        )
    }
}

/**
 * Lays out [labels] in a single row of fixed-width slots so that the content coordinate
 * [position] is aligned with the horizontal center of this layout.
 */
@Composable
private fun CarouselRow(
    labels: List<String>,
    geometry: CarouselGeometry,
    position: () -> Float,
    textStyle: TextStyle,
    contentColor: (Int) -> Color,
    modifier: Modifier = Modifier,
    itemModifier: (Int) -> Modifier = { Modifier }
) {
    Layout(
        content = {
            labels.forEachIndexed { index, label ->
                Box(modifier = itemModifier(index), contentAlignment = Alignment.Center) {
                    Text(
                        text = label,
                        color = contentColor(index),
                        style = textStyle,
                        maxLines = 1,
                        softWrap = false,
                        textAlign = TextAlign.Center
                    )
                }
            }
        },
        modifier = modifier
    ) { measurables, constraints ->
        val height = constraints.maxHeight
        val placeables = measurables.mapIndexed { index, measurable ->
            measurable.measure(Constraints.fixed(ceil(geometry.widths[index]).toInt(), height))
        }
        layout(constraints.maxWidth, height) {
            // Reading the position here limits scroll-driven invalidation to layout and draw.
            val origin = constraints.maxWidth / 2f - position()
            placeables.forEachIndexed { index, placeable ->
                val left = geometry.centers[index] - geometry.widths[index] / 2f
                placeable.placeRelative((origin + left).roundToInt(), 0)
            }
        }
    }
}

/**
 * The inputs that decide whether [CaptureModeCarousel] commits a sub-mode or moves the row.
 *
 * @param settledId the item that the row last came to rest on.
 * @param isUserMovingRow whether the user is dragging the row, or a fling or tap is moving it.
 * @param selectedId the selected sub-mode.
 * @param pendingCommitId the sub-mode committed most recently, if the selection has not yet
 *   changed to it and the wait for that change has not expired.
 */
private data class CarouselSnapshot(
    val settledId: CaptureSubModeId,
    val isUserMovingRow: Boolean,
    val selectedId: CaptureSubModeId,
    val pendingCommitId: CaptureSubModeId?
)

/**
 * A sub-mode that [CaptureModeCarousel] committed and that the selected sub-mode has not yet
 * changed to.
 *
 * @param id the committed sub-mode.
 * @param awaitsEarlierSelection whether [id] was already the selected sub-mode when it was
 *   committed, which happens when the user returns to it while an earlier commit is pending. The
 *   selection for the earlier commit can still arrive, so the commit is confirmed only once the
 *   selected sub-mode changes away from [id] and back.
 */
private data class PendingCommit(val id: CaptureSubModeId, val awaitsEarlierSelection: Boolean)

/**
 * The item whose anchor the row is at, or `null` if the row is between anchors or its offset is not
 * yet initialized.
 */
private fun <T> AnchoredDraggableState<T>.itemAtRest(): T? {
    val offset = offset
    if (offset.isNaN()) return null
    val closest = anchors.closestAnchor(offset) ?: return null
    return closest.takeIf { abs(anchors.positionOf(it) - offset) <= AT_REST_TOLERANCE_PX }
}

/** Runs [block] with this count incremented, so that the count reports how many such blocks run. */
private inline fun <R> MutableIntState.countWhile(block: () -> R): R {
    intValue++
    try {
        return block()
    } finally {
        intValue--
    }
}

/**
 * Slot widths and centers of the carousel items, in pixels along the scroll axis. Adjacent slots
 * are separated by [spacing].
 */
private class CarouselGeometry(val widths: List<Float>, spacing: Float) {
    val centers: List<Float> = buildList {
        var start = 0f
        for (width in widths) {
            add(start + width / 2f)
            start += width + spacing
        }
    }

    fun nearestIndex(position: Float): Int = centers.indices.minBy { abs(centers[it] - position) }

    /** The pill width at [position], interpolated between the two neighbouring slot widths. */
    fun pillWidth(position: Float): Float {
        if (position <= centers.first()) return widths.first()
        if (position >= centers.last()) return widths.last()
        val right = centers.indexOfFirst { it >= position }
        val left = right - 1
        val fraction = (position - centers[left]) / (centers[right] - centers[left])
        return widths[left] + (widths[right] - widths[left]) * fraction
    }
}
