/*
 * Copyright (C) 2025 The Android Open Source Project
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
package com.google.jetpackcamera.ui.components.capture.quicksettings.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.google.jetpackcamera.model.AspectRatio
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.model.DEFAULT_HDR_DYNAMIC_RANGE
import com.google.jetpackcamera.model.DEFAULT_HDR_IMAGE_OUTPUT
import com.google.jetpackcamera.model.DynamicRange
import com.google.jetpackcamera.model.FlashMode
import com.google.jetpackcamera.model.ImageOutputFormat
import com.google.jetpackcamera.ui.components.capture.BTN_QUICK_SETTINGS_CAPTURE_MODE_OPTION_IMAGE_ONLY
import com.google.jetpackcamera.ui.components.capture.BTN_QUICK_SETTINGS_CAPTURE_MODE_OPTION_STANDARD
import com.google.jetpackcamera.ui.components.capture.BTN_QUICK_SETTINGS_CAPTURE_MODE_OPTION_VIDEO_ONLY
import com.google.jetpackcamera.ui.components.capture.BTN_QUICK_SETTINGS_FLASH_OPTION_AUTO
import com.google.jetpackcamera.ui.components.capture.BTN_QUICK_SETTINGS_FLASH_OPTION_LOW_LIGHT_BOOST
import com.google.jetpackcamera.ui.components.capture.BTN_QUICK_SETTINGS_FLASH_OPTION_OFF
import com.google.jetpackcamera.ui.components.capture.BTN_QUICK_SETTINGS_FLASH_OPTION_ON
import com.google.jetpackcamera.ui.components.capture.BTN_QUICK_SETTINGS_HDR_OPTION_OFF
import com.google.jetpackcamera.ui.components.capture.BTN_QUICK_SETTINGS_HDR_OPTION_ON
import com.google.jetpackcamera.ui.components.capture.IndicatorPillIcon
import com.google.jetpackcamera.ui.components.capture.LocalCameraControlBackgroundStyle
import com.google.jetpackcamera.ui.components.capture.QUICK_SETTINGS_DROP_DOWN
import com.google.jetpackcamera.ui.components.capture.QUICK_SETTINGS_RATIO_1_1_BUTTON
import com.google.jetpackcamera.ui.components.capture.QUICK_SETTINGS_RATIO_3_4_BUTTON
import com.google.jetpackcamera.ui.components.capture.QUICK_SETTINGS_RATIO_9_16_BUTTON
import com.google.jetpackcamera.ui.components.capture.R
import com.google.jetpackcamera.ui.components.capture.ROW_QUICK_SETTINGS_ASPECT_RATIO
import com.google.jetpackcamera.ui.components.capture.ROW_QUICK_SETTINGS_CAPTURE_MODE
import com.google.jetpackcamera.ui.components.capture.ROW_QUICK_SETTINGS_FLASH
import com.google.jetpackcamera.ui.components.capture.ROW_QUICK_SETTINGS_HDR
import com.google.jetpackcamera.ui.components.capture.SETTINGS_BUTTON
import com.google.jetpackcamera.ui.components.capture.animateToUpright
import com.google.jetpackcamera.ui.components.capture.containerColor
import com.google.jetpackcamera.ui.components.capture.layout.CameraLayoutDefaults
import com.google.jetpackcamera.ui.components.capture.layout.LocalCameraLayoutSolution
import com.google.jetpackcamera.ui.components.capture.quicksettings.CameraAspectRatio
import com.google.jetpackcamera.ui.components.capture.quicksettings.CameraCaptureMode
import com.google.jetpackcamera.ui.components.capture.quicksettings.CameraDynamicRange
import com.google.jetpackcamera.ui.components.capture.quicksettings.CameraFlashMode
import com.google.jetpackcamera.ui.components.capture.quicksettings.QuickSettingsEnum
import com.google.jetpackcamera.ui.components.capture.rememberLastNonNull
import com.google.jetpackcamera.ui.uistate.SingleSelectableUiState
import com.google.jetpackcamera.ui.uistate.capture.AspectRatioUiState
import com.google.jetpackcamera.ui.uistate.capture.CaptureModeUiState
import com.google.jetpackcamera.ui.uistate.capture.FlashModeUiState
import com.google.jetpackcamera.ui.uistate.capture.HdrUiState

private object Tokens {
    val SettingRowLabelEndPadding = 12.dp
}

// ////////////////////////////////////////////////////
//
// quick settings navigation components
//
// ////////////////////////////////////////////////////
/**
 * Circular medium icon button (`56.dp × 56.dp` at full scale) that toggles the quick settings
 * panel.
 *
 * The container background adapts to viewfinder overlap via [LocalCameraControlBackgroundStyle]
 * (`20%` white over a black background, `60%` black over the viewfinder). When disabled, the
 * container keeps its overlap-aware background color while the icon dims to `38%` opacity. Both
 * container and icon scale down uniformly when the adaptive layout solver compacts the bottom
 * toolbar row.
 *
 * @param isOpen Whether the quick settings panel is currently open.
 * @param onClick The behavior for when this button is clicked.
 * @param modifier The modifier for this component.
 * @param enabled Whether this button is enabled.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ToggleQuickSettingsButton(
    isOpen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val layoutSolution = LocalCameraLayoutSolution.current
    val toolbarScale = layoutSolution?.toolbarHeight?.let { toolbarHeight ->
        (toolbarHeight / CameraLayoutDefaults.BottomToolbarHeight).coerceIn(0f, 1f)
    } ?: 1f
    val baseButtonSize = IconButtonDefaults.mediumContainerSize()
    val buttonSize = DpSize(
        width = baseButtonSize.width * toolbarScale,
        height = baseButtonSize.height * toolbarScale
    )
    val openDescription = stringResource(R.string.quick_settings_toggle_open_description)
    val closedDescription = stringResource(R.string.quick_settings_toggle_closed_description)
    val containerColor = LocalCameraControlBackgroundStyle.current.containerColor
    IconButton(
        modifier = modifier
            .size(buttonSize)
            .testTag(QUICK_SETTINGS_DROP_DOWN)
            .semantics {
                testTag = QUICK_SETTINGS_DROP_DOWN
                contentDescription = if (isOpen) {
                    openDescription
                } else {
                    closedDescription
                }
            },
        onClick = onClick,
        enabled = enabled,
        colors = IconButtonDefaults.iconButtonColors(
            // Set the background color of the button
            containerColor = containerColor,
            // Set the color of the icon inside the button
            contentColor = Color.White,
            disabledContainerColor = containerColor,
            disabledContentColor = Color.White.copy(alpha = 0.38f)
        )
    ) {
        Icon(
            modifier = Modifier
                .size(IconButtonDefaults.mediumIconSize * toolbarScale)
                .animateToUpright(),
            painter = painterResource(R.drawable.settings_photo_camera_icon),
            contentDescription = null
        )
    }
}

/**
 * A button within the quick settings menu that will navigate to the default settings screen
 */
