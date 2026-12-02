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
package com.google.jetpackcamera.core.buildinfo

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.util.Optional
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.concurrent.thread

private const val TAG = "BuildInfo"

/** Delay after startup before the build information is logged. */
private const val LOG_DELAY_MILLIS = 3_000L

/** Name of the background thread that reads and logs the build information. */
private const val LOG_THREAD_NAME = "BuildInfoLog"

/** Application ID of the standalone Jetpack Camera App. */
internal const val JCA_APPLICATION_ID = "com.google.jetpackcamera"

/** Java resource that CameraX core includes in the app to record its version. */
internal const val CAMERAX_VERSION_RESOURCE = "META-INF/androidx.camera_camera-core.version"

/**
 * Provides [BuildInfo] for the running app.
 *
 * The [BuildIdentity] comes from the [BuildIdentityProvider] bound for the build system that
 * produced the app. If none is bound, a fallback identity based on runtime values is used.
 */
@Singleton
class BuildInfoRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val buildIdentityProvider: Optional<BuildIdentityProvider>
) {
    /** Build information for the running app, computed on first access. */
    val buildInfo: BuildInfo by lazy {
        val identity = if (buildIdentityProvider.isPresent) {
            buildIdentityProvider.get().getBuildIdentity()
        } else {
            fallbackBuildIdentity(context)
        }
        assembleBuildInfo(
            identity = identity,
            runtimeCameraXVersion = readCameraXVersion(BuildInfoRepository::class.java.classLoader),
            device = DeviceInfo.current()
        )
    }

    /**
     * Writes the canonical build ID and the CameraX version to the log shortly after startup, so
     * that logs and bug reports identify the build. The build information is read on a background
     * thread after a delay, so that it doesn't add work to app startup or to the main thread.
     */
    fun logBuildInfoAfterStartup() {
        Handler(Looper.getMainLooper()).postDelayed(
            {
                thread(name = LOG_THREAD_NAME) {
                    Log.i(TAG, BuildInfoFormatter.logLine(buildInfo))
                }
            },
            LOG_DELAY_MILLIS
        )
    }
}

/**
 * Combines [identity] with runtime values.
 *
 * The CameraX version detected at runtime takes precedence over the version known at build time.
 * The build-time qualifier, such as a snapshot build ID, is kept only if both versions match.
 */
internal fun assembleBuildInfo(
    identity: BuildIdentity,
    runtimeCameraXVersion: String?,
    device: DeviceInfo
): BuildInfo {
    val buildTimeCameraX = identity.libraryVersions.firstOrNull { it.name == LibraryNames.CAMERAX }
    val cameraX = if (runtimeCameraXVersion != null) {
        LibraryVersion(
            name = LibraryNames.CAMERAX,
            version = runtimeCameraXVersion,
            qualifier = buildTimeCameraX?.takeIf { it.version == runtimeCameraXVersion }?.qualifier
        )
    } else {
        buildTimeCameraX
    }
    return BuildInfo(
        identity = identity,
        cameraX = cameraX,
        device = device
    )
}

/** Reads the CameraX core version from the resource that the library includes in the app. */
internal fun readCameraXVersion(classLoader: ClassLoader?): String? = try {
    classLoader?.getResourceAsStream(CAMERAX_VERSION_RESOURCE)
        ?.bufferedReader()
        ?.use { it.readText().trim() }
        ?.takeIf { it.isNotEmpty() }
} catch (e: IOException) {
    null
}

/**
 * Returns an identity based on values available at runtime, for builds without a
 * [BuildIdentityProvider].
 *
 * If an [UpstreamRevisionStamp] resource is packaged in the app, its version, revision number,
 * commit, and modification status are used. Otherwise, the package version is used only for the
 * standalone app; when the code runs inside another application, the package version belongs to
 * that application.
 */
internal fun fallbackBuildIdentity(
    context: Context,
    stamp: UpstreamRevisionStamp? =
        UpstreamRevisionStamp.read(BuildInfoRepository::class.java.classLoader)
): BuildIdentity {
    val packageVersion = if (context.packageName == JCA_APPLICATION_ID) {
        packageVersionName(context)
    } else {
        null
    }
    val versionName = stamp?.versionName
        ?: packageVersion?.takeIf { it.isNotBlank() }
        ?: BuildInfoFormatter.UNKNOWN_VALUE
    val isDebuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    return BuildIdentity(
        versionName = versionName,
        revisionNumber = stamp?.revisionNumber,
        upstreamCommit = stamp?.commit,
        hasLocalChanges = stamp?.isModified ?: false,
        originCode = OriginCodes.UNKNOWN,
        environmentCode = EnvironmentCodes.UNKNOWN,
        buildId = BuildInfoFormatter.UNKNOWN_VALUE,
        buildTypeCode = if (isDebuggable) BuildTypeCodes.DEBUG else BuildTypeCodes.RELEASE,
        originLabel = ""
    )
}

private fun packageVersionName(context: Context): String? = try {
    val packageManager = context.packageManager
    val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        packageManager.getPackageInfo(context.packageName, 0)
    }
    packageInfo.versionName
} catch (e: PackageManager.NameNotFoundException) {
    null
}
