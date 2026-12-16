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
package com.google.jetpackcamera.settings.ui

import android.content.res.Configuration
import android.icu.text.MessageFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.toUpperCase
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.jetpackcamera.model.AspectRatio
import com.google.jetpackcamera.model.DarkMode
import com.google.jetpackcamera.model.FlashMode
import com.google.jetpackcamera.model.GridType
import com.google.jetpackcamera.model.LensFacing
import com.google.jetpackcamera.model.LowLightBoostPriority
import com.google.jetpackcamera.model.MirrorMode
import com.google.jetpackcamera.model.StabilizationMode
import com.google.jetpackcamera.model.TARGET_FPS_15
import com.google.jetpackcamera.model.TARGET_FPS_30
import com.google.jetpackcamera.model.TARGET_FPS_60
import com.google.jetpackcamera.model.TARGET_FPS_AUTO
import com.google.jetpackcamera.model.UNLIMITED_VIDEO_DURATION
import com.google.jetpackcamera.model.VideoQuality
import com.google.jetpackcamera.settings.AspectRatioUiState
import com.google.jetpackcamera.settings.AudioUiState
import com.google.jetpackcamera.settings.DarkModeUiState
import com.google.jetpackcamera.settings.DefaultCaptureSubModeUiState
import com.google.jetpackcamera.settings.DisabledRationale
import com.google.jetpackcamera.settings.FIVE_SECONDS_DURATION
import com.google.jetpackcamera.settings.FlashUiState
import com.google.jetpackcamera.settings.FlipLensUiState
import com.google.jetpackcamera.settings.FpsUiState
import com.google.jetpackcamera.settings.GridTypeUiState
import com.google.jetpackcamera.settings.LocationUiState
import com.google.jetpackcamera.settings.LowLightBoostPriorityUiState
import com.google.jetpackcamera.settings.MaxVideoDurationUiState
import com.google.jetpackcamera.settings.MirrorModeUiState
import com.google.jetpackcamera.settings.R
import com.google.jetpackcamera.settings.SIXTY_SECONDS_DURATION
import com.google.jetpackcamera.settings.SingleSelectableState
import com.google.jetpackcamera.settings.StabilizationUiState
import com.google.jetpackcamera.settings.TEN_SECONDS_DURATION
import com.google.jetpackcamera.settings.THIRTY_SECONDS_DURATION
import com.google.jetpackcamera.settings.VideoQualityUiState
import com.google.jetpackcamera.settings.ui.theme.SettingsPreviewTheme

/**
 * MAJOR SETTING UI COMPONENTS
 * these are ready to be popped into the ui
 */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsPageHeader(
    title: String,
    navBack: () -> Unit,
    modifier: Modifier = Modifier,
    scrollBehavior: TopAppBarScrollBehavior? = null
) {
    TopAppBar(
        modifier = modifier,
        title = {
            Text(title)
        },
        navigationIcon = {
            IconButton(
                modifier = Modifier.testTag(BACK_BUTTON),
                onClick = { navBack() }
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_arrow_back),
                    contentDescription = stringResource(id = R.string.nav_back_accessibility)
                )
            }
        },
        scrollBehavior = scrollBehavior
    )
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        modifier = modifier
            .padding(start = 20.dp, top = 10.dp),
        text = title,
        color = MaterialTheme.colorScheme.primary,
        fontSize = 18.sp
    )
}

@Composable
fun DarkModeSetting(
    darkModeUiState: DarkModeUiState,
    setDarkMode: (DarkMode) -> Unit,
    modifier: Modifier = Modifier
) {
    BasicPopupSetting(
        modifier = modifier.testTag(BTN_OPEN_DIALOG_SETTING_DARK_MODE_TAG),
        title = stringResource(id = R.string.dark_mode_title),
        leadingIcon = null,
        enabled = true,
        description = when (darkModeUiState) {
            is DarkModeUiState.Enabled -> {
                when (darkModeUiState.currentDarkMode) {
                    DarkMode.SYSTEM -> stringResource(id = R.string.dark_mode_description_system)
                    DarkMode.DARK -> stringResource(id = R.string.dark_mode_description_dark)
                    DarkMode.LIGHT -> stringResource(id = R.string.dark_mode_description_light)
                }
            }
        },
        popupContents = {
            Column(Modifier.selectableGroup()) {
                SingleChoiceSelector(
                    modifier = modifier.testTag(BTN_DIALOG_DARK_MODE_OPTION_ON_TAG),
                    text = stringResource(id = R.string.dark_mode_selector_dark),
                    selected = darkModeUiState.currentDarkMode == DarkMode.DARK,
                    enabled = true,
                    onClick = { setDarkMode(DarkMode.DARK) }
                )
                SingleChoiceSelector(
                    modifier = modifier.testTag(BTN_DIALOG_DARK_MODE_OPTION_OFF_TAG),
                    text = stringResource(id = R.string.dark_mode_selector_light),
                    selected = darkModeUiState.currentDarkMode == DarkMode.LIGHT,
                    enabled = true,
                    onClick = { setDarkMode(DarkMode.LIGHT) }
                )
                SingleChoiceSelector(
                    modifier = modifier.testTag(BTN_DIALOG_DARK_MODE_OPTION_SYSTEM_TAG),
                    text = stringResource(id = R.string.dark_mode_selector_system),
                    selected = darkModeUiState.currentDarkMode == DarkMode.SYSTEM,
                    enabled = true,
                    onClick = { setDarkMode(DarkMode.SYSTEM) }
                )
            }
        }
    )
}

/**
 * Setting row and dialog for selecting the composition grid drawn over the camera preview.
 *
 * @param gridTypeUiState The current [GridTypeUiState].
 * @param setGridType Callback invoked with the [GridType] selected in the dialog.
 * @param modifier The [Modifier] applied to the setting row.
 */
