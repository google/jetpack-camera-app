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
package com.google.jetpackcamera.ui.controller.impl

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.camera.core.ImageCapture
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.core.camera.CameraState
import com.google.jetpackcamera.core.camera.CameraSystem
import com.google.jetpackcamera.core.camera.DEFAULT_MAX_IN_FLIGHT_CAPTURES
import com.google.jetpackcamera.core.camera.OnVideoRecordEvent
import com.google.jetpackcamera.core.camera.testing.FakeCameraSystem
import com.google.jetpackcamera.core.location.LocationProvider
import com.google.jetpackcamera.core.location.testing.FakeLocationProvider
import com.google.jetpackcamera.model.CaptureEvent
import com.google.jetpackcamera.model.ExternalCaptureMode
import com.google.jetpackcamera.model.ImageCaptureEvent
import com.google.jetpackcamera.model.IntProgress
import com.google.jetpackcamera.model.SaveLocation
import com.google.jetpackcamera.model.SaveMode
import com.google.jetpackcamera.model.VideoCaptureEvent
import com.google.jetpackcamera.settings.model.DEFAULT_CAMERA_APP_SETTINGS
import com.google.jetpackcamera.ui.uistate.capture.TrackedCaptureUiState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CaptureControllerImplTest {
    private val testScope = TestScope()
    private val testDispatcher = StandardTestDispatcher(testScope.testScheduler)

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(testDispatcher)

    private val fakeCameraSystem = FakeCameraSystem()
    private val testCameraSystem = TestCameraSystem(fakeCameraSystem)
    private val trackedCaptureUiState = MutableStateFlow(TrackedCaptureUiState())
    private val captureEvents = Channel<CaptureEvent>(capacity = Channel.UNLIMITED)
    private val fakeLocationProvider = FakeLocationProvider()
    private lateinit var contentResolver: ContentResolver

    private val testImageUri = Uri.parse("content://media/external/images/media/1")
    private val testVideoUri = Uri.parse("content://media/external/video/media/2")
    private val testCacheDir = Uri.parse("file:///tmp/cache")

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        contentResolver = context.contentResolver
        testCameraSystem.savedImageUri = testImageUri
        testCameraSystem.savedVideoUri = testVideoUri
    }

    private fun createCaptureController(
        saveMode: SaveMode = SaveMode.Immediate,
        externalCaptureMode: ExternalCaptureMode = ExternalCaptureMode.Standard,
        externalCapturesCallback: () -> Pair<SaveLocation, IntProgress?> = {
            Pair(SaveLocation.Default, null)
        },
        onImageCached: ((Uri) -> Unit)? = null,
        onVideoCached: ((Uri) -> Unit)? = null,
        locationProvider: LocationProvider? = fakeLocationProvider
    ): CaptureControllerImpl {
        return CaptureControllerImpl(
            trackedCaptureUiState = trackedCaptureUiState,
            cameraSystemProvider = { testCameraSystem },
            saveMode = saveMode,
            externalCaptureMode = externalCaptureMode,
            externalCapturesCallback = externalCapturesCallback,
            captureEvents = captureEvents,
            onImageCached = onImageCached,
            onVideoCached = onVideoCached,
            locationProvider = locationProvider,
            coroutineContext = testScope.coroutineContext
        )
    }

    @Test
    fun captureImage_standardSaveLocation_emitsSingleImageSaved() = runCameraTest {
        var imageCachedUri: Uri? = null
        val controller = createCaptureController(
            saveMode = SaveMode.Immediate,
            onImageCached = { imageCachedUri = it }
        )

        controller.captureImage(contentResolver)
        advanceUntilIdle()

        assertThat(imageCachedUri).isNull()
        val event = captureEvents.receive()
        assertThat(event).isInstanceOf(ImageCaptureEvent.SingleImageSaved::class.java)
        assertThat(
            (event as ImageCaptureEvent.SingleImageSaved).capturedUri
        ).isEqualTo(testImageUri)
    }

    @Test
    fun captureImage_cacheSaveLocation_invokesOnImageCachedAndEmitsSingleImageCached() =
        runCameraTest {
            var imageCachedUri: Uri? = null
            val controller = createCaptureController(
                saveMode = SaveMode.CacheAndReview(cacheDir = testCacheDir),
                onImageCached = { imageCachedUri = it }
            )

            controller.captureImage(contentResolver)
            advanceUntilIdle()

            assertThat(imageCachedUri).isEqualTo(testImageUri)
            val event = captureEvents.receive()
            assertThat(event).isInstanceOf(ImageCaptureEvent.SingleImageCached::class.java)
            assertThat(
                (event as ImageCaptureEvent.SingleImageCached).capturedUri
            ).isEqualTo(testImageUri)
        }

    @Test
    fun captureImage_nullOptionalDependencies_succeedsWithoutError() = runCameraTest {
        val controller = createCaptureController(
            saveMode = SaveMode.Immediate,
            onImageCached = null
        )

        controller.captureImage(contentResolver)
        advanceUntilIdle()

        val event = captureEvents.receive()
        assertThat(event).isInstanceOf(ImageCaptureEvent.SingleImageSaved::class.java)
    }

    @Test
    fun captureImage_cacheModeWithNullOnImageCached_succeedsWithoutError() = runCameraTest {
        val controller = createCaptureController(
            saveMode = SaveMode.CacheAndReview(cacheDir = testCacheDir),
            onImageCached = null
        )

        controller.captureImage(contentResolver)
        advanceUntilIdle()

        val event = captureEvents.receive()
        assertThat(event).isInstanceOf(ImageCaptureEvent.SingleImageCached::class.java)
    }

    @Test
    fun captureImage_externalVideoCaptureMode_emitsImageCaptureExternalUnsupported() =
        runCameraTest {
            val controller = createCaptureController(
                externalCaptureMode = ExternalCaptureMode.VideoCapture
            )

            controller.captureImage(contentResolver)
            advanceUntilIdle()

            val event = captureEvents.receive()
            assertThat(event).isEqualTo(ImageCaptureEvent.ImageCaptureExternalUnsupported)
        }

    @Test
    fun captureImage_multipleImageCaptureMode_emitsSequentialImageSaved() = runCameraTest {
        val progress = IntProgress(1, 1..3)
        val controller = createCaptureController(
            externalCaptureMode = ExternalCaptureMode.MultipleImageCapture,
            externalCapturesCallback = {
                Pair(SaveLocation.Explicit(testImageUri), progress)
            }
        )

        controller.captureImage(contentResolver)
        advanceUntilIdle()

        val event = captureEvents.receive()
        assertThat(event).isInstanceOf(ImageCaptureEvent.SequentialImageSaved::class.java)
        val sequentialEvent = event as ImageCaptureEvent.SequentialImageSaved
        assertThat(sequentialEvent.capturedUri).isEqualTo(testImageUri)
        assertThat(sequentialEvent.progress).isEqualTo(progress)
    }

    @Test
    fun startVideoRecording_standardSaveLocation_emitsVideoSaved() = runCameraTest {
        var videoCachedUri: Uri? = null
        val controller = createCaptureController(
            saveMode = SaveMode.Immediate,
            onVideoCached = { videoCachedUri = it }
        )

        controller.startVideoRecording()
        advanceUntilIdle()

        assertThat(videoCachedUri).isNull()
        val event = captureEvents.receive()
        assertThat(event).isInstanceOf(VideoCaptureEvent.VideoSaved::class.java)
        assertThat((event as VideoCaptureEvent.VideoSaved).savedUri).isEqualTo(testVideoUri)
    }

    @Test
    fun startVideoRecording_cacheSaveLocation_invokesOnVideoCachedAndEmitsVideoCached() =
        runCameraTest {
            var videoCachedUri: Uri? = null
            val controller = createCaptureController(
                saveMode = SaveMode.CacheAndReview(cacheDir = testCacheDir),
                onVideoCached = { videoCachedUri = it }
            )

            controller.startVideoRecording()
            advanceUntilIdle()

            assertThat(videoCachedUri).isEqualTo(testVideoUri)
            val event = captureEvents.receive()
            assertThat(event).isInstanceOf(VideoCaptureEvent.VideoCached::class.java)
            assertThat((event as VideoCaptureEvent.VideoCached).capturedUri).isEqualTo(testVideoUri)
        }

    @Test
    fun startVideoRecording_nullOptionalDependencies_succeedsWithoutError() = runCameraTest {
        val controller = createCaptureController(
            saveMode = SaveMode.Immediate,
            onVideoCached = null
        )

        controller.startVideoRecording()
        advanceUntilIdle()

        val event = captureEvents.receive()
        assertThat(event).isInstanceOf(VideoCaptureEvent.VideoSaved::class.java)
    }

    @Test
    fun startVideoRecording_externalImageCaptureMode_emitsVideoCaptureExternalUnsupported() =
        runCameraTest {
            val controller = createCaptureController(
                externalCaptureMode = ExternalCaptureMode.ImageCapture
            )

            controller.startVideoRecording()
            advanceUntilIdle()

            val event = captureEvents.receive()
            assertThat(event).isEqualTo(VideoCaptureEvent.VideoCaptureExternalUnsupported)
        }

    @Test
    fun startVideoRecording_onError_emitsVideoCaptureError() = runCameraTest {
        val expectedError = RuntimeException("Recording failed")
        testCameraSystem.videoRecordError = expectedError

        val controller = createCaptureController()
        controller.startVideoRecording()
        advanceUntilIdle()

        val event = captureEvents.receive()
        assertThat(event).isInstanceOf(VideoCaptureEvent.VideoCaptureError::class.java)
        assertThat((event as VideoCaptureEvent.VideoCaptureError).error).isEqualTo(expectedError)
    }

    @Test
    fun setLockedRecording_updatesTrackedCaptureUiState() {
        val controller = createCaptureController()
        controller.setLockedRecording(true)
        assertThat(trackedCaptureUiState.value.isRecordingLocked).isTrue()

        controller.setLockedRecording(false)
        assertThat(trackedCaptureUiState.value.isRecordingLocked).isFalse()
    }

    @Test
    fun setPaused_pausesAndResumesRecording() = runTest(testDispatcher) {
        val controller = createCaptureController()

        controller.setPaused(true)
        advanceUntilIdle()
        assertThat(fakeCameraSystem.isRecordingPaused).isTrue()

        controller.setPaused(false)
        advanceUntilIdle()
        assertThat(fakeCameraSystem.isRecordingPaused).isFalse()
    }

    @Test
    fun captureImage_passesLocationFromLocationProviderToCameraSystem() = runCameraTest {
        val controller = createCaptureController()
        fakeLocationProvider.setLocation(latitude = 37.4220, longitude = -122.0841)

        controller.captureImage(contentResolver)
        advanceUntilIdle()

        assertThat(fakeCameraSystem.lastPictureTakenLocation).isNotNull()
        assertThat(fakeCameraSystem.lastPictureTakenLocation?.latitude).isEqualTo(37.4220)
        assertThat(fakeCameraSystem.lastPictureTakenLocation?.longitude).isEqualTo(-122.0841)
    }

    @Test
    fun startVideoRecording_passesLocationFromLocationProviderToCameraSystem() = runCameraTest {
        val controller = createCaptureController()
        fakeLocationProvider.setLocation(latitude = 37.4220, longitude = -122.0841)

        controller.startVideoRecording()
        advanceUntilIdle()

        assertThat(fakeCameraSystem.lastVideoRecordingLocation).isNotNull()
        assertThat(fakeCameraSystem.lastVideoRecordingLocation?.latitude).isEqualTo(37.4220)
        assertThat(fakeCameraSystem.lastVideoRecordingLocation?.longitude).isEqualTo(-122.0841)
    }

    @Test
    fun captureImage_locationDisabled_doesNotPassLocationToCameraSystem() = runCameraTest {
        val controller = createCaptureController()
        fakeLocationProvider.setLocation(latitude = 37.4220, longitude = -122.0841)
        fakeLocationProvider.locationEnabled = false

        controller.captureImage(contentResolver)
        advanceUntilIdle()

        assertThat(fakeCameraSystem.lastPictureTakenLocation).isNull()
    }

    @Test
    fun startVideoRecording_locationDisabled_doesNotPassLocationToCameraSystem() = runCameraTest {
        val controller = createCaptureController()
        fakeLocationProvider.setLocation(latitude = 37.4220, longitude = -122.0841)
        fakeLocationProvider.locationEnabled = false

        controller.startVideoRecording()
        advanceUntilIdle()

        assertThat(fakeCameraSystem.lastVideoRecordingLocation).isNull()
    }

    @Test
    fun captureImage_locationProviderThrows_capturesWithoutLocation() = runCameraTest {
        val controller = createCaptureController(locationProvider = ThrowingLocationProvider())

        controller.captureImage(contentResolver)
        advanceUntilIdle()

        val event = captureEvents.receive()
        assertThat(event).isInstanceOf(ImageCaptureEvent.SingleImageSaved::class.java)
        assertThat(fakeCameraSystem.lastPictureTakenLocation).isNull()
    }

    @Test
    fun startVideoRecording_locationProviderThrows_recordsWithoutLocation() = runCameraTest {
        val controller = createCaptureController(locationProvider = ThrowingLocationProvider())

        controller.startVideoRecording()
        advanceUntilIdle()

        val event = captureEvents.receive()
        assertThat(event).isInstanceOf(VideoCaptureEvent.VideoSaved::class.java)
        assertThat(fakeCameraSystem.lastVideoRecordingLocation).isNull()
    }

    @Test
    fun captureImage_inFlightAtMax_isIgnored() = runCameraTest {
        var callbackInvoked = false
        val controller = createCaptureController(
            externalCaptureMode = ExternalCaptureMode.MultipleImageCapture,
            externalCapturesCallback = {
                callbackInvoked = true
                Pair(SaveLocation.Explicit(testImageUri), IntProgress(1, 1..2))
            }
        )
        fakeCameraSystem.setCurrentCameraState(
            CameraState(
                isCameraRunning = true,
                inFlightCapturesCount = 1,
                maxInFlightCaptures = 1
            )
        )

        controller.captureImage(contentResolver)
        advanceUntilIdle()

        assertThat(callbackInvoked).isFalse()
        assertThat(captureEvents.tryReceive().getOrNull()).isNull()
    }

    @Test
    fun captureImage_inFlightBelowMax_capturesImage() = runCameraTest {
        val controller = createCaptureController()
        fakeCameraSystem.setCurrentCameraState(
            CameraState(
                isCameraRunning = true,
                inFlightCapturesCount = 1,
                maxInFlightCaptures = DEFAULT_MAX_IN_FLIGHT_CAPTURES
            )
        )

        controller.captureImage(contentResolver)
        advanceUntilIdle()

        val event = captureEvents.receive()
        assertThat(event).isInstanceOf(ImageCaptureEvent.SingleImageSaved::class.java)
    }

    @Test
    fun captureImage_sessionRestarting_isPassedToCameraSystem() = runCameraTest {
        val controller = createCaptureController()
        fakeCameraSystem.setCurrentCameraState(
            CameraState(isCameraRunning = true, isSessionRestarting = true)
        )

        controller.captureImage(contentResolver)
        advanceUntilIdle()

        // The request is not dropped: the camera system decides when to take it, and the caller
        // always receives a capture event.
        assertThat(fakeCameraSystem.numPicturesTaken).isEqualTo(1)
        assertThat(captureEvents.receive())
            .isInstanceOf(ImageCaptureEvent.SingleImageSaved::class.java)
    }

    @Test
    fun stopVideoRecording_whileActiveRecordingInProgress_preservesLockedUntilFinalize() =
        runCameraTest {
            testCameraSystem.deferVideoFinalize = true
            val controller = createCaptureController()

            controller.setLockedRecording(true)
            controller.startVideoRecording()
            advanceUntilIdle()
            assertThat(trackedCaptureUiState.value.isRecordingLocked).isTrue()

            controller.stopVideoRecording()
            advanceUntilIdle()
            // Lock stays set until CameraSession delivers Finalize so the button does not flash
            // PressedRecording while stopping.
            assertThat(trackedCaptureUiState.value.isRecordingLocked).isTrue()

            testCameraSystem.completeDeferredVideoRecording(
                OnVideoRecordEvent.OnVideoRecorded(testVideoUri)
            )
            advanceUntilIdle()

            assertThat(trackedCaptureUiState.value.isRecordingLocked).isFalse()
            assertThat(captureEvents.receive())
                .isInstanceOf(VideoCaptureEvent.VideoSaved::class.java)
        }

    @Test
    fun startVideoRecording_onRecorded_resetsLockedRecording() = runCameraTest {
        val controller = createCaptureController()
        controller.setLockedRecording(true)

        controller.startVideoRecording()
        advanceUntilIdle()

        assertThat(trackedCaptureUiState.value.isRecordingLocked).isFalse()
        assertThat(captureEvents.receive())
            .isInstanceOf(VideoCaptureEvent.VideoSaved::class.java)
    }

    @Test
    fun startVideoRecording_onError_resetsLockedRecording() = runCameraTest {
        val expectedError = RuntimeException("Recording failed")
        testCameraSystem.videoRecordError = expectedError
        val controller = createCaptureController()
        controller.setLockedRecording(true)

        controller.startVideoRecording()
        advanceUntilIdle()

        assertThat(trackedCaptureUiState.value.isRecordingLocked).isFalse()
        assertThat(captureEvents.receive())
            .isInstanceOf(VideoCaptureEvent.VideoCaptureError::class.java)
    }

    @Test
    fun startVideoRecording_externalImageCaptureMode_resetsLockedRecording() = runCameraTest {
        val controller = createCaptureController(
            externalCaptureMode = ExternalCaptureMode.ImageCapture
        )
        controller.setLockedRecording(true)

        controller.startVideoRecording()
        advanceUntilIdle()

        assertThat(trackedCaptureUiState.value.isRecordingLocked).isFalse()
        assertThat(captureEvents.receive())
            .isEqualTo(VideoCaptureEvent.VideoCaptureExternalUnsupported)
    }

    @Test
    fun startVideoRecording_throwsIllegalStateException_resetsLockedRecording() = runCameraTest {
        testCameraSystem.startVideoRecordingException = IllegalStateException("Camera not bound")
        val controller = createCaptureController()
        controller.setLockedRecording(true)

        controller.startVideoRecording()
        advanceUntilIdle()

        assertThat(trackedCaptureUiState.value.isRecordingLocked).isFalse()
    }

    @Test
    fun stopVideoRecording_beforeStartCoroutineRuns_resetsLockedRecording() = runCameraTest {
        val controller = createCaptureController()
        controller.setLockedRecording(true)

        controller.startVideoRecording()
        controller.stopVideoRecording()
        advanceUntilIdle()

        assertThat(trackedCaptureUiState.value.isRecordingLocked).isFalse()
        assertThat(fakeCameraSystem.numVideoRecordingStarts).isEqualTo(0)
    }

    @Test
    fun stopVideoRecording_duringPreDispatchSuspension_resetsLockedRecording() = runCameraTest {
        testCameraSystem.suspendBeforeStartVideoRecording = CompletableDeferred()
        val controller = createCaptureController()
        controller.setLockedRecording(true)

        controller.startVideoRecording()
        runCurrent()
        assertThat(trackedCaptureUiState.value.isRecordingLocked).isTrue()

        controller.stopVideoRecording()
        advanceUntilIdle()

        assertThat(trackedCaptureUiState.value.isRecordingLocked).isFalse()
        assertThat(fakeCameraSystem.numVideoRecordingStarts).isEqualTo(0)
    }

    private fun runCameraTest(testBody: suspend TestScope.() -> Unit) = runTest(testDispatcher) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            fakeCameraSystem.initialize(DEFAULT_CAMERA_APP_SETTINGS) {}
            fakeCameraSystem.runCamera()
        }
        testBody()
    }
}

