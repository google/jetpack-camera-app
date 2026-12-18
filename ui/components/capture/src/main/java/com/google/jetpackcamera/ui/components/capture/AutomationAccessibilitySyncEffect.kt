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

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalView

private class InitialCompositionTracker(var hasComposed: Boolean = false)

/**
 * Notifies the host [android.view.ViewParent] of an accessibility subtree change whenever any of
 * [keys] change while an instrumentation automation client (such as UIAutomator) is attached
 * without an enabled accessibility service.
 *
 * Compose's accessibility delegate suppresses accessibility events when
 * [AccessibilityManager.isEnabled] is `true` but no accessibility services are enabled. During
 * in-hierarchy modal transitions (which do not open or close a separate Android window), that can
 * leave UIAutomator's `AccessibilityCache` serving stale virtual nodes. Dispatching a View-level
 * [AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE] after the next frame commits invalidates the
 * cached subtree without interfering with active screen readers.
 *
 * @param keys State values whose transitions invalidate the accessibility subtree cache.
 */
@Composable
internal fun AutomationAccessibilitySyncEffect(vararg keys: Any?) {
    val view = LocalView.current
    val tracker = remember { InitialCompositionTracker() }
    LaunchedEffect(*keys) {
        if (!tracker.hasComposed) {
            tracker.hasComposed = true
            return@LaunchedEffect
        }
        withFrameNanos { }
        notifyAutomationAccessibilitySubtreeChanged(view)
    }
}

/**
 * Requests a View-level [AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE] notification for [view]
 * when accessibility is enabled exclusively by a non-service automation client.
 */
@VisibleForTesting
internal fun notifyAutomationAccessibilitySubtreeChanged(view: View) {
    if (!view.isAttachedToWindow) return
    val accessibilityManager =
        view.context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            ?: return
    if (!isAutomationOnlyAccessibilityActive(accessibilityManager)) return
    view.parent?.notifySubtreeAccessibilityStateChanged(
        view,
        view,
        AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE
    )
}

/**
 * Returns `true` when Android accessibility is active without any enabled accessibility services
 * (for example, when UIAutomator is connected during instrumentation or UI automation testing).
 */
@VisibleForTesting
internal fun isAutomationOnlyAccessibilityActive(
    accessibilityManager: AccessibilityManager
): Boolean = accessibilityManager.isEnabled &&
    accessibilityManager
        .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        .isEmpty()