@Composable
fun GridTypeSetting(
    gridTypeUiState: GridTypeUiState,
    setGridType: (GridType) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentGridType = when (gridTypeUiState) {
        is GridTypeUiState.Enabled -> gridTypeUiState.currentGridType
    }
    BasicPopupSetting(
        modifier = modifier.testTag(BTN_OPEN_DIALOG_SETTING_GRID_TYPE_TAG),
        title = stringResource(id = R.string.grid_type_title),
        leadingIcon = null,
        enabled = true,
        description = gridTypeLabel(currentGridType),
        popupContents = {
            Column(Modifier.selectableGroup()) {
                for (gridType in GridType.entries) {
                    SingleChoiceSelector(
                        modifier = Modifier.testTag(gridType.optionTestTag()),
                        text = gridTypeLabel(gridType),
                        selected = currentGridType == gridType,
                        enabled = true,
                        onClick = { setGridType(gridType) }
                    )
                }
            }
        }
    )
}

@Composable
private fun gridTypeLabel(gridType: GridType): String = when (gridType) {
    GridType.NONE -> stringResource(id = R.string.grid_type_selector_none)
    GridType.THREE_BY_THREE ->
        stringResource(id = R.string.grid_type_selector_columns_by_rows, 3, 3)
    GridType.FOUR_BY_FOUR ->
        stringResource(id = R.string.grid_type_selector_columns_by_rows, 4, 4)
    GridType.GOLDEN_RATIO -> stringResource(id = R.string.grid_type_selector_golden_ratio)
}

private fun GridType.optionTestTag(): String = when (this) {
    GridType.NONE -> BTN_DIALOG_GRID_TYPE_OPTION_NONE_TAG
    GridType.THREE_BY_THREE -> BTN_DIALOG_GRID_TYPE_OPTION_THREE_BY_THREE_TAG
    GridType.FOUR_BY_FOUR -> BTN_DIALOG_GRID_TYPE_OPTION_FOUR_BY_FOUR_TAG
    GridType.GOLDEN_RATIO -> BTN_DIALOG_GRID_TYPE_OPTION_GOLDEN_RATIO_TAG
}

@Composable
fun DefaultCameraFacing(
    modifier: Modifier = Modifier,
    lensUiState: FlipLensUiState,
    setDefaultLensFacing: (LensFacing) -> Unit
) {
    val description = stringResource(
        when (lensUiState.currentLensFacing) {
            LensFacing.FRONT -> R.string.default_facing_camera_description_front
            LensFacing.BACK -> R.string.default_facing_camera_description_back
        }
    )
    SwitchSettingUI(
        modifier = modifier
            .testTag(BTN_SWITCH_SETTING_LENS_FACING_TAG)
            .semantics {
                stateDescription = description
            },
        title = stringResource(id = R.string.default_facing_camera_title),
        description = when (lensUiState) {
            is FlipLensUiState.Disabled -> {
                disabledRationaleString(disabledRationale = lensUiState.disabledRationale)
            }

            is FlipLensUiState.Enabled -> {
                null
            }
        },
        leadingIcon = null,
        onSwitchChanged = { on ->
            setDefaultLensFacing(if (on) LensFacing.FRONT else LensFacing.BACK)
        },
        settingValue = lensUiState.currentLensFacing == LensFacing.FRONT,
        enabled = lensUiState is FlipLensUiState.Enabled
    )
}

/**
 * A switch setting component that toggles whether the registered default capture sub-mode override
 * is enabled.
 *
 * When [defaultCaptureSubModeUiState] is [DefaultCaptureSubModeUiState.Enabled], renders a
 * toggleable switch displaying the formatted sub-mode label and active/inactive description. When
 * [DefaultCaptureSubModeUiState.Disabled], renders a disabled switch showing
 * [DefaultCaptureSubModeUiState.Disabled.isEnabled] with the corresponding rationale description.
 * When [DefaultCaptureSubModeUiState.Hidden], renders nothing.
 *
 * @param defaultCaptureSubModeUiState the current UI state for the default capture sub-mode toggle.
 * @param setDefaultCaptureSubModeEnabled callback invoked when the user toggles the switch.
 * @param modifier the [Modifier] to be applied to this setting item.
 */
@Composable
internal fun DefaultCaptureSubModeSetting(
    defaultCaptureSubModeUiState: DefaultCaptureSubModeUiState,
    setDefaultCaptureSubModeEnabled: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val subModeLabel = when (defaultCaptureSubModeUiState) {
        is DefaultCaptureSubModeUiState.Enabled ->
            stringResource(defaultCaptureSubModeUiState.subModeLabelResId)
        is DefaultCaptureSubModeUiState.Disabled ->
            stringResource(defaultCaptureSubModeUiState.subModeLabelResId)
        DefaultCaptureSubModeUiState.Hidden -> return
    }
    SwitchSettingUI(
        modifier = modifier.testTag(BTN_SWITCH_SETTING_DEFAULT_CAPTURE_SUB_MODE_TAG),
        title = stringResource(id = R.string.default_capture_sub_mode_title, subModeLabel),
        description = when (defaultCaptureSubModeUiState) {
            is DefaultCaptureSubModeUiState.Enabled -> {
                if (defaultCaptureSubModeUiState.isEnabled) {
                    stringResource(
                        R.string.default_capture_sub_mode_description_on,
                        subModeLabel
                    )
                } else {
                    stringResource(
                        R.string.default_capture_sub_mode_description_off,
                        subModeLabel
                    )
                }
            }
            is DefaultCaptureSubModeUiState.Disabled -> {
                disabledRationaleString(
                    disabledRationale = defaultCaptureSubModeUiState.disabledRationale
                )
            }
            DefaultCaptureSubModeUiState.Hidden -> null
        },
        leadingIcon = null,
        onSwitchChanged = setDefaultCaptureSubModeEnabled,
        settingValue = when (defaultCaptureSubModeUiState) {
            is DefaultCaptureSubModeUiState.Enabled -> defaultCaptureSubModeUiState.isEnabled
            is DefaultCaptureSubModeUiState.Disabled -> defaultCaptureSubModeUiState.isEnabled
            DefaultCaptureSubModeUiState.Hidden -> false
        },
        enabled = defaultCaptureSubModeUiState is DefaultCaptureSubModeUiState.Enabled
    )
}

