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

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.google.jetpackcamera.model.GridType
import kotlin.math.sqrt

private const val GRID_FADE_DURATION_MILLIS = 200
private val GridLineColor = Color.White.copy(alpha = 0.5f)
private val GridLineStrokeWidth = 1.dp

/** The golden ratio, (1 + √5) / 2. */
private val GOLDEN_RATIO = ((1.0 + sqrt(5.0)) / 2.0).toFloat()

// Line positions are allocated once so that drawing the grid does not allocate on recomposition.
private val THREE_BY_THREE_FRACTIONS = listOf(1f / 3f, 2f / 3f)
private val FOUR_BY_FOUR_FRACTIONS = listOf(1f / 4f, 2f / 4f, 3f / 4f)
private val GOLDEN_RATIO_FRACTIONS = listOf(1f - 1f / GOLDEN_RATIO, 1f / GOLDEN_RATIO)

/**
 * Draws the composition grid selected by [gridType] over the camera preview.
 *
 * The same line positions are used on both axes, so the grid scales with the preview frame. The
 * grid fades in and out when [gridType] changes, unless [LocalDisableAnimations] is set. The grid
 * does not consume touch input, so gestures on the preview below it are unaffected.
 *
 * @param gridType The [GridType] to draw. [GridType.NONE] draws nothing.
 * @param modifier The [Modifier] applied to the grid. The grid fills the incoming constraints.
 */
@Composable
fun GridOverlay(gridType: GridType, modifier: Modifier = Modifier) {
    val disableAnimations = LocalDisableAnimations.current
    Crossfade(
        targetState = gridType,
        modifier = modifier,
        animationSpec = if (disableAnimations) snap() else tween(GRID_FADE_DURATION_MILLIS),
        label = "GridOverlay"
    ) { displayedGridType ->
        val lineFractions = gridLineFractions(displayedGridType)
        if (lineFractions.isNotEmpty()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(GRID_OVERLAY)
            ) {
                drawGridLines(lineFractions)
            }
        }
    }
}

/**
 * Returns the positions of the grid lines for [gridType], as fractions of the preview width (for
 * vertical lines) and height (for horizontal lines).
 *
 * @param gridType The [GridType] to compute line positions for.
 * @return The line positions in ascending order, each in the open range (0, 1). Empty for
 * [GridType.NONE].
 */
internal fun gridLineFractions(gridType: GridType): List<Float> = when (gridType) {
    GridType.NONE -> emptyList()
    GridType.THREE_BY_THREE -> THREE_BY_THREE_FRACTIONS
    GridType.FOUR_BY_FOUR -> FOUR_BY_FOUR_FRACTIONS
    GridType.GOLDEN_RATIO -> GOLDEN_RATIO_FRACTIONS
}

private fun DrawScope.drawGridLines(lineFractions: List<Float>) {
    val strokeWidth = GridLineStrokeWidth.toPx()
    for (fraction in lineFractions) {
        val x = size.width * fraction
        drawLine(
            color = GridLineColor,
            start = Offset(x, 0f),
            end = Offset(x, size.height),
            strokeWidth = strokeWidth
        )
        val y = size.height * fraction
        drawLine(
            color = GridLineColor,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = strokeWidth
        )
    }
}

@Preview(widthDp = 270, heightDp = 480)
@Composable
private fun GridOverlayThreeByThreePreview() {
    Box(modifier = Modifier.background(Color.DarkGray)) {
        GridOverlay(gridType = GridType.THREE_BY_THREE)
    }
}

@Preview(widthDp = 270, heightDp = 480)
@Composable
private fun GridOverlayFourByFourPreview() {
    Box(modifier = Modifier.background(Color.DarkGray)) {
        GridOverlay(gridType = GridType.FOUR_BY_FOUR)
    }
}

@Preview(widthDp = 270, heightDp = 480)
@Composable
private fun GridOverlayGoldenRatioPreview() {
    Box(modifier = Modifier.background(Color.DarkGray)) {
        GridOverlay(gridType = GridType.GOLDEN_RATIO)
    }
}
