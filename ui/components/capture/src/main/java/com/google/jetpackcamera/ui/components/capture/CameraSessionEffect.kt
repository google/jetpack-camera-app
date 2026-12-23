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
import android.content.pm.ActivityInfo
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.google.jetpackcamera.core.common.findActivity
import com.google.jetpackcamera.model.DeviceRotation
import com.google.jetpackcamera.ui.controller.CameraController
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Optional host callback invoked by [CameraSessionEffect] when unlocking a recording orientation
 * lock so host Activities with posture-dependent orientation policies can re-evaluate their
 * requested orientation after recording ends. When `null`, [CameraSessionEffect] restores the
 * `requestedOrientation` value captured before locking.
 */
val LocalRestoreRequestedOrientation: ProvidableCompositionLocal<((Activity) -> Unit)?> =
    compositionLocalOf { null }

/**
 * Composable effect that manages the camera session lifecycle, display rotation updates, and
 * recording orientation lock.
 *
 * While [enabled] is `true` and the current [LocalLifecycleOwner] is at least
 * [Lifecycle.State.STARTED], this effect:
 * 1. Seeds [windowRotation] via [CameraController.setWindowRotation] synchronously before starting
 *    the camera via [CameraController.startCamera] and invoking [onSessionStarted], stopping the
 *    camera via [CameraController.stopCamera] and invoking [onSessionStopped] when the lifecycle
 *    stops, [enabled] becomes `false`, or the effect leaves the composition.
 * 2. Collects [debouncedOrientationFlow] and forwards device rotation changes to
 *    [CameraController.setDisplayRotation] and [onDeviceRotationChanged] while [isRecording] is
 *    `false`, and continues forwarding [windowRotation] changes to
 *    [CameraController.setWindowRotation] even while [isRecording] is `true` so the preview target
 *    rotation stays aligned if the OS rotates a multi-window or large-screen window mid-recording.
 * 3. While [isRecording] is `true`, freezes device rotation updates and, when not in multi-window
 *    mode, locks the host [Activity]'s `requestedOrientation` to
 *    [ActivityInfo.SCREEN_ORIENTATION_LOCKED]. In multi-window mode, locking orientation is
 *    skipped (and any active lock is released if the Activity enters multi-window mode
 *    mid-recording) because multi-window Activities cannot prevent display rotation and requesting
 *    `LOCKED` triggers fixed-orientation letterboxing. Once recording ends (or multi-window mode
 *    begins), it unlocks the Activity via [onUnlockOrientation] when provided, or otherwise
 *    restores the `requestedOrientation` captured before locking (falling back to
 *    [ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED] if the Activity was already locked), and
 *    flushes any pending sensor rotation once recording ends.
 *
 * [enabled] has no default value so that host screens make an explicit readiness or runtime
 * permission decision before starting the camera session.
 *
 * @param cameraController the [CameraController] to start, stop, and update with rotation changes.
 * @param enabled whether the camera session is allowed to run (for example, `true` once required
 *   camera permissions have been granted).
 * @param isRecording whether an active or starting video recording session is in progress.
 * @param windowRotation active OS display/window [DeviceRotation] used for preview target rotation
 *   and viewport framing.
 * @param onDeviceRotationChanged optional callback notified with the active (unfrozen) physical
 *   [DeviceRotation].
 * @param onSessionStarted optional callback invoked right after [CameraController.startCamera].
 * @param onSessionStopped optional callback invoked right before [CameraController.stopCamera].
 * @param onUnlockOrientation optional callback to restore the host [Activity]'s orientation policy
 *   after recording ends; defaults to [LocalRestoreRequestedOrientation].
 */
@Composable
fun CameraSessionEffect(
    cameraController: CameraController,
    enabled: Boolean,
    isRecording: Boolean = false,
    windowRotation: DeviceRotation = rememberWindowRotation(),
    onDeviceRotationChanged: (DeviceRotation) -> Unit = {},
    onSessionStarted: () -> Unit = {},
    onSessionStopped: () -> Unit = {},
    onUnlockOrientation: ((Activity) -> Unit)? = LocalRestoreRequestedOrientation.current
) {
    val context = LocalContext.current
    CameraSessionEffect(
        cameraController = cameraController,
        enabled = enabled,
        orientationFlow = remember(context) { debouncedOrientationFlow(context) },
        isRecording = isRecording,
        windowRotation = windowRotation,
        onDeviceRotationChanged = onDeviceRotationChanged,
        onSessionStarted = onSessionStarted,
        onSessionStopped = onSessionStopped,
        onUnlockOrientation = onUnlockOrientation
    )
}