@Composable
fun FlashModeSetting(
    flashUiState: FlashUiState,
    setFlashMode: (FlashMode) -> Unit,
    modifier: Modifier = Modifier
) {
    BasicPopupSetting(
        modifier = modifier.testTag(BTN_OPEN_DIALOG_SETTING_FLASH_TAG),
        title = stringResource(id = R.string.flash_mode_title),
        leadingIcon = null,
        enabled = flashUiState is FlashUiState.Enabled,
        description =
        when (flashUiState) {
            is FlashUiState.Enabled -> when (flashUiState.currentFlashMode) {
                FlashMode.AUTO -> stringResource(id = R.string.flash_mode_description_auto)
                FlashMode.ON -> stringResource(id = R.string.flash_mode_description_on)
                FlashMode.OFF -> stringResource(id = R.string.flash_mode_description_off)
                FlashMode.LOW_LIGHT_BOOST -> stringResource(
                    id = R.string.flash_mode_description_llb
                )
            }

            is FlashUiState.Disabled -> disabledRationaleString(flashUiState.disabledRationale)
        },
        popupContents = {
            if (flashUiState is FlashUiState.Enabled) {
                Column(Modifier.selectableGroup()) {
                    SingleChoiceSelector(
                        modifier = Modifier.testTag(BTN_DIALOG_FLASH_OPTION_AUTO_TAG),
                        text = stringResource(id = R.string.flash_mode_selector_auto),
                        selected = flashUiState.currentFlashMode == FlashMode.AUTO,
                        selectableState = flashUiState.autoSelectableState,
                        onClick = { setFlashMode(FlashMode.AUTO) }
                    )

                    SingleChoiceSelector(
                        modifier = Modifier.testTag(BTN_DIALOG_FLASH_OPTION_ON_TAG),
                        text = stringResource(id = R.string.flash_mode_selector_on),
                        selected = flashUiState.currentFlashMode == FlashMode.ON,
                        selectableState = flashUiState.onSelectableState,
                        onClick = { setFlashMode(FlashMode.ON) }
                    )

                    SingleChoiceSelector(
                        modifier = Modifier.testTag(BTN_DIALOG_FLASH_OPTION_LLB_TAG),
                        text = stringResource(id = R.string.flash_mode_selector_llb),
                        selected = flashUiState.currentFlashMode == FlashMode.LOW_LIGHT_BOOST,
                        selectableState = flashUiState.lowLightSelectableState,
                        onClick = { setFlashMode(FlashMode.LOW_LIGHT_BOOST) }
                    )

                    SingleChoiceSelector(
                        modifier = Modifier.testTag(BTN_DIALOG_FLASH_OPTION_OFF_TAG),
                        text = stringResource(id = R.string.flash_mode_selector_off),
                        selected = flashUiState.currentFlashMode == FlashMode.OFF,
                        enabled = true,
                        onClick = { setFlashMode(FlashMode.OFF) }
                    )
                }
            }
        }
    )
}

/**
 * A setting item that opens a single-choice dialog for selecting the camera [AspectRatio].
 *
 * The row displays the currently selected ratio as its description, and the dialog presents
 * the available aspect ratios (3:4, 1:1, 9:16) as radio button options.
 *
 * @param aspectRatioUiState The current [AspectRatioUiState] containing the selected aspect ratio.
 * @param setAspectRatio Callback invoked when the user selects a new [AspectRatio].
 * @param modifier [Modifier] to be applied to the setting row.
 */
@Composable
fun AspectRatioSetting(
    aspectRatioUiState: AspectRatioUiState,
    setAspectRatio: (AspectRatio) -> Unit,
    modifier: Modifier = Modifier
) {
    BasicPopupSetting(
        modifier = modifier.testTag(BTN_OPEN_DIALOG_SETTING_ASPECT_RATIO_TAG),
        title = stringResource(id = R.string.aspect_ratio_title),
        leadingIcon = null,
        description = when (aspectRatioUiState) {
            is AspectRatioUiState.Enabled -> when (aspectRatioUiState.currentAspectRatio) {
                AspectRatio.THREE_FOUR -> stringResource(
                    id = R.string.aspect_ratio_description_3_4
                )

                AspectRatio.ONE_ONE -> stringResource(
                    id = R.string.aspect_ratio_description_1_1
                )

                AspectRatio.NINE_SIXTEEN -> stringResource(
                    id = R.string.aspect_ratio_description_9_16
                )
            }

            is AspectRatioUiState.Disabled ->
                disabledRationaleString(aspectRatioUiState.disabledRationale)
        },
        enabled = aspectRatioUiState is AspectRatioUiState.Enabled,
        popupContents = {
            if (aspectRatioUiState is AspectRatioUiState.Enabled) {
                Column(Modifier.selectableGroup()) {
                    SingleChoiceSelector(
                        modifier = Modifier.testTag(BTN_DIALOG_ASPECT_RATIO_OPTION_3_4_TAG),
                        text = stringResource(id = R.string.aspect_ratio_selector_3_4),
                        selected = aspectRatioUiState.currentAspectRatio == AspectRatio.THREE_FOUR,
                        selectableState = aspectRatioUiState.threeFourState,
                        onClick = { setAspectRatio(AspectRatio.THREE_FOUR) }
                    )
                    SingleChoiceSelector(
                        modifier = Modifier.testTag(BTN_DIALOG_ASPECT_RATIO_OPTION_1_1_TAG),
                        text = stringResource(id = R.string.aspect_ratio_selector_1_1),
                        selected = aspectRatioUiState.currentAspectRatio == AspectRatio.ONE_ONE,
                        selectableState = aspectRatioUiState.oneOneState,
                        onClick = { setAspectRatio(AspectRatio.ONE_ONE) }
                    )
                    SingleChoiceSelector(
                        modifier = Modifier.testTag(BTN_DIALOG_ASPECT_RATIO_OPTION_9_16_TAG),
                        text = stringResource(id = R.string.aspect_ratio_selector_9_16),
                        selected = aspectRatioUiState.currentAspectRatio ==
                            AspectRatio.NINE_SIXTEEN,
                        selectableState = aspectRatioUiState.nineSixteenState,
                        onClick = { setAspectRatio(AspectRatio.NINE_SIXTEEN) }
                    )
                }
            }
        }
    )
}

