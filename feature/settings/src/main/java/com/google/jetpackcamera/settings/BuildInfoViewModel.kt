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
package com.google.jetpackcamera.settings

import androidx.lifecycle.ViewModel
import com.google.jetpackcamera.core.buildinfo.BuildInfo
import com.google.jetpackcamera.core.buildinfo.BuildInfoRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** Provides the [BuildInfo] shown in the About section and on the build information page. */
@HiltViewModel
class BuildInfoViewModel @Inject constructor(
    buildInfoRepository: BuildInfoRepository
) : ViewModel() {
    /** The build information of the running app. */
    val buildInfo: BuildInfo = buildInfoRepository.buildInfo
}
