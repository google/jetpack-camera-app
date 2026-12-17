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

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Tests for the [CaptureButton] drag-to-lock switch layout and alignment.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
internal class CaptureButtonLockSwitchTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    /**
     * Verifies that the lock icon stays centered on the fully dragged nucleus position with a
     * 48dp touch target across button diameters and layout directions.
     */
    @Test
    fun lockSwitchIcon_isCenteredAtDraggedNucleusPositionAcrossDiametersAndLayoutDirections() {
        var diameter by mutableStateOf(CaptureButtonDefaults.StandardDiameter)
        var layoutDirection by mutableStateOf(LayoutDirection.Ltr)
        val lockVideoRecordingDesc = ApplicationProvider.getApplicationContext<Context>()
            .getString(R.string.capture_button_lock_video_recording)

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalDisableAnimations provides true,
                LocalLayoutDirection provides layoutDirection
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CaptureButton(
                        captureButtonUiState =
                        CaptureButtonUiState.Enabled.Recording.PressedRecording,
                        diameter = diameter
                    )
                }
            }
        }

        val testCases = listOf(
            CaptureButtonDefaults.StandardDiameter to LayoutDirection.Ltr,
            CaptureButtonDefaults.MediumDiameter to LayoutDirection.Ltr,
            CaptureButtonDefaults.MiniDiameter to LayoutDirection.Ltr,
            CaptureButtonDefaults.StandardDiameter to LayoutDirection.Rtl
        )

        for ((targetDiameter, targetDirection) in testCases) {
            composeTestRule.runOnIdle {
                diameter = targetDiameter
                layoutDirection = targetDirection
            }
            composeTestRule.waitForIdle()

            val buttonBounds = composeTestRule.onNodeWithTag(CAPTURE_BUTTON).getBoundsInRoot()
            val lockBounds = composeTestRule
                .onNodeWithContentDescription(lockVideoRecordingDesc)
                .getBoundsInRoot()

            assertThat(lockBounds.width.value).isWithin(0.5f).of(48f)
            assertThat(lockBounds.height.value).isWithin(0.5f).of(48f)

            val buttonCenterX = (buttonBounds.left + buttonBounds.right).value / 2f
            val buttonCenterY = (buttonBounds.top + buttonBounds.bottom).value / 2f
            val lockCenterX = (lockBounds.left + lockBounds.right).value / 2f
            val lockCenterY = (lockBounds.top + lockBounds.bottom).value / 2f

            val pressedNucleusSize = targetDiameter.value * 0.5f
            val ringClearance = targetDiameter.value * 0.05f
            val draggedOffset = (targetDiameter.value + pressedNucleusSize) / 2f + ringClearance
            val expectedCenterX = if (targetDirection == LayoutDirection.Ltr) {
                buttonCenterX - draggedOffset
            } else {
                buttonCenterX + draggedOffset
            }

            assertThat(lockCenterX).isWithin(0.5f).of(expectedCenterX)
            assertThat(lockCenterY).isWithin(0.5f).of(buttonCenterY)
        }
    }
}
