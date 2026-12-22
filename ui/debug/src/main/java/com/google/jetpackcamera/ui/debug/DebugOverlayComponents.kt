/*
 * Copyright (C) 2024 The Android Open Source Project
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
package com.google.jetpackcamera.ui.debug

import android.util.Log
import android.view.Surface
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.jetpackcamera.model.DeviceRotation
import com.google.jetpackcamera.model.TestPattern
import kotlin.math.roundToInt

private const val TAG = "DebugOverlayComponents"

@Composable
fun DebugDialogContainerToggle(toggleIsOpen: () -> Unit, modifier: Modifier = Modifier) {
    Button(modifier = modifier.testTag(DEBUG_OVERLAY_BUTTON), onClick = { toggleIsOpen() }) {
        Text(text = stringResource(R.string.debug_overlay_toggle_btn_text))
    }
}

@Composable
private fun LogicalCameraIdText(logicalCameraId: String?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        DebugTextBar(
            title = stringResource(R.string.debug_text_logical_camera_id_prefix),
            value = logicalCameraId ?: "---",
            tag = LOGICAL_CAMERA_ID_TAG
        )
    }
}

@Composable
private fun PhysicalCameraIdText(physicalCameraId: String?) {
    DebugTextBar(
        title = stringResource(R.string.debug_text_physical_camera_id_prefix),
        value = physicalCameraId ?: "---",
        tag = PHYSICAL_CAMERA_ID_TAG
    )
}

@Composable
private fun ZoomRatioText(modifier: Modifier = Modifier, primaryZoomRatio: Float?) {
    DebugTextBar(
        modifier = modifier,
        title = "Zoom Ratio: ",
        value = stringResource(id = R.string.debug_zoom_ratio_text, primaryZoomRatio ?: 1f),
        tag = ZOOM_RATIO_TAG
    )
}

/**
 * Window container orientation derived from `widthDp` vs. `heightDp`.
 */
enum class DebugWindowOrientation {
    PORTRAIT,
    HORIZONTAL,
    UNKNOWN;

    companion object {
        fun fromWindowDp(widthDp: Int, heightDp: Int): DebugWindowOrientation = when {
            widthDp <= 0 || heightDp <= 0 -> UNKNOWN
            heightDp >= widthDp -> PORTRAIT
            else -> HORIZONTAL
        }
    }
}

/**
 * Snapshot of window container dimensions, orientation, the capture layout resolved by the adaptive
 * orchestrator, and rotation signals displayed by the debug console's layout readout.
 *
 * @property widthDp Current window container width in density-independent pixels.
 * @property heightDp Current window container height in density-independent pixels.
 * @property windowOrientation Derived [DebugWindowOrientation] (`PORTRAIT` when `heightDp >=
 *   widthDp`; `HORIZONTAL` when `widthDp > heightDp`).
 * @property cameraLayoutMode Name of the `CameraLayoutMode` resolved by `CaptureScaffoldLayout`,
 *   or `null` when not hosted inside it.
 * @property activeLayoutName Name of the posture layout composable being rendered, or `null` when
 *   not hosted inside `CaptureScaffoldLayout`.
 * @property isCompactPortraitLayout Whether the resolved layout is backed by
 *   `CompactPortraitLayout`, which counter-rotates horizontal windows into portrait.
 * @property deviceRotation Physical hardware orientation relative to gravity.
 * @property windowRotation OS window/display orientation relative to natural posture.
 */
