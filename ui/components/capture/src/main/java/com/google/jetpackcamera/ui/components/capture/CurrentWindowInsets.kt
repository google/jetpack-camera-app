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
package com.google.jetpackcamera.ui.components.capture

import android.content.Context
import android.content.res.Configuration
import android.graphics.Rect
import android.os.Build
import android.view.WindowManager
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.ViewCompat
import com.google.jetpackcamera.model.DeviceRotation

/**
 * The system bar and display cutout insets of the host window, consistent with the window's
 * current configuration and rotation.
 *
 * @property systemBarsIgnoringVisibility the system bar insets, ignoring their visibility.
 * @property navigationBarsIgnoringVisibility the navigation bar insets, ignoring their visibility.
 * @property statusBars the live visible status bar insets.
 * @property tappableElement the tappable element insets.
 * @property systemGestures the system gesture insets.
 * @property displayCutout the display cutout insets.
 * @property displayCutoutBoundingRects the bounding rectangles of the display cutout in window
 *   coordinates, or `null` if they are unavailable and should be read from the host view.
 */
@Immutable
internal data class CurrentWindowInsets(
    val systemBarsIgnoringVisibility: WindowInsets,
    val navigationBarsIgnoringVisibility: WindowInsets,
    val statusBars: WindowInsets,
    val tappableElement: WindowInsets,
    val systemGestures: WindowInsets,
    val displayCutout: WindowInsets,
    val displayCutoutBoundingRects: List<Rect>?
)

/**
 * Provides the [CurrentWindowInsets] of the compact counter-rotated capture layout, or `null`
 * outside of it.
 */
internal val LocalCurrentWindowInsets = compositionLocalOf<CurrentWindowInsets?> { null }

