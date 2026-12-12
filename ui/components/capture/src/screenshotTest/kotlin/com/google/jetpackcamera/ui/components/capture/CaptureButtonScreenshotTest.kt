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

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.ui.uistate.capture.CaptureButtonUiState

// --- Standard Mode ---

@PreviewTest
@Preview
@Composable
fun IdleStandardCaptureButtonScreenshotPreview() {
    IdleStandardCaptureButtonPreview()
}

@PreviewTest
@Preview
@Composable
fun IdleStandardCaptureButtonBlack60ScreenshotPreview() {
    CompositionLocalProvider(
        LocalCameraControlBackgroundStyle provides CameraControlBackgroundStyle.BLACK_60
    ) {
        IdleStandardCaptureButtonPreview()
    }
}

@PreviewTest
@Preview
@Composable
fun DisabledStandardCaptureButtonScreenshotPreview() {
    IdleStandardCaptureButtonDisabledPreview()
}

@PreviewTest
@Preview
@Composable
fun DisabledStandardCaptureButtonBlack60ScreenshotPreview() {
    CompositionLocalProvider(
        LocalCameraControlBackgroundStyle provides CameraControlBackgroundStyle.BLACK_60
    ) {
        IdleStandardCaptureButtonDisabledPreview()
    }
}

@PreviewTest
@Preview
@Composable
fun PressedStandardCaptureButtonScreenshotPreview() {
    CompositionLocalProvider(LocalInitialPressedState provides true) {
        PreviewCaptureButton(
            captureButtonUiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD)
        )
    }
}

@PreviewTest
@Preview
@Composable
fun PressedStandardCaptureButtonBlack60ScreenshotPreview() {
    CompositionLocalProvider(
        LocalCameraControlBackgroundStyle provides CameraControlBackgroundStyle.BLACK_60,
        LocalInitialPressedState provides true
    ) {
        PreviewCaptureButton(
            captureButtonUiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.STANDARD)
        )
    }
}

// --- Image Only Mode ---

@PreviewTest
@Preview
@Composable
fun IdleImageCaptureButtonScreenshotPreview() {
    IdleImageCaptureButtonPreview()
}

@PreviewTest
@Preview
@Composable
fun IdleImageCaptureButtonBlack60ScreenshotPreview() {
    CompositionLocalProvider(
        LocalCameraControlBackgroundStyle provides CameraControlBackgroundStyle.BLACK_60
    ) {
        IdleImageCaptureButtonPreview()
    }
}

@PreviewTest
@Preview
@Composable
fun DisabledImageCaptureButtonScreenshotPreview() {
    IdleImageCaptureButtonDisabledPreview()
}

@PreviewTest
@Preview
@Composable
fun DisabledImageCaptureButtonBlack60ScreenshotPreview() {
    CompositionLocalProvider(
        LocalCameraControlBackgroundStyle provides CameraControlBackgroundStyle.BLACK_60
    ) {
        IdleImageCaptureButtonDisabledPreview()
    }
}

@PreviewTest
@Preview
@Composable
fun PressedImageCaptureButtonScreenshotPreview() {
    CompositionLocalProvider(LocalInitialPressedState provides true) {
        PreviewCaptureButton(
            captureButtonUiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.IMAGE_ONLY)
        )
    }
}

@PreviewTest
@Preview
@Composable
fun PressedImageCaptureButtonBlack60ScreenshotPreview() {
    CompositionLocalProvider(
        LocalCameraControlBackgroundStyle provides CameraControlBackgroundStyle.BLACK_60,
        LocalInitialPressedState provides true
    ) {
        PreviewCaptureButton(
            captureButtonUiState = CaptureButtonUiState.Enabled.Idle(CaptureMode.IMAGE_ONLY)
        )
    }
}

// --- Video Only Mode ---

@PreviewTest
@Preview
@Composable
fun IdleVideoOnlyCaptureButtonScreenshotPreview() {
    IdleVideoOnlyCaptureButtonPreview()
}

@PreviewTest
@Preview
@Composable
fun IdleVideoOnlyCaptureButtonBlack60ScreenshotPreview() {
    CompositionLocalProvider(
        LocalCameraControlBackgroundStyle provides CameraControlBackgroundStyle.BLACK_60
    ) {
        IdleVideoOnlyCaptureButtonPreview()
    }
}

@PreviewTest
@Preview
@Composable
fun DisabledVideoOnlyCaptureButtonScreenshotPreview() {
    IdleVideoOnlyCaptureButtonDisabledPreview()
}

@PreviewTest
@Preview
@Composable
fun DisabledVideoOnlyCaptureButtonBlack60ScreenshotPreview() {
    CompositionLocalProvider(
        LocalCameraControlBackgroundStyle provides CameraControlBackgroundStyle.BLACK_60
    ) {
        IdleVideoOnlyCaptureButtonDisabledPreview()
    }
}

// --- Recording States ---

@PreviewTest
@Preview
@Composable
fun PressedRecordingScreenshotPreview() {
    PreviewCaptureButton(
        modifier = Modifier.width(172.dp),
        captureButtonUiState = CaptureButtonUiState.Enabled.Recording.PressedRecording
    )
}

@PreviewTest
@Preview
@Composable
fun LockedRecordingScreenshotPreview() {
    LockedRecordingPreview()
}

@PreviewTest
@Preview
@Composable
fun PressedRecordingBlack60ScreenshotPreview() {
    CompositionLocalProvider(
        LocalCameraControlBackgroundStyle provides CameraControlBackgroundStyle.BLACK_60
    ) {
        PreviewCaptureButton(
            modifier = Modifier.width(172.dp),
            captureButtonUiState = CaptureButtonUiState.Enabled.Recording.PressedRecording
        )
    }
}

@PreviewTest
@Preview
@Composable
fun LockedRecordingBlack60ScreenshotPreview() {
    CompositionLocalProvider(
        LocalCameraControlBackgroundStyle provides CameraControlBackgroundStyle.BLACK_60
    ) {
        PreviewCaptureButton(
            captureButtonUiState = CaptureButtonUiState.Enabled.Recording.LockedRecording
        )
    }
}

/** Screenshot preview of the capture button lock switch fully dragged into the locked state. */
@PreviewTest
@Preview
@Composable
internal fun LockSwitchLockedPressedRecordingScreenshotPreview() {
    LockSwitchLockedPressedRecordingPreview()
}

// --- Capture In Progress States ---

@PreviewTest
@Preview
@Composable
fun CapturingIndeterminateScreenshotPreview() {
    CompositionLocalProvider(LocalDisableAnimations provides true) {
        CapturingIndeterminateCaptureButtonPreview()
    }
}

@PreviewTest
@Preview
@Composable
fun CapturingDeterminateScreenshotPreview() {
    CompositionLocalProvider(LocalDisableAnimations provides true) {
        CapturingDeterminateCaptureButtonPreview()
    }
}

@PreviewTest
@Preview
@Composable
fun CapturingEstimatedScreenshotPreview() {
    CompositionLocalProvider(LocalDisableAnimations provides true) {
        CapturingEstimatedCaptureButtonPreview()
    }
}

@PreviewTest
@Preview
@Composable
fun CapturingDeterminateBlack60ScreenshotPreview() {
    CompositionLocalProvider(
        LocalCameraControlBackgroundStyle provides CameraControlBackgroundStyle.BLACK_60,
        LocalDisableAnimations provides true
    ) {
        CapturingDeterminateCaptureButtonPreview()
    }
}
