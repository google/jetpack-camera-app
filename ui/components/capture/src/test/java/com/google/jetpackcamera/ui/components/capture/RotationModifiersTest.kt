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

import android.app.Activity
import android.content.res.Configuration
import android.view.Display
import android.view.Surface
import android.view.Window
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.model.DeviceRotation
import java.lang.reflect.Proxy
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDisplay
import org.robolectric.shadows.ShadowDisplayManager

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w1000dp-h1000dp-mdpi")
class RotationModifiersTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun rememberGravityRotationState_usesShortestPathAcrossZeroAnd270Boundary() {
        var deviceRotation by mutableStateOf(DeviceRotation.Natural)
        var currentDegrees = 0f

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                val state = rememberGravityRotationState(
                    deviceRotation = deviceRotation,
                    windowRotation = DeviceRotation.Natural
                )
                currentDegrees = state.value
            }
        }

        assertThat(currentDegrees).isEqualTo(0f)

        // Tilting 90° CW (Dev 90°, Win 0°) -> target 270°, shortest path from 0° is -90°
        deviceRotation = DeviceRotation.Rotated90
        composeTestRule.waitForIdle()
        assertThat(currentDegrees).isEqualTo(-90f)

        // Returning to Natural (Dev 0°, Win 0°) -> shortest path from -90° back to 0° is 0°
        deviceRotation = DeviceRotation.Natural
        composeTestRule.waitForIdle()
        assertThat(currentDegrees).isEqualTo(0f)

        // Tilting 90° CCW (Dev 270°, Win 0°) -> target 90°, shortest path from 0° is +90°
        deviceRotation = DeviceRotation.Rotated270
        composeTestRule.waitForIdle()
        assertThat(currentDegrees).isEqualTo(90f)
    }

    @Test
    fun rememberGravityRotationState_maintainsPreviousGravityAt180AndRoutesThroughUprightZero() {
        var deviceRotation by mutableStateOf(DeviceRotation.Natural)
        var currentDegrees = 0f

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides true) {
                val state = rememberGravityRotationState(
                    deviceRotation = deviceRotation,
                    windowRotation = DeviceRotation.Natural
                )
                currentDegrees = state.value
            }
        }
        composeTestRule.waitForIdle()
        assertThat(currentDegrees).isEqualTo(0f)

        // Direct 0° -> 180° stays at previous gravity (0°).
        deviceRotation = DeviceRotation.Rotated180
        composeTestRule.waitForIdle()
        assertThat(currentDegrees).isEqualTo(0f)

        // 0° -> Rotated90 (-90°) -> Rotated180 holds -90° instead of snapping back to 0°.
        deviceRotation = DeviceRotation.Rotated90
        composeTestRule.waitForIdle()
        assertThat(currentDegrees).isEqualTo(-90f)

        deviceRotation = DeviceRotation.Rotated180
        composeTestRule.waitForIdle()
        assertThat(currentDegrees).isEqualTo(-90f)

        // Continuing from Rotated180 to Rotated270 (+90°) sweeps +180° through 0° upright to +90°.
        deviceRotation = DeviceRotation.Rotated270
        composeTestRule.waitForIdle()
        assertThat(currentDegrees).isEqualTo(90f)

        // Re-entering Rotated180 from Rotated270 holds +90°; continuing to Rotated90 sweeps -180°
        // back through 0° upright to -90°.
        deviceRotation = DeviceRotation.Rotated180
        composeTestRule.waitForIdle()
        assertThat(currentDegrees).isEqualTo(90f)

        deviceRotation = DeviceRotation.Rotated90
        composeTestRule.waitForIdle()
        assertThat(currentDegrees).isEqualTo(-90f)
    }

    @Test
    fun rememberGravityRotationState_animatesQuarterTurnsByDefaultAndSnapsOn180Flip() {
        var deviceRotation by mutableStateOf(DeviceRotation.Natural)
        var animateQuarterTurns by mutableStateOf(true)
        var currentDegrees = 0f

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDisableAnimations provides false) {
                val state = if (animateQuarterTurns) {
                    rememberGravityRotationState(
                        deviceRotation = deviceRotation,
                        windowRotation = DeviceRotation.Natural
                    )
                } else {
                    rememberGravityRotationState(
                        deviceRotation = deviceRotation,
                        windowRotation = DeviceRotation.Natural,
                        animateQuarterTurns = false
                    )
                }
                currentDegrees = state.value
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.autoAdvance = false
        try {
            // Default (animateQuarterTurns = true): 0° -> 90° animates across frames over 250ms
            deviceRotation = DeviceRotation.Rotated270
            Snapshot.sendApplyNotifications()
            composeTestRule.mainClock.advanceTimeBy(125L)
            assertThat(currentDegrees).isGreaterThan(0f)
            assertThat(currentDegrees).isLessThan(90f)
            composeTestRule.mainClock.advanceTimeBy(250L)
            assertThat(currentDegrees).isEqualTo(90f)

            // 180° flip from 90° CCW (gravity +90°) to 90° CW (gravity -90°/270°) snaps immediately
            deviceRotation = DeviceRotation.Rotated90
            Snapshot.sendApplyNotifications()
            composeTestRule.mainClock.advanceTimeBy(32L)
            assertThat(((currentDegrees % 360f) + 360f) % 360f).isEqualTo(270f)

            // With animateQuarterTurns = false: 90° turn back to 0° snaps immediately
            animateQuarterTurns = false
            Snapshot.sendApplyNotifications()
            composeTestRule.mainClock.advanceTimeByFrame()

            deviceRotation = DeviceRotation.Natural
            Snapshot.sendApplyNotifications()
            composeTestRule.mainClock.advanceTimeByFrame()
            assertThat(((currentDegrees % 360f) + 360f) % 360f).isEqualTo(0f)
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun rotateLayoutToGravity_swapsOuterDimensionsAt90And270Degrees() {
        var outerSize = IntSize.Zero
        var rotationDegrees by mutableStateOf(0)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                Box(
                    modifier = Modifier.onSizeChanged { outerSize = it }
                ) {
                    Box(
                        modifier = Modifier
                            .rotateLayoutToGravity(rotationDegrees)
                            .size(width = 200.dp, height = 60.dp)
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        assertThat(outerSize).isEqualTo(IntSize(200, 60))

        rotationDegrees = 90
        composeTestRule.waitForIdle()
        assertThat(outerSize).isEqualTo(IntSize(60, 200))

        rotationDegrees = 180
        composeTestRule.waitForIdle()
        assertThat(outerSize).isEqualTo(IntSize(200, 60))

        rotationDegrees = 270
        composeTestRule.waitForIdle()
        assertThat(outerSize).isEqualTo(IntSize(60, 200))
    }

    @Test
    fun counterRotateToPortrait_swapsConstraintsAndRotatesForLandscape_andIsNoOpForPortrait() {
        val topStripTag = "CounterRotateTopStrip"
        var windowRotation by mutableStateOf(DeviceRotation.Natural)
        var outerSize = IntSize.Zero
        var innerMeasuredSize = IntSize.Zero

        composeTestRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                Box(
                    modifier = Modifier
                        .size(width = 740.dp, height = 360.dp)
                        .onSizeChanged { outerSize = it }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .counterRotateToPortrait(windowRotation)
                            .onSizeChanged { innerMeasuredSize = it }
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag(topStripTag)
                        )
                        // Also exercise unbounded width constraint swapping without crashing.
                        Box(
                            modifier = Modifier
                                .wrapContentWidth(unbounded = true)
                                .counterRotateToPortrait(windowRotation)
                                .size(width = 24.dp, height = 12.dp)
                        )
                    }
                }
            }
        }

        // Natural: no constraint swap, placed at (0, 0) with 0° rotation.
        composeTestRule.waitForIdle()
        assertThat(outerSize).isEqualTo(IntSize(740, 360))
        assertThat(innerMeasuredSize).isEqualTo(IntSize(740, 360))
        assertThat(composeTestRule.onNodeWithTag(topStripTag).fetchSemanticsNode().boundsInRoot)
            .isEqualTo(Rect(0f, 0f, 740f, 48f))

        // Rotated180: still portrait (!isLandscape), complete no-op with 0° rotation.
        windowRotation = DeviceRotation.Rotated180
        composeTestRule.waitForIdle()
        assertThat(innerMeasuredSize).isEqualTo(IntSize(740, 360))
        assertThat(composeTestRule.onNodeWithTag(topStripTag).fetchSemanticsNode().boundsInRoot)
            .isEqualTo(Rect(0f, 0f, 740f, 48f))

        // Rotated90: swaps constraints to 360x740 and counter-rotates +90° CW -> top strip on right
        windowRotation = DeviceRotation.Rotated90
        composeTestRule.waitForIdle()
        assertThat(outerSize).isEqualTo(IntSize(740, 360))
        assertThat(innerMeasuredSize).isEqualTo(IntSize(360, 740))
        assertThat(composeTestRule.onNodeWithTag(topStripTag).fetchSemanticsNode().boundsInRoot)
            .isEqualTo(Rect(692f, 0f, 740f, 360f))

        // Rotated270: swaps constraints to 360x740 and counter-rotates -90° CCW -> top on left.
        windowRotation = DeviceRotation.Rotated270
        composeTestRule.waitForIdle()
        assertThat(outerSize).isEqualTo(IntSize(740, 360))
        assertThat(innerMeasuredSize).isEqualTo(IntSize(360, 740))
        assertThat(composeTestRule.onNodeWithTag(topStripTag).fetchSemanticsNode().boundsInRoot)
            .isEqualTo(Rect(0f, 0f, 48f, 360f))
    }

    @Test
    fun toPortraitWindowInsets_remapsAllEdges_acrossAllRotationsInLtrAndRtl() {
        val density = Density(1f)
        val observedDirections = mutableListOf<LayoutDirection>()
        val baseInsets = object : WindowInsets {
            override fun getLeft(density: Density, layoutDirection: LayoutDirection): Int {
                observedDirections.add(layoutDirection)
                return 10
            }

            override fun getTop(density: Density): Int = 20

            override fun getRight(density: Density, layoutDirection: LayoutDirection): Int {
                observedDirections.add(layoutDirection)
                return 30
            }

            override fun getBottom(density: Density): Int = 40
        }

        for (direction in listOf(LayoutDirection.Ltr, LayoutDirection.Rtl)) {
            observedDirections.clear()
            val natural = baseInsets.toPortraitWindowInsets(DeviceRotation.Natural)
            assertThat(natural.getLeft(density, direction)).isEqualTo(10)
            assertThat(natural.getTop(density)).isEqualTo(20)
            assertThat(natural.getRight(density, direction)).isEqualTo(30)
            assertThat(natural.getBottom(density)).isEqualTo(40)
            // Natural orientation preserves the caller's LayoutDirection.
            assertThat(observedDirections).containsExactly(direction, direction)

            observedDirections.clear()
            val rotated270 = baseInsets.toPortraitWindowInsets(DeviceRotation.Rotated270)
            assertThat(rotated270.getLeft(density, direction)).isEqualTo(40)
            assertThat(rotated270.getTop(density)).isEqualTo(10)
            assertThat(rotated270.getRight(density, direction)).isEqualTo(20)
            assertThat(rotated270.getBottom(density)).isEqualTo(30)

            val rotated90 = baseInsets.toPortraitWindowInsets(DeviceRotation.Rotated90)
            assertThat(rotated90.getLeft(density, direction)).isEqualTo(20)
            assertThat(rotated90.getTop(density)).isEqualTo(30)
            assertThat(rotated90.getRight(density, direction)).isEqualTo(40)
            assertThat(rotated90.getBottom(density)).isEqualTo(10)

            val rotated180 = baseInsets.toPortraitWindowInsets(DeviceRotation.Rotated180)
            assertThat(rotated180.getLeft(density, direction)).isEqualTo(30)
            assertThat(rotated180.getTop(density)).isEqualTo(40)
            assertThat(rotated180.getRight(density, direction)).isEqualTo(10)
            assertThat(rotated180.getBottom(density)).isEqualTo(20)

            // Rotated physical window edges must always query baseInsets with LayoutDirection.Ltr.
            assertThat(observedDirections).isNotEmpty()
            assertThat(observedDirections.all { it == LayoutDirection.Ltr }).isTrue()
        }

        // Verify value equality and hashCode contract on PortraitWindowInsets.
        val first = baseInsets.toPortraitWindowInsets(DeviceRotation.Rotated90)
        val second = baseInsets.toPortraitWindowInsets(DeviceRotation.Rotated90)
        val different = baseInsets.toPortraitWindowInsets(DeviceRotation.Rotated270)
        assertThat(first).isEqualTo(second)
        assertThat(first.hashCode()).isEqualTo(second.hashCode())
        assertThat(first).isNotEqualTo(different)
    }

    @Test
    fun rememberWindowRotation_updatesSynchronouslyOnConfigChangeAndRetainsDisplayListenerAfter() {
        var config by mutableStateOf(
            Configuration().apply { orientation = Configuration.ORIENTATION_PORTRAIT }
        )
        val observedRotations = mutableListOf<DeviceRotation>()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalConfiguration provides config) {
                observedRotations += rememberWindowRotation()
            }
        }
        composeTestRule.waitForIdle()
        assertThat(observedRotations.last()).isEqualTo(DeviceRotation.Natural)

        // Simulate a 90° rotation accompanied by a configuration change; rememberWindowRotation()
        // must read the new rotation synchronously during the very first composition for newConfig.
        composeTestRule.runOnIdle {
            ShadowDisplayManager.changeDisplay(Display.DEFAULT_DISPLAY, "+land")
            val nextConfig = Configuration(config).apply {
                orientation = Configuration.ORIENTATION_LANDSCAPE
            }
            observedRotations.clear()
            config = nextConfig
        }
        composeTestRule.waitForIdle()
        assertThat(observedRotations).isNotEmpty()
        assertThat(observedRotations.first())
            .isEqualTo(DeviceRotation.fromUiSurfaceRotation(Surface.ROTATION_90))

        // A 90° DisplayListener-only change without a Configuration update must not prematurely
        // update windowRotation ahead of resized layout constraints.
        composeTestRule.runOnIdle {
            ShadowDisplayManager.changeDisplay(Display.DEFAULT_DISPLAY, "+port")
        }
        composeTestRule.waitForIdle()
        assertThat(observedRotations.last())
            .isEqualTo(DeviceRotation.fromUiSurfaceRotation(Surface.ROTATION_90))

        // Once Configuration catches up, windowRotation updates synchronously.
        composeTestRule.runOnIdle {
            config = Configuration(config).apply {
                orientation = Configuration.ORIENTATION_PORTRAIT
            }
        }
        composeTestRule.waitForIdle()
        assertThat(observedRotations.last()).isEqualTo(DeviceRotation.Natural)

        // A config-silent 180° flip (ROTATION_0 -> ROTATION_180) delivered via DisplayListener
        // updates windowRotation immediately.
        val shadowDisplay = shadowOf(ShadowDisplay.getDefaultDisplay())
        try {
            composeTestRule.runOnIdle {
                shadowDisplay.setRotation(Surface.ROTATION_180)
            }
            composeTestRule.waitForIdle()
            assertThat(observedRotations.last()).isEqualTo(DeviceRotation.Rotated180)
        } finally {
            shadowDisplay.setRotation(Surface.ROTATION_0)
        }
    }

    @Test
    fun resolveHorizontalCounterRotationFallback_flipsAcross180OnLandscapeNaturalDisplay() {
        assertThat(
            resolveHorizontalCounterRotationFallback(
                windowRotation = DeviceRotation.Natural,
                isNaturalLandscape = false
            )
        ).isEqualTo(DeviceRotation.Rotated270)
        assertThat(
            resolveHorizontalCounterRotationFallback(
                windowRotation = DeviceRotation.Rotated180,
                isNaturalLandscape = false
            )
        ).isEqualTo(DeviceRotation.Rotated270)

        assertThat(
            resolveHorizontalCounterRotationFallback(
                windowRotation = DeviceRotation.Natural,
                isNaturalLandscape = true
            )
        ).isEqualTo(DeviceRotation.Rotated270)
        assertThat(
            resolveHorizontalCounterRotationFallback(
                windowRotation = DeviceRotation.Rotated180,
                isNaturalLandscape = true
            )
        ).isEqualTo(DeviceRotation.Rotated90)
    }

    @Test
    fun toPortraitWindowInsets_natural_preservesDirectionalLayoutDirectionInRtl() {
        val density = Density(1f)
        val startOnlyInsets = WindowInsets(left = 12, top = 0, right = 34, bottom = 0)
            .only(WindowInsetsSides.Start)
        val naturalPortrait = startOnlyInsets.toPortraitWindowInsets(DeviceRotation.Natural)

        // In LTR, Start selects left (12); in RTL, Start selects right (34).
        assertThat(naturalPortrait.getLeft(density, LayoutDirection.Ltr)).isEqualTo(12)
        assertThat(naturalPortrait.getRight(density, LayoutDirection.Ltr)).isEqualTo(0)
        assertThat(naturalPortrait.getLeft(density, LayoutDirection.Rtl)).isEqualTo(0)
        assertThat(naturalPortrait.getRight(density, LayoutDirection.Rtl)).isEqualTo(34)
    }

    @Config(sdk = [26])
    @Test
    fun seamlessRotationAnimationEffect_refCountsAndRestoresPreviousAnimation() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val window = activity.window
        window.attributes = window.attributes.apply {
            rotationAnimation = WindowManager.LayoutParams.ROTATION_ANIMATION_ROTATE
        }
        var attributesWriteCount = 0
        installAttributesWriteCounter(window) { attributesWriteCount++ }

        var firstEnabled by mutableStateOf(true)
        var secondEnabled by mutableStateOf(false)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalActivity provides activity) {
                SeamlessRotationAnimationEffect(enabled = firstEnabled)
                SeamlessRotationAnimationEffect(enabled = secondEnabled)
            }
        }
        composeTestRule.waitForIdle()

        assertThat(window.attributes.rotationAnimation)
            .isEqualTo(WindowManager.LayoutParams.ROTATION_ANIMATION_SEAMLESS)
        assertThat(attributesWriteCount).isEqualTo(1)

        // Adding a second active owner and disposing the first keeps seamless active without extra
        // window attribute writes.
        secondEnabled = true
        composeTestRule.waitForIdle()
        firstEnabled = false
        composeTestRule.waitForIdle()

        assertThat(window.attributes.rotationAnimation)
            .isEqualTo(WindowManager.LayoutParams.ROTATION_ANIMATION_SEAMLESS)
        assertThat(attributesWriteCount).isEqualTo(1)

        // Disposing the last active owner restores the previous animation.
        secondEnabled = false
        composeTestRule.waitForIdle()

        assertThat(window.attributes.rotationAnimation)
            .isEqualTo(WindowManager.LayoutParams.ROTATION_ANIMATION_ROTATE)
        assertThat(attributesWriteCount).isEqualTo(2)
    }

    @Config(sdk = [26])
    @Test
    fun seamlessRotationAnimationEffect_alreadySeamless_skipsWindowAttributeWrites() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val window = activity.window
        window.attributes = window.attributes.apply {
            rotationAnimation = WindowManager.LayoutParams.ROTATION_ANIMATION_SEAMLESS
        }
        var attributesWriteCount = 0
        installAttributesWriteCounter(window) { attributesWriteCount++ }

        var enabled by mutableStateOf(true)
        composeTestRule.setContent {
            CompositionLocalProvider(LocalActivity provides activity) {
                SeamlessRotationAnimationEffect(enabled = enabled)
            }
        }
        composeTestRule.waitForIdle()

        enabled = false
        composeTestRule.waitForIdle()

        assertThat(window.attributes.rotationAnimation)
            .isEqualTo(WindowManager.LayoutParams.ROTATION_ANIMATION_SEAMLESS)
        assertThat(attributesWriteCount).isEqualTo(0)
    }

    private fun installAttributesWriteCounter(window: Window, onWrite: () -> Unit) {
        val originalCallback = checkNotNull(window.callback)
        window.callback = Proxy.newProxyInstance(
            Window.Callback::class.java.classLoader,
            arrayOf(Window.Callback::class.java)
        ) { _, method, args ->
            if (method.name == "onWindowAttributesChanged") {
                onWrite()
            }
            method.invoke(originalCallback, *(args ?: emptyArray()))
        } as Window.Callback
    }

    @Test
    fun animateToUpright_modifierNode_supportsEqualityAndStateSwap() {
        val stateA = mutableFloatStateOf(0f)
        val stateB = mutableFloatStateOf(90f)
        assertThat(Modifier.animateToUpright()).isEqualTo(Modifier.animateToUpright())
        assertThat(Modifier.animateToUpright(stateA)).isEqualTo(Modifier.animateToUpright(stateA))
        assertThat(Modifier.animateToUpright(stateA)).isNotEqualTo(
            Modifier.animateToUpright(stateB)
        )

        var activeState by mutableStateOf<State<Float>>(DefaultGravityRotationState)
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(1f),
                LocalGravityRotationState provides activeState
            ) {
                Box(
                    modifier = Modifier.size(300.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 120.dp, height = 40.dp)
                            .animateToUpright()
                            .testTag("upright_node")
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val boundsAt0 = composeTestRule.onNodeWithTag("upright_node").getBoundsInRoot()
        assertThat(boundsAt0.width.value).isWithin(0.5f).of(120f)
        assertThat(boundsAt0.height.value).isWithin(0.5f).of(40f)

        // Swapping from DefaultGravityRotationState (no-layer fast path) to a rotated State<Float>
        // attaches the rotation layer and updates bounds.
        activeState = stateB
        composeTestRule.waitForIdle()

        val boundsAt90 = composeTestRule.onNodeWithTag("upright_node").getBoundsInRoot()
        assertThat(boundsAt90.width.value).isWithin(0.5f).of(40f)
        assertThat(boundsAt90.height.value).isWithin(0.5f).of(120f)

        // Swapping back to DefaultGravityRotationState restores unrotated placement.
        activeState = DefaultGravityRotationState
        composeTestRule.waitForIdle()

        val boundsBackAt0 = composeTestRule.onNodeWithTag("upright_node").getBoundsInRoot()
        assertThat(boundsBackAt0.width.value).isWithin(0.5f).of(120f)
        assertThat(boundsBackAt0.height.value).isWithin(0.5f).of(40f)
    }

    @Test
    fun rotateLayoutToGravity_usesLocalTargetGravityDegreesWithoutAnimationDelay() {
        var targetDegrees by mutableIntStateOf(0)
        // Animated state stays mid-turn at 10° (well below the 45° quadrant threshold).
        val animatedGravity = mutableFloatStateOf(10f)
        var measuredOuterSize = IntSize.Zero

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(1f),
                LocalTargetGravityDegrees provides targetDegrees,
                LocalGravityRotationState provides animatedGravity
            ) {
                Box(
                    modifier = Modifier.size(width = 360.dp, height = 740.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .onSizeChanged { measuredOuterSize = it }
                            .rotateLayoutToGravity()
                            .size(width = 200.dp, height = 80.dp)
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        assertThat(measuredOuterSize).isEqualTo(IntSize(200, 80))

        // Flipping discrete target to 90° swaps layout axes immediately without waiting for
        // animatedGravity to pass 45°.
        targetDegrees = 90
        composeTestRule.waitForIdle()
        assertThat(measuredOuterSize).isEqualTo(IntSize(80, 200))
    }

    @Test
    fun rememberGravityRotationState_sameFrameRecomposition_keepsSnapLatched() {
        var deviceRotation by mutableStateOf(DeviceRotation.Rotated270)
        var windowRotation by mutableStateOf(DeviceRotation.Natural)
        var recomposeTick by mutableIntStateOf(0)
        var currentDegrees = 0f

        composeTestRule.setContent {
            // Read recomposeTick so we can force an extra recomposition before animateFloatAsState
            // consumes its channel.
            val tick = recomposeTick
            CompositionLocalProvider(LocalDisableAnimations provides false) {
                val state = rememberGravityRotationState(
                    deviceRotation = deviceRotation,
                    windowRotation = windowRotation
                )
                currentDegrees = state.value + (tick * 0f)
            }
        }
        composeTestRule.waitForIdle()
        assertThat(currentDegrees).isEqualTo(90f)

        composeTestRule.mainClock.autoAdvance = false
        try {
            // 180° half-turn flip (Rotated270 -> Rotated90) followed by an immediate same-frame
            // recomposition must keep snap() latched instead of falling back to tween(250ms).
            deviceRotation = DeviceRotation.Rotated90
            Snapshot.sendApplyNotifications()
            composeTestRule.mainClock.advanceTimeByFrame()
            recomposeTick++
            Snapshot.sendApplyNotifications()
            composeTestRule.mainClock.advanceTimeBy(32L)
            assertThat(((currentDegrees % 360f) + 360f) % 360f).isEqualTo(270f)

            // Window rotation change (Natural -> Rotated90) with a same-frame recomposition must
            // likewise snap immediately to 0° instead of tweening.
            windowRotation = DeviceRotation.Rotated90
            Snapshot.sendApplyNotifications()
            composeTestRule.mainClock.advanceTimeByFrame()
            recomposeTick++
            Snapshot.sendApplyNotifications()
            composeTestRule.mainClock.advanceTimeBy(32L)
            assertThat(((currentDegrees % 360f) + 360f) % 360f).isEqualTo(0f)
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun rememberStickyGravityTargetDegrees_resetsFallbackToZeroOnWindowRotationChange() {
        var deviceRotation by mutableStateOf(DeviceRotation.Rotated90)
        var windowRotation by mutableStateOf(DeviceRotation.Natural)
        var resolvedTarget = -1

        composeTestRule.setContent {
            resolvedTarget = rememberStickyGravityTargetDegrees(
                deviceRotation = deviceRotation,
                windowRotation = windowRotation
            )
        }
        composeTestRule.waitForIdle()
        assertThat(resolvedTarget).isEqualTo(270)

        // Entering 180° delta inside the same window holds sticky 270°.
        deviceRotation = DeviceRotation.Rotated180
        composeTestRule.waitForIdle()
        assertThat(resolvedTarget).isEqualTo(270)

        // Changing windowRotation to Rotated180 with deviceRotation = Natural produces a 180° delta
        // in the new window and must reset the fallback to 0° rather than carrying stale 270°.
        deviceRotation = DeviceRotation.Natural
        windowRotation = DeviceRotation.Rotated180
        composeTestRule.waitForIdle()
        assertThat(resolvedTarget).isEqualTo(0)
    }

    @Test
    fun snapToQuadrantDegrees_handlesNonFiniteNegativeAndWrapAroundAngles() {
        assertThat(snapToQuadrantDegrees(Float.NaN)).isEqualTo(0)
        assertThat(snapToQuadrantDegrees(Float.POSITIVE_INFINITY)).isEqualTo(0)
        assertThat(snapToQuadrantDegrees(Float.NEGATIVE_INFINITY)).isEqualTo(0)
        assertThat(snapToQuadrantDegrees(0f)).isEqualTo(0)
        assertThat(snapToQuadrantDegrees(44f)).isEqualTo(0)
        assertThat(snapToQuadrantDegrees(45f)).isEqualTo(90)
        assertThat(snapToQuadrantDegrees(-90f)).isEqualTo(270)
        assertThat(snapToQuadrantDegrees(-270f)).isEqualTo(90)
        assertThat(snapToQuadrantDegrees(450f)).isEqualTo(90)
        assertThat(snapToQuadrantDegrees(180f)).isEqualTo(180)
        assertThat(snapToQuadrantDegrees(-180f)).isEqualTo(180)
    }
}