@Composable
fun LowLightBoostPrioritySetting(
    lowLightBoostPriorityUiState: LowLightBoostPriorityUiState,
    setLowLightBoostPriority: (LowLightBoostPriority) -> Unit,
    modifier: Modifier = Modifier
) {
    BasicPopupSetting(
        modifier = modifier.testTag(BTN_OPEN_DIALOG_SETTING_LOW_LIGHT_BOOST_PRIORITY_TAG),
        title = stringResource(R.string.low_light_boost_priority_title),
        leadingIcon = null,
        enabled = true,
        description =
        if (lowLightBoostPriorityUiState is LowLightBoostPriorityUiState.Enabled) {
            when (lowLightBoostPriorityUiState.currentLowLightBoostPriority) {
                LowLightBoostPriority.PRIORITIZE_AE_MODE -> stringResource(
                    id = R.string.low_light_boost_priority_description_ae_mode
                )

                LowLightBoostPriority.PRIORITIZE_GOOGLE_PLAY_SERVICES -> stringResource(
                    id = R.string.low_light_boost_priority_description_camera_effect
                )
            }
        } else {
            TODO("low light boost priority currently has no disabled criteria")
        },
        popupContents = {
            Column(Modifier.selectableGroup()) {
                SingleChoiceSelector(
                    modifier = Modifier.testTag(
                        BTN_DIALOG_LOW_LIGHT_BOOST_PRIORITY_OPTION_AE_MODE_TAG
                    ),
                    text = stringResource(id = R.string.low_light_boost_priority_selector_ae_mode),
                    selected = lowLightBoostPriorityUiState.currentLowLightBoostPriority ==
                        LowLightBoostPriority.PRIORITIZE_AE_MODE,
                    enabled = true,
                    onClick = { setLowLightBoostPriority(LowLightBoostPriority.PRIORITIZE_AE_MODE) }
                )
                SingleChoiceSelector(
                    modifier = Modifier.testTag(
                        BTN_DIALOG_LOW_LIGHT_BOOST_PRIORITY_OPTION_GOOGLE_PLAY_SERVICES_TAG
                    ),
                    text = stringResource(
                        id = R.string.low_light_boost_priority_selector_camera_effect
                    ),
                    selected = lowLightBoostPriorityUiState.currentLowLightBoostPriority ==
                        LowLightBoostPriority.PRIORITIZE_GOOGLE_PLAY_SERVICES,
                    enabled = true,
                    onClick = {
                        setLowLightBoostPriority(
                            LowLightBoostPriority.PRIORITIZE_GOOGLE_PLAY_SERVICES
                        )
                    }
                )
            }
        }
    )
}

private fun getMaxVideoDurationTestTag(videoDuration: Long): String = when (videoDuration) {
    UNLIMITED_VIDEO_DURATION -> BTN_DIALOG_VIDEO_DURATION_OPTION_UNLIMITED_TAG
    FIVE_SECONDS_DURATION -> BTN_DIALOG_VIDEO_DURATION_OPTION_1S_TAG
    TEN_SECONDS_DURATION -> BTN_DIALOG_VIDEO_DURATION_OPTION_10S_TAG
    THIRTY_SECONDS_DURATION -> BTN_DIALOG_VIDEO_DURATION_OPTION_30S_TAG
    SIXTY_SECONDS_DURATION -> BTN_DIALOG_VIDEO_DURATION_OPTION_60S_TAG
    else -> BTN_DIALOG_VIDEO_DURATION_OPTION_UNLIMITED_TAG
}

@Composable
fun MaxVideoDurationSetting(
    maxVideoDurationUiState: MaxVideoDurationUiState.Enabled,
    setMaxDuration: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    BasicPopupSetting(
        modifier = modifier.testTag(BTN_OPEN_DIALOG_SETTING_VIDEO_DURATION_TAG),
        enabled = true,
        title = stringResource(R.string.duration_title),
        leadingIcon = null,
        description = when (val maxDuration = maxVideoDurationUiState.currentMaxDurationMillis) {
            UNLIMITED_VIDEO_DURATION -> stringResource(R.string.duration_description_none)
            else -> {
                val seconds = (maxDuration / 1000).toInt()
                MessageFormat.format(
                    stringResource(R.string.duration_description_seconds),
                    mapOf("count" to seconds)
                )
            }
        },
        popupContents = {
            Column(Modifier.selectableGroup()) {
                SingleChoiceSelector(
                    modifier = modifier.testTag(
                        getMaxVideoDurationTestTag(
                            UNLIMITED_VIDEO_DURATION
                        )
                    ),
                    enabled = true,
                    text = stringResource(R.string.duration_description_none),
                    selected = maxVideoDurationUiState.currentMaxDurationMillis
                        == UNLIMITED_VIDEO_DURATION,
                    onClick = { setMaxDuration(UNLIMITED_VIDEO_DURATION) }
                )
                listOf(
                    FIVE_SECONDS_DURATION,
                    TEN_SECONDS_DURATION,
                    THIRTY_SECONDS_DURATION,
                    SIXTY_SECONDS_DURATION
                ).forEach { maxDuration ->
                    val seconds = (maxDuration / 1000).toInt()
                    SingleChoiceSelector(
                        modifier = Modifier.testTag(getMaxVideoDurationTestTag(maxDuration)),
                        enabled = true,
                        text = MessageFormat.format(
                            stringResource(R.string.duration_description_seconds),
                            mapOf("count" to seconds)
                        ),
                        selected = maxVideoDurationUiState.currentMaxDurationMillis == maxDuration,
                        onClick = { setMaxDuration(maxDuration) }
                    )
                }
            }
        }
    )
}

private fun getTargetFpsTestTag(fpsOption: Int): String = when (fpsOption) {
    TARGET_FPS_15 -> BTN_DIALOG_FPS_OPTION_15_TAG
    TARGET_FPS_30 -> BTN_DIALOG_FPS_OPTION_30_TAG
    TARGET_FPS_60 -> BTN_DIALOG_FPS_OPTION_60_TAG
    TARGET_FPS_AUTO -> BTN_DIALOG_FPS_OPTION_AUTO_TAG
    else -> TODO("Unhandled FPS option for test tag: $fpsOption")
}

