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
package com.google.jetpackcamera.core.camera

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.core.camera.postprocess.VideoPostProcessor
import com.google.jetpackcamera.core.camera.postprocess.VideoPostProcessorFeatureKey
import java.io.File
import java.io.FileNotFoundException
import javax.inject.Provider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.Q])
class VideoPostProcessingTest {

    private lateinit var context: Context
    private lateinit var mediaStoreProvider: FakeVideoMediaContentProvider
    private lateinit var tempDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        tempDir = File(context.cacheDir, "video_post_processing_test_${System.nanoTime()}").apply {
            mkdirs()
        }
        mediaStoreProvider = FakeVideoMediaContentProvider(tempDir).apply {
            attachInfo(
                context,
                ProviderInfo().apply {
                    authority = MediaStore.AUTHORITY
                }
            )
        }
        ShadowContentResolver.registerProviderInternal(MediaStore.AUTHORITY, mediaStoreProvider)
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun createPendingMediaStoreVideo_insertsPendingRowAndOpensReadWriteFd() {
        val pending = createPendingMediaStoreVideo(
            contentResolver = context.contentResolver,
            displayName = "VID_TEST.mp4",
            relativePath = "Movies/Test"
        )
        pending.pfd.close()

        val values = mediaStoreProvider.valuesFor(pending.uri)
        assertThat(values).isNotNull()
        assertThat(values!!.getAsString(MediaStore.Video.Media.DISPLAY_NAME))
            .isEqualTo("VID_TEST.mp4")
        assertThat(values.getAsString(MediaStore.Video.Media.MIME_TYPE)).isEqualTo("video/mp4")
        assertThat(values.getAsString(MediaStore.Video.Media.RELATIVE_PATH))
            .isEqualTo("Movies/Test")
        assertThat(values.getAsInteger(MediaStore.Video.Media.IS_PENDING)).isEqualTo(1)
    }

    @Test
    fun createPendingMediaStoreVideo_whenOpenFdFails_deletesInsertedRow() {
        mediaStoreProvider.failOpenFile = true

        var thrown: Throwable? = null
        try {
            createPendingMediaStoreVideo(
                contentResolver = context.contentResolver,
                displayName = "VID_FAIL.mp4",
                relativePath = "Movies/Test"
            )
        } catch (e: Exception) {
            thrown = e
        }

        assertThat(thrown).isNotNull()
        assertThat(mediaStoreProvider.lastInsertedUri).isNotNull()
        assertThat(mediaStoreProvider.exists(mediaStoreProvider.lastInsertedUri!!)).isFalse()
    }

    @Test
    fun finalizeAndPostProcessVideo_runsProcessorsInOrderWhilePendingThenPublishes() = runTest {
        val pending = createPendingMediaStoreVideo(
            contentResolver = context.contentResolver,
            displayName = "VID_ORDER.mp4",
            relativePath = "Movies/Test"
        )
        pending.pfd.close()

        val observedOrder = mutableListOf<String>()
        val observedPendingStates = mutableListOf<Int?>()
        val observedUris = mutableListOf<Uri>()
        val processors = linkedMapOf<VideoPostProcessorFeatureKey, Provider<VideoPostProcessor>>(
            TestVideoFeatureKey("first") to Provider {
                FakeTestVideoPostProcessor { uri ->
                    observedOrder += "first"
                    observedUris += uri
                    observedPendingStates += mediaStoreProvider.isPending(uri)
                }
            },
            TestVideoFeatureKey("second") to Provider {
                FakeTestVideoPostProcessor { uri ->
                    observedOrder += "second"
                    observedUris += uri
                    observedPendingStates += mediaStoreProvider.isPending(uri)
                }
            }
        )
        val cameraState = MutableStateFlow(
            CameraState(
                isCameraRunning = true,
                videoRecordingState = VideoRecordingState.Finalizing(finalElapsedTimeNanos = 42L)
            )
        )
        val events = mutableListOf<OnVideoRecordEvent>()

        finalizeAndPostProcessVideo(
            context = context,
            cameraXOutputUri = Uri.EMPTY,
            target = VideoFinalizationTarget(
                fallbackUri = pending.uri,
                pendingMediaStoreUri = pending.uri
            ),
            videoPostProcessors = processors,
            ioContext = StandardTestDispatcher(testScheduler),
            finalElapsedTimeNanos = 42L,
            currentCameraState = cameraState,
            onVideoRecord = { events += it }
        )

        assertThat(observedOrder).containsExactly("first", "second").inOrder()
        assertThat(observedUris).containsExactly(pending.uri, pending.uri)
        assertThat(observedPendingStates).containsExactly(1, 1)
        assertThat(mediaStoreProvider.isPending(pending.uri)).isEqualTo(0)
        assertThat(cameraState.value.videoRecordingState)
            .isEqualTo(VideoRecordingState.Inactive(finalElapsedTimeNanos = 42L))
        assertThat(events).containsExactly(OnVideoRecordEvent.OnVideoRecorded(pending.uri))
    }

