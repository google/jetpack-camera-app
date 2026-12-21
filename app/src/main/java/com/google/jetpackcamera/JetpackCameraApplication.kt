/*
 * Copyright (C) 2023 The Android Open Source Project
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
package com.google.jetpackcamera

import android.app.Application
import android.util.Log
import com.google.jetpackcamera.core.buildinfo.BuildInfoRepository
import com.google.jetpackcamera.di.DefaultCoroutineScope
import com.google.jetpackcamera.di.IODispatcher
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private const val TAG = "JetpackCameraApplication"

/**
 * [Application] class for JetpackCameraApp.
 */
@HiltAndroidApp
class JetpackCameraApplication : Application() {
    /** Provides the build information that is logged at startup. */
    @Inject
    lateinit var buildInfoRepository: BuildInfoRepository

    /** Runs app-lifetime background work, such as logging the build information. */
    @Inject
    @DefaultCoroutineScope
    lateinit var appScope: CoroutineScope

    /** Dispatcher for the blocking reads that assemble the build information. */
    @Inject
    @IODispatcher
    lateinit var ioDispatcher: CoroutineDispatcher

    override fun onCreate() {
        super.onCreate()
        // Record the build in logs and bug reports, off the main thread.
        appScope.launch(ioDispatcher) {
            // The build information only helps diagnose issues, so failing to assemble it must not
            // crash the app.
            try {
                buildInfoRepository.logBuildInfo()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Unable to log the build information", e)
            }
        }
    }
}
