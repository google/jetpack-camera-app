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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import com.google.jetpackcamera.model.CaptureSubModeId
import com.google.jetpackcamera.ui.uistate.SingleSelectableUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureSubModeOption
import com.google.jetpackcamera.ui.uistate.capture.CaptureSubModeUiState

@PreviewTest
@Preview
@Composable
fun CaptureModeCarouselScreenshotPreview() {
    CaptureModeCarouselScreenshotContent(isEnabled = true)
}

@PreviewTest
@Preview
@Composable
fun DisabledCaptureModeCarouselScreenshotPreview() {
    CaptureModeCarouselScreenshotContent(isEnabled = false)
}

@Composable
private fun CaptureModeCarouselScreenshotContent(isEnabled: Boolean) {
    MaterialTheme(colorScheme = darkColorScheme()) {
        Box(Modifier.width(360.dp).background(Color.Black)) {
            CaptureModeCarousel(
                uiState = CaptureSubModeUiState.Available(
                    selectedSubMode = CaptureSubModeId.DEFAULT,
                    availableSubModes = listOf(
                        SingleSelectableUiState.SelectableUi(
                            CaptureSubModeOption(
                                id = CaptureSubModeId.DEFAULT,
                                labelResId = R.string.quick_settings_text_capture_mode_image_only
                            )
                        ),
                        SingleSelectableUiState.SelectableUi(
                            CaptureSubModeOption(
                                id = CaptureSubModeId("submode_two"),
                                labelResId = R.string.quick_settings_text_capture_mode_video_only
                            )
                        )
                    ),
                    isEnabled = isEnabled
                ),
                onSelectSubMode = {}
            )
        }
    }
}
