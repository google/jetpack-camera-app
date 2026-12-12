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

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * Publishes the progress of a single still capture to [CameraState.stillCaptureProgress].
 *
 * Create one publisher per capture, forward the capture's callbacks to [onCaptureStarted] and
 * [onCaptureProcessProgressed], and call [clear] when the capture ends. The publisher only clears
 * or updates progress that it published itself, so a capture that ends after the next capture has
 * started does not clear the next capture's progress.
 *
 * This class is not thread-safe: call all of its functions from the same thread. CameraX calls
 * `onCaptureStarted` on the main thread, and delivers the other callbacks of a suspending capture
 * on the dispatcher of the coroutine that takes the picture. To meet this requirement, take the
 * picture and call [clear] on the main thread.
 *
 * @param cameraState The camera state to publish to.
 * @param captureLatencyMillis Returns the camera's current estimate of how long capturing frames
 * takes, or `null` if the camera does not report one. Read when the capture starts.
 * @param uptimeMillis Returns the current [SystemClock.uptimeMillis] time.
 */
internal class StillCaptureProgressPublisher(
    private val cameraState: MutableStateFlow<CameraState>,
    private val captureLatencyMillis: () -> Long?,
    private val uptimeMillis: () -> Long = SystemClock::uptimeMillis
) {
    /** The progress that this publisher last published, or `null` if it has not published any. */
    private var published: StillCaptureProgress? = null

    /** Whether [clear] has been called. A cleared publisher ignores the capture's callbacks. */
    private var isCleared = false

    /**
     * Publishes that the camera started capturing frames for this capture.
     *
     * Some cameras report processing progress before the capture starts; that progress is kept.
     */
    fun onCaptureStarted() {
        if (isCleared) return
        publish(
            StillCaptureProgress(
                startedAtUptimeMillis = uptimeMillis(),
                captureLatencyMillis = captureLatencyMillis()?.takeIf { it > 0 },
                processProgressPercent = published?.processProgressPercent
            )
        )
    }

    /**
     * Publishes the processing progress of this capture, from 0 to 100. Progress never decreases,
     * so a value that is not higher than the last one published is ignored.
     */
    fun onCaptureProcessProgressed(percent: Int) {
        if (isCleared) return
        val clampedPercent = percent.coerceIn(0, 100)
        val lastPercent = published?.processProgressPercent
        if (lastPercent != null && clampedPercent <= lastPercent) return
        val base = published ?: StillCaptureProgress(startedAtUptimeMillis = uptimeMillis())
        publish(base.copy(processProgressPercent = clampedPercent))
    }

    /**
     * Clears the progress of this capture, if it is still the published progress. Callbacks that
     * arrive after this call are ignored.
     */
    fun clear() {
        if (isCleared) return
        isCleared = true
        val previous = published ?: return
        published = null
        cameraState.update { old ->
            if (old.stillCaptureProgress == previous) {
                old.copy(stillCaptureProgress = null)
            } else {
                old
            }
        }
    }

    private fun publish(progress: StillCaptureProgress) {
        val previous = published
        published = progress
        cameraState.update { old ->
            // Another capture has replaced this capture's progress; leave it in place.
            if (previous != null && old.stillCaptureProgress != previous) {
                old
            } else {
                old.copy(stillCaptureProgress = progress)
            }
        }
    }
}