    @Test
    fun finalizeAndPostProcessVideo_whenCallingJobCancelled_completesUnderNonCancellable() =
        runTest {
            val pending = createPendingMediaStoreVideo(
                contentResolver = context.contentResolver,
                displayName = "VID_CANCEL.mp4",
                relativePath = "Movies/Test"
            )
            pending.pfd.close()

            val processorStarted = CompletableDeferred<Unit>()
            val allowProcessorFinish = CompletableDeferred<Unit>()
            var processorCompleted = false

            val processors = mapOf<VideoPostProcessorFeatureKey, Provider<VideoPostProcessor>>(
                TestVideoFeatureKey("slow") to Provider {
                    FakeTestVideoPostProcessor {
                        processorStarted.complete(Unit)
                        allowProcessorFinish.await()
                        processorCompleted = true
                    }
                }
            )
            val cameraState = MutableStateFlow(
                CameraState(
                    isCameraRunning = true,
                    videoRecordingState = VideoRecordingState.Finalizing(
                        finalElapsedTimeNanos = 99L
                    )
                )
            )
            val events = mutableListOf<OnVideoRecordEvent>()
            val ioDispatcher = StandardTestDispatcher(testScheduler)

            val job = launch {
                finalizeAndPostProcessVideo(
                    context = context,
                    cameraXOutputUri = Uri.EMPTY,
                    target = VideoFinalizationTarget(
                        fallbackUri = pending.uri,
                        pendingMediaStoreUri = pending.uri
                    ),
                    videoPostProcessors = processors,
                    ioContext = ioDispatcher,
                    finalElapsedTimeNanos = 99L,
                    currentCameraState = cameraState,
                    onVideoRecord = { events += it }
                )
            }

            advanceUntilIdle()
            processorStarted.await()

            job.cancel()
            allowProcessorFinish.complete(Unit)
            advanceUntilIdle()

            assertThat(processorCompleted).isTrue()
            assertThat(mediaStoreProvider.isPending(pending.uri)).isEqualTo(0)
            assertThat(cameraState.value.videoRecordingState)
                .isEqualTo(VideoRecordingState.Inactive(finalElapsedTimeNanos = 99L))
            assertThat(events).containsExactly(OnVideoRecordEvent.OnVideoRecorded(pending.uri))
        }

