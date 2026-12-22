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
package com.google.jetpackcamera.core.common

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.os.Build
import android.view.Display
import android.view.Surface
import android.view.WindowManager
import androidx.core.content.ContextCompat

/**
 * Returns the [Activity] this [Context] belongs to by unwrapping any [ContextWrapper] layers (such
 * as `ContextThemeWrapper` or Hilt's component wrappers), or `null` if it isn't backed by an
 * [Activity].
 */
fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

/**
 * Resolves whether a physical display's natural orientation ([Surface.ROTATION_0]) is landscape
 * based on its current [surfaceRotation] and active pixel dimensions
 * ([displayWidth] x [displayHeight]).
 */
fun isNaturalLandscapeDisplay(
    surfaceRotation: Int,
    displayWidth: Int,
    displayHeight: Int
): Boolean = if (
    surfaceRotation == Surface.ROTATION_0 ||
    surfaceRotation == Surface.ROTATION_180
) {
    displayWidth > displayHeight
} else {
    displayHeight > displayWidth
}

/**
 * Returns whether the physical display associated with this [Context] (or [display] when provided)
 * has a natural landscape orientation (`displayWidth > displayHeight` at [Surface.ROTATION_0]).
 *
 * Falls back from [WindowManager.getMaximumWindowMetrics] (API 30+) to `resources.displayMetrics`
 * and finally [configuration]'s `screenWidthDp` / `screenHeightDp` when dimensions are zero or
 * unavailable.
 */
fun Context.isNaturalLandscapeDisplay(
    display: Display? = null,
    configuration: Configuration = resources.configuration
): Boolean {
    val surfaceRotation = runCatching {
        (display ?: ContextCompat.getDisplayOrDefault(this)).rotation
    }.getOrDefault(Surface.ROTATION_0)
    val maxBounds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        runCatching {
            getSystemService(WindowManager::class.java)?.maximumWindowMetrics?.bounds
        }.getOrNull()
    } else {
        null
    }
    val displayMetrics = resources.displayMetrics
    val (displayWidth, displayHeight) = when {
        maxBounds != null && maxBounds.width() > 0 && maxBounds.height() > 0 -> {
            maxBounds.width() to maxBounds.height()
        }

        displayMetrics.widthPixels > 0 && displayMetrics.heightPixels > 0 -> {
            displayMetrics.widthPixels to displayMetrics.heightPixels
        }

        else -> {
            configuration.screenWidthDp to configuration.screenHeightDp
        }
    }
    return isNaturalLandscapeDisplay(
        surfaceRotation = surfaceRotation,
        displayWidth = displayWidth,
        displayHeight = displayHeight
    )
}
