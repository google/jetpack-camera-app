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
package com.google.jetpackcamera.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.MultiplePermissionsState
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.google.accompanist.permissions.shouldShowRationale
import com.google.jetpackcamera.core.buildinfo.BuildInfo
import com.google.jetpackcamera.model.AspectRatio
import com.google.jetpackcamera.model.DarkMode
import com.google.jetpackcamera.model.FlashMode
import com.google.jetpackcamera.model.GridType
import com.google.jetpackcamera.model.LensFacing
import com.google.jetpackcamera.model.LowLightBoostPriority
import com.google.jetpackcamera.model.MirrorMode
import com.google.jetpackcamera.model.StabilizationMode
import com.google.jetpackcamera.model.VideoQuality
import com.google.jetpackcamera.settings.ui.AspectRatioSetting
import com.google.jetpackcamera.settings.ui.BTN_LOCATION_PERMISSION_DIALOG_CANCEL_TAG
import com.google.jetpackcamera.settings.ui.BTN_LOCATION_PERMISSION_DIALOG_CONFIRM_TAG
import com.google.jetpackcamera.settings.ui.BuildInfoPage
import com.google.jetpackcamera.settings.ui.DIALOG_LOCATION_PERMISSION_RATIONALE_TAG
import com.google.jetpackcamera.settings.ui.DarkModeSetting
import com.google.jetpackcamera.settings.ui.DefaultCameraFacing
import com.google.jetpackcamera.settings.ui.DefaultCaptureSubModeSetting
import com.google.jetpackcamera.settings.ui.FlashModeSetting
import com.google.jetpackcamera.settings.ui.GridTypeSetting
import com.google.jetpackcamera.settings.ui.LocationSetting
import com.google.jetpackcamera.settings.ui.LowLightBoostPrioritySetting
import com.google.jetpackcamera.settings.ui.MaxVideoDurationSetting
import com.google.jetpackcamera.settings.ui.MirrorFrontCameraSetting
import com.google.jetpackcamera.settings.ui.RecordingAudioSetting
import com.google.jetpackcamera.settings.ui.SETTINGS_TITLE
import com.google.jetpackcamera.settings.ui.SectionHeader
import com.google.jetpackcamera.settings.ui.SettingsPageHeader
import com.google.jetpackcamera.settings.ui.StabilizationSetting
import com.google.jetpackcamera.settings.ui.TargetFpsSetting
import com.google.jetpackcamera.settings.ui.VersionSetting
import com.google.jetpackcamera.settings.ui.VideoQualitySetting

private val LOADING_INDICATOR_SIZE = 50.dp
private const val SETTINGS_PAGE_STATE_KEY = "SettingsPage"