/**
 * [CameraSessionEffect] that reads device rotation changes from [orientationFlow] instead of
 * [debouncedOrientationFlow], so tests can drive rotation changes directly.
 */
@Composable
internal fun CameraSessionEffect(
    cameraController: CameraController,
    enabled: Boolean,
    orientationFlow: Flow<DeviceRotation>,
    isRecording: Boolean = false,
    windowRotation: DeviceRotation = rememberWindowRotation(),
    onDeviceRotationChanged: (DeviceRotation) -> Unit = {},
    onSessionStarted: () -> Unit = {},
    onSessionStopped: () -> Unit = {},
    onUnlockOrientation: ((Activity) -> Unit)? = LocalRestoreRequestedOrientation.current
) {
    val currentOnSessionStarted by rememberUpdatedState(onSessionStarted)
    val currentOnSessionStopped by rememberUpdatedState(onSessionStopped)
    val currentWindowRotation by rememberUpdatedState(windowRotation)
    var lastDeliveredWindowRotation by remember(cameraController) {
        mutableStateOf<DeviceRotation?>(null)
    }

    LifecycleStartEffect(enabled, cameraController) {
        if (enabled) {
            if (currentWindowRotation != lastDeliveredWindowRotation) {
                lastDeliveredWindowRotation = currentWindowRotation
                cameraController.setWindowRotation(currentWindowRotation)
            }
            cameraController.startCamera()
            currentOnSessionStarted()
        }
        onStopOrDispose {
            if (enabled) {
                currentOnSessionStopped()
                cameraController.stopCamera()
            }
        }
    }

    if (enabled) {
        val context = LocalContext.current
        val lifecycleOwner = LocalLifecycleOwner.current
        val currentIsRecording by rememberUpdatedState(isRecording)
        val currentOnDeviceRotationChanged by rememberUpdatedState(onDeviceRotationChanged)
        var pendingRotation by remember(cameraController, orientationFlow) {
            mutableStateOf<DeviceRotation?>(null)
        }
        var lastDeliveredRotation by remember(cameraController, orientationFlow) {
            mutableStateOf<DeviceRotation?>(null)
        }

        LaunchedEffect(cameraController, orientationFlow, lifecycleOwner) {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    snapshotFlow { currentWindowRotation }
                        .distinctUntilChanged()
                        .collect { rotation ->
                            if (rotation != lastDeliveredWindowRotation) {
                                lastDeliveredWindowRotation = rotation
                                cameraController.setWindowRotation(rotation)
                            }
                        }
                }
                orientationFlow.collect { rotation ->
                    pendingRotation = rotation
                    if (!currentIsRecording) {
                        lastDeliveredRotation = rotation
                        cameraController.setDisplayRotation(rotation)
                        currentOnDeviceRotationChanged(rotation)
                    }
                }
            }
        }

        LaunchedEffect(isRecording, cameraController, orientationFlow, lifecycleOwner) {
            if (
                !isRecording &&
                lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            ) {
                val rotation = pendingRotation
                if (rotation != null && rotation != lastDeliveredRotation) {
                    lastDeliveredRotation = rotation
                    cameraController.setDisplayRotation(rotation)
                    currentOnDeviceRotationChanged(rotation)
                }
            }
        }

        val currentOnUnlockOrientation by rememberUpdatedState(onUnlockOrientation)
        val activity = LocalActivity.current ?: remember(context) { context.findActivity() }
        val isInMultiWindowMode = rememberIsInMultiWindowMode(activity)
        DisposableEffect(activity, isRecording, isInMultiWindowMode) {
            if (activity != null && isRecording && !isInMultiWindowMode) {
                val previousOrientation = activity.requestedOrientation
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
                onDispose {
                    val customRestore = currentOnUnlockOrientation
                    if (customRestore != null) {
                        customRestore(activity)
                    } else {
                        activity.requestedOrientation =
                            if (previousOrientation != ActivityInfo.SCREEN_ORIENTATION_LOCKED) {
                                previousOrientation
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                            }
                    }
                }
            } else {
                onDispose {}
            }
        }
    }
}