@Composable
fun TargetFpsSetting(
    fpsUiState: FpsUiState,
    setTargetFps: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    BasicPopupSetting(
        modifier = modifier.testTag(BTN_OPEN_DIALOG_SETTING_FPS_TAG),
        title = stringResource(id = R.string.fps_title),
        enabled = fpsUiState is FpsUiState.Enabled,
        leadingIcon = null,
        description = if (fpsUiState is FpsUiState.Enabled) {
            when (fpsUiState.currentSelection) {
                TARGET_FPS_15 -> stringResource(id = R.string.fps_description, TARGET_FPS_15)
                TARGET_FPS_30 -> stringResource(id = R.string.fps_description, TARGET_FPS_30)
                TARGET_FPS_60 -> stringResource(id = R.string.fps_description, TARGET_FPS_60)
                TARGET_FPS_AUTO -> stringResource(id = R.string.fps_description_auto)
                else -> TODO("Unhandled Target FPS")
            }
        } else {
            disabledRationaleString((fpsUiState as FpsUiState.Disabled).disabledRationale)
        },
        popupContents = {
            if (fpsUiState is FpsUiState.Enabled) {
                Column(Modifier.selectableGroup()) {
                    Text(
                        modifier = Modifier.testTag(getTargetFpsTestTag(TARGET_FPS_AUTO)),
                        text = stringResource(id = R.string.fps_stabilization_disclaimer),
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )

                    SingleChoiceSelector(
                        text = stringResource(id = R.string.fps_selector_auto),
                        selected = fpsUiState.currentSelection == TARGET_FPS_AUTO,
                        onClick = { setTargetFps(TARGET_FPS_AUTO) },
                        selectableState = fpsUiState.fpsAutoState
                    )
                    listOf(TARGET_FPS_15, TARGET_FPS_30, TARGET_FPS_60).forEach { fpsOption ->
                        SingleChoiceSelector(
                            modifier = Modifier.testTag(getTargetFpsTestTag(fpsOption)),
                            text = "%d".format(fpsOption),
                            selected = fpsUiState.currentSelection == fpsOption,
                            onClick = { setTargetFps(fpsOption) },
                            selectableState = when (fpsOption) {
                                TARGET_FPS_15 -> fpsUiState.fpsFifteenState
                                TARGET_FPS_30 -> fpsUiState.fpsThirtyState
                                else -> fpsUiState.fpsSixtyState
                            }
                        )
                    }
                }
            }
        }
    )
}

/**
 * Returns the description text depending on the preview/video stabilization configuration.
 * On - preview is on and video is NOT off.
 * High Quality - preview is unspecified and video is ON.
 * Off - Every other configuration.
 */
private fun getStabilizationStringRes(stabilizationMode: StabilizationMode): Int =
    when (stabilizationMode) {
        StabilizationMode.OFF -> R.string.stabilization_description_off
        StabilizationMode.AUTO -> R.string.stabilization_description_auto
        StabilizationMode.ON -> R.string.stabilization_description_on
        StabilizationMode.HIGH_QUALITY -> R.string.stabilization_description_high_quality
        StabilizationMode.OPTICAL -> R.string.stabilization_description_optical
    }

private fun getVideoQualityStringRes(videoQuality: VideoQuality): Int = when (videoQuality) {
    VideoQuality.UNSPECIFIED -> R.string.video_quality_value_auto
    VideoQuality.SD -> R.string.video_quality_value_sd
    VideoQuality.HD -> R.string.video_quality_value_hd
    VideoQuality.FHD -> R.string.video_quality_value_fhd
    VideoQuality.UHD -> R.string.video_quality_value_uhd
}

private fun getVideoQualitySecondaryStringRes(videoQuality: VideoQuality): Int =
    when (videoQuality) {
        VideoQuality.UNSPECIFIED -> R.string.video_quality_value_auto_info
        VideoQuality.SD -> R.string.video_quality_value_sd_info
        VideoQuality.HD -> R.string.video_quality_value_hd_info
        VideoQuality.FHD -> R.string.video_quality_value_fhd_info
        VideoQuality.UHD -> R.string.video_quality_value_uhd_info
    }

private fun getVideoQualityOptionTestTag(quality: VideoQuality): String = when (quality) {
    VideoQuality.UNSPECIFIED -> BTN_DIALOG_VIDEO_QUALITY_OPTION_UNSPECIFIED_TAG
    VideoQuality.SD -> BTN_DIALOG_VIDEO_QUALITY_OPTION_SD_TAG
    VideoQuality.HD -> BTN_DIALOG_VIDEO_QUALITY_OPTION_HD_TAG
    VideoQuality.FHD -> BTN_DIALOG_VIDEO_QUALITY_OPTION_FHD_TAG
    VideoQuality.UHD -> BTN_DIALOG_VIDEO_QUALITY_OPTION_UHD_TAG
}

/**
 * A Setting to set preview and video stabilization.
 *
 * ON - Both preview and video are stabilized.
 * HIGH_QUALITY - Video will be stabilized, preview might be stabilized, depending on the device.
 * OFF - Preview and video stabilization is disabled.
 *
 * @param stabilizationUiState the state for this setting.
 */