    @Test
    fun finalizeAndPostProcessVideo_whenProcessorThrows_stillPublishesAndReportsError() = runTest {
        val pending = createPendingMediaStoreVideo(
            contentResolver = context.contentResolver,
            displayName = "VID_ERROR.mp4",
            relativePath = "Movies/Test"
        )
        pending.pfd.close()

        val expectedError = IllegalStateException("post-process failed")
        val processors = mapOf<VideoPostProcessorFeatureKey, Provider<VideoPostProcessor>>(
            TestVideoFeatureKey("failing") to Provider {
                FakeTestVideoPostProcessor {
                    throw expectedError
                }
            }
        )
        val cameraState = MutableStateFlow(
            CameraState(
                isCameraRunning = true,
                videoRecordingState = VideoRecordingState.Finalizing(finalElapsedTimeNanos = 15L)
            )
        )
        val events = mutableListOf<OnVideoRecordEvent>()

        finalizeAndPostProcessVideo(
            context = context,
            cameraXOutputUri = Uri.EMPTY,
            target = VideoFinalizationTarget(
                fallbackUri = pending.uri,
                pendingMediaStoreUri = pending.uri
            ),
            videoPostProcessors = processors,
            ioContext = StandardTestDispatcher(testScheduler),
            finalElapsedTimeNanos = 15L,
            currentCameraState = cameraState,
            onVideoRecord = { events += it }
        )

        assertThat(mediaStoreProvider.isPending(pending.uri)).isEqualTo(0)
        assertThat(cameraState.value.videoRecordingState)
            .isEqualTo(VideoRecordingState.Inactive(finalElapsedTimeNanos = 15L))
        assertThat(events).containsExactly(OnVideoRecordEvent.OnVideoRecordError(expectedError))
    }

    @Test
    fun finalizeAndPostProcessVideo_explicitTempFallback_postProcessesCopiesAndDeletesTemp() =
        runTest {
            val targetUri = mediaStoreProvider.createTargetEntry("explicit_target.mp4")
            val tempFile = File(tempDir, "temp_recording.mp4").apply {
                writeText("raw-video")
            }
            var processedUri: Uri? = null
            val processors = mapOf<VideoPostProcessorFeatureKey, Provider<VideoPostProcessor>>(
                TestVideoFeatureKey("rewrite") to Provider {
                    FakeTestVideoPostProcessor { uri ->
                        processedUri = uri
                        File(uri.path!!).appendText("-processed")
                    }
                }
            )
            val cameraState = MutableStateFlow(
                CameraState(
                    isCameraRunning = true,
                    videoRecordingState = VideoRecordingState.Finalizing(finalElapsedTimeNanos = 7L)
                )
            )
            val events = mutableListOf<OnVideoRecordEvent>()

            finalizeAndPostProcessVideo(
                context = context,
                cameraXOutputUri = Uri.fromFile(tempFile),
                target = VideoFinalizationTarget(
                    fallbackUri = targetUri,
                    explicitTempFile = tempFile,
                    explicitCopyTargetUri = targetUri
                ),
                videoPostProcessors = processors,
                ioContext = StandardTestDispatcher(testScheduler),
                finalElapsedTimeNanos = 7L,
                currentCameraState = cameraState,
                onVideoRecord = { events += it }
            )

            assertThat(processedUri).isEqualTo(Uri.fromFile(tempFile))
            assertThat(mediaStoreProvider.readText(targetUri)).isEqualTo("raw-video-processed")
            assertThat(tempFile.exists()).isFalse()
            assertThat(cameraState.value.videoRecordingState)
                .isEqualTo(VideoRecordingState.Inactive(finalElapsedTimeNanos = 7L))
            assertThat(events).containsExactly(OnVideoRecordEvent.OnVideoRecorded(targetUri))
        }

    @Test
    fun finalizeAndPostProcessVideo_explicitTempFallback_onProcessorError_stillCopiesAndDeletes() =
        runTest {
            val targetUri = mediaStoreProvider.createTargetEntry("explicit_error_target.mp4")
            val tempFile = File(tempDir, "temp_error_recording.mp4").apply {
                writeText("raw-video")
            }
            val expectedError = RuntimeException("processor error")
            val processors = mapOf<VideoPostProcessorFeatureKey, Provider<VideoPostProcessor>>(
                TestVideoFeatureKey("failing") to Provider {
                    FakeTestVideoPostProcessor { throw expectedError }
                }
            )
            val cameraState = MutableStateFlow(
                CameraState(
                    isCameraRunning = true,
                    videoRecordingState = VideoRecordingState.Finalizing(finalElapsedTimeNanos = 8L)
                )
            )
            val events = mutableListOf<OnVideoRecordEvent>()

            finalizeAndPostProcessVideo(
                context = context,
                cameraXOutputUri = Uri.fromFile(tempFile),
                target = VideoFinalizationTarget(
                    fallbackUri = targetUri,
                    explicitTempFile = tempFile,
                    explicitCopyTargetUri = targetUri
                ),
                videoPostProcessors = processors,
                ioContext = StandardTestDispatcher(testScheduler),
                finalElapsedTimeNanos = 8L,
                currentCameraState = cameraState,
                onVideoRecord = { events += it }
            )

            assertThat(mediaStoreProvider.readText(targetUri)).isEqualTo("raw-video")
            assertThat(tempFile.exists()).isFalse()
            assertThat(cameraState.value.videoRecordingState)
                .isEqualTo(VideoRecordingState.Inactive(finalElapsedTimeNanos = 8L))
            assertThat(events).containsExactly(OnVideoRecordEvent.OnVideoRecordError(expectedError))
        }

