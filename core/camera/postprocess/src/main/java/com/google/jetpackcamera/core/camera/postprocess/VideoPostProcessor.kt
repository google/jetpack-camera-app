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
package com.google.jetpackcamera.core.camera.postprocess

import android.net.Uri

/**
 * An interface for performing post-processing on a recorded video.
 *
 * Each post-processor should be associated with a unique [VideoPostProcessorFeatureKey].
 */
interface VideoPostProcessor {
    /**
     * Performs a post-processing operation on the video located at [uri] after a recording has
     * been finalized and before the output is published to callers.
     *
     * Callers invoke this on an I/O dispatcher so implementations may perform file or MediaStore
     * operations without blocking the main thread. For default MediaStore saves on Android 10+,
     * the entry remains marked pending (`IS_PENDING = 1`) until post-processing completes.
     *
     * @param uri The [Uri] of the finalized video that needs to be processed.
     */
    suspend fun postProcessVideo(uri: Uri)
}