/**
 * Remembers the [CurrentWindowInsets] of the host window for the given [windowRotation].
 *
 * When the window rotates, it receives its new configuration and bounds one frame before its new
 * insets, so [WindowInsets] (and `View.getRootWindowInsets()`) still report the insets of the
 * previous rotation for the first frame laid out in the new rotation. Remapping those stale insets
 * with the new rotation shifts any content padded by them for that frame.
 *
 * On API 30+, the insets are instead read from [WindowManager.getCurrentWindowMetrics], which the
 * system computes for the window's current configuration. They are re-read whenever the
 * configuration, the window rotation, or the insets reported to the window change. When
 * `currentWindowMetrics` reports empty insets while the view reports non-empty insets (such as
 * synthetic insets dispatched in tests), or on older API levels, the insets reported to the window
 * are used as is.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun rememberCurrentWindowInsets(windowRotation: DeviceRotation): CurrentWindowInsets {
    val systemBarsIgnoringVisibility = WindowInsets.systemBarsIgnoringVisibility
    val navigationBarsIgnoringVisibility = WindowInsets.navigationBarsIgnoringVisibility
    val statusBars = WindowInsets.statusBars
    val tappableElement = WindowInsets.tappableElement
    val systemGestures = WindowInsets.systemGestures
    val displayCutout = WindowInsets.displayCutout

    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
        return remember(
            systemBarsIgnoringVisibility,
            navigationBarsIgnoringVisibility,
            statusBars,
            tappableElement,
            systemGestures,
            displayCutout
        ) {
            CurrentWindowInsets(
                systemBarsIgnoringVisibility = systemBarsIgnoringVisibility,
                navigationBarsIgnoringVisibility = navigationBarsIgnoringVisibility,
                statusBars = statusBars,
                tappableElement = tappableElement,
                systemGestures = systemGestures,
                displayCutout = displayCutout,
                displayCutoutBoundingRects = null
            )
        }
    }

    val context = LocalContext.current
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    // Reading the reported insets also refreshes the window metrics for inset changes that are not
    // accompanied by a configuration change, using primitive edge fingerprints to avoid allocations.
    val sysBarsEdges = systemBarsIgnoringVisibility.packEdges(density)
    val navBarsEdges = navigationBarsIgnoringVisibility.packEdges(density)
    val statusBarsEdges = statusBars.packEdges(density)
    val tappableEdges = tappableElement.packEdges(density)
    val gesturesEdges = systemGestures.packEdges(density)
    val cutoutEdges = displayCutout.packEdges(density)
    val hasReportedCutout = ViewCompat.getRootWindowInsets(view)
        ?.displayCutout?.boundingRects?.isNotEmpty() == true
    val hasAnyReportedInset = hasReportedCutout ||
        (
            sysBarsEdges or navBarsEdges or statusBarsEdges or
                tappableEdges or gesturesEdges or cutoutEdges
            ) != 0L

    val cache = remember(context, view, density) { CurrentWindowInsetsCache() }
    val cached = cache.result
    val matchesCache = cached != null &&
        cache.configuration == configuration &&
        cache.windowRotation == windowRotation &&
        cache.hasReportedCutout == hasReportedCutout &&
        cache.sysBarsEdges == sysBarsEdges &&
        cache.navBarsEdges == navBarsEdges &&
        cache.statusBarsEdges == statusBarsEdges &&
        cache.tappableEdges == tappableEdges &&
        cache.gesturesEdges == gesturesEdges &&
        cache.cutoutEdges == cutoutEdges

    val resolved = if (matchesCache) {
        cached
    } else {
        val metrics = context.currentWindowMetricsInsets()
        if (metrics == null || (hasAnyReportedInset && metrics.isAllZero(density))) {
            CurrentWindowInsets(
                systemBarsIgnoringVisibility = systemBarsIgnoringVisibility,
                navigationBarsIgnoringVisibility = navigationBarsIgnoringVisibility,
                statusBars = statusBars,
                tappableElement = tappableElement,
                systemGestures = systemGestures,
                displayCutout = displayCutout,
                displayCutoutBoundingRects = null
            )
        } else {
            metrics
        }
    }

    SideEffect {
        if (!matchesCache) {
            cache.configuration = configuration
            cache.windowRotation = windowRotation
            cache.hasReportedCutout = hasReportedCutout
            cache.sysBarsEdges = sysBarsEdges
            cache.navBarsEdges = navBarsEdges
            cache.statusBarsEdges = statusBarsEdges
            cache.tappableEdges = tappableEdges
            cache.gesturesEdges = gesturesEdges
            cache.cutoutEdges = cutoutEdges
            cache.result = resolved
        }
    }

    return resolved
}

private class CurrentWindowInsetsCache {
    var configuration: Configuration? = null
    var windowRotation: DeviceRotation? = null
    var hasReportedCutout: Boolean = false
    var sysBarsEdges: Long = 0L
    var navBarsEdges: Long = 0L
    var statusBarsEdges: Long = 0L
    var tappableEdges: Long = 0L
    var gesturesEdges: Long = 0L
    var cutoutEdges: Long = 0L
    var result: CurrentWindowInsets? = null
}

private fun CurrentWindowInsets.isAllZero(density: Density): Boolean {
    if (!displayCutoutBoundingRects.isNullOrEmpty()) return false
    return systemBarsIgnoringVisibility.packEdges(density) == 0L &&
        navigationBarsIgnoringVisibility.packEdges(density) == 0L &&
        statusBars.packEdges(density) == 0L &&
        tappableElement.packEdges(density) == 0L &&
        systemGestures.packEdges(density) == 0L &&
        displayCutout.packEdges(density) == 0L
}

private fun WindowInsets.packEdges(density: Density): Long {
    val left = getLeft(density, LayoutDirection.Ltr).coerceIn(0, 0xFFFF).toLong()
    val top = getTop(density).coerceIn(0, 0xFFFF).toLong()
    val right = getRight(density, LayoutDirection.Ltr).coerceIn(0, 0xFFFF).toLong()
    val bottom = getBottom(density).coerceIn(0, 0xFFFF).toLong()
    return (left shl 48) or (top shl 32) or (right shl 16) or bottom
}

@RequiresApi(Build.VERSION_CODES.R)
private fun Context.currentWindowMetricsInsets(): CurrentWindowInsets? {
    val windowManager = getSystemService(WindowManager::class.java) ?: return null
    val windowInsets = try {
        windowManager.currentWindowMetrics.windowInsets
    } catch (_: UnsupportedOperationException) {
        // Thrown when the context is not associated with a window.
        return null
    }
    return CurrentWindowInsets(
        systemBarsIgnoringVisibility = windowInsets.getInsetsIgnoringVisibility(
            android.view.WindowInsets.Type.systemBars()
        ).toWindowInsets(),
        navigationBarsIgnoringVisibility = windowInsets.getInsetsIgnoringVisibility(
            android.view.WindowInsets.Type.navigationBars()
        ).toWindowInsets(),
        statusBars = windowInsets.getInsets(
            android.view.WindowInsets.Type.statusBars()
        ).toWindowInsets(),
        tappableElement = windowInsets.getInsets(
            android.view.WindowInsets.Type.tappableElement()
        ).toWindowInsets(),
        systemGestures = windowInsets.getInsets(
            android.view.WindowInsets.Type.systemGestures()
        ).toWindowInsets(),
        displayCutout = windowInsets.getInsets(
            android.view.WindowInsets.Type.displayCutout()
        ).toWindowInsets(),
        displayCutoutBoundingRects = windowInsets.displayCutout?.boundingRects.orEmpty()
    )
}

@RequiresApi(Build.VERSION_CODES.Q)
private fun android.graphics.Insets.toWindowInsets(): WindowInsets =
    WindowInsets(left = left, top = top, right = right, bottom = bottom)
