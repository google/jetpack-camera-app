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

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.camera.video.PendingRecording
import com.google.jetpackcamera.core.camera.postprocess.VideoPostProcessor
import com.google.jetpackcamera.core.camera.postprocess.VideoPostProcessorFeatureKey
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import javax.inject.Provider
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

private const val TAG = "VideoPostProcessing"

/**
 * Describes the post-finalization publication, fallback URI, and cleanup state for a video
 * recording once CameraX emits `VideoRecordEvent.Finalize`.
 */
internal data class VideoFinalizationTarget(
    val fallbackUri: Uri? = null,
    val pendingMediaStoreUri: Uri? = null,
    val explicitTempFile: File? = null,
    val explicitCopyTargetUri: Uri? = null
) {
    /**
     * Whether finalizing this recording requires asynchronous I/O work even when no
     * [VideoPostProcessor] is registered (for example, publishing a pending MediaStore row or
     * copying a temporary recording to an explicit output URI).
     */
    val requiresPostFinalization: Boolean
        get() = pendingMediaStoreUri != null || explicitTempFile != null
}

/**
 * Bundles a prepared CameraX [PendingRecording] with the file descriptor to close after starting
 * and the [VideoFinalizationTarget] used when recording finishes or fails.
 */
internal data class PreparedVideoRecording(
    val pendingRecording: PendingRecording,
    val fdToCloseOnStart: ParcelFileDescriptor? = null,
    val finalizationTarget: VideoFinalizationTarget = VideoFinalizationTarget()
)

/**
 * Holds a newly inserted `IS_PENDING = 1` MediaStore video row and its open read-write file
 * descriptor.
 */
internal data class PendingMediaStoreVideo(val uri: Uri, val pfd: ParcelFileDescriptor)

/**
 * Inserts a new `MediaStore.Video.Media` row marked `IS_PENDING = 1` and opens a read-write
 * [ParcelFileDescriptor] for it. If opening the file descriptor fails, the inserted row is deleted
 * before rethrowing.
 */
@RequiresApi(Build.VERSION_CODES.Q)
internal fun createPendingMediaStoreVideo(
    contentResolver: ContentResolver,
    displayName: String,
    relativePath: String
): PendingMediaStoreVideo {
    val contentValues = ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        put(MediaStore.Video.Media.RELATIVE_PATH, relativePath)
        put(MediaStore.Video.Media.IS_PENDING, 1)
    }
    val uri = contentResolver.insert(
        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
        contentValues
    ) ?: throw IOException("Failed to insert pending MediaStore video entry for $displayName")

    return try {
        val pfd = contentResolver.openFileDescriptor(uri, "rw")
            ?: throw IOException("Failed to open read-write file descriptor for $uri")
        PendingMediaStoreVideo(uri = uri, pfd = pfd)
    } catch (e: Exception) {
        deletePendingMediaStoreVideo(contentResolver, uri)
        throw e
    }
}

/**
 * Marks a previously pending MediaStore video entry as published (`IS_PENDING = 0`).
 */
@RequiresApi(Build.VERSION_CODES.Q)
internal fun publishPendingMediaStoreVideo(contentResolver: ContentResolver, uri: Uri) {
    val values = ContentValues().apply {
        put(MediaStore.Video.Media.IS_PENDING, 0)
    }
    contentResolver.update(uri, values, null, null)
}

/**
 * Best-effort deletion of a pending MediaStore video row that failed before completion.
 */
internal fun deletePendingMediaStoreVideo(contentResolver: ContentResolver, uri: Uri) {
    try {
        contentResolver.delete(uri, null, null)
    } catch (e: Exception) {
        Log.w(TAG, "Failed to delete pending MediaStore video $uri", e)
    }
}

/**
 * Streams [sourceFile] into [targetUri] via [contentResolver].
 */
internal fun copyFileToOutputUri(
    contentResolver: ContentResolver,
    sourceFile: File,
    targetUri: Uri
) {
    val outputStream = contentResolver.openOutputStream(targetUri)
        ?: throw IOException("Failed to open output stream for $targetUri")
    outputStream.use { out ->
        FileInputStream(sourceFile).use { input ->
            input.copyTo(out)
        }
    }
}

/**
 * Runs registered [videoPostProcessors], publishes any pending MediaStore entry or explicit-URI
 * temp copy, resets [currentCameraState] to [VideoRecordingState.Inactive], and delivers the final
 * [OnVideoRecordEvent].
 *
 * Runs inside [NonCancellable] on [ioContext] so a session restart or UI lifecycle change cannot
 * interrupt an in-place video rewrite mid-flight.
 */
