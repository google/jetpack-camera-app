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
package com.google.jetpackcamera

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.hardware.Camera
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import android.view.Surface as AndroidSurface
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.annotation.RequiresApi
import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.tracing.Trace
import com.google.jetpackcamera.MainActivityUiState.Loading
import com.google.jetpackcamera.MainActivityUiState.Success
import com.google.jetpackcamera.core.common.traceFirstFrameMainActivity
import com.google.jetpackcamera.data.camera.CameraLaunchConfigProvider
import com.google.jetpackcamera.model.CaptureEvent
import com.google.jetpackcamera.model.DarkMode
import com.google.jetpackcamera.model.DebugSettings
import com.google.jetpackcamera.model.ExternalCaptureMode
import com.google.jetpackcamera.model.ImageCaptureEvent
import com.google.jetpackcamera.model.VideoCaptureEvent
import com.google.jetpackcamera.ui.JcaApp
import com.google.jetpackcamera.ui.components.capture.LocalDisableAnimations
import com.google.jetpackcamera.ui.components.capture.LocalRestoreRequestedOrientation
import com.google.jetpackcamera.ui.theme.JetpackCameraTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.collections.emptyList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

private const val TAG = "MainActivity"
private const val LARGE_SCREEN_MIN_WIDTH_DP = 600

/**
 * Resolves whether the physical display's natural orientation ([AndroidSurface.ROTATION_0]) is
 * landscape based on the current [surfaceRotation] and physical display dimensions
 * ([displayWidth] x [displayHeight]).
 */
@VisibleForTesting
internal fun isNaturalLandscapeDisplay(
    surfaceRotation: Int,
    displayWidth: Int,
    displayHeight: Int
): Boolean = if (
    surfaceRotation == AndroidSurface.ROTATION_0 ||
    surfaceRotation == AndroidSurface.ROTATION_180
) {
    displayWidth > displayHeight
} else {
    displayHeight > displayWidth
}

/**
 * Resolves the Activity's [ActivityInfo] screen orientation policy for the current window posture.
 *
 * Full-screen portrait-natural compact handhelds (`!isInMultiWindowMode && !isNaturalLandscape &&
 * smallestScreenWidthDp < 600`) lock the window to [ActivityInfo.SCREEN_ORIENTATION_NOSENSOR] so
 * the UI counter-rotates via sensor gravity without triggering a system window rotation.
 * Multi-window panes, large screens (`smallestScreenWidthDp >= 600`), and landscape-natural
 * displays (including small tablets or landscape-natural foldables whose `smallestScreenWidthDp`
 * drops below `600` at large Display size settings) use
 * [ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED] so the OS does not pin them to landscape or apply
 * 1:1 portrait compatibility letterboxing.
 *
 * Note: Full-screen portrait-natural short compact displays (e.g. flip cover screens with
 * `smallestScreenWidthDp < 600`) intentionally remain under
 * [ActivityInfo.SCREEN_ORIENTATION_NOSENSOR] for now so their UI stays unrotated; this behavior
 * should be aligned with UX/design and verified manually on device.
 */
@VisibleForTesting
internal fun resolveRequestedOrientation(
    isInMultiWindowMode: Boolean,
    smallestScreenWidthDp: Int,
    isNaturalLandscape: Boolean = false
): Int = if (
    !isInMultiWindowMode &&
    !isNaturalLandscape &&
    smallestScreenWidthDp < LARGE_SCREEN_MIN_WIDTH_DP
) {
    ActivityInfo.SCREEN_ORIENTATION_NOSENSOR
} else {
    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
}