@Immutable
data class DebugLayoutReadoutState(
    val widthDp: Int,
    val heightDp: Int,
    val windowOrientation: DebugWindowOrientation =
        DebugWindowOrientation.fromWindowDp(widthDp, heightDp),
    val cameraLayoutMode: String? = null,
    val activeLayoutName: String? = null,
    val isCompactPortraitLayout: Boolean = false,
    val deviceRotation: DeviceRotation = DeviceRotation.Natural,
    val windowRotation: DeviceRotation = DeviceRotation.Natural
) {
    /**
     * Clockwise rotation in degrees needed inside the current window so that icons and overlays
     * point upright against gravity (clamping `180°` to `0°`).
     */
    val iconRotationDegrees: Int
        get() = deviceRotation.toGravityRotationDegrees(windowRotation)

    /**
     * Clockwise rotation in degrees that the capture layout is expected to apply to align its
     * primary axis with the window's dimensions. Only [isCompactPortraitLayout] layouts in
     * horizontal windows (`widthDp > heightDp`) counter-rotate (`90°` or `270°`); every other
     * layout stays upright (`0°`).
     */
    val expectedLayoutRotationDegrees: Int
        get() = if (isCompactPortraitLayout && widthDp > heightDp) {
            resolveHorizontalLayoutRotationDegrees()
        } else {
            0
        }

    private fun resolveHorizontalLayoutRotationDegrees(): Int {
        val counter = windowRotation.toWindowCounterRotationDegrees()
        val gravity = iconRotationDegrees
        return when {
            counter == 90 || counter == 270 -> counter
            gravity == 90 || gravity == 270 -> gravity
            else -> DEFAULT_WIDE_COMPACT_LAYOUT_ROTATION_DEGREES
        }
    }

    companion object {
        private const val DEFAULT_WIDE_COMPACT_LAYOUT_ROTATION_DEGREES = 270
    }
}

/**
 * Displays the debug layout and rotation readout as individually tagged rows for window container
 * size, [DebugWindowOrientation], the resolved `CameraLayoutMode` and active layout composable
 * (when provided), physical device rotation, OS window rotation, expected layout rotation, and
 * derived in-window icon rotation.
 */
@Composable
internal fun DebugLayoutReadout(
    state: DebugLayoutReadoutState? = null,
    modifier: Modifier = Modifier,
    disableAnimations: Boolean = false
) {
    val resolvedState = if (state != null) {
        state
    } else {
        val view = LocalView.current
        val liveWindowRotation = DeviceRotation.fromUiSurfaceRotation(
            runCatching { view.display?.rotation }.getOrNull() ?: Surface.ROTATION_0
        )
        val (liveWidthDp, liveHeightDp) = with(LocalDensity.current) {
            val containerSize = LocalWindowInfo.current.containerSize
            containerSize.width.toDp().value.roundToInt() to
                containerSize.height.toDp().value.roundToInt()
        }
        DebugLayoutReadoutState(
            widthDp = liveWidthDp,
            heightDp = liveHeightDp,
            deviceRotation = liveWindowRotation,
            windowRotation = liveWindowRotation
        )
    }

    val orientationText = stringResource(
        when (resolvedState.windowOrientation) {
            DebugWindowOrientation.PORTRAIT -> R.string.debug_text_window_orientation_portrait
            DebugWindowOrientation.HORIZONTAL -> R.string.debug_text_window_orientation_horizontal
            DebugWindowOrientation.UNKNOWN -> R.string.debug_text_unknown
        }
    )

    Column(modifier = modifier.testTag(DEBUG_LAYOUT_READOUT_TAG)) {
        DebugTextBar(
            title = stringResource(R.string.debug_text_layout_prefix),
            value = stringResource(
                R.string.debug_text_window_size,
                resolvedState.widthDp,
                resolvedState.heightDp
            ),
            tag = DEBUG_WINDOW_SIZE_TAG
        )
        DebugTextBar(
            title = stringResource(R.string.debug_text_window_orientation_prefix),
            value = orientationText,
            tag = DEBUG_WINDOW_ORIENTATION_TAG
        )
        resolvedState.cameraLayoutMode?.let { mode ->
            DebugTextBar(
                title = stringResource(R.string.debug_text_layout_mode_prefix),
                value = mode,
                tag = DEBUG_LAYOUT_MODE_TAG
            )
        }
        resolvedState.activeLayoutName?.let { layoutName ->
            DebugTextBar(
                title = stringResource(R.string.debug_text_active_layout_prefix),
                value = layoutName,
                tag = DEBUG_ACTIVE_LAYOUT_TAG
            )
        }
        DebugTextBar(
            title = stringResource(R.string.debug_text_device_rotation_prefix),
            value = stringResource(
                R.string.debug_text_rotation_degrees,
                resolvedState.deviceRotation.toClockwiseRotationDegrees()
            ),
            tag = DEBUG_DEVICE_ROTATION_TAG
        )
        DebugTextBar(
            title = stringResource(R.string.debug_text_window_rotation_prefix),
            value = stringResource(
                R.string.debug_text_rotation_degrees,
                resolvedState.windowRotation.toClockwiseRotationDegrees()
            ),
            tag = DEBUG_WINDOW_ROTATION_TAG
        )
        DebugTextBar(
            title = stringResource(R.string.debug_text_expected_layout_rotation_prefix),
            value = stringResource(
                R.string.debug_text_rotation_degrees,
                resolvedState.expectedLayoutRotationDegrees
            ),
            tag = DEBUG_EXPECTED_LAYOUT_ROTATION_TAG
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            DebugTextBar(
                title = stringResource(R.string.debug_text_icon_rotation_prefix),
                value = stringResource(
                    R.string.debug_text_rotation_degrees,
                    resolvedState.iconRotationDegrees
                ),
                tag = DEBUG_ICON_ROTATION_TAG
            )
            DebugUpwardTriangleIndicator(
                rotationDegrees = resolvedState.iconRotationDegrees,
                disableAnimations = disableAnimations,
                modifier = Modifier.testTag(DEBUG_ICON_ROTATION_INDICATOR_TAG)
            )
        }
    }
}