internal suspend fun finalizeAndPostProcessVideo(
    context: Context,
    cameraXOutputUri: Uri,
    target: VideoFinalizationTarget,
    videoPostProcessors: Map<VideoPostProcessorFeatureKey, Provider<VideoPostProcessor>>,
    ioContext: CoroutineContext,
    finalElapsedTimeNanos: Long,
    currentCameraState: MutableStateFlow<CameraState>,
    onVideoRecord: (OnVideoRecordEvent) -> Unit
) {
    val processingUri = resolveVideoProcessingUri(cameraXOutputUri, target)
    var failure: Throwable? = null

    withContext(NonCancellable) {
        withContext(ioContext.minusKey(Job)) {
            if (processingUri != Uri.EMPTY) {
                try {
                    for ((key, value) in videoPostProcessors) {
                        value.get().postProcessVideo(processingUri)
                        Log.d(TAG, "Post processed video with $key")
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Video post-processing failed", e)
                    failure = e
                }
            }

            // Publish even if a post-processor threw so the recorded video is not orphaned as
            // IS_PENDING = 1 or stranded in a temporary cache file.
            try {
                if (target.pendingMediaStoreUri != null &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                ) {
                    publishPendingMediaStoreVideo(
                        context.contentResolver,
                        target.pendingMediaStoreUri
                    )
                }
                if (target.explicitTempFile != null && target.explicitCopyTargetUri != null) {
                    try {
                        copyFileToOutputUri(
                            context.contentResolver,
                            target.explicitTempFile,
                            target.explicitCopyTargetUri
                        )
                    } finally {
                        if (!target.explicitTempFile.delete()) {
                            Log.w(
                                TAG,
                                "Failed to delete temporary video file ${target.explicitTempFile}"
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to publish finalized video", e)
                if (failure == null) {
                    failure = e
                }
            }
        }

        val finalUri = resolveFinalVideoUri(processingUri, target)
        currentCameraState.update { old ->
            old.copy(
                videoRecordingState = VideoRecordingState.Inactive(
                    finalElapsedTimeNanos = finalElapsedTimeNanos
                )
            )
        }

        val error = failure
        if (error != null) {
            onVideoRecord(OnVideoRecordEvent.OnVideoRecordError(error))
        } else {
            onVideoRecord(OnVideoRecordEvent.OnVideoRecorded(finalUri))
        }
    }
}

/**
 * Closes [fdToClose] and deletes any pending MediaStore entry or temporary cache file in [target]
 * when a prepared recording is discarded before starting (for example, due to coroutine
 * cancellation).
 */
internal suspend fun discardPreparedVideoRecording(
    context: Context,
    fdToClose: ParcelFileDescriptor?,
    target: VideoFinalizationTarget,
    ioContext: CoroutineContext
) {
    withContext(ioContext.minusKey(Job) + NonCancellable) {
        try {
            fdToClose?.close()
        } catch (e: IOException) {
            Log.w(TAG, "Failed to close discarded recording ParcelFileDescriptor", e)
        }
        target.pendingMediaStoreUri?.let {
            deletePendingMediaStoreVideo(context.contentResolver, it)
        }
        target.explicitTempFile?.let { tempFile ->
            if (tempFile.exists() && !tempFile.delete()) {
                Log.w(TAG, "Failed to delete discarded temporary video file $tempFile")
            }
        }
    }
}

/**
 * Cleans up any pending MediaStore entry or temporary cache file when a video recording fails
 * before producing a valid output, then transitions [currentCameraState] back to
 * [VideoRecordingState.Inactive] and reports [error].
 */
internal suspend fun cleanupFailedVideoRecording(
    context: Context,
    target: VideoFinalizationTarget,
    ioContext: CoroutineContext,
    finalElapsedTimeNanos: Long,
    error: Throwable,
    currentCameraState: MutableStateFlow<CameraState>,
    onVideoRecord: (OnVideoRecordEvent) -> Unit
) {
    withContext(NonCancellable) {
        withContext(ioContext.minusKey(Job)) {
            target.pendingMediaStoreUri?.let {
                deletePendingMediaStoreVideo(context.contentResolver, it)
            }
            target.explicitTempFile?.let { tempFile ->
                if (tempFile.exists() && !tempFile.delete()) {
                    Log.w(TAG, "Failed to delete temporary video file $tempFile")
                }
            }
        }
        currentCameraState.update { old ->
            old.copy(
                videoRecordingState = VideoRecordingState.Inactive(
                    finalElapsedTimeNanos = finalElapsedTimeNanos
                )
            )
        }
        onVideoRecord(OnVideoRecordEvent.OnVideoRecordError(error))
    }
}

/**
 * Resolves the [Uri] that [VideoPostProcessor] implementations should read and modify.
 *
 * Prefers a local cache temp file when recording fell back from a write-only explicit URI, then
 * falls back to CameraX's output URI or [VideoFinalizationTarget.fallbackUri] when
 * `FileDescriptorOutputOptions` causes CameraX to emit [Uri.EMPTY].
 */
internal fun resolveVideoProcessingUri(
    cameraXOutputUri: Uri,
    target: VideoFinalizationTarget
): Uri = when {
    target.explicitTempFile != null -> Uri.fromFile(target.explicitTempFile)
    cameraXOutputUri != Uri.EMPTY -> cameraXOutputUri
    target.fallbackUri != null -> target.fallbackUri
    else -> Uri.EMPTY
}

/**
 * Resolves the public output [Uri] to deliver in [OnVideoRecordEvent.OnVideoRecorded] once
 * post-processing and publication have completed.
 */
internal fun resolveFinalVideoUri(processingUri: Uri, target: VideoFinalizationTarget): Uri =
    target.explicitCopyTargetUri
        ?: target.pendingMediaStoreUri
        ?: processingUri
