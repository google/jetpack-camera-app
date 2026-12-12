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
package com.google.jetpackcamera.core.buildinfo

import android.os.Build
import java.util.Locale

/**
 * Build information for the running app: the [BuildIdentity] supplied by the build system,
 * combined with values detected at runtime.
 *
 * @param cameraX the CameraX version included in the app, or `null` if it is unknown.
 * @param device the device the app is running on.
 */
data class BuildInfo(
    val identity: BuildIdentity,
    val cameraX: LibraryVersion?,
    val device: DeviceInfo
) {
    /** The canonical build ID derived from [identity], see [BuildInfoFormatter.canonicalId]. */
    val canonicalId: String = BuildInfoFormatter.canonicalId(identity)
}

/** Device and platform values that are relevant to camera bug reports. */
data class DeviceInfo(
    val manufacturer: String,
    val model: String,
    val device: String,
    val androidRelease: String,
    val sdkInt: Int,
    val securityPatch: String,
    val fingerprint: String
) {
    /** The manufacturer, model, and device name, for example "Google Pixel 9 Pro (caiman)". */
    val displayName: String
        get() {
            val maker = manufacturer.trim().replaceFirstChar { it.titlecase(Locale.ROOT) }
            val trimmedModel = model.trim()
            val name = if (maker.isNotEmpty() && trimmedModel.startsWith(
                    maker,
                    ignoreCase = true
                )
            ) {
                trimmedModel
            } else {
                listOf(maker, trimmedModel).filter { it.isNotEmpty() }.joinToString(" ")
            }
            return listOfNotNull(
                name.ifEmpty { null },
                device.trim().ifEmpty { null }?.let { "($it)" }
            ).joinToString(" ")
        }

    companion object {
        /** Returns the [DeviceInfo] for the device the app is running on. */
        fun current(): DeviceInfo = DeviceInfo(
            manufacturer = Build.MANUFACTURER.orEmpty(),
            model = Build.MODEL.orEmpty(),
            device = Build.DEVICE.orEmpty(),
            androidRelease = Build.VERSION.RELEASE.orEmpty(),
            sdkInt = Build.VERSION.SDK_INT,
            securityPatch = Build.VERSION.SECURITY_PATCH.orEmpty(),
            fingerprint = Build.FINGERPRINT.orEmpty()
        )
    }
}