@Composable
internal fun QuickNavSettings(onNavigateToSettings: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.End
    ) {
        Button(
            modifier = Modifier.testTag(SETTINGS_BUTTON),
            onClick = onNavigateToSettings,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primaryFixed,
                contentColor = MaterialTheme.colorScheme.onPrimaryFixed
            ),
            content = { Text(text = stringResource(R.string.quick_settings_more_text)) }
        )
    }
}

/**
 * A row component in the quick settings menu that allows the user to select the capture mode.
 *
 * @param modifier The [Modifier] to be applied to this row.
 * @param onSetCaptureMode Callback invoked when a new capture mode is selected.
 * @param captureModeUiState The current [CaptureModeUiState] representing available and selected
 * modes.
 */
@Composable
internal fun CaptureModeRow(
    modifier: Modifier = Modifier,
    onSetCaptureMode: (CaptureMode) -> Unit,
    captureModeUiState: CaptureModeUiState
) {
    if (captureModeUiState is CaptureModeUiState.Available) {
        val enum = when (captureModeUiState.selectedCaptureMode) {
            CaptureMode.STANDARD -> CameraCaptureMode.STANDARD
            CaptureMode.IMAGE_ONLY -> CameraCaptureMode.IMAGE_ONLY
            CaptureMode.VIDEO_ONLY -> CameraCaptureMode.VIDEO_ONLY
        }

        QuickSettingsListRow(
            modifier = modifier.testTag(ROW_QUICK_SETTINGS_CAPTURE_MODE),
            title = stringResource(id = R.string.quick_settings_title_capture_mode),
            stateSubtitle = stringResource(enum.getTextResId()),
            items = captureModeUiState.availableCaptureModes,
            selectedItem = captureModeUiState.selectedCaptureMode,
            onItemClick = onSetCaptureMode,
            testTagMapper = { mode ->
                when (mode) {
                    CaptureMode.STANDARD -> BTN_QUICK_SETTINGS_CAPTURE_MODE_OPTION_STANDARD
                    CaptureMode.IMAGE_ONLY -> BTN_QUICK_SETTINGS_CAPTURE_MODE_OPTION_IMAGE_ONLY
                    CaptureMode.VIDEO_ONLY -> BTN_QUICK_SETTINGS_CAPTURE_MODE_OPTION_VIDEO_ONLY
                }
            },
            enumMapper = { mode ->
                when (mode) {
                    CaptureMode.STANDARD -> CameraCaptureMode.STANDARD
                    CaptureMode.IMAGE_ONLY -> CameraCaptureMode.IMAGE_ONLY
                    CaptureMode.VIDEO_ONLY -> CameraCaptureMode.VIDEO_ONLY
                }
            }
        )
    }
}