    @Test
    fun cleanupFailedVideoRecording_deletesPendingRowAndTempFileAndReportsError() = runTest {
        val pending = createPendingMediaStoreVideo(
            contentResolver = context.contentResolver,
            displayName = "VID_CLEANUP.mp4",
            relativePath = "Movies/Test"
        )
        pending.pfd.close()
        val tempFile = File(tempDir, "failed_recording.mp4").apply {
            writeText("partial")
        }
        val expectedError = RuntimeException("recording failed")
        val cameraState = MutableStateFlow(
            CameraState(
                isCameraRunning = true,
                videoRecordingState = VideoRecordingState.Finalizing(finalElapsedTimeNanos = 5L)
            )
        )
        val events = mutableListOf<OnVideoRecordEvent>()

        cleanupFailedVideoRecording(
            context = context,
            target = VideoFinalizationTarget(
                fallbackUri = pending.uri,
                pendingMediaStoreUri = pending.uri,
                explicitTempFile = tempFile
            ),
            ioContext = StandardTestDispatcher(testScheduler),
            finalElapsedTimeNanos = 5L,
            error = expectedError,
            currentCameraState = cameraState,
            onVideoRecord = { events += it }
        )

        assertThat(mediaStoreProvider.exists(pending.uri)).isFalse()
        assertThat(tempFile.exists()).isFalse()
        assertThat(cameraState.value.videoRecordingState)
            .isEqualTo(VideoRecordingState.Inactive(finalElapsedTimeNanos = 5L))
        assertThat(events).containsExactly(OnVideoRecordEvent.OnVideoRecordError(expectedError))
    }

    @Test
    fun discardPreparedVideoRecording_closesFdAndDeletesPendingRowAndTempFile() = runTest {
        val pending = createPendingMediaStoreVideo(
            contentResolver = context.contentResolver,
            displayName = "VID_DISCARD.mp4",
            relativePath = "Movies/Test"
        )
        val tempFile = File(tempDir, "discarded_recording.mp4").apply {
            writeText("partial")
        }

        discardPreparedVideoRecording(
            context = context,
            fdToClose = pending.pfd,
            target = VideoFinalizationTarget(
                fallbackUri = pending.uri,
                pendingMediaStoreUri = pending.uri,
                explicitTempFile = tempFile
            ),
            ioContext = StandardTestDispatcher(testScheduler)
        )

        assertThat(pending.pfd.fileDescriptor.valid()).isFalse()
        assertThat(mediaStoreProvider.exists(pending.uri)).isFalse()
        assertThat(tempFile.exists()).isFalse()
    }