/**
 * Draws an upward-pointing triangle rotated clockwise by [rotationDegrees] so its apex continuously
 * points upward against physical gravity inside the current window.
 */
@Composable
private fun DebugUpwardTriangleIndicator(
    rotationDegrees: Int,
    modifier: Modifier = Modifier,
    disableAnimations: Boolean = false
) {
    val targetAngle = rotationDegrees.toFloat()
    val angleHolder = remember { CumulativeAngleHolder(targetAngle) }
    val currentNormalized = ((angleHolder.cumulativeTargetDegrees % 360f) + 360f) % 360f
    var delta = targetAngle - currentNormalized
    if (delta > 180f) delta -= 360f
    if (delta <= -180f) delta += 360f
    val nextTarget = angleHolder.cumulativeTargetDegrees + delta
    SideEffect {
        angleHolder.cumulativeTargetDegrees = nextTarget
    }
    val animatedDegrees = animateFloatAsState(
        targetValue = nextTarget,
        animationSpec = if (disableAnimations) snap() else tween(durationMillis = 300),
        label = "DebugUpwardTriangleRotation"
    )
    val triangleColor = LocalContentColor.current
    val rotationDescription = stringResource(R.string.debug_text_rotation_degrees, rotationDegrees)
    val trianglePath = remember { Path() }

    Box(
        modifier = modifier
            .background(Color.Black.copy(alpha = .4f))
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .size(14.dp)
            .semantics {
                stateDescription = rotationDescription
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(10.dp)
                .graphicsLayer {
                    rotationZ = animatedDegrees.value
                }
        ) {
            trianglePath.rewind()
            trianglePath.moveTo(size.width / 2f, 0f)
            trianglePath.lineTo(size.width, size.height)
            trianglePath.lineTo(0f, size.height)
            trianglePath.close()
            drawPath(path = trianglePath, color = triangleColor)
        }
    }
}

private class CumulativeAngleHolder(var cumulativeTargetDegrees: Float)

@Composable
private fun DebugTextBar(modifier: Modifier = Modifier, title: String, value: String, tag: String) {
    Row(modifier = modifier) {
        Text(modifier = Modifier.background(Color.Black.copy(alpha = .7f)), text = title)
        Text(
            modifier = Modifier
                .background(Color.Black.copy(alpha = .4f))
                .testTag(tag),
            text = value
        )
    }
}

