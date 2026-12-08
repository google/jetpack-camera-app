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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.model.GridType
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GridOverlayTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun gridLineFractions_none_isEmpty() {
        assertThat(gridLineFractions(GridType.NONE)).isEmpty()
    }

    @Test
    fun gridLineFractions_threeByThree_dividesIntoThirds() {
        assertThat(gridLineFractions(GridType.THREE_BY_THREE))
            .usingTolerance(TOLERANCE.toDouble())
            .containsExactly(1f / 3f, 2f / 3f)
            .inOrder()
    }

    @Test
    fun gridLineFractions_fourByFour_dividesIntoQuarters() {
        assertThat(gridLineFractions(GridType.FOUR_BY_FOUR))
            .usingExactEquality()
            .containsExactly(0.25f, 0.5f, 0.75f)
            .inOrder()
    }

    @Test
    fun gridLineFractions_goldenRatio_placesLinesAtGoldenSections() {
        val fractions = gridLineFractions(GridType.GOLDEN_RATIO)

        assertThat(fractions)
            .usingTolerance(TOLERANCE.toDouble())
            .containsExactly(0.381966f, 0.618034f)
            .inOrder()
        // The larger section is to the whole as the smaller section is to the larger.
        assertThat(fractions[1]).isWithin(TOLERANCE).of(fractions[0] / fractions[1])
    }

    @Test
    fun gridLineFractions_allTypes_areSymmetricAndInsideFrame() {
        for (gridType in GridType.entries) {
            val fractions = gridLineFractions(gridType)
            for (fraction in fractions) {
                assertThat(fraction).isGreaterThan(0f)
                assertThat(fraction).isLessThan(1f)
            }
            assertThat(fractions.toList()).isInOrder()
            for ((start, end) in fractions.zip(fractions.reversed())) {
                assertThat(start + end).isWithin(TOLERANCE).of(1f)
            }
        }
    }

    @Test
    fun visibleGridType_controlsVisible_returnsSelectedGridType() {
        for (gridType in GridType.entries) {
            assertThat(visibleGridType(gridType, controlsVisible = true)).isEqualTo(gridType)
        }
    }

    @Test
    fun visibleGridType_controlsHidden_returnsNone() {
        for (gridType in GridType.entries) {
            assertThat(visibleGridType(gridType, controlsVisible = false))
                .isEqualTo(GridType.NONE)
        }
    }

    @Test
    fun gridOverlay_changingGridType_showsAndHidesGrid() {
        var gridType by mutableStateOf(GridType.NONE)
        composeTestRule.setContent {
            Box(modifier = Modifier.size(200.dp)) {
                GridOverlay(gridType = gridType)
            }
        }
        composeTestRule.onNodeWithTag(GRID_OVERLAY_TAG).assertDoesNotExist()

        for (visibleGridType in listOf(
            GridType.THREE_BY_THREE,
            GridType.FOUR_BY_FOUR,
            GridType.GOLDEN_RATIO
        )) {
            composeTestRule.runOnIdle { gridType = visibleGridType }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag(GRID_OVERLAY_TAG).assertExists()
        }

        composeTestRule.runOnIdle { gridType = GridType.NONE }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(GRID_OVERLAY_TAG).assertDoesNotExist()
    }

    private companion object {
        const val TOLERANCE = 1e-5f
    }
}