private class TestCameraSystem(private val delegate: FakeCameraSystem) :
    CameraSystem by delegate {
    var savedImageUri: Uri? = null
    var savedVideoUri: Uri = Uri.EMPTY
    var videoRecordError: Throwable? = null
    var deferVideoFinalize: Boolean = false
    var startVideoRecordingException: Throwable? = null
    var suspendBeforeStartVideoRecording: CompletableDeferred<Unit>? = null
    private var pendingVideoRecordCallback: ((OnVideoRecordEvent) -> Unit)? = null

    override suspend fun takePicture(
        contentResolver: ContentResolver,
        saveLocation: SaveLocation,
        location: android.location.Location?,
        onCaptureStarted: () -> Unit
    ): ImageCapture.OutputFileResults {
        val unused = delegate.takePicture(contentResolver, saveLocation, location, onCaptureStarted)
        return ImageCapture.OutputFileResults(savedImageUri)
    }

    override suspend fun startVideoRecording(
        saveLocation: SaveLocation,
        location: android.location.Location?,
        onVideoRecord: (OnVideoRecordEvent) -> Unit
    ) {
        suspendBeforeStartVideoRecording?.await()
        startVideoRecordingException?.let { throw it }
        delegate.startVideoRecording(saveLocation, location, onVideoRecord)
        if (deferVideoFinalize) {
            pendingVideoRecordCallback = onVideoRecord
            return
        }
        val error = videoRecordError
        if (error != null) {
            onVideoRecord(OnVideoRecordEvent.OnVideoRecordError(error))
        } else {
            onVideoRecord(OnVideoRecordEvent.OnVideoRecorded(savedVideoUri))
        }
    }

    fun completeDeferredVideoRecording(event: OnVideoRecordEvent) {
        val callback = checkNotNull(pendingVideoRecordCallback) {
            "No deferred video recording in progress"
        }
        pendingVideoRecordCallback = null
        callback(event)
    }
}

private class ThrowingLocationProvider : LocationProvider {
    override fun getCurrentLocation(): android.location.Location? =
        throw IllegalStateException("Location unavailable")

    override suspend fun runLocationUpdates() {}
}
