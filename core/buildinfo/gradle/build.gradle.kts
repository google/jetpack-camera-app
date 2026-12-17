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

import com.android.build.api.variant.BuildConfigField

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.android.legacy.kapt)
    alias(libs.plugins.dagger.hilt.android)
}

android {
    namespace = "com.google.jetpackcamera.core.buildinfo.gradle"
    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()
        testOptions.targetSdk = libs.versions.targetSdk.get().toInt()
        lint.targetSdk = libs.versions.targetSdk.get().toInt()
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        jvmToolchain(17)
    }
    buildFeatures {
        buildConfig = true
    }

    // Lets Robolectric tests read the string resources of this module.
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

// Build values are connected to BuildConfig generation as lazy providers, so they are read when the
// BuildConfig task runs. A new commit or a different CI run does not invalidate the configuration
// cache.
val jcaVersion = jcaVersion()
val isCi = providers.environmentVariable("GITHUB_ACTIONS").orElse("")
val ciRunId = providers.environmentVariable("GITHUB_RUN_ID").orElse("")
val ciRef = providers.environmentVariable("GITHUB_REF").orElse("")
val ciRefName = providers.environmentVariable("GITHUB_REF_NAME").orElse("")
val cameraXSnapshotBuildId = providers.gradleProperty("jca.androidxSnapshotBuildId").orElse("")
val cameraXVersion = libs.versions.androidxCamera

androidComponents {
    onVariants { variant ->
        // Null only if BuildConfig generation is disabled, which this module requires.
        variant.buildConfigFields?.apply {
            put(
                "JCA_VERSION_NAME",
                jcaVersion.versionName.asJavaStringLiteral()
                    .map { BuildConfigField("String", it, "Version name of the app") }
            )
            put(
                "REVISION_NUMBER",
                jcaVersion.revisionNumber
                    .map { BuildConfigField("long", "${it}L", "Upstream revision, or -1") }
            )
            put(
                "UPSTREAM_COMMIT",
                jcaVersion.commit.asJavaStringLiteral()
                    .map { BuildConfigField("String", it, "Commit hash, or empty") }
            )
            put(
                "HAS_LOCAL_CHANGES",
                jcaVersion.hasLocalChanges
                    .map { BuildConfigField("boolean", it.toString(), "Uncommitted changes") }
            )
            put(
                "IS_CI",
                isCi.map { BuildConfigField("boolean", (it == "true").toString(), "Built on CI") }
            )
            put(
                "CI_RUN_ID",
                ciRunId.asJavaStringLiteral().map { BuildConfigField("String", it, null) }
            )
            put("CI_REF", ciRef.asJavaStringLiteral().map { BuildConfigField("String", it, null) })
            put(
                "CI_REF_NAME",
                ciRefName.asJavaStringLiteral().map { BuildConfigField("String", it, null) }
            )
            put(
                "CAMERAX_VERSION",
                cameraXVersion.asJavaStringLiteral().map { BuildConfigField("String", it, null) }
            )
            put(
                "CAMERAX_SNAPSHOT_BUILD_ID",
                cameraXSnapshotBuildId.asJavaStringLiteral()
                    .map { BuildConfigField("String", it, null) }
            )
        }
    }
}

dependencies {
    implementation(project(":core:buildinfo"))

    // Hilt
    implementation(libs.dagger.hilt.android)
    kapt(libs.dagger.hilt.compiler)

    // Testing
    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}

kapt {
    correctErrorTypes = true
}