@Composable
fun StabilizationSetting(
    stabilizationUiState: StabilizationUiState,
    setStabilizationMode: (StabilizationMode) -> Unit,
    modifier: Modifier = Modifier
) {
    // entire setting disabled when no available fps or target fps = 60
    // stabilization is unsupported >30 fps
    BasicPopupSetting(
        modifier = modifier.testTag(BTN_OPEN_DIALOG_SETTING_VIDEO_STABILIZATION_TAG),
        title = stringResource(R.string.video_stabilization_title),
        leadingIcon = null,
        enabled = stabilizationUiState is StabilizationUiState.Enabled,
        description = when (stabilizationUiState) {
            is StabilizationUiState.Enabled ->
                stringResource(
                    id = getStabilizationStringRes(stabilizationUiState.currentStabilizationMode)
                )

            is StabilizationUiState.Disabled -> {
                // disabled setting description
                disabledRationaleString(stabilizationUiState.disabledRationale)
            }
        },

        popupContents = {
            Column(Modifier.selectableGroup()) {
                Text(
                    text = stringResource(id = R.string.lens_stabilization_disclaimer),
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )

                // on (preview) selector
                // disabled if target fps != (30 or off)
                // TODO(b/328223562): device always resolves to 30fps when using preview stabilization
                when (stabilizationUiState) {
                    is StabilizationUiState.Enabled -> {
                        SingleChoiceSelector(
                            modifier = Modifier.testTag(
                                BTN_DIALOG_VIDEO_STABILIZATION_OPTION_AUTO_TAG
                            ),
                            text = stringResource(id = R.string.stabilization_selector_auto),
                            secondaryText = stringResource(
                                id = R.string.stabilization_selector_auto_info
                            ),
                            selectableState = stabilizationUiState.stabilizationAutoState,
                            selected = stabilizationUiState.currentStabilizationMode
                                == StabilizationMode.AUTO,
                            onClick = {
                                setStabilizationMode(StabilizationMode.AUTO)
                            }
                        )

                        SingleChoiceSelector(
                            modifier = Modifier.testTag(
                                BTN_DIALOG_VIDEO_STABILIZATION_OPTION_ON_TAG
                            ),
                            text = stringResource(id = R.string.stabilization_selector_on),
                            secondaryText = stringResource(
                                id = R.string.stabilization_selector_on_info
                            ),
                            selectableState = stabilizationUiState.stabilizationOnState,
                            selected = stabilizationUiState.currentStabilizationMode
                                == StabilizationMode.ON,
                            onClick = {
                                setStabilizationMode(StabilizationMode.ON)
                            }
                        )

                        // high quality selector
                        // disabled if target fps = 60 (see VideoCapabilities.isStabilizationSupported)
                        SingleChoiceSelector(
                            modifier = Modifier.testTag(
                                BTN_DIALOG_VIDEO_STABILIZATION_OPTION_HIGH_QUALITY_TAG
                            ),
                            text = stringResource(
                                id = R.string.stabilization_selector_high_quality
                            ),
                            secondaryText = stringResource(
                                id = R.string.stabilization_selector_high_quality_info
                            ),
                            selectableState = stabilizationUiState.stabilizationHighQualityState,

                            selected = stabilizationUiState.currentStabilizationMode
                                == StabilizationMode.HIGH_QUALITY,
                            onClick = {
                                setStabilizationMode(StabilizationMode.HIGH_QUALITY)
                            }
                        )

                        // optical selector
                        SingleChoiceSelector(
                            modifier = Modifier.testTag(
                                BTN_DIALOG_VIDEO_STABILIZATION_OPTION_OPTICAL_TAG
                            ),
                            text = stringResource(
                                id = R.string.stabilization_selector_optical
                            ),
                            secondaryText = stringResource(
                                id = R.string.stabilization_selector_optical_info
                            ),
                            selectableState = stabilizationUiState.stabilizationOpticalState,

                            selected = stabilizationUiState.currentStabilizationMode
                                == StabilizationMode.OPTICAL,
                            onClick = {
                                setStabilizationMode(StabilizationMode.OPTICAL)
                            }
                        )

                        // off selector
                        SingleChoiceSelector(
                            modifier = Modifier.testTag(
                                BTN_DIALOG_VIDEO_STABILIZATION_OPTION_OFF_TAG
                            ),
                            text = stringResource(id = R.string.stabilization_selector_off),
                            selected = stabilizationUiState.currentStabilizationMode
                                == StabilizationMode.OFF,
                            onClick = {
                                setStabilizationMode(StabilizationMode.OFF)
                            },
                            enabled = true
                        )
                    }

                    else -> {}
                }
            }
        }
    )
}

@Composable
fun VideoQualitySetting(
    videQualityUiState: VideoQualityUiState,
    setVideoQuality: (VideoQuality) -> Unit,
    modifier: Modifier = Modifier
) {
    BasicPopupSetting(
        modifier = modifier.testTag(BTN_OPEN_DIALOG_SETTING_VIDEO_QUALITY_TAG),
        title = stringResource(R.string.video_quality_title),
        leadingIcon = null,
        enabled = videQualityUiState is VideoQualityUiState.Enabled,
        description = when (videQualityUiState) {
            is VideoQualityUiState.Enabled ->
                stringResource(getVideoQualityStringRes(videQualityUiState.currentVideoQuality))

            is VideoQualityUiState.Disabled -> {
                disabledRationaleString(
                    disabledRationale = videQualityUiState.disabledRationale
                )
            }
        },
        popupContents = {
            Column(Modifier.selectableGroup()) {
                SingleChoiceSelector(
                    modifier = Modifier.testTag(
                        getVideoQualityOptionTestTag(VideoQuality.UNSPECIFIED)
                    ),
                    text = stringResource(getVideoQualityStringRes(VideoQuality.UNSPECIFIED)),
                    secondaryText = stringResource(
                        getVideoQualitySecondaryStringRes(
                            VideoQuality.UNSPECIFIED
                        )
                    ),
                    selected = (videQualityUiState as VideoQualityUiState.Enabled)
                        .currentVideoQuality == VideoQuality.UNSPECIFIED,
                    selectableState = videQualityUiState.videoQualityAutoState,
                    onClick = { setVideoQuality(VideoQuality.UNSPECIFIED) }
                )
                listOf(VideoQuality.SD, VideoQuality.HD, VideoQuality.FHD, VideoQuality.UHD)
                    .forEach { videoQuality ->
                        SingleChoiceSelector(
                            modifier = Modifier.testTag(getVideoQualityOptionTestTag(videoQuality)),
                            text = stringResource(getVideoQualityStringRes(videoQuality)),
                            secondaryText = stringResource(
                                getVideoQualitySecondaryStringRes(
                                    videoQuality
                                )
                            ),
                            selected = videQualityUiState.currentVideoQuality == videoQuality,
                            selectableState = videQualityUiState.getSelectableState(videoQuality),
                            onClick = { setVideoQuality(videoQuality) }
                        )
                    }
            }
        }
    )
}

