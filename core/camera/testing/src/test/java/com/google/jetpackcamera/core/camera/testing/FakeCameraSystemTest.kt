/*
 * Copyright (C) 2024 The Android Open Source Project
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
package com.google.jetpackcamera.core.camera.testing

import com.google.common.truth.Truth
import com.google.jetpackcamera.core.camera.CameraState
import com.google.jetpackcamera.core.camera.CameraSystem
import com.google.jetpackcamera.core.camera.StillCaptureProgress
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.model.FlashMode
import com.google.jetpackcamera.model.LensFacing
import com.google.jetpackcamera.settings.model.DEFAULT_CAMERA_APP_SETTINGS
import com.google.jetpackcamera.settings.model.TYPICAL_SYSTEM_CONSTRAINTS
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(JUnit4::class)
class FakeCameraSystemTest {
    private val testScope = TestScope()
    private val testDispatcher = StandardTestDispatcher(testScope.testScheduler)

    private val cameraSystem = FakeCameraSystem()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun canInitialize() = runTest(testDispatcher) {
        cameraSystem.initialize(
            cameraAppSettings = DEFAULT_CAMERA_APP_SETTINGS
        ) {}
    }

    @Test
    fun canRunCamera() = runTest(testDispatcher) {
        initAndRunCamera()
        Truth.assertThat(cameraSystem.isPreviewStarted()).isTrue()
    }

    @Test
    fun screenFlashDisabled_whenFlashModeOffAndFrontCamera() = runTest(testDispatcher) {
        initAndRunCamera()

        cameraSystem.setLensFacing(lensFacing = LensFacing.FRONT)
        cameraSystem.setFlashMode(flashMode = FlashMode.OFF)
        advanceUntilIdle()

        Truth.assertThat(cameraSystem.isScreenFlashEnabled()).isFalse()
    }

    @Test
    fun screenFlashDisabled_whenFlashModeOnAndNotFrontCamera() = runTest(testDispatcher) {
        initAndRunCamera()

        cameraSystem.setLensFacing(lensFacing = LensFacing.BACK)
        cameraSystem.setFlashMode(flashMode = FlashMode.ON)
        advanceUntilIdle()

        Truth.assertThat(cameraSystem.isScreenFlashEnabled()).isFalse()
    }

    @Test
    fun screenFlashDisabled_whenFlashModeAutoAndNotFrontCamera() = runTest(testDispatcher) {
        initAndRunCamera()

        cameraSystem.setLensFacing(lensFacing = LensFacing.BACK)
        cameraSystem.setFlashMode(flashMode = FlashMode.AUTO)
        advanceUntilIdle()

        Truth.assertThat(cameraSystem.isScreenFlashEnabled()).isFalse()
    }

    @Test
    fun screenFlashEnabled_whenFlashModeOnAndFrontCamera() = runTest(testDispatcher) {
        initAndRunCamera()

        cameraSystem.setLensFacing(lensFacing = LensFacing.FRONT)
        cameraSystem.setFlashMode(flashMode = FlashMode.ON)
        advanceUntilIdle()

        Truth.assertThat(cameraSystem.isScreenFlashEnabled()).isTrue()
    }

    @Test
    fun screenFlashEnabled_whenFlashModeAutoAndFrontCamera() = runTest(testDispatcher) {
        initAndRunCamera()

        cameraSystem.setLensFacing(lensFacing = LensFacing.FRONT)
        cameraSystem.setFlashMode(flashMode = FlashMode.AUTO)
        advanceUntilIdle()

        Truth.assertThat(cameraSystem.isScreenFlashEnabled()).isTrue()
    }

    @Test
    fun captureScreenFlashImage_screenFlashEventsEmittedInCorrectSequence() = runTest(
        testDispatcher
    ) {
        initAndRunCamera()
        val events = mutableListOf<CameraSystem.ScreenFlashEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            cameraSystem.getScreenFlashEvents().consumeAsFlow().toList(events)
        }

        // FlashMode.ON in front facing camera automatically enables screen flash
        cameraSystem.setLensFacing(lensFacing = LensFacing.FRONT)
        cameraSystem.setFlashMode(FlashMode.ON)
        advanceUntilIdle()
        cameraSystem.takePicture()

        advanceUntilIdle()
        Truth.assertThat(events.map { it.type }).containsExactlyElementsIn(
            listOf(
                CameraSystem.ScreenFlashEvent.Type.APPLY_UI,
                CameraSystem.ScreenFlashEvent.Type.CLEAR_UI
            )
        ).inOrder()
    }

    @Test
    fun setSystemConstraints_updatesFlow() = runTest(testDispatcher) {
        cameraSystem.setSystemConstraints(TYPICAL_SYSTEM_CONSTRAINTS)
        advanceUntilIdle()
        Truth.assertThat(
            cameraSystem.getSystemConstraints().value
        ).isEqualTo(TYPICAL_SYSTEM_CONSTRAINTS)
    }

    @Test
    fun setCurrentCameraState_updatesFlow() = runTest(testDispatcher) {
        val newState = CameraState(isCameraRunning = true)
        cameraSystem.setCurrentCameraState(newState)
        Truth.assertThat(cameraSystem.getCurrentCameraState().value).isEqualTo(newState)
    }

    @Test
    fun setCaptureMode_updatesSettings() = runTest(testDispatcher) {
        initAndRunCamera()
        cameraSystem.setCaptureMode(CaptureMode.VIDEO_ONLY)
        advanceUntilIdle()
        Truth.assertThat(cameraSystem.getCurrentSettings().value?.captureMode)
            .isEqualTo(CaptureMode.VIDEO_ONLY)
    }

    @Test
    fun takePicture_countsCaptureAsInFlightUntilItCompletes() = runTest(testDispatcher) {
        initAndRunCamera()
        advanceUntilIdle()
        var inFlightCapturesCountDuringCapture: Int? = null

        cameraSystem.takePicture(
            onCaptureStarted = {
                inFlightCapturesCountDuringCapture =
                    cameraSystem.getCurrentCameraState().value.inFlightCapturesCount
            }
        )
        advanceUntilIdle()

        Truth.assertThat(inFlightCapturesCountDuringCapture).isEqualTo(1)
        Truth.assertThat(
            cameraSystem.getCurrentCameraState().value.inFlightCapturesCount
        ).isEqualTo(0)
    }

    @Test
    fun takePicture_publishesStillCaptureProgressWhileInFlight() = runTest(testDispatcher) {
        initAndRunCamera()
        advanceUntilIdle()
        val progress = StillCaptureProgress(
            startedAtUptimeMillis = 10L,
            captureLatencyMillis = 3_000L
        )
        val releaseCapture = CompletableDeferred<Unit>()
        var progressWhenCaptureStarted: StillCaptureProgress? = null
        cameraSystem.stillCaptureProgress = progress
        cameraSystem.onCaptureInFlight = { releaseCapture.await() }

        val capture = launch {
            cameraSystem.takePicture {
                progressWhenCaptureStarted =
                    cameraSystem.getCurrentCameraState().value.stillCaptureProgress
            }
        }
        advanceUntilIdle()

        Truth.assertThat(progressWhenCaptureStarted).isEqualTo(progress)
        Truth.assertThat(cameraSystem.getCurrentCameraState().value.stillCaptureProgress)
            .isEqualTo(progress)

        releaseCapture.complete(Unit)
        capture.join()

        Truth.assertThat(cameraSystem.getCurrentCameraState().value.stillCaptureProgress).isNull()
    }

    private fun TestScope.initAndRunCamera() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            cameraSystem.initialize(
                cameraAppSettings = DEFAULT_CAMERA_APP_SETTINGS
            ) {}
            cameraSystem.runCamera()
        }
    }
}
