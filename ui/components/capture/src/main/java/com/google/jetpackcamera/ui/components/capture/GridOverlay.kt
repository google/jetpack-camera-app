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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import com.google.jetpackcamera.model.GridType
import kotlin.math.sqrt

private object GridOverlayTokens {
    /** Lines are opaque so that they stay visible over bright scenes. */
    val LineColor = Color.White

    /** Lines are one physical pixel wide so that they do not obscure the preview. */
    val LineWidthPx = 1f

    /** The golden ratio, (1 + √5) / 2. */
    val GoldenRatio = ((1.0 + sqrt(5.0)) / 2.0).toFloat()

    // Line positions are allocated once so that drawing the grid does not allocate.
    val NoLineFractions = FloatArray(0)
    val ThreeByThreeLineFractions = floatArrayOf(1f / 3f, 2f / 3f)
    val FourByFourLineFractions = floatArrayOf(1f / 4f, 2f / 4f, 3f / 4f)
    val GoldenRatioLineFractions = floatArrayOf(1f - 1f / GoldenRatio, 1f / GoldenRatio)
}

/**
 * Draws the composition grid selected by [gridType] over the camera preview.
 *
 * The same line positions are used on both axes, so the grid scales with the preview frame. The
 * grid does not consume touch input, so gestures on the preview below it are unaffected.
 *
 * @param gridType The [GridType] to draw. [GridType.NONE] draws nothing.
 * @param modifier The [Modifier] applied to the grid. The grid fills the incoming constraints.
 */
@Composable
fun GridOverlay(gridType: GridType, modifier: Modifier = Modifier) {
    if (gridType == GridType.NONE) return
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .testTag(GRID_OVERLAY_TAG)
    ) {
        val lineFractions = gridLineFractions(gridType)
        for (index in lineFractions.indices) {
            val x = size.width * lineFractions[index]
            drawLine(
                color = GridOverlayTokens.LineColor,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = GridOverlayTokens.LineWidthPx
            )
            val y = size.height * lineFractions[index]
            drawLine(
                color = GridOverlayTokens.LineColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = GridOverlayTokens.LineWidthPx
            )
        }
    }
}

/**
 * Returns the positions of the grid lines for [gridType], as fractions of the preview width (for
 * vertical lines) and height (for horizontal lines).
 *
 * The returned array is shared and must not be modified.
 *
 * @param gridType The [GridType] to compute line positions for.
 * @return The line positions in ascending order, each in the open range (0, 1). Empty for
 * [GridType.NONE].
 */
internal fun gridLineFractions(gridType: GridType): FloatArray = when (gridType) {
    GridType.NONE -> GridOverlayTokens.NoLineFractions
    GridType.THREE_BY_THREE -> GridOverlayTokens.ThreeByThreeLineFractions
    GridType.FOUR_BY_FOUR -> GridOverlayTokens.FourByFourLineFractions
    GridType.GOLDEN_RATIO -> GridOverlayTokens.GoldenRatioLineFractions
}

/**
 * Returns the grid to draw over the preview, hiding it along with the other camera controls.
 *
 * @param gridType The [GridType] selected in the settings.
 * @param controlsVisible Whether the camera controls are visible.
 * @return [gridType] when [controlsVisible] is `true`, otherwise [GridType.NONE].
 */
internal fun visibleGridType(gridType: GridType, controlsVisible: Boolean): GridType =
    if (controlsVisible) gridType else GridType.NONE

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