/**
 * A settings item that renders a toggle switch for mirroring front camera photos and videos.
 *
 * The switch is on for any [MirrorMode] other than [MirrorMode.OFF]. Turning it on selects
 * [MirrorMode.ON_FRONT_ONLY].
 *
 * @param modifier Modifier to be applied to the setting layout.
 * @param mirrorModeUiState The current [MirrorModeUiState].
 * @param setMirrorMode Callback invoked with the selected [MirrorMode] when the user toggles the
 *   switch.
 */
@Composable
fun MirrorFrontCameraSetting(
    modifier: Modifier = Modifier,
    mirrorModeUiState: MirrorModeUiState,
    setMirrorMode: (MirrorMode) -> Unit
) {
    val isMirrored = when (mirrorModeUiState) {
        is MirrorModeUiState.Enabled -> mirrorModeUiState.currentMirrorMode != MirrorMode.OFF
    }
    SwitchSettingUI(
        modifier = modifier.testTag(BTN_SWITCH_SETTING_MIRROR_FRONT_CAMERA_TAG),
        title = stringResource(id = R.string.mirror_front_camera_title),
        description = if (isMirrored) {
            stringResource(R.string.mirror_front_camera_description_on)
        } else {
            stringResource(R.string.mirror_front_camera_description_off)
        },
        leadingIcon = null,
        onSwitchChanged = { on ->
            setMirrorMode(if (on) MirrorMode.ON_FRONT_ONLY else MirrorMode.OFF)
        },
        settingValue = isMirrored,
        enabled = true
    )
}

@Composable
fun RecordingAudioSetting(
    modifier: Modifier = Modifier,
    audioUiState: AudioUiState,
    setDefaultAudio: (Boolean) -> Unit
) {
    SwitchSettingUI(
        modifier = modifier.testTag(BTN_SWITCH_SETTING_ENABLE_AUDIO_TAG),
        title = stringResource(id = R.string.audio_title),
        description = when (audioUiState) {
            is AudioUiState.Enabled.On -> {
                stringResource(R.string.audio_selector_on)
            }

            is AudioUiState.Enabled.Mute -> {
                stringResource(R.string.audio_selector_off)
            }

            is AudioUiState.Disabled -> {
                disabledRationaleString(disabledRationale = audioUiState.disabledRationale)
            }
        },
        leadingIcon = null,
        onSwitchChanged = { on -> setDefaultAudio(on) },
        settingValue = when (audioUiState) {
            is AudioUiState.Enabled.On -> true
            is AudioUiState.Disabled, is AudioUiState.Enabled.Mute -> false
        },
        enabled = audioUiState is AudioUiState.Enabled
    )
}

/**
 * A settings item that renders a toggle switch for enabling or disabling location geotagging.
 *
 * @param modifier Modifier to be applied to the setting layout.
 * @param locationUiState The current [LocationUiState] controlling title, rationale, and state.
 * @param onLocationToggled Callback invoked when the user toggles the switch.
 */
@Composable
fun LocationSetting(
    modifier: Modifier = Modifier,
    locationUiState: LocationUiState,
    onLocationToggled: (Boolean) -> Unit
) {
    if (locationUiState is LocationUiState.Hidden) return

    SwitchSettingUI(
        modifier = modifier.testTag(BTN_SWITCH_SETTING_LOCATION_TAG),
        title = stringResource(id = R.string.location_setting_title),
        description = when (locationUiState) {
            is LocationUiState.Enabled.On -> {
                stringResource(R.string.location_setting_description_on)
            }

            is LocationUiState.Enabled.Off -> {
                stringResource(R.string.location_setting_description_off)
            }

            is LocationUiState.Disabled -> {
                disabledRationaleString(disabledRationale = locationUiState.disabledRationale)
            }

            LocationUiState.Hidden -> ""
        },
        leadingIcon = null,
        onSwitchChanged = onLocationToggled,
        settingValue = when (locationUiState) {
            is LocationUiState.Enabled.On -> true
            is LocationUiState.Disabled,
            is LocationUiState.Enabled.Off,
            LocationUiState.Hidden -> false
        },
        enabled = true // always clickable to allow on-demand permission prompts
    )
}

@Composable
fun VersionInfo(versionName: String, modifier: Modifier = Modifier, buildType: String = "") {
    SettingUI(
        modifier = modifier,
        title = stringResource(id = R.string.version_info_title),
        leadingIcon = null,
        enabled = true
    ) {
        val versionString = versionName +
            if (buildType.isNotEmpty()) {
                "/${buildType.toUpperCase(Locale.current)}"
            } else {
                ""
            }
        Text(text = versionString, modifier = Modifier.testTag(TEXT_SETTING_APP_VERSION_TAG))
    }
}

/*
 * Setting UI sub-Components
 * small and whimsical :)
 * don't use these directly, use them to build the ready-to-use setting components
 */

/** a composable for creating a simple popup setting **/

@Composable
fun BasicPopupSetting(
    title: String,
    description: String?,
    leadingIcon: @Composable (() -> Unit)?,
    popupContents: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean,
    popupStatus: MutableState<Boolean> = remember { mutableStateOf(false) }
) {
    SettingUI(
        modifier = modifier.clickable(enabled = enabled) { popupStatus.value = true },
        title = title,
        enabled = enabled,
        description = description,
        leadingIcon = leadingIcon,
        trailingContent = null
    )
    if (popupStatus.value) {
        AlertDialog(
            modifier = Modifier.semantics { testTagsAsResourceId = true },
            onDismissRequest = { popupStatus.value = false },
            confirmButton = {
                TextButton(
                    onClick = { popupStatus.value = false },
                    modifier = Modifier.testTag(CLOSE_BUTTON)
                ) {
                    Text(text = stringResource(R.string.dialog_close))
                }
            },
            title = { Text(text = title) },
            text = {
                // Apply a scroll state to ensure content is reachable
                val scrollState = rememberScrollState()
                Column(
                    modifier = Modifier
                        .testTag(CONTAINER_DIALOG_CONTENTS)
                        .verticalScroll(scrollState)
                ) {
                    MaterialTheme(
                        colorScheme = MaterialTheme.colorScheme.copy(surface = Color.Transparent),
                        content = popupContents
                    )
                }
            }
        )
    }
}

