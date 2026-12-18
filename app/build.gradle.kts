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

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.android.legacy.kapt)
    alias(libs.plugins.dagger.hilt.android)
    alias(libs.plugins.compose.compiler)
}

android {
    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }

    namespace = "com.google.jetpackcamera"

    defaultConfig {
        applicationId = "com.google.jetpackcamera"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        // The version name and versionCode are derived from version.properties and the git history;
        // see androidComponents below. Every build type uses the revision as its versionCode, so
        // installing a build of an older commit over a newer one fails as a version downgrade.
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        testInstrumentationRunnerArguments["clearPackageData"] = "true"
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("debug")
        }
        getByName("release") {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
        create("benchmark") {
            initWith(buildTypes.getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }

    flavorDimensions += "flavor"
    productFlavors {
        create("stable") {
            dimension = "flavor"
            isDefault = true
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        jvmToolchain(17)
    }
    buildFeatures {
        compose = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    @Suppress("UnstableApiUsage")
    testOptions {
        execution = "ANDROIDX_TEST_ORCHESTRATOR"

        managedDevices {
            localDevices {
                create("pixel2Api28") {
                    device = "Pixel 2"
                    apiLevel = 28
                }
                create("pixel8Api34") {
                    device = "Pixel 8"
                    apiLevel = 34
                    systemImageSource = "aosp_atd"
                }
            }
        }
    }
}

val jcaVersion = jcaVersion()

androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            output.versionName.set(jcaVersion.versionName)
            // The commit count is unknown in shallow clones and source archives; those builds use 1.
            output.versionCode.set(jcaVersion.versionCode)
        }
    }
}

dependencies {
    implementation(libs.androidx.tracing)
    implementation(project(":core:common"))
    implementation(project(":core:buildinfo"))
    implementation(project(":core:buildinfo:gradle"))
    implementation(project(":core:camera"))
    implementation(project(":core:camera:low-light"))
    implementation(project(":core:camera:postprocess"))
    implementation(project(":data:camera"))
    implementation(project(":data:media"))
    implementation(project(":feature:postcapture"))
    // Compose
    val composeBom = platform(libs.compose.bom)
    implementation(composeBom)
    androidTestImplementation(composeBom)

    // Compose - Material Design 3
    implementation(libs.compose.material3)

    // Compose - Android Studio Preview support
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    // Compose - Integration with ViewModels
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    // Compose - Integration with Activities
    implementation(libs.androidx.activity.compose)

    // Compose - Testing
    androidTestImplementation(libs.compose.junit)

    // Testing
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.truth)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.rules)
    androidTestImplementation(libs.androidx.uiautomator)
    androidTestImplementation(libs.camera.lifecycle) // to reset CameraX between tests
    androidTestImplementation(libs.truth)
    androidTestImplementation(libs.testParameterInjector)
    androidTestImplementation(project(":ui:uistate"))
    androidTestImplementation(project(":ui:components:capture"))
    androidTestImplementation(project(":ui:debug"))
    androidTestImplementation(project(":core:camera:concurrent"))
    androidTestImplementation(project(":core:camera:night"))
    androidTestImplementation(project(":core:camera:auto"))
    androidTestUtil(libs.androidx.orchestrator)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.compose)

    // Hilt
    implementation(libs.hilt.navigation.compose)
    implementation(libs.dagger.hilt.android)
    kapt(libs.dagger.hilt.compiler)

    // Accompanist - Permissions
    implementation(libs.accompanist.permissions)

    // Jetpack Navigation
    implementation(libs.androidx.navigation.compose)

    // Access settings & model data
    implementation(project(":data:settings"))
    implementation(project(":core:settings:datastore-proto"))
    implementation(project(":core:settings"))

    implementation(project(":core:model"))

    // Camera Preview
    implementation(project(":feature:preview"))

    // Settings Screen
    implementation(project(":feature:settings"))

    // Permissions Screen
    implementation(project(":feature:permissions"))
    // benchmark
    implementation(libs.androidx.profileinstaller)

    // Desugaring
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    // capture components
    implementation(project(":ui:uistate"))
    implementation(project(":ui:components:capture"))
    implementation(project(":ui:debug"))

    implementation(project(":core:camera"))

    // Low Light implementations
    implementation(project(":core:camera:low-light:low-light-di"))
    implementation(project(":core:camera:low-light-playservices-di"))

    // Postprocess implementations
    implementation(project(":core:camera:postprocess:postprocess-di"))
    implementation(project(":core:camera:low-light-playservices"))
    implementation(project(":core:camera:effects:single-stream"))

    // Concurrent camera sub-mode implementation
    implementation(project(":core:camera:concurrent:concurrent-di"))

    // Night mode sub-mode implementation
    implementation(project(":core:camera:night:night-di"))

    // Auto extension sub-mode implementation
    implementation(project(":core:camera:auto:auto-di"))

    // Location implementations
    implementation(project(":core:location"))
    implementation(project(":core:location:location-di"))
    implementation(project(":core:location:location-manager-di"))
}

// Allow references to generated code
kapt {
    correctErrorTypes = true
}