/**
 * A row component in the quick settings menu that allows the user to toggle HDR (High Dynamic
 * Range) settings.
 *
 * @param modifier The [Modifier] to be applied to this row.
 * @param onClick Callback invoked when HDR is toggled, providing the selected [DynamicRange] and
 * [ImageOutputFormat].
 * @param hdrUiState The current [HdrUiState] representing HDR availability and selection.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun HdrRow(
    modifier: Modifier = Modifier,
    onClick: (DynamicRange, ImageOutputFormat) -> Unit,
    hdrUiState: HdrUiState
) {
    val isSupported = hdrUiState is HdrUiState.Available && hdrUiState.isSupported
    val isHdrOn = isSupported &&
        (
            hdrUiState.selectedDynamicRange == DEFAULT_HDR_DYNAMIC_RANGE ||
                hdrUiState.selectedImageFormat == DEFAULT_HDR_IMAGE_OUTPUT
            )

    QuickSettingsListRow(
        modifier = modifier.testTag(ROW_QUICK_SETTINGS_HDR),
        title = stringResource(id = R.string.quick_settings_title_hdr),
        stateSubtitle = if (isHdrOn) {
            stringResource(R.string.quick_settings_dynamic_range_hdr)
        } else {
            stringResource(R.string.quick_settings_dynamic_range_sdr)
        },
        items = listOf(
            SingleSelectableUiState.SelectableUi(true),
            SingleSelectableUiState.SelectableUi(false)
        ),
        selectedItem = isHdrOn,
        onItemClick = { hdrEnabled ->
            if (hdrEnabled) {
                onClick(DEFAULT_HDR_DYNAMIC_RANGE, DEFAULT_HDR_IMAGE_OUTPUT)
            } else {
                onClick(DynamicRange.SDR, ImageOutputFormat.JPEG)
            }
        },
        testTagMapper = { hdrEnabled ->
            if (hdrEnabled) BTN_QUICK_SETTINGS_HDR_OPTION_ON else BTN_QUICK_SETTINGS_HDR_OPTION_OFF
        },
        enumMapper = { hdrEnabled ->
            if (hdrEnabled) CameraDynamicRange.HDR else CameraDynamicRange.SDR
        },
        isItemEnabled = { item -> !item.value || isSupported }
    )
}

/**
 * A row component in the quick settings menu that allows the user to select the aspect ratio.
 *
 * @param modifier The [Modifier] to be applied to this row.
 * @param onSetAspectRatio Callback invoked when a new aspect ratio is selected.
 * @param aspectRatioUiState The current [AspectRatioUiState] representing available and selected
 * aspect ratios.
 */