/**
 * Screen used for the Settings feature.
 *
 * @param onNavigateBack Callback when the user navigates back from settings.
 * @param viewModel The [SettingsViewModel] providing the settings state.
 * @param onOpenAppSettings Optional callback when user chooses to open system app settings.
 * @param buildInfo The [BuildInfo] shown in the About section and on the build information page,
 * or `null` while it is loading.
 * @param cameraSettingsSlot Slot for the camera settings section.
 * @param recordingSettingsSlot Slot for the recording settings section.
 * @param appSettingsSlot Slot for the general application settings section, or `null` for the
 * default section, whose Version row opens the build information page. The slot receives a
 * callback that opens the build information page.
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
    onOpenAppSettings: (() -> Unit)? = null,
    buildInfo: BuildInfo? = hiltViewModel<BuildInfoViewModel>().buildInfo.collectAsState().value,
    cameraSettingsSlot: @Composable () -> Unit = { DefaultCameraSettings(viewModel = viewModel) },
    recordingSettingsSlot: @Composable () -> Unit = {
        DefaultRecordingSettings(viewModel = viewModel)
    },
    appSettingsSlot: (@Composable (onOpenBuildInfo: () -> Unit) -> Unit)? = null
) {
    val buildInfoPageStatus = rememberSaveable { mutableStateOf(false) }
    val openBuildInfoPage = remember(buildInfoPageStatus) { { buildInfoPageStatus.value = true } }
    SettingsScreen(
        buildInfo = buildInfo,
        onNavigateBack = onNavigateBack,
        permissionStates = rememberMultiplePermissionsState(
            permissions = listOf(
                Manifest.permission.CAMERA,
                Manifest.permission.RECORD_AUDIO,
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        ),
        viewModel = viewModel,
        onOpenAppSettings = onOpenAppSettings,
        buildInfoPageStatus = buildInfoPageStatus,
        cameraSettingsSlot = cameraSettingsSlot,
        recordingSettingsSlot = recordingSettingsSlot,
        appSettingsSlot = {
            if (appSettingsSlot != null) {
                appSettingsSlot(openBuildInfoPage)
            } else {
                DefaultAppSettings(
                    buildInfo = buildInfo,
                    viewModel = viewModel,
                    onOpenAppSettings = onOpenAppSettings,
                    onOpenBuildInfo = openBuildInfoPage
                )
            }
        }
    )
}

/**
 * Settings screen with the build information page, which slides in below the shared top app bar
 * when the Version row is clicked.
 *
 * @param buildInfo The [BuildInfo] shown in the About section and on the build information page,
 * or `null` while it is loading.
 * @param onNavigateBack Callback when the user navigates back from settings.
 * @param permissionStates The permission states used by the settings that need permissions.
 * @param viewModel The [SettingsViewModel] providing the settings state.
 * @param onOpenAppSettings Optional callback when user chooses to open system app settings.
 * @param buildInfoPageStatus Whether the build information page is shown instead of the settings.
 * @param cameraSettingsSlot Slot for the camera settings section.
 * @param recordingSettingsSlot Slot for the recording settings section.
 * @param appSettingsSlot Slot for the general application settings section.
 */
