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
import android.os.Looper
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows

@RunWith(RobolectricTestRunner::class)
class AutomationAccessibilitySyncEffectTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var accessibilityManager: AccessibilityManager

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        accessibilityManager =
            context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
    }

    @After
    fun tearDown() {
        val shadow = Shadows.shadowOf(accessibilityManager)
        shadow.setEnabled(false)
        shadow.setEnabledAccessibilityServiceList(emptyList())
    }

    @Test
    fun notifyAutomationAccessibilitySubtreeChanged_whenEnabledWithoutServices_notifiesParent() {
        val shadow = Shadows.shadowOf(accessibilityManager)
        shadow.setEnabled(true)
        shadow.setEnabledAccessibilityServiceList(emptyList())

        val (parent, child) = createAttachedViewHierarchy()

        notifyAutomationAccessibilitySubtreeChanged(child)

        assertThat(parent.notifications).containsExactly(
            SubtreeNotification(
                child = child,
                source = child,
                changeType = AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE
            )
        )
    }

    @Test
    fun notifyAutomationAccessibilitySubtreeChanged_whenAccessibilityDisabled_doesNotNotify() {
        val shadow = Shadows.shadowOf(accessibilityManager)
        shadow.setEnabled(false)
        shadow.setEnabledAccessibilityServiceList(emptyList())

        val (parent, child) = createAttachedViewHierarchy()

        notifyAutomationAccessibilitySubtreeChanged(child)

        assertThat(parent.notifications).isEmpty()
    }

    @Test
    fun notifyAutomationAccessibilitySubtreeChanged_whenAccessibilityServiceActive_doesNotNotify() {
        val shadow = Shadows.shadowOf(accessibilityManager)
        shadow.setEnabled(true)
        shadow.setEnabledAccessibilityServiceList(listOf(AccessibilityServiceInfo()))

        val (parent, child) = createAttachedViewHierarchy()

        notifyAutomationAccessibilitySubtreeChanged(child)

        assertThat(parent.notifications).isEmpty()
    }

    @Test
    fun notifyAutomationAccessibilitySubtreeChanged_whenDetached_doesNotNotify() {
        val shadow = Shadows.shadowOf(accessibilityManager)
        shadow.setEnabled(true)
        shadow.setEnabledAccessibilityServiceList(emptyList())

        val context = ApplicationProvider.getApplicationContext<Context>()
        val parent = RecordingAccessibilityParent(context)
        val child = View(context)
        parent.addView(child)

        notifyAutomationAccessibilitySubtreeChanged(child)

        assertThat(parent.notifications).isEmpty()
    }

    @Test
    fun automationAccessibilitySyncEffect_notifiesOnlyAfterKeyTransitions() {
        val shadow = Shadows.shadowOf(accessibilityManager)
        shadow.setEnabled(true)
        shadow.setEnabledAccessibilityServiceList(emptyList())

        val (parent, child) = createAttachedViewHierarchy()
        var isModalOpen by mutableStateOf(false)
        var unrelatedTick by mutableStateOf(0)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalView provides child) {
                // Read unrelated state to verify recomposing without a key change is a no-op.
                unrelatedTick.let { AutomationAccessibilitySyncEffect(isModalOpen) }
            }
        }
        composeTestRule.waitForIdle()
        assertThat(parent.notifications).isEmpty()

        composeTestRule.runOnIdle { unrelatedTick++ }
        composeTestRule.waitForIdle()
        assertThat(parent.notifications).isEmpty()

        composeTestRule.runOnIdle { isModalOpen = true }
        composeTestRule.waitForIdle()
        assertThat(parent.notifications).hasSize(1)
        assertThat(parent.notifications.last().changeType)
            .isEqualTo(AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE)

        composeTestRule.runOnIdle { isModalOpen = false }
        composeTestRule.waitForIdle()
        assertThat(parent.notifications).hasSize(2)
        assertThat(parent.notifications.last().changeType)
            .isEqualTo(AccessibilityEvent.CONTENT_CHANGE_TYPE_SUBTREE)
    }

    private fun createAttachedViewHierarchy(): Pair<RecordingAccessibilityParent, View> {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val parent = RecordingAccessibilityParent(activity)
        val child = View(activity)
        parent.addView(child)
        activity.setContentView(parent)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        // Clear any initial layout/attach subtree notifications emitted by Activity.setContentView.
        parent.notifications.clear()
        return parent to child
    }

    private data class SubtreeNotification(
        val child: View,
        val source: View,
        val changeType: Int
    )

    private class RecordingAccessibilityParent(context: Context) : FrameLayout(context) {
        val notifications = mutableListOf<SubtreeNotification>()

        override fun notifySubtreeAccessibilityStateChanged(
            child: View,
            source: View,
            changeType: Int
        ) {
            notifications.add(SubtreeNotification(child, source, changeType))
        }
    }
}