@Composable
internal fun AspectRatioRow(
    modifier: Modifier = Modifier,
    onSetAspectRatio: (AspectRatio) -> Unit,
    aspectRatioUiState: AspectRatioUiState
) {
    if (aspectRatioUiState is AspectRatioUiState.Available) {
        val currentAspectRatio = aspectRatioUiState.selectedAspectRatio.toCameraAspectRatio()
        QuickSettingsListRow(
            modifier = modifier.testTag(ROW_QUICK_SETTINGS_ASPECT_RATIO),
            title = stringResource(id = R.string.quick_settings_title_aspect_ratio),
            stateSubtitle = stringResource(
                id = aspectRatioUiState.selectedAspectRatio.toSubtitleStringRes()
            ),
            stateContentDescription = stringResource(currentAspectRatio.getDescriptionResId()),
            items = aspectRatioUiState.availableAspectRatios,
            selectedItem = aspectRatioUiState.selectedAspectRatio,
            onItemClick = onSetAspectRatio,
            testTagMapper = { ratio ->
                when (ratio) {
                    AspectRatio.THREE_FOUR -> QUICK_SETTINGS_RATIO_3_4_BUTTON
                    AspectRatio.NINE_SIXTEEN -> QUICK_SETTINGS_RATIO_9_16_BUTTON
                    AspectRatio.ONE_ONE -> QUICK_SETTINGS_RATIO_1_1_BUTTON
                }
            },
            enumMapper = AspectRatio::toCameraAspectRatio
        )
    }
}

/**
 * A row component in the quick settings menu that allows the user to select the flash mode.
 *
 * @param modifier The [Modifier] to be applied to this row.
 * @param onSetFlashMode Callback invoked when a new flash mode is selected.
 * @param flashModeUiState The current [FlashModeUiState] representing available and selected flash
 * modes.
 */
@Composable
internal fun FlashRow(
    modifier: Modifier = Modifier,
    onSetFlashMode: (FlashMode) -> Unit,
    flashModeUiState: FlashModeUiState
) {
    if (flashModeUiState is FlashModeUiState.Available) {
        QuickSettingsListRow(
            modifier = modifier.testTag(ROW_QUICK_SETTINGS_FLASH),
            title = stringResource(id = R.string.quick_settings_title_flash_mode),
            stateSubtitle = stringResource(
                id = flashModeUiState.selectedFlashMode.toSubtitleStringRes()
            ),
            items = flashModeUiState.availableFlashModes,
            selectedItem = flashModeUiState.selectedFlashMode,
            onItemClick = onSetFlashMode,
            testTagMapper = { mode ->
                when (mode) {
                    FlashMode.OFF -> BTN_QUICK_SETTINGS_FLASH_OPTION_OFF
                    FlashMode.ON -> BTN_QUICK_SETTINGS_FLASH_OPTION_ON
                    FlashMode.AUTO -> BTN_QUICK_SETTINGS_FLASH_OPTION_AUTO
                    FlashMode.LOW_LIGHT_BOOST -> BTN_QUICK_SETTINGS_FLASH_OPTION_LOW_LIGHT_BOOST
                }
            },
            enumMapper = { mode ->
                when (mode) {
                    FlashMode.OFF -> CameraFlashMode.OFF
                    FlashMode.ON -> CameraFlashMode.ON
                    FlashMode.AUTO -> CameraFlashMode.AUTO
                    FlashMode.LOW_LIGHT_BOOST ->
                        if (flashModeUiState.isLowLightBoostActive) {
                            CameraFlashMode.LOW_LIGHT_BOOST_ACTIVE
                        } else {
                            CameraFlashMode.LOW_LIGHT_BOOST_INACTIVE
                        }
                }
            }
        )
    }
}