    @Test
    fun resolveVideoProcessingUri_and_resolveFinalVideoUri_preferExpectedUris() {
        val cameraXUri = Uri.parse("content://media/external/video/media/1")
        val fallbackUri = Uri.parse("content://media/external/video/media/2")
        val explicitTargetUri = Uri.parse("content://example.provider/video/3")
        val tempFile = File(tempDir, "temp.mp4")

        val fromCameraX = resolveVideoProcessingUri(
            cameraXOutputUri = cameraXUri,
            target = VideoFinalizationTarget(fallbackUri = fallbackUri)
        )
        assertThat(fromCameraX).isEqualTo(cameraXUri)

        val fromFallback = resolveVideoProcessingUri(
            cameraXOutputUri = Uri.EMPTY,
            target = VideoFinalizationTarget(fallbackUri = fallbackUri)
        )
        assertThat(fromFallback).isEqualTo(fallbackUri)
        assertThat(
            resolveFinalVideoUri(fromFallback, VideoFinalizationTarget(fallbackUri = fallbackUri))
        ).isEqualTo(fallbackUri)

        val tempTarget = VideoFinalizationTarget(
            fallbackUri = explicitTargetUri,
            explicitTempFile = tempFile,
            explicitCopyTargetUri = explicitTargetUri
        )
        val fromTemp = resolveVideoProcessingUri(cameraXOutputUri = Uri.EMPTY, target = tempTarget)
        assertThat(fromTemp).isEqualTo(Uri.fromFile(tempFile))
        assertThat(resolveFinalVideoUri(fromTemp, tempTarget)).isEqualTo(explicitTargetUri)
    }

    @Test
    fun cameraState_canStartCapture_isFalseWhileFinalizing() {
        val finalizingState = CameraState(
            isCameraRunning = true,
            videoRecordingState = VideoRecordingState.Finalizing(finalElapsedTimeNanos = 100L)
        )
        val inactiveState = CameraState(
            isCameraRunning = true,
            videoRecordingState = VideoRecordingState.Inactive(finalElapsedTimeNanos = 100L)
        )

        assertThat(finalizingState.canStartCapture).isFalse()
        assertThat(inactiveState.canStartCapture).isTrue()
    }
}

private data class TestVideoFeatureKey(val name: String) : VideoPostProcessorFeatureKey

private class FakeTestVideoPostProcessor(private val onPostProcess: suspend (Uri) -> Unit) :
    VideoPostProcessor {
    override suspend fun postProcessVideo(uri: Uri) {
        onPostProcess(uri)
    }
}

/**
 * In-memory and temp-file backed [ContentProvider] that models MediaStore video rows and
 * `IS_PENDING` updates for JVM unit tests.
 */
private class FakeVideoMediaContentProvider(private val storageDir: File) : ContentProvider() {
    private var nextId = 1
    private val rows = mutableMapOf<Uri, ContentValues>()
    private val files = mutableMapOf<Uri, File>()

    var failOpenFile: Boolean = false
    var lastInsertedUri: Uri? = null
        private set

    fun createTargetEntry(filename: String): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, filename)
        }
        return insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)!!
    }

    fun valuesFor(uri: Uri): ContentValues? = rows[uri]

    fun isPending(uri: Uri): Int? = rows[uri]?.getAsInteger(MediaStore.Video.Media.IS_PENDING)

    fun exists(uri: Uri): Boolean = rows.containsKey(uri)

    fun readText(uri: Uri): String = files.getValue(uri).readText()

    override fun onCreate(): Boolean = true

    override fun insert(uri: Uri, values: ContentValues?): Uri {
        val id = nextId++
        val insertedUri = Uri.withAppendedPath(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "$id")
        rows[insertedUri] = ContentValues(values ?: ContentValues())
        files[insertedUri] = File(storageDir, "media_$id.mp4").apply { createNewFile() }
        lastInsertedUri = insertedUri
        return insertedUri
    }

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int {
        val existing = rows[uri] ?: return 0
        if (values != null) {
            existing.putAll(values)
        }
        return 1
    }

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
        val removed = rows.remove(uri) != null
        files.remove(uri)?.delete()
        return if (removed) 1 else 0
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (failOpenFile) {
            throw FileNotFoundException("Simulated openFile failure for $uri")
        }
        val file = files[uri] ?: throw FileNotFoundException("Unknown URI: $uri")
        val modeBits = ParcelFileDescriptor.parseMode(mode)
        return ParcelFileDescriptor.open(file, modeBits)
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun getType(uri: Uri): String = "video/mp4"
}
