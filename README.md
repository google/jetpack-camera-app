<img src="docs/images/readme-banner-uhdr.jpg" alt="Jetpack Camera App Banner" width="2560" height="1440">
<p align="end"><sup>Ultra HDR image created with <a href="https://github.com/google/libultrahdr">libultrahdr</a></sup></p>

# Jetpack Camera App

Jetpack Camera App (JCA) is a reference camera application built with CameraX, Kotlin, and Jetpack Compose. It implements Android architecture and camera development best practices and serves as a validation tool for app developers and OEMs verifying camera features across devices.

[Capabilities](#capabilities) · [Architecture](#architecture) · [Development Environment](#development-environment) · [Testing and Performance](#testing-and-performance) · [Versioning](#versioning) · [Feature Reference](#feature-reference) · [Contributing](#contributing)

## Capabilities

| Area | Highlights |
| --- | --- |
| **Photo & Video Capture** | Hybrid capture (tap for photo, press-and-hold or drag-to-lock for video), dedicated Photo and Video modes, pause/resume, video quality (`SD`–`UHD`), target frame rate, duration limits, audio toggle with live amplitude meter, and flip-while-recording. |
| **Dynamic Range & Low Light** | 10-bit HDR video, Ultra HDR JPEG photos with embedded gain maps, HDR viewfinder preview (`COLOR_MODE_HDR`), Screen Flash, Low Light Boost (Camera2 AE mode and Google Play Services camera effect), and CameraX Night extension mode. |
| **Multi-Camera & Extensions** | Logical multi-camera zoom transitions with interactive preset stops, Dual Concurrent Camera video capture (picture-in-picture front and rear streams), and pluggable single-stream camera effects. |
| **Adaptive UI & Media Review** | Responsive Jetpack Compose layouts for phones, foldables, and tablets (bottom sheet and side sheet Quick Settings, side rails), composition grids (`3 × 3`, `4 × 4`, `Golden Ratio`), Image Well and Media3 post-capture viewer, geotagging, and Light/Dark/System themes. |
| **Validation & Developer Tooling** | Standard camera intents, Cache-and-Review workflow, Debug Overlay (camera IDs, live zoom, video resolution, Camera2 properties JSON, test patterns), testing launch extras, Gradle Managed Devices, Compose screenshot tests, and Macro/Microbenchmarks. |

## Architecture

JCA follows [Modern Android Development (MAD)](https://developer.android.com/modern-android-development) and [Guide to App Architecture](https://developer.android.com/topic/architecture) principles. The codebase is organized into focused Gradle modules with strict boundaries between UI components, state adaptation, repositories, and camera hardware integrations.

Camera capabilities are queried at runtime into `CameraSystemConstraints` and combined with `CameraFeaturePolicy` rules before reaching the UI. Optional camera features—such as Night mode, Dual Concurrent Camera, Low Light Boost providers, and single-stream effects—are isolated in dedicated modules and bound into `:app` through Hilt multibindings.

### Module Architecture

```mermaid
flowchart TD
    app["<b>:app</b><br/>MainActivity · Navigation<br/>Hilt Dependency Graph"]

    features["<b>Feature Layer</b><br/>:feature:preview<br/>:feature:postcapture<br/>:feature:settings<br/>:feature:permissions"]
    plugins["<b>Pluggable Camera Modules</b><br/>:core:camera:night<br/>:core:camera:concurrent<br/>:core:camera:low-light*<br/>:core:camera:effects:*<br/>:core:camera:postprocess"]

    ui["<b>UI Layer</b><br/>:ui:components:capture<br/>:ui:uistate:*<br/>:ui:uistateadapter:*<br/>:ui:controller · :ui:debug"]
    data["<b>Data Layer</b><br/>:data:camera<br/>:data:settings<br/>:data:media"]

    c_set["<b>:core:settings</b><br/>Proto DataStore"]
    c_cam["<b>:core:camera</b><br/>CameraXCameraSystem"]
    c_base["<b>Shared Core</b><br/>:core:model<br/>:core:common<br/>:core:location<br/>:core:buildinfo"]

    app --> features
    app -.->|"Hilt multibindings"| plugins
    features --> ui
    features --> data
    ui --> c_cam
    ui --> c_base
    data --> c_set
    data --> c_cam
    plugins --> c_cam
    c_set --> c_base
    c_cam --> c_base
```

| Layer | Modules | Responsibility |
| --- | --- | --- |
| **Application** | `:app` | Entry point (`MainActivity`), Compose navigation (`JcaApp`), intent parsing, and Hilt dependency wiring for pluggable camera features. |
| **Features** | `:feature:preview`, `:feature:postcapture`, `:feature:settings`, `:feature:permissions` | Screen-level `ViewModel`s, navigation destinations, Media3 post-capture playback, settings workflows, and permission handling. |
| **UI** | `:ui:components:capture`, `:ui:uistate:*`, `:ui:uistateadapter:*`, `:ui:controller`, `:ui:debug` | Stateless Compose components, adaptive layouts, immutable UI state models, constraint-aware state adapters, controller interfaces, and the Debug Overlay. |
| **Data** | `:data:camera`, `:data:settings`, `:data:media` | Repository abstractions over camera launch configuration, persisted settings, and MediaStore/cached media storage. |
| **Core** | `:core:camera`, `:core:camera:{night,concurrent,low-light*,effects:single-stream,postprocess}`, `:core:settings`, `:core:location`, `:core:model`, `:core:common`, `:core:buildinfo` | CameraX session lifecycle, pluggable capture sub-modes and effects, Proto DataStore persistence, location provider, shared domain models, and build metadata. |
| **Verification** | `:benchmark`, `:microbenchmark`, `*:testing` | Macrobenchmarks, microbenchmarks, and shared fakes/test utilities for deterministic unit and UI tests. |

### Unidirectional Data Flow

```mermaid
flowchart TD
    compose["<b>Stateless Compose UI</b><br/>CaptureScaffold<br/>SettingsScreen<br/>PostCaptureScreen<br/>DebugOverlay"]
    controllers["<b>UI Controllers</b><br/>Camera · Capture · Zoom<br/>QuickSettings · Debug"]
    vm["<b>ViewModels & UiStateAdapters</b><br/>CameraSystemConstraints<br/>+ CameraFeaturePolicy"]
    uistate["<b>Immutable UiState</b><br/>StateFlow"]
    repos["<b>Data Repositories</b><br/>CameraSystem<br/>Settings · Media"]
    hw["<b>CameraX & System Services</b><br/>CameraSystem<br/>Proto DataStore<br/>MediaStore"]

    compose -->|"User actions"| controllers
    controllers -->|"Commands"| vm
    vm -->|"Adapted state"| uistate
    uistate -->|"Renders"| compose
    vm -->|"Capture & settings"| repos
    repos -->|"State flows"| vm
    repos <-->|"CameraX & storage ops"| hw
```

## Development Environment

This project uses the Gradle build system and can be imported directly into Android Studio.

* **Android Studio & AGP:** Requires a version of Android Studio compatible with the Android Gradle Plugin version declared in [`gradle/libs.versions.toml`](gradle/libs.versions.toml).
* **Toolchains, SDK Levels & Libraries:** JDK 17 (`jvmToolchain(17)`). All pinned SDK levels (`minSdk`, `targetSdk`, `compileSdk`), Kotlin, Compose BOM, CameraX snapshot, and library versions are maintained in [`gradle/libs.versions.toml`](gradle/libs.versions.toml) (with CameraX snapshot repositories configured in [`settings.gradle.kts`](settings.gradle.kts)).

### Common Gradle Commands

| Task | Command |
| --- | --- |
| Build debug APK | `./gradlew assembleStableDebug --parallel --build-cache` |
| Run all local unit tests | `./gradlew test --parallel --build-cache` |
| Check code formatting (Spotless) | `./gradlew spotlessCheck --init-script gradle/init.gradle.kts` |
| Apply code formatting (Spotless) | `./gradlew spotlessApply --init-script gradle/init.gradle.kts` |
| Validate Compose screenshot tests | `./gradlew :ui:components:capture:validateStableDebugScreenshotTest` |
| Update Compose screenshot references | `./gradlew :ui:components:capture:updateStableDebugScreenshotTest` |
| Regenerate README UI diagrams | `JCA_GENERATE_DOCS_IMAGES=true ./gradlew :ui:components:capture:testStableDebugUnitTest --tests "*.DocsDiagramGeneratorTest" --rerun` |
| Run GMD instrumentation tests (API 28) | `./gradlew pixel2Api28StableDebugAndroidTest` |
| Run GMD instrumentation tests (API 34) | `./gradlew pixel8Api34StableDebugAndroidTest` |

### Pre-push Formatting Hook (Recommended)

This repository includes a `pre-push` hook that runs `spotlessCheck` before pushing changes to catch formatting issues before CI runs.

To enable the hook once from the root of the repository:

```bash
git config core.hooksPath scripts/git-hooks
```

This configures Git to use the hooks in `scripts/git-hooks/` for this repository only without affecting other Git projects.

#### Bypassing the Hook

If you need to skip the pre-push formatting check temporarily, pass `--no-verify`:

```bash
git push origin <your-branch-name> --no-verify
```

## Testing and Performance

JCA uses multiple automated verification layers across unit, UI, accessibility, screenshot, and performance tests:

* **Local Unit Tests:** Fast JVM and Robolectric tests using JUnit 4, Truth, and module fakes (`*:testing`). Run across all modules with `./gradlew test --parallel --build-cache`.
* **On-Device Instrumentation Tests:** End-to-end camera, UI, and accessibility tests built with [Compose Test](https://developer.android.com/develop/ui/compose/testing), [UI Automator](https://developer.android.com/training/testing/other-components/ui-automator), Accessibility Test Framework, and AndroidX Test Orchestrator. Run on a connected device from Android Studio or on built-in Gradle Managed Devices:
  * Pixel 2 (API 28): `./gradlew pixel2Api28StableDebugAndroidTest`
  * Pixel 8 (API 34, `aosp_atd`): `./gradlew pixel8Api34StableDebugAndroidTest`
* **Compose Preview Screenshot Tests:** Component visual regression tests in `:ui:components:capture` using the Android Compose Screenshot Testing plugin (`validateStableDebugScreenshotTest`).
* **Benchmarks & Tracing:** Startup and runtime performance suites live in `:benchmark` (Macrobenchmark) and `:microbenchmark`, paired with `androidx.profileinstaller` and `androidx.tracing` spans measuring activity startup through the first captured frame.

## Versioning

The app version follows [Semantic Versioning](https://semver.org/) in the form `<major>.<minor>.<revision>`, for example `1.0.459`. The major and minor numbers are defined in [`version.properties`](version.properties). The revision is the commit count in the history of the built commit (`git rev-list --count HEAD`), so each commit merged into `main` increments the revision. Computing the revision requires full Git history, and commits pushed to `main` are tagged with `v<major>.<minor>.<revision>` by CI.

Other build contexts use distinct formats:

* **Pull request builds on GitHub Actions** use `<major>.<minor>.0-pr.<number>` (for example, `1.0.0-pr.662`) because they build from a merge commit not yet on `main`. Their `versionCode` matches the commit count of the target `main` commit so PR builds install over earlier builds of `main`, and the merged build installs over the PR build.
* **Shallow clones or source archives**, where commit count is unavailable, use `<major>.<minor>.0-unknown` with `versionCode` `1`.
* **Dirty working trees** append `+modified`, for example `1.0.459+modified`.

Read the installed version name on a connected device with:

```bash
adb shell dumpsys package com.google.jetpackcamera | grep versionName
```

## Feature Reference

* [Standard Camera Features](#standard-camera-features)
  * [Viewfinder](#viewfinder)
  * [Quick Settings and Full Settings](#quick-settings-and-full-settings)
  * [Aspect Ratio](#aspect-ratio)
  * [Composition Grid](#composition-grid)
  * [Image Capture](#image-capture)
  * [Tap to Focus](#tap-to-focus)
  * [Flip Camera](#flip-camera)
  * [Mirror Front Camera](#mirror-front-camera)
  * [Zoom](#zoom)
  * [Scene Illumination / Flash](#scene-illumination--flash)
* [Video Features](#video-features)
  * [Video Capture](#video-capture)
  * [Pause / Resume](#pause--resume)
  * [Video Duration Limit](#video-duration-limit)
  * [Video Quality](#video-quality)
  * [Audio / Amplitude Visualization](#audio--amplitude-visualization)
  * [Frame Rate](#frame-rate)
  * [Video Stabilization](#video-stabilization)
  * [Flip Camera While Recording](#flip-camera-while-recording)
* [Advanced Camera Features](#advanced-camera-features)
  * [Screen Flash](#screen-flash)
  * [HDR (High Dynamic Range)](#hdr-high-dynamic-range)
  * [LLB (Low Light Boost)](#llb-low-light-boost)
  * [Night Mode](#night-mode)
  * [Dual Concurrent Camera](#dual-concurrent-camera)
  * [Camera Effects / Single-Stream Mode](#camera-effects--single-stream-mode)
* [Application and Developer Features](#application-and-developer-features)
  * [Post-Capture Viewer and Image Well](#post-capture-viewer-and-image-well)
  * [Adaptive Layouts](#adaptive-layouts)
  * [Geotagging (Save Location)](#geotagging-save-location)
  * [Dark Mode](#dark-mode)
  * [Media Saving and Review](#media-saving-and-review)
  * [Intent Capture Modes](#intent-capture-modes)
  * [Debug Mode and Launch Extras](#debug-mode-and-launch-extras)

### Standard Camera Features

![Jetpack Camera App Capture Screen Anatomy](docs/images/readme-ui-anatomy.png "Capture Screen Anatomy")

#### Viewfinder

Displays a real-time preview of the camera sensor output with accurate scaling and orientation. When hardware and processing constraints allow, the viewfinder operates as a "What You See Is What You Get" (WYSIWYG) surface showing only the pixels included in the captured image or video.

##### How to Enable / Use

* The viewfinder is active whenever the camera screen is open.

##### Constraints / Limitations

* Viewfinder resolution is bounded by screen resolution and CameraX's 1080p preview target as a balance between performance and quality.
* When Video Stabilization is set to **High Quality**, the viewfinder may not match the final video crop or stabilization because high-quality stabilization applies only to the recorded video stream.

---

#### Quick Settings and Full Settings

Frequently adjusted capture controls live in **Quick Settings**, while persistent camera, recording, and application preferences live on the full **Settings** screen.

##### How to Enable / Use

1. Tap the **Quick Settings** button on the capture screen to open the Quick Settings panel (a bottom sheet on compact portrait layouts, or a side sheet on wide, foldable, and landscape layouts).
2. Adjust **Flash mode**, **Capture Mode** (`Hybrid Capture`, `Video Only`, `Image Only` when in Hybrid Capture), **Aspect ratio**, or **HDR** directly inside the panel.
3. Tap **More settings** at the bottom of the Quick Settings panel to open the full **Settings** screen:
   * **Default Camera Settings:** Default to Front Camera, Mirror Front Camera, Set Flash Mode, Set Frame Rate, Set Aspect Ratio, Set Grid Type, Set Camera Effect, Set Low Light Boost Priority.
   * **Default Recording Settings:** Enable Audio, Set Maximum Video Duration, Set Video Stabilization, Set Video Quality.
   * **App Settings & Software Information:** Save Location, Set Dark Mode, and app Version.

---

#### Aspect Ratio

Sets the proportions (`3:4`, `9:16`, or `1:1`) of the viewfinder preview and captured images or videos.

##### How to Enable / Use

1. Open **Quick Settings** and select an option in the **Aspect ratio** row (available in Hybrid Capture and Image Only modes).
2. Alternatively, open **Quick Settings → More settings → Set Aspect Ratio** to change the persisted default.

---

#### Composition Grid

Draws guide lines over the viewfinder to help frame shots. Available grid types are **3 × 3**, **4 × 4**, and **Golden Ratio**. The grid appears only in the preview, is never saved in captured photos or videos, and hides alongside other camera controls.

##### How to Enable / Use

1. Open **Quick Settings → More settings → Set Grid Type**.
2. Select **No Grid**, **3 × 3**, **4 × 4**, or **Golden Ratio**.
3. Return to the viewfinder to see the selected grid.

---

#### Image Capture

Captures a still photo matching the viewfinder scene and active processing settings (such as Ultra HDR or Night mode).

##### How to Enable / Use

1. Open the app in **Hybrid Capture** (default) or **Image Only** mode.
2. Tap the shutter button.
3. The captured image is saved to the device MediaStore, cached for review in [Cache-and-Review](#media-saving-and-review) mode, or written to the URI(s) provided when launched via `ACTION_IMAGE_CAPTURE` or `INTENT_ACTION_STILL_IMAGE_CAMERA`.

##### Constraints / Limitations

* Capture requires available device storage.
* Image capture is disabled when launched via `ACTION_VIDEO_CAPTURE`, when in **Dual Concurrent Camera** mode, or when **HDR** is enabled on a device that does not support Ultra HDR image capture.

---

#### Tap to Focus

Sets a manual focus and metering point on the viewfinder.

##### How to Enable / Use

1. Tap the desired region of the viewfinder.
2. The camera focuses on the tapped area and displays a focus indicator.

##### Constraints / Limitations

* Focus lock performance depends on ambient light, subject motion, and the lens's minimum focus distance.

---

#### Flip Camera

Switches between the device's front-facing and rear-facing cameras.

##### How to Enable / Use

* Tap the **Flip Camera** button beside the shutter button, or
* Double-tap the viewfinder.

##### Constraints / Limitations

* Disabled on devices that have only one camera lens (or when launched with `KEY_DEBUG_SINGLE_LENS_MODE`).

---

#### Mirror Front Camera

Controls whether photos and videos captured with the front-facing camera are saved mirrored to match the on-screen preview, or saved unmirrored.

##### How to Enable / Use

1. Open **Quick Settings → More settings**.
2. Toggle **Mirror Front Camera** under **Default Camera Settings**.

##### Constraints / Limitations

* Applies only to front-facing camera captures.
* In Dual Concurrent Camera mode, front camera mirroring requires Android 13 (API 33) or higher.

---

#### Zoom

Supports digital and optical zoom across the active camera's zoom range. On devices advertising Camera2's `LOGICAL_MULTI_CAMERA` capability, zooming transitions automatically across available physical lenses (such as ultra-wide, wide, and telephoto).

##### How to Enable / Use

* Use **pinch-to-zoom** gestures on the viewfinder, or
* Tap discrete lens stops on the **Zoom Controls** bar above the capture button.

##### Constraints / Limitations

* Digital zoom beyond optical limits may reduce image sharpness.
* In Dual Concurrent Camera mode, zoom adjusts only the primary camera stream; the secondary picture-in-picture stream does not zoom.

---

#### Scene Illumination / Flash

Controls how the scene is illuminated during photo and video capture:

* **On:** Fires the flash burst for still capture and activates continuous torch illumination during video recording.
* **Auto:** Uses ambient light metering to decide whether to fire the flash during still capture.
* **Low Light Boost:** Enhances preview and capture brightness in low light without firing the flash (see [LLB (Low Light Boost)](#llb-low-light-boost)).
* **Off:** Disables scene illumination.

##### How to Enable / Use

* Open **Quick Settings** and select an option in the **Flash mode** row, or
* Tap the active flash indicator when shown on the capture screen, or
* Set a default in **Quick Settings → More settings → Set Flash Mode**.

##### Constraints / Limitations

* **Auto** applies ambient metering only to still capture and behaves as **On** during video capture.
* Front-facing cameras use [Screen Flash](#screen-flash) rather than dedicated front flash hardware.
* Hardware Low Light Boost AE mode may not apply to still captures in multi-stream mode; use single-stream mode or Night mode for darkened still scenes.

---

### Video Features

#### Video Capture

![Hybrid Video Recording Flow](docs/images/readme-video-capture.png "Hybrid Video Recording Flow")

Records video from the active camera stream, including 10-bit HDR video when HDR mode is enabled on supported hardware.

##### How to Enable / Use

* **In Hybrid Capture mode (default):** Press and hold the shutter button until recording starts (indicated by the red recording state and elapsed timer). Release to stop recording, or drag toward the lock icon to lock hands-free recording and tap the shutter button when finished.
* **In Video Only mode:** Tap the shutter button to start recording and tap again to stop.
* Recordings are saved to MediaStore, cached for review in [Cache-and-Review](#media-saving-and-review) mode, or written to the URI provided by `ACTION_VIDEO_CAPTURE`.

##### Constraints / Limitations

* Recording requires available device storage.
* With **High Quality** video stabilization, the preview may not reflect the stabilized recording crop in real time.
* Video capture is disabled when launched via `ACTION_IMAGE_CAPTURE` or `INTENT_ACTION_STILL_IMAGE_CAMERA`, or when HDR is enabled on a device without 10-bit HDR video support.

---

#### Pause / Resume

Temporarily pauses and resumes an active video recording into a single output file.

##### How to Enable / Use

1. Launch the app with [Debug Mode](#debug-mode-and-launch-extras) enabled (`KEY_DEBUG_MODE=true`), which surfaces the pause/resume control in the debug console.
2. Start recording a video and tap the **Pause** button; the timer shows `PAUSED`.
3. Tap **Resume** to continue recording.

##### Constraints / Limitations

* Availability depends on device capabilities and active recording mode.

---

#### Video Duration Limit

Configures an automatic maximum length for recorded videos.

##### How to Enable / Use

1. Open **Quick Settings → More settings → Set Maximum Video Duration**.
2. Choose **Unlimited duration** or a fixed duration in seconds.

---

#### Video Quality

Configures the target video recording resolution: **Auto**, **SD** (480p), **HD** (720p), **FHD** (1080p), or **UHD** (2160p / 4K).

##### How to Enable / Use

1. Open **Quick Settings → More settings → Set Video Quality**.
2. Select a supported resolution.

##### Constraints / Limitations

* Available qualities depend on each lens's hardware capabilities.
* **UHD** (4K) may only be available in dedicated Video Only mode depending on stream combination limits.
* Fixed video quality selection is unavailable in Dual Concurrent Camera mode.

---

#### Audio / Amplitude Visualization

Records microphone audio alongside video and provides a live amplitude visualization and mute/unmute toggle control. The default initial recording audio state is configurable in Settings.

##### How to Enable / Use

1. Toggle the default recording audio state in **Quick Settings → More settings → Enable Audio** (requires `RECORD_AUDIO` permission).
2. Launch with [Debug Mode](#debug-mode-and-launch-extras) enabled (`KEY_DEBUG_MODE=true`) to display the live microphone mute/unmute and amplitude toggle button while recording.

---

#### Frame Rate

Configures the target recording frame rate (**Auto**, or fixed options such as 15, 30, or 60 fps depending on hardware).

##### How to Enable / Use

1. Open **Quick Settings → More settings → Set Frame Rate**.
2. Select **Auto** or a supported fixed frame rate.

##### Constraints / Limitations

* Supported frame rates vary by lens and may constrain available Video Stabilization modes.
* Low Light Boost and Dual Concurrent Camera override fixed frame rate selections.

---

#### Video Stabilization

Provides five stabilization options and displays the active stabilization state in the top indicator bar:

* **Auto:** Automatically selects stabilization based on device capabilities and current capture mode. In Image Only mode, **Auto** uses optical stabilization (if supported) rather than preview stabilization to avoid cropping still captures.
* **On:** Stabilizes both the viewfinder preview and recorded video streams.
* **High Quality:** Applies high-quality stabilization to the recorded video stream; the preview stream may remain unstabilized.
* **Optical:** Uses hardware optical image stabilization (OIS) across streams.
* **Off:** Disables video stabilization (indicated by a slashed stabilization icon in the top bar).

##### How to Enable / Use

1. Open **Quick Settings → More settings → Set Video Stabilization**.
2. Select a supported stabilization mode and tap **Close**. The selection persists across app restarts.

##### Constraints / Limitations

* **On** and **High Quality** stabilization may crop the field of view.
* Supported modes depend on the selected lens and frame rate; selecting **Auto** frame rate maximizes stabilization compatibility.
* If a lens switch or capture sub-mode (such as Night or Dual) does not support the chosen stabilization mode, stabilization is disabled temporarily until a compatible configuration is restored.

---

#### Flip Camera While Recording

Switches between front and rear cameras during an active video recording using CameraX's persistent recording API.

##### How to Enable / Use

1. Start recording a video.
2. Tap the **Flip Camera** button while recording is in progress.

##### Constraints / Limitations

* Relies on the experimental Persistent Recording API and may behave inconsistently with pause/resume on some devices.
* Unavailable when using Dual Concurrent Camera, active stabilization, or single-stream effects.

---

### Advanced Camera Features

#### Screen Flash

Illuminates front-facing still captures by displaying a bright full-screen overlay at maximum display brightness.

##### How to Enable / Use

1. Switch to the front-facing camera.
2. Set Flash mode to **On** or **Auto** in Quick Settings or Settings.
3. Capture a photo.

##### Constraints / Limitations

* Applies only to front-facing still image capture (no continuous illumination for video).
* **Auto** behaves identically to **On** for screen flash regardless of ambient lighting.

---

#### HDR (High Dynamic Range)

Combines three CameraX and Android HDR capabilities:

* **10-bit HDR Video Capture:** Records 10-bit HDR video via CameraX's `DynamicRange` APIs on `VideoCapture`, capturing wider color gamut and highlight/shadow detail.
* **Ultra HDR Image Capture:** Captures backward-compatible JPEGs with an embedded gain map when the device supports `ImageCapture.OUTPUT_FORMAT_JPEG_ULTRA_HDR`. HDR displays render extended peak luminance while SDR displays render the base JPEG cleanly.
* **HDR Viewfinder Preview:** Switches the window to `ActivityInfo.COLOR_MODE_HDR` during 10-bit HDR video mode on supported displays (API 26+) so the preview reflects HDR output in real time.

##### How to Enable / Use

1. Open **Quick Settings** and toggle **HDR** on.
2. Close Quick Settings and use the on-screen **Photo / Video toggle** to switch between Ultra HDR photo capture and 10-bit HDR video capture (when the device supports both).
3. Capture a photo or record a video as usual.

##### Constraints / Limitations

* Hardware support varies per device and per lens; some lenses support only 10-bit HDR video or only Ultra HDR photos.
* HDR operates in either Photo (`IMAGE_ONLY`) or Video (`VIDEO_ONLY`) mode rather than simultaneously in Hybrid Capture mode.
* Unavailable in Dual Concurrent Camera mode.
* Ultra HDR photo capture is unavailable when Single Stream Effect is enabled.
* While HDR preview rendering is active, SDR UI controls may appear dimmed relative to HDR highlights.

---

#### LLB (Low Light Boost)

Brightens preview and video streams in low-light environments without firing the flash. JCA supports two Low Light Boost backends through pluggable modules:

* **AE Mode (`:core:camera:low-light`):** Hardware Camera2 `ON_LOW_LIGHT_BOOST_BRIGHTNESS_PRIORITY` auto-exposure mode.
* **Camera Effect (`:core:camera:low-light-playservices`):** Software low-light camera effect via Google Play Services Camera Low Light Boost.

##### How to Enable / Use

1. Open **Quick Settings** (or **Settings → Set Flash Mode**) and select **Low Light Boost** (crescent moon icon).
2. The indicator displays two states:
   * **Outlined Crescent Moon:** Enabled, waiting for a sufficiently dark scene.
   * **Filled Crescent Moon:** Active and brightening the scene.
3. When both backends are supported on the device, configure which one takes precedence under **Quick Settings → More settings → Set Low Light Boost Priority** (`AE Mode` vs. `Camera Effect`).

##### Constraints / Limitations

* Reduced exposure frame rates in dark scenes can introduce motion blur and override fixed frame rate settings.
* Hardware AE Mode applies to Preview and Video Capture in multi-stream mode; capturing brightened still images with AE Mode requires single-stream mode.
* Availability depends on per-lens Camera2 AE support and/or Google Play Services Low Light Boost support.

---

#### Night Mode

Captures enhanced low-light still photos using CameraX Extensions (`ExtensionMode.NIGHT`), isolated in the pluggable `:core:camera:night` module.

##### How to Enable / Use

1. Switch capture mode to **Image Only** (**Quick Settings → Capture Mode → Image Only**, or tap the Photo/Video toggle).
2. On lenses that support `ExtensionMode.NIGHT`, the mode carousel appears at the bottom of the screen; select **Night**.
3. Tap the shutter button to capture a Night mode photo.

##### Constraints / Limitations

* Available only in **Image Only** mode on lenses where `ExtensionsManager.isExtensionAvailable(selector, ExtensionMode.NIGHT)` returns `true`.
* Flash, video stabilization, and incompatible camera effects are disabled by the Night mode feature policy while active, and in-flight captures are limited to one at a time.
* Unavailable when launched via `ACTION_VIDEO_CAPTURE`.

---

#### Dual Concurrent Camera

Records simultaneous video from both the front-facing and rear-facing cameras, composited into a picture-in-picture output stream. Implemented as a pluggable capture sub-mode in `:core:camera:concurrent` using CameraX concurrent camera APIs (`PackageManager.FEATURE_CAMERA_CONCURRENT`). Tapping **Flip Camera** swaps which lens serves as the primary full-screen stream and which serves as the secondary picture-in-picture overlay.

##### How to Enable / Use

1. Switch capture mode to **Video Only** (**Quick Settings → Capture Mode → Video Only**, or tap the Photo/Video toggle).
2. On devices supporting concurrent front and rear cameras, select **Dual** in the mode carousel at the bottom of the screen.
3. Tap the shutter button to record the composited dual-camera video.

##### Constraints / Limitations

* Video capture only; still image capture is disabled.
* HDR, Video Stabilization, fixed Frame Rate, fixed Video Quality, and Camera Effects are disabled while Dual mode is active.
* Front-camera mirroring requires Android 13 (API 33) or higher.
* Zoom and tap-to-focus apply only to the primary camera stream.
* Running two camera sensors concurrently increases power consumption and thermal load.
* Unavailable during external capture intents.

---

#### Camera Effects / Single-Stream Mode

Controls whether CameraX binds separate hardware streams for preview, video, and image capture (**Multi-stream** / `None`), or routes all outputs through a shared single-stream effect pipeline (`:core:camera:effects:single-stream`).

* **None (Multi-stream):** Uses separate streams for preview, video, and image capture for maximum efficiency and independent output tuning.
* **Single Stream Effect:** Shares a single stream across preview, photo, and video capture so applied effects appear identically in preview and saved media.

##### How to Enable / Use

1. Open **Quick Settings → More settings → Set Camera Effect**.
2. Choose **Single Stream Effect** or **None**.

##### Constraints / Limitations

* Ultra HDR photo capture is disabled when Single Stream Effect is selected.
* Unavailable in Dual Concurrent Camera mode and in sub-modes whose feature policy excludes incompatible effects.

---

### Application and Developer Features

#### Post-Capture Viewer and Image Well

Displays a thumbnail of the most recently captured photo or video in the **Image Well** beside the shutter button. Tapping the Image Well opens the `:feature:postcapture` viewer with full-screen image display and Media3 ExoPlayer video playback, along with **Share**, **Delete**, and (when reviewing cached media) **Save** actions.

##### How to Enable / Use

1. Capture a photo or video.
2. Tap the **Image Well** thumbnail to inspect, play back, share, save, or delete the captured media.

---

#### Adaptive Layouts

![Adaptive Compose Layouts](docs/images/readme-adaptive-layouts.png "Adaptive Compose Layouts")

JCA adapts its capture layout to screen size and device posture using Material 3 `WindowSizeClass`:

* **Compact portrait screens:** Controls anchor below the viewfinder and Quick Settings opens as a modal bottom sheet.
* **Landscape, foldable, and tablet layouts:** Controls reorganize into vertical side rails (`CaptureSideRails`) and Quick Settings opens in an in-hierarchy side sheet (`QuickSettingsSideSheet`).

---

#### Geotagging (Save Location)

Optionally writes device GPS coordinates into captured photo and video metadata via `:core:location`.

##### How to Enable / Use

1. Open **Quick Settings → More settings**.
2. Toggle **Save Location** under **App Settings** and grant location permissions (`ACCESS_FINE_LOCATION` or `ACCESS_COARSE_LOCATION`) when prompted.

---

#### Dark Mode

Configures the UI theme independently of captured media:

* **On:** Always uses the dark color scheme.
* **Off:** Always uses the light color scheme.
* **System:** Follows the device's system-wide dark theme setting.

##### How to Enable / Use

1. Open **Quick Settings → More settings → Set Dark Mode** under **App Settings**.
2. Select **On**, **Off**, or **System**.

---

#### Media Saving and Review

JCA supports two saving workflows for validating camera capture pipelines:

* **Immediate Save (Default):** Captured photos and videos are written directly to MediaStore.
* **Cache-and-Review:** Captured media is written to temporary cache and opened in the post-capture review screen, where the user chooses to save it to MediaStore or delete it. When JCA is launched via `ACTION_IMAGE_CAPTURE` or `ACTION_VIDEO_CAPTURE`, Cache-and-Review is bypassed and media is written directly to the caller's output URI.

##### How to Enable / Customize

* Enable per launch by passing `KEY_REVIEW_AFTER_CAPTURE=true` (see [Debug Mode and Launch Extras](#debug-mode-and-launch-extras)).
* For custom forks, change the default `SaveMode` (`SaveMode.Immediate` or `SaveMode.CacheAndReview`) returned by `providesSaveMode()` in `app/src/main/java/com/google/jetpackcamera/AppModule.kt`.

---

#### Intent Capture Modes

Supports standard Android camera intents so external apps can delegate media capture to JCA:

* `android.media.action.IMAGE_CAPTURE` (`ACTION_IMAGE_CAPTURE`) — single photo capture returned to `MediaStore.EXTRA_OUTPUT`.
* `android.media.action.VIDEO_CAPTURE` (`ACTION_VIDEO_CAPTURE`) — single video capture returned to `MediaStore.EXTRA_OUTPUT`.
* `android.media.action.STILL_IMAGE_CAMERA` (`INTENT_ACTION_STILL_IMAGE_CAMERA`) — multiple sequential still image captures using a list of URIs passed in `MediaStore.EXTRA_OUTPUT`.

---

#### Debug Mode and Launch Extras

JCA accepts intent extras for developer diagnostics, camera hardware inspection, and deterministic UI testing:

| Intent Extra | Type | Values / Behavior |
| --- | --- | --- |
| `KEY_DEBUG_MODE` | `Boolean` | Enables the on-screen Debug Overlay displaying live Logical Camera ID, Physical Camera ID, and Zoom Ratio, plus a **Debug** menu showing active Video Resolution, full **Camera Properties JSON**, numeric **Set Zoom Ratio**, and Camera2 **Set Test Pattern** selection. |
| `KEY_DEBUG_SINGLE_LENS_MODE` | `String` | `"front"` or `"back"` — restricts the camera system to a single lens facing for testing single-camera behavior. |
| `KEY_REVIEW_AFTER_CAPTURE` | `Boolean` | Launches the app in `CacheAndReview` save mode instead of immediate MediaStore saving. |
| `KEY_DISABLE_ANIMATIONS` | `Boolean` | Disables UI transitions via `LocalDisableAnimations` for deterministic automated tests. |

Example launch with Debug Mode enabled via `adb`:

```bash
adb shell am start -n com.google.jetpackcamera/.MainActivity --ez KEY_DEBUG_MODE true
```

##### Constraints / Limitations

* Debug controls are intended for development and hardware validation and may expose non-standard camera configurations.

## Contributing

Contributions are welcome via GitHub pull requests. Before submitting a pull request, sign the [Contributor License Agreement](https://cla.developers.google.com/about) and review [`docs/CONTRIBUTING.md`](docs/CONTRIBUTING.md) and [`docs/code-of-conduct.md`](docs/code-of-conduct.md).

### Source Code Headers

Every file containing source code must include copyright and license information (including JS/CSS or script files):

```text
Copyright (C) 2026 The Android Open Source Project

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    https://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
```