// ////////////////////////////////////////////////////
//
// subcomponents used to build completed components
//
// ////////////////////////////////////////////////////

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun <T> QuickSettingsListRow(
    title: String,
    stateSubtitle: String,
    items: List<SingleSelectableUiState<T>>,
    selectedItem: T,
    onItemClick: (T) -> Unit,
    enumMapper: (T) -> QuickSettingsEnum,
    testTagMapper: (T) -> String,
    modifier: Modifier = Modifier,
    stateContentDescription: String? = null,
    isItemEnabled: (
        SingleSelectableUiState<T>
    ) -> Boolean = { it is SingleSelectableUiState.SelectableUi }
) {
    SettingRow(
        modifier = modifier,
        title = title,
        stateSubtitle = stateSubtitle,
        stateContentDescription = stateContentDescription
    ) {
        items.forEachIndexed { index, selectableItem ->
            val value = selectableItem.value
            val isSelected = value == selectedItem
            val enumVal = enumMapper(value)
            val testTag = testTagMapper(value)
            val enabled = isItemEnabled(selectableItem)

            val shapes = when {
                items.size == 1 -> ToggleButtonDefaults.shapesFor(ButtonDefaults.MinHeight)
                index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                index == items.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }

            QuickSettingToggleSelectorButton(
                modifier = Modifier.testTag(testTag),
                enum = enumVal,
                onClick = { onItemClick(value) },
                isSelected = isSelected,
                enabled = enabled,
                shapes = shapes
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SettingRow(
    title: String,
    stateSubtitle: String,
    modifier: Modifier = Modifier,
    stateContentDescription: String? = null,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(2.dp),
    buttons: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp, horizontal = 16.dp)
            .semantics { isTraversalGroup = true },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = Tokens.SettingRowLabelEndPadding)
                .semantics(mergeDescendants = true) {}
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium
            )
            Text(
                modifier = if (stateContentDescription != null) {
                    Modifier.semantics { contentDescription = stateContentDescription }
                } else {
                    Modifier
                },
                text = stateSubtitle,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primaryFixed
            )
        }

        Row(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = horizontalArrangement,
            verticalAlignment = Alignment.CenterVertically,
            content = buttons
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun QuickSettingToggleSelectorButton(
    modifier: Modifier = Modifier,
    enum: QuickSettingsEnum,
    onClick: () -> Unit,
    isSelected: Boolean = false,
    enabled: Boolean = true,
    shapes: ToggleButtonShapes = ToggleButtonDefaults.shapesFor(ButtonDefaults.MinHeight)
) {
    QuickSettingToggleSelectorButton(
        modifier = modifier,
        accessibilityText = stringResource(id = enum.getDescriptionResId()),
        onClick = { onClick() },
        isSelected = isSelected,
        enabled = enabled,
        painter = enum.getPainter(),
        shapes = shapes
    )
}

/**
 * A customizable toggle button used within the quick settings menu.
 *
 * @param onClick The lambda function to be invoked when the button is clicked.
 * @param accessibilityText The content description for accessibility purposes.
 * @param painter The [Painter] for the icon displayed inside the button.
 * @param modifier The [Modifier] to be applied to this composable.
 * @param isSelected A boolean indicating whether the button is currently in a highlighted
 * (selected) state.
 * @param enabled A boolean indicating whether the button is interactive.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun QuickSettingToggleSelectorButton(
    onClick: () -> Unit,
    accessibilityText: String,
    painter: Painter,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    enabled: Boolean = true,
    shapes: ToggleButtonShapes = ToggleButtonDefaults.shapesFor(ButtonDefaults.MinHeight)
) {
    ToggleButton(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .semantics { role = Role.RadioButton },
        checked = isSelected,
        enabled = enabled,
        onCheckedChange = { _ -> onClick() },
        shapes = shapes,
        colors = ToggleButtonDefaults.colors(
            containerColor = MaterialTheme.colorScheme.onSecondaryFixedVariant,
            checkedContainerColor = MaterialTheme.colorScheme.primaryFixed,
            contentColor = MaterialTheme.colorScheme.secondaryFixed,
            checkedContentColor = MaterialTheme.colorScheme.onPrimaryFixed
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Icon(
            modifier = Modifier.size(IconButtonDefaults.mediumIconSize),
            painter = painter,
            contentDescription = accessibilityText
        )
    }
}

/**
 * An indicator showing the current HDR status (SDR vs HDR).
 *
 * @param hdrUiState The current [HdrUiState] containing the selected dynamic range and format.
 * @param modifier The [Modifier] to be applied to this indicator.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HdrIndicator(hdrUiState: HdrUiState, modifier: Modifier = Modifier) {
    val isHdrActive =
        hdrUiState is HdrUiState.Available &&
            hdrUiState.isSupported &&
            (
                hdrUiState.selectedDynamicRange == DEFAULT_HDR_DYNAMIC_RANGE ||
                    hdrUiState.selectedImageFormat == DEFAULT_HDR_IMAGE_OUTPUT
                )
    IndicatorPillIcon(
        visible = isHdrActive,
        modifier = modifier
    ) {
        Icon(
            modifier = Modifier
                .size(IconButtonDefaults.smallIconSize)
                .animateToUpright(),
            painter = CameraDynamicRange.HDR.getPainter(),
            contentDescription = stringResource(CameraDynamicRange.HDR.getDescriptionResId())
        )
    }
}

/**
 * A composable that displays an icon indicating the current flash mode.
 *
 * @param modifier the modifier for this component.
 * @param flashModeUiState the [FlashModeUiState] for this component.
 */
@Composable
fun FlashModeIndicator(flashModeUiState: FlashModeUiState, modifier: Modifier = Modifier) {
    val activeFlashMode = if (
        flashModeUiState is FlashModeUiState.Available &&
        flashModeUiState.selectedFlashMode != FlashMode.OFF
    ) {
        flashModeUiState.selectedFlashMode.toCameraFlashMode(
            flashModeUiState.isLowLightBoostActive
        )
    } else {
        null
    }
    val displayedFlashMode = rememberLastNonNull(activeFlashMode)
    IndicatorPillIcon(
        visible = activeFlashMode != null,
        modifier = modifier
    ) {
        if (displayedFlashMode != null) {
            TopBarQuickSettingIcon(enum = displayedFlashMode)
        }
    }
}

/**
 * The top bar indicators for quick settings items.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TopBarQuickSettingIcon(enum: QuickSettingsEnum, modifier: Modifier = Modifier) {
    Icon(
        painter = enum.getPainter(),
        contentDescription = stringResource(id = enum.getDescriptionResId()),
        modifier = modifier
            .size(IconButtonDefaults.smallIconSize)
            .animateToUpright()
    )
}

private fun FlashMode.toCameraFlashMode(isActive: Boolean) = when (this) {
    FlashMode.OFF -> CameraFlashMode.OFF
    FlashMode.AUTO -> CameraFlashMode.AUTO
    FlashMode.ON -> CameraFlashMode.ON
    FlashMode.LOW_LIGHT_BOOST -> {
        when (isActive) {
            true -> CameraFlashMode.LOW_LIGHT_BOOST_ACTIVE
            false -> CameraFlashMode.LOW_LIGHT_BOOST_INACTIVE
        }
    }
}

private fun AspectRatio.toCameraAspectRatio(): CameraAspectRatio = when (this) {
    AspectRatio.THREE_FOUR -> CameraAspectRatio.THREE_FOUR
    AspectRatio.NINE_SIXTEEN -> CameraAspectRatio.NINE_SIXTEEN
    AspectRatio.ONE_ONE -> CameraAspectRatio.ONE_ONE
}

@StringRes
private fun AspectRatio.toSubtitleStringRes(): Int = when (this) {
    AspectRatio.THREE_FOUR -> R.string.quick_settings_aspect_ratio_subtitle_three_four
    AspectRatio.NINE_SIXTEEN -> R.string.quick_settings_aspect_ratio_subtitle_nine_sixteen
    AspectRatio.ONE_ONE -> R.string.quick_settings_aspect_ratio_subtitle_one_one
}

@StringRes
private fun FlashMode.toSubtitleStringRes(): Int = when (this) {
    FlashMode.OFF -> R.string.quick_settings_flash_mode_subtitle_off
    FlashMode.AUTO -> R.string.quick_settings_flash_mode_subtitle_auto
    FlashMode.ON -> R.string.quick_settings_flash_mode_subtitle_on
    FlashMode.LOW_LIGHT_BOOST -> R.string.quick_settings_flash_mode_subtitle_low_light_boost
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Preview
@Composable
private fun QuickSettingToggleButtonPreview() {
    // A sample state variable to make the preview interactive in live edit

    Box(
        modifier = Modifier
            .background(color = Color.DarkGray)
            .padding(10.dp)
    ) {
        Row(
            modifier = Modifier
                .width(300.dp)
                .height(180.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Instance 1: Unchecked state
            QuickSettingToggleSelectorButton(
                onClick = {},
                accessibilityText = "",
                painter = CameraFlashMode.OFF.getPainter(),
                isSelected = false,
                enabled = true
            )

            // Instance 2: Checked state
            QuickSettingToggleSelectorButton(
                onClick = {},
                accessibilityText = "",
                painter = CameraFlashMode.ON.getPainter(),
                isSelected = true,
                enabled = true
            )

            // Instance 3: Disabled state
            QuickSettingToggleSelectorButton(
                onClick = {},
                accessibilityText = "",
                painter = CameraFlashMode.OFF.getPainter(),
                isSelected = false,
                enabled = false
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Preview(
    name = "JCA Setting Row - Dark Mode",
    showBackground = true,
    backgroundColor = 0xFF000000
)
@Composable
private fun PreviewSettingRowDark() {
    MaterialTheme(colorScheme = darkColorScheme()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            // Consistent with Camera UI
            color = Color.Black
        ) {
            SettingRow(
                title = stringResource(R.string.quick_settings_preview_video_resolution),
                stateSubtitle = stringResource(R.string.quick_settings_preview_standard_definition)
            ) {
                // Off State (Highlighted per your screenshot)
                QuickSettingToggleSelectorButton(
                    accessibilityText = stringResource(
                        R.string.quick_settings_preview_sd_description
                    ),
                    painter = painterResource(id = R.drawable.video_resolution_sd_icon),
                    isSelected = true,
                    shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                    onClick = {}
                )
                // On State
                QuickSettingToggleSelectorButton(
                    accessibilityText = stringResource(
                        R.string.quick_settings_preview_hd_description
                    ),
                    painter = painterResource(id = R.drawable.video_resolution_hd_icon),
                    isSelected = false,
                    shapes = ButtonGroupDefaults.connectedMiddleButtonShapes(),
                    onClick = {}
                )
                // Auto State
                QuickSettingToggleSelectorButton(
                    accessibilityText = stringResource(
                        R.string.quick_settings_preview_fhd_description
                    ),
                    painter = painterResource(id = R.drawable.video_resolution_fhd_icon),
                    isSelected = false,
                    shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                    onClick = {}
                )
            }
        }
    }
}

/**
 * Shows a [ToggleQuickSettingsButton] over a gray gradient, using the
 * [LocalCameraControlBackgroundStyle] provided by the caller.
 *
 * @param enabled whether the button is interactive. When `false`, the container keeps its
 * overlap-aware background color while the icon is dimmed.
 */
@Composable
private fun PreviewToggleQuickSettingsButton(enabled: Boolean = true) {
    MaterialTheme(colorScheme = darkColorScheme()) {
        Box(
            modifier = Modifier
                .background(Brush.verticalGradient(colors = listOf(Color.Gray, Color.DarkGray)))
                .padding(8.dp)
        ) {
            ToggleQuickSettingsButton(
                isOpen = false,
                onClick = {},
                enabled = enabled
            )
        }
    }
}

/**
 * Preview of the [ToggleQuickSettingsButton] in its enabled state.
 */
@Preview
@Composable
internal fun ToggleQuickSettingsButtonEnabledPreview() {
    PreviewToggleQuickSettingsButton(enabled = true)
}

/**
 * Preview of the [ToggleQuickSettingsButton] in its disabled state.
 */
@Preview
@Composable
internal fun ToggleQuickSettingsButtonDisabledPreview() {
    PreviewToggleQuickSettingsButton(enabled = false)
}