@OptIn(ExperimentalPermissionsApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsScreen(
    buildInfo: BuildInfo?,
    onNavigateBack: () -> Unit,
    permissionStates: MultiplePermissionsState,
    viewModel: SettingsViewModel = hiltViewModel(),
    onOpenAppSettings: (() -> Unit)? = null,
    buildInfoPageStatus: MutableState<Boolean> = rememberSaveable { mutableStateOf(false) },
    cameraSettingsSlot: @Composable () -> Unit = { DefaultCameraSettings(viewModel = viewModel) },
    recordingSettingsSlot: @Composable () -> Unit = {
        DefaultRecordingSettings(viewModel = viewModel)
    },
    appSettingsSlot: @Composable () -> Unit = {
        DefaultAppSettings(
            buildInfo = buildInfo,
            viewModel = viewModel,
            onOpenAppSettings = onOpenAppSettings,
            onOpenBuildInfo = { buildInfoPageStatus.value = true }
        )
    }
) {
    viewModel.setGrantedPermissions(permissionStates)

    val uiState by viewModel.settingsUiState.collectAsState()

    // Remembered outside the animated content, so that the settings list keeps its scroll position
    // when the user returns from the build information page.
    val settingsScrollState = rememberScrollState()
    // Keeps the saveable state of the settings list, such as a pending location permission request,
    // while the animated content shows the build information page instead.
    val settingsStateHolder = rememberSaveableStateHolder()
    val settingsTopAppBarState = rememberTopAppBarState()
    val snackbarHostState = remember { SnackbarHostState() }

    val showBuildInfoPage = buildInfoPageStatus.value
    val closeBuildInfoPage = remember(buildInfoPageStatus) {
        { buildInfoPageStatus.value = false }
    }
    BackHandler(enabled = showBuildInfoPage, onBack = closeBuildInfoPage)

    // The build information page always opens scrolled to the top, so its app bar state starts
    // over each time the page opens.
    val buildInfoTopAppBarState =
        rememberSaveable(showBuildInfoPage, saver = TopAppBarState.Saver) {
            TopAppBarState(
                initialHeightOffsetLimit = -Float.MAX_VALUE,
                initialHeightOffset = 0f,
                initialContentOffset = 0f
            )
        }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(
        if (showBuildInfoPage) buildInfoTopAppBarState else settingsTopAppBarState
    )

    // The app bar stays in place and only its title and back action follow the page, while the
    // content below it slides between the settings list and the build information page.
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            SettingsPageHeader(
                modifier = Modifier.testTag(SETTINGS_TITLE),
                title = stringResource(
                    id = if (showBuildInfoPage) {
                        R.string.build_info_title
                    } else {
                        R.string.settings_title
                    }
                ),
                navBack = if (showBuildInfoPage) closeBuildInfoPage else onNavigateBack,
                scrollBehavior = scrollBehavior
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        AnimatedContent(
            targetState = showBuildInfoPage,
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize(),
            transitionSpec = {
                // Opening the build information page pushes it in from the end edge; going back
                // reverses the motion.
                val direction = if (targetState) {
                    AnimatedContentTransitionScope.SlideDirection.Start
                } else {
                    AnimatedContentTransitionScope.SlideDirection.End
                }
                slideIntoContainer(towards = direction, animationSpec = tween()) togetherWith
                    slideOutOfContainer(towards = direction, animationSpec = tween())
            },
            label = "SettingsBuildInfoTransition"
        ) { isBuildInfoPage ->
            // Both pages share one window, so a pane title lets screen readers announce the page.
            val pageTitle = stringResource(
                id = if (isBuildInfoPage) R.string.build_info_title else R.string.settings_title
            )
            val pageSemantics = Modifier.semantics { paneTitle = pageTitle }
            if (isBuildInfoPage) {
                // The page can be shown before the build information has loaded, for example when
                // it is restored after the process was recreated.
                if (buildInfo != null) {
                    BuildInfoPage(
                        buildInfo = buildInfo,
                        snackbarHostState = snackbarHostState,
                        modifier = pageSemantics
                    )
                } else {
                    LoadingIndicator(modifier = pageSemantics)
                }
            } else {
                settingsStateHolder.SaveableStateProvider(key = SETTINGS_PAGE_STATE_KEY) {
                    when (uiState) {
                        SettingsUiState.Loading -> LoadingIndicator(modifier = pageSemantics)

                        is SettingsUiState.Enabled -> Column(
                            modifier = pageSemantics
                                .fillMaxSize()
                                .background(color = MaterialTheme.colorScheme.background)
                                .verticalScroll(settingsScrollState)
                        ) {
                            cameraSettingsSlot()
                            recordingSettingsSlot()
                            appSettingsSlot()
                        }
                    }
                }
            }
        }
    }
}

/** Full-page progress indicator shown while the content of a page loads. */
@Composable
private fun LoadingIndicator(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(color = MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(modifier = Modifier.size(LOADING_INDICATOR_SIZE))
    }
}

/**
 * Stateful wrapper for the default camera settings section.
 *
 * @param customEffectSlot A slot for injecting custom camera effects.
 * @param viewModel The [SettingsViewModel] providing the settings state.
 */
@Composable
fun DefaultCameraSettings(
    customEffectSlot: @Composable () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.settingsUiState.collectAsState()
    val enabledState = uiState as? SettingsUiState.Enabled ?: return

    DefaultCameraSettings(
        customEffectSlot = customEffectSlot,
        enabledState = enabledState,
        setDefaultLensFacing = viewModel::setDefaultLensFacing,
        setMirrorMode = viewModel::setMirrorMode,
        setFlashMode = viewModel::setFlashMode,
        setTargetFrameRate = viewModel::setTargetFrameRate,
        setAspectRatio = viewModel::setAspectRatio,
        setGridType = viewModel::setGridType,
        setLowLightBoostPriority = viewModel::setLowLightBoostPriority,
        setDefaultCaptureSubModeEnabled = viewModel::setDefaultCaptureSubModeEnabled
    )
}

/**
 * Stateless default camera settings section.
 *
 * @param customEffectSlot A slot for injecting custom camera effects.
 * @param enabledState The current [SettingsUiState.Enabled] state.
 * @param setDefaultLensFacing Callback to set default lens facing.
 * @param setMirrorMode Callback to set the mirror mode.
 * @param setFlashMode Callback to set flash mode.
 * @param setTargetFrameRate Callback to set target frame rate.
 * @param setAspectRatio Callback to set aspect ratio.
 * @param setGridType Callback to set the composition grid drawn over the preview.
 * @param setLowLightBoostPriority Callback to set low light boost priority.
 * @param setDefaultCaptureSubModeEnabled Callback to set whether the default capture sub-mode is
 * enabled.
 */
@Composable
fun DefaultCameraSettings(
    customEffectSlot: @Composable () -> Unit,
    enabledState: SettingsUiState.Enabled,
    setDefaultLensFacing: (LensFacing) -> Unit,
    setMirrorMode: (MirrorMode) -> Unit,
    setFlashMode: (FlashMode) -> Unit,
    setTargetFrameRate: (Int) -> Unit,
    setAspectRatio: (AspectRatio) -> Unit,
    setGridType: (GridType) -> Unit,
    setLowLightBoostPriority: (LowLightBoostPriority) -> Unit,
    setDefaultCaptureSubModeEnabled: (Boolean) -> Unit = {}
) {
    SectionHeader(title = stringResource(id = R.string.section_title_camera_settings))

    DefaultCameraFacing(
        lensUiState = enabledState.lensFlipUiState,
        setDefaultLensFacing = setDefaultLensFacing
    )

    MirrorFrontCameraSetting(
        mirrorModeUiState = enabledState.mirrorModeUiState,
        setMirrorMode = setMirrorMode
    )

    if (enabledState.defaultCaptureSubModeUiState !is DefaultCaptureSubModeUiState.Hidden) {
        DefaultCaptureSubModeSetting(
            defaultCaptureSubModeUiState = enabledState.defaultCaptureSubModeUiState,
            setDefaultCaptureSubModeEnabled = setDefaultCaptureSubModeEnabled
        )
    }

    FlashModeSetting(
        flashUiState = enabledState.flashUiState,
        setFlashMode = setFlashMode
    )

    TargetFpsSetting(
        fpsUiState = enabledState.fpsUiState,
        setTargetFps = setTargetFrameRate
    )

    AspectRatioSetting(
        aspectRatioUiState = enabledState.aspectRatioUiState,
        setAspectRatio = setAspectRatio
    )

    GridTypeSetting(
        gridTypeUiState = enabledState.gridTypeUiState,
        setGridType = setGridType
    )

    customEffectSlot()

    LowLightBoostPrioritySetting(
        lowLightBoostPriorityUiState = enabledState.lowLightBoostPriorityUiState,
        setLowLightBoostPriority = setLowLightBoostPriority
    )
}

/**
 * Stateful wrapper for the default recording settings section.
 *
 * @param viewModel The [SettingsViewModel] providing the settings state.
 */
@Composable
fun DefaultRecordingSettings(viewModel: SettingsViewModel = hiltViewModel()) {
    val uiState by viewModel.settingsUiState.collectAsState()
    val enabledState = uiState as? SettingsUiState.Enabled ?: return

    DefaultRecordingSettings(
        enabledState = enabledState,
        setVideoAudio = viewModel::setVideoAudio,
        setMaxVideoDuration = viewModel::setMaxVideoDuration,
        setStabilizationMode = viewModel::setStabilizationMode,
        setVideoQuality = viewModel::setVideoQuality
    )
}

/**
 * Stateless default recording settings section.
 *
 * @param enabledState The current [SettingsUiState.Enabled] state.
 * @param setVideoAudio Callback to set video audio state.
 * @param setMaxVideoDuration Callback to set max video duration.
 * @param setStabilizationMode Callback to set stabilization mode.
 * @param setVideoQuality Callback to set video quality.
 */
@Composable
fun DefaultRecordingSettings(
    enabledState: SettingsUiState.Enabled,
    setVideoAudio: (Boolean) -> Unit,
    setMaxVideoDuration: (Long) -> Unit,
    setStabilizationMode: (StabilizationMode) -> Unit,
    setVideoQuality: (VideoQuality) -> Unit
) {
    SectionHeader(title = stringResource(R.string.section_title_recording_settings))

    RecordingAudioSetting(
        audioUiState = enabledState.audioUiState,
        setDefaultAudio = setVideoAudio
    )

    MaxVideoDurationSetting(
        maxVideoDurationUiState = enabledState.maxVideoDurationUiState,
        setMaxDuration = setMaxVideoDuration
    )

    StabilizationSetting(
        stabilizationUiState = enabledState.stabilizationUiState,
        setStabilizationMode = setStabilizationMode
    )

    VideoQualitySetting(
        videQualityUiState = enabledState.videoQualityUiState,
        setVideoQuality = setVideoQuality
    )
}

/**
 * Stateful wrapper for the default app settings section.
 *
 * @param buildInfo The [BuildInfo] shown in the About section, or `null` while it is loading.
 * @param viewModel The [SettingsViewModel] providing the settings state.
 * @param rememberLocationPermissionsState Creates the [MultiplePermissionsState] for the location
 * permissions. Its argument must be called with the result of each location permission request.
 * @param onOpenAppSettings Optional callback when user chooses to open system app settings.
 * @param onOpenBuildInfo Callback when the user opens the build information page, or `null` to
 * show the Version row without opening the page.
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun DefaultAppSettings(
    buildInfo: BuildInfo?,
    viewModel: SettingsViewModel = hiltViewModel(),
    rememberLocationPermissionsState: @Composable (
        onPermissionsResult: (Map<String, Boolean>) -> Unit
    ) -> MultiplePermissionsState = { onPermissionsResult ->
        rememberMultiplePermissionsState(
            permissions = listOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ),
            onPermissionsResult = onPermissionsResult
        )
    },
    onOpenAppSettings: (() -> Unit)? = null,
    onOpenBuildInfo: (() -> Unit)? = null
) {
    val uiState by viewModel.settingsUiState.collectAsState()
    val enabledState = uiState as? SettingsUiState.Enabled ?: return

    val context = LocalContext.current
    val openSettingsHandler = onOpenAppSettings ?: {
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).also(context::startActivity)
    }

    var showLocationRationaleDialog by rememberSaveable { mutableStateOf(false) }
    var hasAttemptedLocationRequest by rememberSaveable { mutableStateOf(false) }
    var pendingLocationEnable by rememberSaveable { mutableStateOf(false) }

    // Whether a rationale could be shown when the current location request was launched, or null
    // when no request is in progress.
    var rationaleAtLaunch by remember { mutableStateOf<Boolean?>(null) }
    var deniedRequestCount by remember { mutableIntStateOf(0) }

    val locationPermissionStates = rememberLocationPermissionsState { results ->
        if (results.values.none { it }) {
            deniedRequestCount++
        } else {
            rationaleAtLaunch = null
        }
    }
    val hasLocationPermission = locationPermissionStates.permissions.any { it.status.isGranted }
    val canShowLocationRationale =
        locationPermissionStates.permissions.any { it.status.shouldShowRationale }

    // Report location grants to the view model directly, so the toggle reflects a grant from this
    // section without waiting for the screen-level permission state to refresh.
    LaunchedEffect(locationPermissionStates.permissions.map { it.status }) {
        viewModel.updateGrantedPermissions(locationPermissionStates)
    }

    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission && pendingLocationEnable) {
            viewModel.setLocationEnabled(true)
            pendingLocationEnable = false
        }
    }

    // A request that ends without a grant, with no rationale available before or after it, was
    // either dismissed or denied by the system without a prompt because the user denied it
    // permanently earlier. In both cases, explain how to enable location from app settings.
    LaunchedEffect(deniedRequestCount) {
        val rationaleBeforeRequest = rationaleAtLaunch ?: return@LaunchedEffect
        rationaleAtLaunch = null
        if (!rationaleBeforeRequest && !canShowLocationRationale) {
            showLocationRationaleDialog = true
        }
    }

    DefaultAppSettings(
        buildInfo = buildInfo,
        enabledState = enabledState,
        setDarkMode = viewModel::setDarkMode,
        setLocationEnabled = { enabled ->
            if (enabled) {
                if (hasLocationPermission) {
                    viewModel.setLocationEnabled(true)
                } else {
                    pendingLocationEnable = true
                    // After a request has been denied without a rationale, the system no longer
                    // shows the prompt, so direct the user to app settings instead.
                    if (canShowLocationRationale || !hasAttemptedLocationRequest) {
                        hasAttemptedLocationRequest = true
                        rationaleAtLaunch = canShowLocationRationale
                        locationPermissionStates.launchMultiplePermissionRequest()
                    } else {
                        showLocationRationaleDialog = true
                    }
                }
            } else {
                pendingLocationEnable = false
                viewModel.setLocationEnabled(false)
            }
        },
        onOpenBuildInfo = onOpenBuildInfo
    )

    if (showLocationRationaleDialog) {
        LocationPermissionRationaleDialog(
            onConfirm = {
                showLocationRationaleDialog = false
                pendingLocationEnable = true
                openSettingsHandler()
            },
            onDismiss = {
                showLocationRationaleDialog = false
                pendingLocationEnable = false
            }
        )
    }
}

/**
 * Stateless default app settings section.
 *
 * @param buildInfo The [BuildInfo] shown in the About section, or `null` while it is loading.
 * @param enabledState The current [SettingsUiState.Enabled] state.
 * @param setDarkMode Callback to set the dark mode.
 * @param setLocationEnabled Callback to set whether location is enabled.
 * @param onOpenBuildInfo Callback when the user opens the build information page, or `null` to
 * show the Version row without opening the page.
 */
@Composable
fun DefaultAppSettings(
    buildInfo: BuildInfo?,
    enabledState: SettingsUiState.Enabled,
    setDarkMode: (DarkMode) -> Unit,
    setLocationEnabled: (Boolean) -> Unit = {},
    onOpenBuildInfo: (() -> Unit)? = null
) {
    SectionHeader(title = stringResource(id = R.string.section_title_app_settings))

    if (enabledState.locationUiState !is LocationUiState.Hidden) {
        LocationSetting(
            locationUiState = enabledState.locationUiState,
            onLocationToggled = setLocationEnabled
        )
    }

    DarkModeSetting(
        darkModeUiState = enabledState.darkModeUiState,
        setDarkMode = setDarkMode
    )

    SectionHeader(title = stringResource(id = R.string.section_title_about))

    VersionSetting(
        buildInfo = buildInfo,
        // The build information page can only be opened once the build information has loaded.
        onClick = onOpenBuildInfo?.takeIf { buildInfo != null }
    )
}

/**
 * Dialog informing the user that location permissions are required for geotagging and
 * providing an action to navigate to system app settings.
 *
 * @param onConfirm Callback when the user confirms navigating to app settings.
 * @param onDismiss Callback when the dialog is dismissed or cancelled.
 * @param modifier Modifier for the dialog layout.
 */
@Composable
fun LocationPermissionRationaleDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AlertDialog(
        modifier = modifier.testTag(DIALOG_LOCATION_PERMISSION_RATIONALE_TAG),
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(R.string.location_permission_dialog_title))
        },
        text = {
            Text(text = stringResource(R.string.location_permission_dialog_message))
        },
        confirmButton = {
            TextButton(
                modifier = Modifier.testTag(BTN_LOCATION_PERMISSION_DIALOG_CONFIRM_TAG),
                onClick = onConfirm
            ) {
                Text(text = stringResource(R.string.location_permission_dialog_open_settings))
            }
        },
        dismissButton = {
            TextButton(
                modifier = Modifier.testTag(BTN_LOCATION_PERMISSION_DIALOG_CANCEL_TAG),
                onClick = onDismiss
            ) {
                Text(text = stringResource(R.string.location_permission_dialog_cancel))
            }
        }
    )
}