@Composable
private fun ToggleVisibilityButton(
    modifier: Modifier = Modifier,
    onToggleHidingComponents: () -> Unit,
    isHidingComponents: Boolean
) {
    val stateDescption = if (isHidingComponents) {
        stringResource(id = R.string.debug_hide_components_desc)
    } else {
        stringResource(id = R.string.debug_show_components_desc)
    }

    IconButton(
        modifier = modifier
            .semantics {
                testTag = BTN_DEBUG_HIDE_COMPONENTS_TAG
                stateDescription = stateDescption
            },
        onClick = { onToggleHidingComponents() }
    ) {
        if (isHidingComponents) {
            Icon(
                painter = painterResource(R.drawable.ic_visibility_off),
                contentDescription = null,
                modifier = Modifier.alpha(.5f)
            )
        } else {
            Icon(painter = painterResource(R.drawable.ic_visibility), contentDescription = null)
        }
    }
}

/**
 * Renders the top-level debug console and, when open, the modal debug inspection dialogs over the
 * camera preview.
 *
 * When [DebugUiState.Enabled.debugHidingComponents] is `true`, only the visibility toggle button is
 * shown so the camera feed can be inspected unobstructed.
 */
@Composable
fun DebugOverlay(
    modifier: Modifier = Modifier,
    onChangeZoomRatio: (Float) -> Unit,
    debugUiState: DebugUiState.Enabled,
    vararg extraControls: @Composable () -> Unit,
    debugController: DebugController,
    layoutReadoutState: DebugLayoutReadoutState? = null,
    disableAnimations: Boolean = false
) {
    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(top = 100.dp)) {
            ToggleVisibilityButton(
                onToggleHidingComponents = debugController::toggleDebugHidingComponents,
                isHidingComponents = debugUiState.debugHidingComponents
            )
            if (!debugUiState.debugHidingComponents) {
                DebugConsole(
                    debugUiState = debugUiState,
                    onToggleDebugOverlay = debugController::toggleDebugOverlay,
                    extraControls = extraControls,
                    layoutReadoutState = layoutReadoutState,
                    disableAnimations = disableAnimations
                )
            }
        }
        (debugUiState as? DebugUiState.Enabled.Open)?.let {
            if (!debugUiState.debugHidingComponents) {
                DebugDialogContainer(
                    modifier = Modifier,
                    onChangeZoomRatio = onChangeZoomRatio,
                    onSetTestPattern = debugController::setTestPattern,
                    toggleIsOpen = debugController::toggleDebugOverlay,
                    debugUiState = it
                )
            }
        }
    }
}

/**
 * A row of components visible at the top of the debug screen.
 * The first button will always be the [DebugDialogContainerToggle], followed by any components passed
 * into [extraControls].
 *
 * @param debugUiState the current [DebugUiState.Enabled]
 * @param onToggleDebugOverlay a callback to open and hide the [DebugDialogContainer]
 * @param extraControls additional composable functions to be displayed in the debug top row.
 * These should NOT include components intended to be exclusive to the debug screen.
 */
@Composable
private fun DebugConsole(
    debugUiState: DebugUiState.Enabled,
    onToggleDebugOverlay: () -> Unit,
    vararg extraControls: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    layoutReadoutState: DebugLayoutReadoutState? = null,
    disableAnimations: Boolean = false
) {
    Column(modifier = modifier) {
        FlowRow(
            verticalArrangement = Arrangement.Center,
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            DebugDialogContainerToggle(toggleIsOpen = onToggleDebugOverlay)
            extraControls.forEach { it() }
        }
        LogicalCameraIdText(debugUiState.currentLogicalCameraId)
        PhysicalCameraIdText(debugUiState.currentPhysicalCameraId)
        ZoomRatioText(
            modifier = Modifier,
            primaryZoomRatio = debugUiState.currentPrimaryZoomRatio
        )
        DebugLayoutReadout(state = layoutReadoutState, disableAnimations = disableAnimations)
    }
}

// Debug Dialogs