/**
 * Activity for the JetpackCameraApp.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var cameraLaunchConfigProvider: CameraLaunchConfigProvider
    private val viewModel: MainActivityViewModel by viewModels()
    private val splashExitController = SplashScreenExitController()

    @OptIn(ExperimentalComposeUiApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()

        // Force light content (white icons) on transparent bars instead of the default "auto"
        // styles. "auto" picks its light/dark variant from the system-wide configuration, which is
        // unrelated to this app's own theme, so on a light system the status bar icons would be
        // drawn dark on top of the black viewfinder and become invisible. Explicit styles also
        // avoid the translucent scrim "auto" applies below API 29.
        @Suppress("DEPRECATION")
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            window.attributes = window.attributes.apply {
                rotationAnimation = WindowManager.LayoutParams.ROTATION_ANIMATION_SEAMLESS
            }
        }
        updateRequestedOrientation(resources.configuration)
        addOnMultiWindowModeChangedListener { info ->
            updateRequestedOrientation(resources.configuration, info.isInMultiWindowMode)
        }
        cameraLaunchConfigProvider.setIntent(intent)
        var uiState: MainActivityUiState by mutableStateOf(Loading)

        lifecycleScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState
                    .onEach {
                        uiState = it
                    }
                    .collect()
            }
        }

        var firstFrameComplete: CompletableDeferred<Unit>? = null
        if (Trace.isEnabled()) {
            firstFrameComplete = CompletableDeferred()
            // start trace between app starting and the earliest possible completed capture
            lifecycleScope.launch {
                traceFirstFrameMainActivity(cookie = 0) {
                    firstFrameComplete.await()
                }
            }
        }

        val disableAnimations = intent?.getBooleanExtra(KEY_DISABLE_ANIMATIONS, false) ?: false
        Log.d(TAG, "LocalDisableAnimations: $disableAnimations")

        splashScreen.setKeepOnScreenCondition { uiState is Loading }
        splashScreen.setOnExitAnimationListener { splashScreenViewProvider ->
            splashExitController.onSplashScreenExit(
                provider = splashScreenViewProvider,
                disableAnimations = disableAnimations
            )
        }

        setContent {
            CompositionLocalProvider(
                LocalDisableAnimations provides disableAnimations,
                LocalRestoreRequestedOrientation provides {
                    updateRequestedOrientation(
                        configuration = resources.configuration,
                        forceUnlock = true
                    )
                }
            ) {
                when (uiState) {
                    Loading -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(50.dp))
                            Text(text = stringResource(R.string.jca_loading), color = Color.White)
                        }
                    }

                    is Success -> {
                        val isDarkTheme = isInDarkMode(uiState = uiState)
                        JetpackCameraTheme(
                            darkTheme = isDarkTheme,
                            dynamicColor = false
                        ) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .semantics {
                                        testTagsAsResourceId = true
                                    },
                                color = MaterialTheme.colorScheme.background
                            ) {
                                JcaApp(
                                    externalCaptureMode = externalCaptureMode,
                                    shouldReviewAfterCapture = shouldReviewAfterCapture,
                                    captureUris = captureUris,
                                    debugSettings = debugSettings,
                                    openAppSettings = ::openAppSettings,
                                    onStoragePermissionGranted =
                                    viewModel::refreshLastCapturedMedia,
                                    onRequestWindowColorMode = { colorMode ->
                                        // Window color mode APIs require API level 26+
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            Log.d(
                                                TAG,
                                                "Setting window color mode to:" +
                                                    " ${colorMode.toColorModeString()}"
                                            )
                                            window?.colorMode = colorMode
                                        }
                                    },
                                    onFirstFrameCaptureCompleted = {
                                        firstFrameComplete?.complete(Unit)
                                    },
                                    onCaptureEvent = captureEventCallback,
                                    isDarkTheme = isDarkTheme,
                                    onCloseCamera = ::finish
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateRequestedOrientation(newConfig)
    }

    private fun updateRequestedOrientation(
        configuration: Configuration,
        multiWindowMode: Boolean = isInMultiWindowMode,
        forceUnlock: Boolean = false
    ) {
        val targetOrientation = resolveRequestedOrientation(
            isInMultiWindowMode = multiWindowMode,
            smallestScreenWidthDp = configuration.smallestScreenWidthDp,
            isNaturalLandscape = isDisplayNaturalLandscape(configuration)
        )
        if ((forceUnlock || requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_LOCKED) &&
            requestedOrientation != targetOrientation
        ) {
            requestedOrientation = targetOrientation
        }
    }

    private fun isDisplayNaturalLandscape(configuration: Configuration): Boolean {
        val surfaceRotation = runCatching {
            ContextCompat.getDisplayOrDefault(this).rotation
        }.getOrDefault(AndroidSurface.ROTATION_0)
        val (displayWidth, displayHeight) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.maximumWindowMetrics.bounds
            if (bounds.width() > 0 && bounds.height() > 0) {
                bounds.width() to bounds.height()
            } else {
                configuration.screenWidthDp to configuration.screenHeightDp
            }
        } else {
            val dm = resources.displayMetrics
            if (dm.widthPixels > 0 && dm.heightPixels > 0) {
                dm.widthPixels to dm.heightPixels
            } else {
                configuration.screenWidthDp to configuration.screenHeightDp
            }
        }
        return isNaturalLandscapeDisplay(
            surfaceRotation = surfaceRotation,
            displayWidth = displayWidth,
            displayHeight = displayHeight
        )
    }

    private val debugSettings: DebugSettings
        get() = cameraLaunchConfigProvider.config.value.debugSettings

    private val externalCaptureMode: ExternalCaptureMode
        get() = cameraLaunchConfigProvider.config.value.externalCaptureMode

    private val Intent.shouldReviewAfterCapture: Boolean
        get() = this.getBooleanExtra(KEY_REVIEW_AFTER_CAPTURE, false)

    private val shouldReviewAfterCapture: Boolean
        get() = intent?.shouldReviewAfterCapture == true

    private val Intent.externalCaptureUri: Uri?
        get() = IntentCompat.getParcelableExtra(
            this,
            MediaStore.EXTRA_OUTPUT,
            Uri::class.java
        ) ?: this.clipData?.getItemAt(0)?.uri

    private val Intent.multipleExternalCaptureUri: List<Uri>?
        get() = this.getStringArrayListExtra(MediaStore.EXTRA_OUTPUT)?.map(Uri::parse)

    private val captureUris: List<Uri>
        get() = when (externalCaptureMode) {
            ExternalCaptureMode.ImageCapture,
            ExternalCaptureMode.VideoCapture ->
                intent?.externalCaptureUri?.let(::listOf) ?: emptyList()

            ExternalCaptureMode.MultipleImageCapture ->
                intent?.multipleExternalCaptureUri ?: emptyList()

            ExternalCaptureMode.Standard -> emptyList()
        }

    val pictureTakenUriList by lazy { arrayListOf<String>() }
    private val captureEventCallback: (CaptureEvent) -> Unit
        get() {
            return when (externalCaptureMode) {
                ExternalCaptureMode.ImageCapture -> { event ->
                    Log.d(TAG, "onImageCapture, event: $event")
                    if (event is ImageCaptureEvent.ImageCaptured) {
                        val resultIntent = Intent()
                        resultIntent.putExtra(MediaStore.EXTRA_OUTPUT, event.capturedUri)
                        setResult(RESULT_OK, resultIntent)
                        Log.d(TAG, "onImageCapture, finish()")
                        finish()
                    }
                }

                ExternalCaptureMode.VideoCapture -> { event ->
                    Log.d(TAG, "onVideoCapture, event: $event")
                    if (event is VideoCaptureEvent.VideoSaved) {
                        val resultIntent = Intent()
                        resultIntent.putExtra(MediaStore.EXTRA_OUTPUT, event.savedUri)
                        setResult(RESULT_OK, resultIntent)
                        Log.d(TAG, "onVideoCapture, finish()")
                        finish()
                    }
                }

                ExternalCaptureMode.MultipleImageCapture -> { event ->
                    Log.d(TAG, "onMultipleImageCapture, event: $event")
                    val progress = when (event) {
                        is ImageCaptureEvent.SequentialImageSaved -> {
                            event.progress
                        }

                        is ImageCaptureEvent.SequentialImageCaptureError ->
                            event.progress

                        else -> null
                    }

                    if (progress == null) {
                        if (event is ImageCaptureEvent.ImageCaptured) {
                            pictureTakenUriList.add(event.capturedUri.toString())
                        } else if (event is ImageCaptureEvent.ImageCaptureError) {
                            pictureTakenUriList.add("")
                        }

                        val resultIntent = Intent()
                        resultIntent.putStringArrayListExtra(
                            MediaStore.EXTRA_OUTPUT,
                            pictureTakenUriList
                        )
                        setResult(RESULT_OK, resultIntent)
                    } else if (progress.currentValue == progress.range.endInclusive) {
                        setResult(RESULT_OK, Intent())
                        Log.d(TAG, "onMultipleImageCapture, finish()")
                        finish()
                    }
                }

                ExternalCaptureMode.Standard -> { event ->
                    if (event is ImageCaptureEvent.ImageCaptured &&
                        event !is ImageCaptureEvent.SingleImageCached
                    ) {
                        @Suppress("DEPRECATION")
                        val intent = Intent(Camera.ACTION_NEW_PICTURE)
                        intent.data = event.capturedUri
                        sendBroadcast(intent)
                    }
                }
            }
        }

    override fun onDestroy() {
        splashExitController.cancel()
        super.onDestroy()
    }

    companion object {
        private const val KEY_REVIEW_AFTER_CAPTURE = "KEY_REVIEW_AFTER_CAPTURE"

        const val KEY_DEBUG_SINGLE_LENS_MODE = "KEY_DEBUG_SINGLE_LENS_MODE"
        const val KEY_DISABLE_ANIMATIONS = "KEY_DISABLE_ANIMATIONS"
    }
}

/**
 * Determines whether the Theme should be in dark, light, or follow system theme
 */
@Composable
private fun isInDarkMode(uiState: MainActivityUiState): Boolean = when (uiState) {
    Loading -> isSystemInDarkTheme()
    is Success -> when (uiState.cameraAppSettings.darkMode) {
        DarkMode.DARK -> true
        DarkMode.LIGHT -> false
        DarkMode.SYSTEM -> isSystemInDarkTheme()
    }
}

@RequiresApi(Build.VERSION_CODES.O)
private fun Int.toColorModeString(): String {
    return when (this) {
        ActivityInfo.COLOR_MODE_DEFAULT -> "COLOR_MODE_DEFAULT"
        ActivityInfo.COLOR_MODE_HDR -> "COLOR_MODE_HDR"
        ActivityInfo.COLOR_MODE_WIDE_COLOR_GAMUT -> "COLOR_MODE_WIDE_COLOR_GAMUT"
        else -> "<Unknown>"
    }
}

/**
 * Open the app settings when necessary. I.e. to enable permissions that have been denied by a user
 */
private fun Activity.openAppSettings() {
    Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", packageName, null)
    ).also(::startActivity)
}