/**
 * A composable for creating a setting with a Switch.
 *
 * <p> the value should correspond to the setting's UI state value. the switch will only change
 * appearance if the UI state has been successfully updated
 */
@Composable
fun SwitchSettingUI(
    title: String,
    description: String?,
    leadingIcon: @Composable (() -> Unit)?,
    onSwitchChanged: (Boolean) -> Unit,
    settingValue: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    SettingUI(
        modifier = modifier
            .toggleable(
                enabled = enabled,
                role = Role.Switch,
                value = settingValue,
                onValueChange = { value -> onSwitchChanged(value) }
            ),
        enabled = enabled,
        title = title,
        description = description,
        leadingIcon = leadingIcon,
        trailingContent = {
            Switch(
                enabled = enabled,
                checked = settingValue,
                onCheckedChange = null
            )
        }
    )
}

/**
 * A composable used as a template used to construct other settings components
 */
@Composable
fun SettingUI(
    title: String,
    leadingIcon: @Composable (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean,
    description: String? = null,
    trailingContent: @Composable (() -> Unit)?
) {
    ListItem(
        modifier = modifier,
        headlineContent = {
            if (enabled) {
                Text(title)
            } else {
                Text(text = title, color = LocalContentColor.current.copy(alpha = .7f))
            }
        },
        supportingContent = {
            if (description != null) {
                if (enabled) {
                    Text(description)
                } else {
                    Text(
                        text = description,
                        color = LocalContentColor.current.copy(alpha = .7f)
                    )
                }
            }
        },
        leadingContent = leadingIcon,
        trailingContent = trailingContent
    )
}

/**
 * A [SingleChoiceSelector] that is enabled when [selectableState] is selectable. A disabled option
 * shows the reason it is disabled in place of [secondaryText], so it is also read by
 * accessibility services.
 */
@Composable
fun SingleChoiceSelector(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    selectableState: SingleSelectableState,
    modifier: Modifier = Modifier,
    secondaryText: String? = null
) {
    SingleChoiceSelector(
        text = text,
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        secondaryText = when (selectableState) {
            is SingleSelectableState.Disabled ->
                disabledRationaleString(selectableState.disabledRationale)
            SingleSelectableState.Selectable -> secondaryText
        },
        enabled = selectableState is SingleSelectableState.Selectable
    )
}

/**
 * A component for a single-choice selector for a multiple choice list
 */
@Composable
fun SingleChoiceSelector(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryText: String? = null,
    enabled: Boolean
) {
    Row(
        modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
                enabled = enabled
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingUI(
            title = text,
            description = secondaryText,
            enabled = enabled,
            leadingIcon = {
                RadioButton(
                    selected = selected,
                    onClick = null,
                    enabled = enabled
                )
            },
            trailingContent = null
        )
    }
}

@Composable
@ReadOnlyComposable
fun disabledRationaleString(disabledRationale: DisabledRationale): String =
    when (disabledRationale) {
        is DisabledRationale.DeviceUnsupportedRationale -> stringResource(

            disabledRationale.reasonTextResId,
            stringResource(disabledRationale.affectedSettingNameResId)
        )

        is DisabledRationale.FpsUnsupportedRationale -> stringResource(
            disabledRationale.reasonTextResId,
            stringResource(disabledRationale.affectedSettingNameResId),
            disabledRationale.currentFps
        )

        is DisabledRationale.LensUnsupportedRationale -> stringResource(
            disabledRationale.reasonTextResId,
            stringResource(disabledRationale.affectedSettingNameResId)
        )

        is DisabledRationale.StabilizationUnsupportedRationale -> stringResource(
            disabledRationale.reasonTextResId,
            stringResource(disabledRationale.affectedSettingNameResId)
        )

        is DisabledRationale.VideoQualityUnsupportedRationale -> stringResource(
            disabledRationale.reasonTextResId,
            stringResource(disabledRationale.affectedSettingNameResId)
        )

        is DisabledRationale.PermissionRecordAudioNotGrantedRationale -> stringResource(
            disabledRationale.reasonTextResId,
            stringResource(disabledRationale.affectedSettingNameResId)
        )

        is DisabledRationale.PermissionLocationNotGrantedRationale -> stringResource(
            disabledRationale.reasonTextResId,
            stringResource(disabledRationale.affectedSettingNameResId)
        )

        is DisabledRationale.UltraHdrUnsupportedRationale -> stringResource(
            disabledRationale.reasonTextResId,
            stringResource(disabledRationale.affectedSettingNameResId)
        )

        is DisabledRationale.CaptureSubModeActiveRationale -> stringResource(
            disabledRationale.reasonTextResId,
            stringResource(disabledRationale.affectedSettingNameResId),
            stringResource(disabledRationale.captureSubModeLabelResId)
        )
    }

@Preview(name = "Light Mode")
@Preview(name = "Dark Mode", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun Preview_VersionInfo() {
    SettingsPreviewTheme {
        VersionInfo(versionName = "0.1.0", buildType = "debug")
    }
}

@Preview(name = "Light Mode")
@Preview(name = "Dark Mode", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun Preview_Popup() {
    SettingsPreviewTheme {
        BasicPopupSetting(
            title = "Test Popup",
            description = "Test Description",
            leadingIcon = null,
            popupContents = {
                Column(Modifier.selectableGroup()) {
                    Text(
                        text = "Test sub-text",
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    SingleChoiceSelector(
                        text = "Option 1",
                        selected = true,
                        enabled = true,
                        onClick = { }
                    )
                    SingleChoiceSelector(
                        text = "Option 2",
                        selected = false,
                        enabled = true,
                        onClick = { }
                    )
                }
            },
            enabled = true,
            popupStatus = remember { mutableStateOf(true) }
        )
    }
}