@Composable
private fun DebugDialogContainer(
    modifier: Modifier = Modifier,
    onChangeZoomRatio: (Float) -> Unit,
    onSetTestPattern: (TestPattern) -> Unit,
    toggleIsOpen: () -> Unit,
    debugUiState: DebugUiState.Enabled.Open
) {
    var selectedDialog by remember { mutableStateOf(SelectedDialog.None) }
    val backgroundColor = Color.Black.copy(
        alpha =
        when (selectedDialog) {
            SelectedDialog.None,
            SelectedDialog.SetTestPattern -> 0.7f

            else -> 0.9f
        }
    )

    BackHandler(onBack = { toggleIsOpen() })

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(color = backgroundColor)
    ) {
        AnimatedContent(
            modifier = Modifier.safeContentPadding(),
            targetState = selectedDialog,
            transitionSpec = { fadeIn() togetherWith fadeOut() using null }
        ) { dialog ->
            when (dialog) {
                SelectedDialog.None ->
                    DebugDialogOptionsMenuDialog(
                        debugUiState,
                        onMoveToComponent = { selectedDialog = it },
                        onClose = { toggleIsOpen() }
                    )

                SelectedDialog.CameraJSON ->
                    CameraPropertiesJSONDialog(debugUiState.cameraPropertiesJSON) {
                        selectedDialog = SelectedDialog.None
                    }

                SelectedDialog.SetZoom ->
                    SetZoomRatioDialog(onChangeZoomRatio) {
                        selectedDialog = SelectedDialog.None
                    }

                SelectedDialog.SetTestPattern ->
                    SetTestPatternDialog(
                        onSetTestPattern = onSetTestPattern,
                        selectedTestPattern = debugUiState.selectedTestPattern,
                        availableTestPatterns = debugUiState.availableTestPatterns,
                        onClose = { selectedDialog = SelectedDialog.None }
                    )
            }
        }
    }
}

@Composable
private fun DebugDialogOptionsMenuDialog(
    debugUiState: DebugUiState.Enabled.Open,
    onMoveToComponent: (SelectedDialog) -> Unit,
    onClose: () -> Unit
) {
    // Buttons
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeContentPadding()
            .noIndicationClickable(onClick = onClose),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row {
            Text("Video resolution: ")
            val size = debugUiState.videoResolution
            val videoResText = if (size == null) {
                "null"
            } else {
                "${size.width}x${size.height}"
            }
            Text(
                modifier = Modifier.testTag(
                    DEBUG_OVERLAY_VIDEO_RESOLUTION_TAG
                ),
                text = videoResText
            )
        }

        // show camera properties json button
        Button(
            modifier = Modifier.testTag(
                DEBUG_OVERLAY_SHOW_CAMERA_PROPERTIES_BUTTON
            ),
            onClick = {
                onMoveToComponent(SelectedDialog.CameraJSON)
            }
        ) {
            Text(text = "Show Camera Properties JSON")
        }

        // set zoom ratio
        Button(
            modifier = Modifier.testTag(
                DEBUG_OVERLAY_SET_ZOOM_RATIO_BUTTON
            ),
            onClick = {
                onMoveToComponent(SelectedDialog.SetZoom)
            }
        ) {
            Text(text = "Set Zoom Ratio")
        }

        // set test pattern
        Button(
            enabled = debugUiState.availableTestPatterns.size > 1,
            onClick = {
                onMoveToComponent(SelectedDialog.SetTestPattern)
            }
        ) {
            Text(text = "Set Test Pattern")
        }
    }
}

@Composable
private fun CameraPropertiesJSONDialog(cameraPropertiesJSON: String, onClose: () -> Unit) {
    BackHandler(onBack = { onClose() })
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(state = scrollState)
            .noIndicationClickable(onClick = onClose)
    ) {
        Text(
            modifier = Modifier.testTag(DEBUG_OVERLAY_CAMERA_PROPERTIES_TAG),
            text = cameraPropertiesJSON,
            fontSize = 10.sp
        )
    }
}

@Composable
private fun SetZoomRatioDialog(onChangeZoomRatio: (Float) -> Unit, onClose: () -> Unit) {
    val zoomRatioText = remember { mutableStateOf("") }
    BackHandler(onBack = { onClose() })
    Box(
        modifier = Modifier
            .fillMaxSize()
            .noIndicationClickable(onClick = onClose),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = "Enter and confirm zoom ratio")
            TextField(
                modifier = Modifier.testTag(DEBUG_OVERLAY_SET_ZOOM_RATIO_TEXT_FIELD),
                value = zoomRatioText.value,
                onValueChange = { zoomRatioText.value = it },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            Button(
                modifier = Modifier.testTag(
                    DEBUG_OVERLAY_SET_ZOOM_RATIO_SET_BUTTON
                ),
                onClick = {
                    try {
                        // no-op if confirmed with empty entry
                        if (zoomRatioText.value.isEmpty()) {
                            onClose()
                        } else {
                            val newRatio = zoomRatioText.value.toFloat()
                            onChangeZoomRatio(newRatio)
                        }
                    } catch (_: NumberFormatException) {
                        Log.d(TAG, "Zoom ratio should be a float")
                    }
                    onClose()
                }
            ) {
                Text(text = "Confirm")
            }
        }
    }
}

@Composable
private fun SetTestPatternDialog(
    onSetTestPattern: (TestPattern) -> Unit,
    selectedTestPattern: TestPattern,
    availableTestPatterns: Set<TestPattern>,
    onClose: () -> Unit
) {
    BackHandler(onBack = { onClose() })
    Column(
        modifier = Modifier
            .fillMaxSize()
            .noIndicationClickable(onClick = onClose)
    ) {
        Text(text = "Select test pattern")
        val sortedTestPatterns = remember(availableTestPatterns) {
            availableTestPatterns.sortedBy { if (it == TestPattern.Off) "" else it.toString() }
        }
        LazyColumn {
            items(sortedTestPatterns) { testPattern ->
                FilledIconToggleButton(
                    modifier = Modifier.fillMaxWidth(),
                    checked = testPattern == selectedTestPattern,
                    onCheckedChange = { selected ->
                        if (selected) {
                            onSetTestPattern(testPattern)
                        }
                    }
                ) {
                    Text("$testPattern")
                }
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.End
        ) {
            TextButton(
                onClick = { onClose() }
            ) {
                Text(text = "Close")
            }
        }
    }
}

@Composable
private fun Modifier.noIndicationClickable(onClick: () -> Unit): Modifier = this.clickable(
    interactionSource = remember { MutableInteractionSource() },
    indication = null,
    onClick = onClick
)

private enum class SelectedDialog {
    None,
    CameraJSON,
    SetZoom,
    SetTestPattern
}

@Preview(name = "Compact Portrait", showBackground = true)
@Composable
private fun DebugLayoutReadoutCompactPreview() {
    MaterialTheme(colorScheme = darkColorScheme()) {
        DebugLayoutReadout(
            state = DebugLayoutReadoutState(
                widthDp = 412,
                heightDp = 915,
                cameraLayoutMode = "COMPACT",
                activeLayoutName = "CompactPortraitLayout",
                isCompactPortraitLayout = true
            )
        )
    }
}

@Preview(name = "Foldable", showBackground = true)
@Composable
private fun DebugLayoutReadoutFoldablePreview() {
    MaterialTheme(colorScheme = darkColorScheme()) {
        DebugLayoutReadout(
            state = DebugLayoutReadoutState(
                widthDp = 852,
                heightDp = 883,
                cameraLayoutMode = "FOLDABLE",
                activeLayoutName = "FoldableLayout"
            )
        )
    }
}

@Preview(name = "Tablet Portrait", showBackground = true)
@Composable
private fun DebugLayoutReadoutTabletPortraitPreview() {
    MaterialTheme(colorScheme = darkColorScheme()) {
        DebugLayoutReadout(
            state = DebugLayoutReadoutState(
                widthDp = 800,
                heightDp = 1280,
                cameraLayoutMode = "TABLET_PORTRAIT",
                activeLayoutName = "TabletPortraitLayout"
            )
        )
    }
}
