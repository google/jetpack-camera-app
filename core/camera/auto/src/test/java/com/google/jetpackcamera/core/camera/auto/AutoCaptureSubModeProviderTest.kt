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
package com.google.jetpackcamera.core.camera.auto

import android.content.Context
import android.os.Build
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.concurrent.futures.await
import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.model.CameraEffectId
import com.google.jetpackcamera.model.CaptureMode
import com.google.jetpackcamera.model.CaptureSubModeIndicator
import com.google.jetpackcamera.model.CaptureSubModeVariantId
import com.google.jetpackcamera.model.DynamicRange
import com.google.jetpackcamera.model.ExternalCaptureMode
import com.google.jetpackcamera.model.FlashMode
import com.google.jetpackcamera.model.ImageOutputFormat
import com.google.jetpackcamera.model.NONE_EFFECT_ID
import com.google.jetpackcamera.model.StabilizationMode
import com.google.jetpackcamera.settings.model.CameraAppSettings
import com.google.jetpackcamera.settings.model.CameraFeaturePolicy
import com.google.jetpackcamera.settings.model.CameraSystemConstraints
import com.google.jetpackcamera.settings.model.OptionVisibility
import com.google.jetpackcamera.settings.model.SettingConfig
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.S_V2])
class AutoCaptureSubModeProviderTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val provider = AutoCaptureSubModeProvider(context)

    @Test
    fun descriptor_hasImageOnlyParentAndAutoId() {
        assertThat(AutoCaptureSubModeKey.id).isEqualTo(AUTO_SUB_MODE_ID)
        assertThat(provider.descriptor.id).isEqualTo(AUTO_SUB_MODE_ID)
        assertThat(provider.descriptor.parentCaptureMode).isEqualTo(CaptureMode.IMAGE_ONLY)
        assertThat(provider.descriptor.quickSettingsTitleResId)
            .isEqualTo(R.string.quick_settings_title_auto_settings)
    }

    @Test
    fun maxInFlightCaptures_isOne() {
        assertThat(provider.maxInFlightCaptures).isEqualTo(1)
    }

    @Test
    fun isCompatibleWith_returnsTrueOnlyForImageOnly() {
        assertThat(isCompatible(CameraAppSettings(captureMode = CaptureMode.IMAGE_ONLY))).isTrue()
        assertThat(isCompatible(CameraAppSettings(captureMode = CaptureMode.STANDARD))).isFalse()
        assertThat(isCompatible(CameraAppSettings(captureMode = CaptureMode.VIDEO_ONLY))).isFalse()
        assertThat(
            isCompatible(
                CameraAppSettings(captureMode = CaptureMode.IMAGE_ONLY),
                externalCaptureMode = ExternalCaptureMode.VideoCapture
            )
        ).isFalse()

        // A selected effect is turned off by the policy rather than preventing Auto mode.
        assertThat(
            isCompatible(
                CameraAppSettings(
                    captureMode = CaptureMode.IMAGE_ONLY,
                    selectedCameraEffect = CameraEffectId("custom_effect")
                )
            )
        ).isTrue()
    }

    @Test
    fun descriptor_hasAutoIndicatorWithVariants() {
        assertThat(provider.descriptor.indicator).isEqualTo(
            CaptureSubModeIndicator(
                iconResId = R.drawable.ic_auto_mode_indicator,
                contentDescriptionResId = R.string.auto_mode_indicator_description,
                variants = mapOf(
                    AUTO_NIGHT_VARIANT_ID to CaptureSubModeIndicator(
                        iconResId = R.drawable.ic_auto_mode_night_indicator,
                        contentDescriptionResId = R.string.auto_mode_night_indicator_description
                    ),
                    AUTO_BOKEH_VARIANT_ID to CaptureSubModeIndicator(
                        iconResId = R.drawable.ic_auto_mode_bokeh_indicator,
                        contentDescriptionResId = R.string.auto_mode_bokeh_indicator_description
                    ),
                    AUTO_FACE_RETOUCH_VARIANT_ID to CaptureSubModeIndicator(
                        iconResId = R.drawable.ic_auto_mode_face_retouch_indicator,
                        contentDescriptionResId =
                        R.string.auto_mode_face_retouch_indicator_description
                    )
                )
            )
        )
    }

    @Test
    fun activeVariant_beforeExtensionsAreQueried_reportsNoVariant() = runTest {
        val variants = provider.activeVariant(fakeCameraInfo(CameraSelector.DEFAULT_BACK_CAMERA))
            .toList()

        assertThat(variants).containsExactly(null)
    }

    @Test
    fun activeVariant_whenCurrentModeUnavailable_reportsNoVariant() = runTest {
        val unavailableProvider = AutoCaptureSubModeProvider(
            applicationContext = context,
            isAutoAvailable = { _, _ -> true },
            enableAutoSelector = { _, selector -> selector },
            currentExtensionModes = { _, _ -> null }
        )
        val cameraInfo = fakeCameraInfo(CameraSelector.DEFAULT_BACK_CAMERA)
        assertThat(
            unavailableProvider.isSupported(
                context,
                ProcessCameraProvider.awaitInstance(context),
                cameraInfo
            )
        ).isTrue()

        assertThat(unavailableProvider.activeVariant(cameraInfo).toList()).containsExactly(null)
    }

    @Test
    fun activeVariant_whenCurrentModeQueryThrows_reportsNoVariant() = runTest {
        val throwingProvider = AutoCaptureSubModeProvider(
            applicationContext = context,
            isAutoAvailable = { _, _ -> true },
            enableAutoSelector = { _, selector -> selector },
            currentExtensionModes = { _, _ -> throw IllegalStateException("Mode failure") }
        )
        val cameraInfo = fakeCameraInfo(CameraSelector.DEFAULT_BACK_CAMERA)
        assertThat(
            throwingProvider.isSupported(
                context,
                ProcessCameraProvider.awaitInstance(context),
                cameraInfo
            )
        ).isTrue()

        assertThat(throwingProvider.activeVariant(cameraInfo).toList()).containsExactly(null)
    }

    @Test
    fun activeVariant_whenCurrentModeQueryCancelled_rethrowsCancellationException() = runTest {
        val cancellingProvider = AutoCaptureSubModeProvider(
            applicationContext = context,
            isAutoAvailable = { _, _ -> true },
            enableAutoSelector = { _, selector -> selector },
            currentExtensionModes = { _, _ -> throw CancellationException("Cancelled") }
        )
        val cameraInfo = fakeCameraInfo(CameraSelector.DEFAULT_BACK_CAMERA)
        assertThat(
            cancellingProvider.isSupported(
                context,
                ProcessCameraProvider.awaitInstance(context),
                cameraInfo
            )
        ).isTrue()

        val exception = assertSuspendingThrows<CancellationException> {
            cancellingProvider.activeVariant(cameraInfo).toList()
        }

        assertThat(exception).hasMessageThat().isEqualTo("Cancelled")
    }

    @Test
    fun activeVariant_mapsStableExtensionModesToVariants() = runTest {
        val currentMode = MutableStateFlow(ExtensionMode.AUTO)
        val reportingProvider = AutoCaptureSubModeProvider(
            applicationContext = context,
            isAutoAvailable = { _, _ -> true },
            enableAutoSelector = { _, selector -> selector },
            currentExtensionModes = { _, _ -> currentMode }
        )
        val cameraInfo = fakeCameraInfo(CameraSelector.DEFAULT_BACK_CAMERA)
        assertThat(
            reportingProvider.isSupported(
                context,
                ProcessCameraProvider.awaitInstance(context),
                cameraInfo
            )
        ).isTrue()
        val variants = mutableListOf<CaptureSubModeVariantId?>()
        backgroundScope.launch { reportingProvider.activeVariant(cameraInfo).toList(variants) }

        advanceTimeBy(VARIANT_STABLE_MILLIS + 1)
        currentMode.value = ExtensionMode.NIGHT
        advanceTimeBy(VARIANT_STABLE_MILLIS + 1)
        // HDR is Auto's default processing, so it isn't reported as a variant.
        currentMode.value = ExtensionMode.HDR
        advanceTimeBy(VARIANT_STABLE_MILLIS + 1)
        // A mode that doesn't last for VARIANT_STABLE_MILLIS isn't reported.
        currentMode.value = ExtensionMode.BOKEH
        advanceTimeBy(VARIANT_STABLE_MILLIS / 2)
        currentMode.value = ExtensionMode.FACE_RETOUCH
        advanceTimeBy(VARIANT_STABLE_MILLIS + 1)
        currentMode.value = ExtensionMode.BOKEH
        advanceTimeBy(VARIANT_STABLE_MILLIS + 1)

        assertThat(variants).containsExactly(
            null,
            AUTO_NIGHT_VARIANT_ID,
            null,
            AUTO_FACE_RETOUCH_VARIANT_ID,
            AUTO_BOKEH_VARIANT_ID
        ).inOrder()
    }

    @Test
    fun featurePolicy_limitsStabilizationPreservesImageFormatAndExcludesLowLightBoost() {
        assertThat(provider.featurePolicy.captureMode).isNull()
        assertThat(provider.featurePolicy.imageFormat).isNull()
        assertThat(provider.featurePolicy.dynamicRange).isNull()
        assertThat(provider.featurePolicy.stabilizationMode).isEqualTo(
            SettingConfig(
                defaultValue = StabilizationMode.AUTO,
                visibility = OptionVisibility.from(
                    StabilizationMode.AUTO,
                    StabilizationMode.OPTICAL,
                    StabilizationMode.OFF
                )
            )
        )

        val restrictedFromLlb = provider.featurePolicy.enforceRestrictions(
            CameraAppSettings(
                captureMode = CaptureMode.IMAGE_ONLY,
                dynamicRange = DynamicRange.HLG10,
                imageFormat = ImageOutputFormat.JPEG_ULTRA_HDR,
                stabilizationMode = StabilizationMode.ON,
                flashMode = FlashMode.LOW_LIGHT_BOOST
            )
        )
        assertThat(restrictedFromLlb.captureMode).isEqualTo(CaptureMode.IMAGE_ONLY)
        assertThat(restrictedFromLlb.dynamicRange).isEqualTo(DynamicRange.HLG10)
        assertThat(restrictedFromLlb.imageFormat).isEqualTo(ImageOutputFormat.JPEG_ULTRA_HDR)
        assertThat(restrictedFromLlb.stabilizationMode).isEqualTo(StabilizationMode.AUTO)
        assertThat(restrictedFromLlb.flashMode).isEqualTo(FlashMode.OFF)

        assertThat(
            CameraFeaturePolicy(
                imageFormat = SettingConfig(defaultValue = ImageOutputFormat.JPEG_ULTRA_HDR)
            ).isCompatibleWith(provider.featurePolicy)
        ).isTrue()

        for (stabilizationMode in listOf(StabilizationMode.OPTICAL, StabilizationMode.OFF)) {
            val restricted = provider.featurePolicy.enforceRestrictions(
                CameraAppSettings(
                    captureMode = CaptureMode.IMAGE_ONLY,
                    stabilizationMode = stabilizationMode
                )
            )
            assertThat(restricted.stabilizationMode).isEqualTo(stabilizationMode)
        }

        val restrictedWithFlashOn = provider.featurePolicy.enforceRestrictions(
            CameraAppSettings(
                captureMode = CaptureMode.IMAGE_ONLY,
                flashMode = FlashMode.ON
            )
        )
        assertThat(restrictedWithFlashOn.flashMode).isEqualTo(FlashMode.ON)

        val restrictedWithFlashAuto = provider.featurePolicy.enforceRestrictions(
            CameraAppSettings(
                captureMode = CaptureMode.IMAGE_ONLY,
                flashMode = FlashMode.AUTO
            )
        )
        assertThat(restrictedWithFlashAuto.flashMode).isEqualTo(FlashMode.AUTO)
    }

    @Test
    fun featurePolicy_locksCameraEffectToNone() {
        val cameraEffect = provider.featurePolicy.cameraEffect

        assertThat(cameraEffect?.defaultValue).isEqualTo(NONE_EFFECT_ID)
        assertThat(cameraEffect?.visibility).isEqualTo(OptionVisibility.Hidden)
    }

    @Test
    fun compatibleCameraEffects_areAllowedByPolicyAndCompatibility() {
        val compatibleEffect = CameraEffectId("compatible_effect")
        val providerWithEffect = AutoCaptureSubModeProvider(context, setOf(compatibleEffect))

        assertThat(providerWithEffect.featurePolicy.cameraEffect).isEqualTo(
            SettingConfig(
                defaultValue = NONE_EFFECT_ID,
                visibility = OptionVisibility.Only(NONE_EFFECT_ID, compatibleEffect)
            )
        )
        assertThat(
            isCompatible(
                CameraAppSettings(
                    captureMode = CaptureMode.IMAGE_ONLY,
                    selectedCameraEffect = compatibleEffect
                ),
                provider = providerWithEffect
            )
        ).isTrue()
        assertThat(
            isCompatible(
                CameraAppSettings(
                    captureMode = CaptureMode.IMAGE_ONLY,
                    selectedCameraEffect = CameraEffectId("other_effect")
                ),
                provider = providerWithEffect
            )
        ).isTrue()

        // The compatible effect stays on; any other effect is turned off.
        val policy = providerWithEffect.featurePolicy
        assertThat(
            policy.enforceRestrictions(
                CameraAppSettings(selectedCameraEffect = compatibleEffect)
            ).selectedCameraEffect
        ).isEqualTo(compatibleEffect)
        assertThat(
            policy.enforceRestrictions(
                CameraAppSettings(selectedCameraEffect = CameraEffectId("other_effect"))
            ).selectedCameraEffect
        ).isEqualTo(NONE_EFFECT_ID)
    }

    @Test
    fun featurePolicy_whenHostLocksAnEffect_isIncompatibleUnlessAllowed() {
        val effect = CameraEffectId("locked_effect")
        val hostPolicy = CameraFeaturePolicy(
            cameraEffect = SettingConfig(effect, OptionVisibility.Hidden)
        )

        assertThat(hostPolicy.isCompatibleWith(provider.featurePolicy)).isFalse()
        assertThat(
            hostPolicy.isCompatibleWith(
                AutoCaptureSubModeProvider(context, setOf(effect)).featurePolicy
            )
        ).isTrue()
    }

    @Test
    fun isSupported_whenExtensionUnavailable_returnsFalse() = runTest {
        val cameraProvider = ProcessCameraProvider.awaitInstance(context)
        val cameraInfo = fakeCameraInfo(CameraSelector.DEFAULT_BACK_CAMERA)

        assertThat(provider.isSupported(context, cameraProvider, cameraInfo)).isFalse()
    }

    @Test
    fun sessionBinding_whenExtensionUnavailable_throwsIllegalStateException() = runTest {
        val cameraProvider = ProcessCameraProvider.awaitInstance(context)

        val exception = assertSuspendingThrows<IllegalStateException> {
            provider.sessionBinding.transformCameraSelector(
                cameraProvider,
                CameraSelector.DEFAULT_BACK_CAMERA
            )
        }

        assertThat(exception).hasMessageThat().contains("Auto extension is not available")
    }

    @Test
    fun isSupported_whenExtensionAvailable_returnsTrue() = runTest {
        val supportedProvider = AutoCaptureSubModeProvider(
            applicationContext = context,
            isAutoAvailable = { _, selector ->
                selector === CameraSelector.DEFAULT_BACK_CAMERA
            },
            enableAutoSelector = { _, selector -> selector }
        )
        val cameraProvider = ProcessCameraProvider.awaitInstance(context)
        val backCameraInfo = fakeCameraInfo(CameraSelector.DEFAULT_BACK_CAMERA)

        assertThat(supportedProvider.isSupported(context, cameraProvider, backCameraInfo))
            .isTrue()
    }

    @Test
    fun sessionBinding_whenExtensionAvailableOnBackOnly_returnsAutoEnabledSelectorForBack() =
        runTest {
            val autoSelector = CameraSelector.Builder().build()
            val supportedProvider = AutoCaptureSubModeProvider(
                applicationContext = context,
                isAutoAvailable = { _, selector ->
                    selector === CameraSelector.DEFAULT_BACK_CAMERA
                },
                enableAutoSelector = { _, _ -> autoSelector }
            )
            val cameraProvider = ProcessCameraProvider.awaitInstance(context)

            assertThat(
                supportedProvider.sessionBinding.transformCameraSelector(
                    cameraProvider,
                    CameraSelector.DEFAULT_BACK_CAMERA
                )
            ).isSameInstanceAs(autoSelector)
        }

    @Test
    fun sessionBinding_whenExtensionAvailableOnBackOnly_throwsForUnsupportedFrontLens() = runTest {
        val supportedProvider = AutoCaptureSubModeProvider(
            applicationContext = context,
            isAutoAvailable = { _, selector ->
                selector === CameraSelector.DEFAULT_BACK_CAMERA
            },
            enableAutoSelector = { _, selector -> selector }
        )
        val cameraProvider = ProcessCameraProvider.awaitInstance(context)

        val exception = assertSuspendingThrows<IllegalStateException> {
            supportedProvider.sessionBinding.transformCameraSelector(
                cameraProvider,
                CameraSelector.DEFAULT_FRONT_CAMERA
            )
        }

        assertThat(exception).hasMessageThat().contains("Auto extension is not available")
    }

    @Test
    fun isSupported_whenExtensionQueryThrows_returnsFalse() = runTest {
        val throwingProvider = AutoCaptureSubModeProvider(
            applicationContext = context,
            isAutoAvailable = { _, _ -> throw IllegalStateException("Extension failure") },
            enableAutoSelector = { _, selector -> selector }
        )
        val cameraProvider = ProcessCameraProvider.awaitInstance(context)
        val backCameraInfo = fakeCameraInfo(CameraSelector.DEFAULT_BACK_CAMERA)

        assertThat(throwingProvider.isSupported(context, cameraProvider, backCameraInfo)).isFalse()
    }

    @Test
    fun sessionBinding_whenExtensionQueryThrows_propagatesException() = runTest {
        val throwingProvider = AutoCaptureSubModeProvider(
            applicationContext = context,
            isAutoAvailable = { _, _ -> throw IllegalStateException("Extension failure") },
            enableAutoSelector = { _, selector -> selector }
        )
        val cameraProvider = ProcessCameraProvider.awaitInstance(context)

        val exception = assertSuspendingThrows<IllegalStateException> {
            throwingProvider.sessionBinding.transformCameraSelector(
                cameraProvider,
                CameraSelector.DEFAULT_BACK_CAMERA
            )
        }

        assertThat(exception).hasMessageThat().isEqualTo("Extension failure")
    }

    @Test
    fun isSupported_whenExtensionQueryCancelled_rethrowsCancellationException() = runTest {
        val cancellingProvider = AutoCaptureSubModeProvider(
            applicationContext = context,
            isAutoAvailable = { _, _ -> throw CancellationException("Cancelled") },
            enableAutoSelector = { _, selector -> selector }
        )
        val cameraProvider = ProcessCameraProvider.awaitInstance(context)
        val backCameraInfo = fakeCameraInfo(CameraSelector.DEFAULT_BACK_CAMERA)

        val exception = assertSuspendingThrows<CancellationException> {
            cancellingProvider.isSupported(context, cameraProvider, backCameraInfo)
        }

        assertThat(exception).hasMessageThat().isEqualTo("Cancelled")
    }

    @Test
    fun sessionBinding_whenExtensionQueryCancelled_propagatesCancellationException() = runTest {
        val cancellingProvider = AutoCaptureSubModeProvider(
            applicationContext = context,
            isAutoAvailable = { _, _ -> throw CancellationException("Cancelled") },
            enableAutoSelector = { _, selector -> selector }
        )
        val cameraProvider = ProcessCameraProvider.awaitInstance(context)

        val exception = assertSuspendingThrows<CancellationException> {
            cancellingProvider.sessionBinding.transformCameraSelector(
                cameraProvider,
                CameraSelector.DEFAULT_BACK_CAMERA
            )
        }

        assertThat(exception).hasMessageThat().isEqualTo("Cancelled")
    }

    @Test
    fun getExtensionsManager_concurrentCalls_initializesManagerOnlyOnce() = runTest {
        val factoryInvocations = AtomicInteger(0)
        val factoryGate = CompletableDeferred<Unit>()
        val autoSelector = CameraSelector.Builder().build()
        val cachingProvider = AutoCaptureSubModeProvider(
            applicationContext = context,
            isAutoAvailable = { _, _ -> true },
            enableAutoSelector = { _, _ -> autoSelector },
            extensionsManagerFactory = { cameraProvider ->
                factoryInvocations.incrementAndGet()
                // Hold the first initialization until every caller has started.
                factoryGate.await()
                ExtensionsManager.getInstanceAsync(context, cameraProvider).await()
            }
        )
        val cameraProvider = ProcessCameraProvider.awaitInstance(context)
        val backCameraInfo = fakeCameraInfo(CameraSelector.DEFAULT_BACK_CAMERA)

        val jobs = listOf(
            async { cachingProvider.isSupported(context, cameraProvider, backCameraInfo) },
            async { cachingProvider.isSupported(context, cameraProvider, backCameraInfo) },
            async {
                cachingProvider.sessionBinding.transformCameraSelector(
                    cameraProvider,
                    CameraSelector.DEFAULT_BACK_CAMERA
                )
            }
        )
        // All callers are now waiting; only one may be initializing the manager.
        runCurrent()
        assertThat(factoryInvocations.get()).isEqualTo(1)

        factoryGate.complete(Unit)
        jobs.awaitAll()

        assertThat(factoryInvocations.get()).isEqualTo(1)
    }

    private fun isCompatible(
        settings: CameraAppSettings,
        externalCaptureMode: ExternalCaptureMode = ExternalCaptureMode.Standard,
        provider: AutoCaptureSubModeProvider = this.provider
    ): Boolean = provider.isCompatibleWith(settings, CameraSystemConstraints(), externalCaptureMode)

    private suspend inline fun <reified T : Throwable> assertSuspendingThrows(
        block: () -> Any?
    ): T {
        try {
            val unused = block()
        } catch (e: Throwable) {
            if (e is T) return e
            throw e
        }
        throw AssertionError(
            "Expected ${T::class.java.simpleName} to be thrown, but nothing was thrown."
        )
    }

    private fun fakeCameraInfo(selector: CameraSelector): CameraInfo = Proxy.newProxyInstance(
        CameraInfo::class.java.classLoader,
        arrayOf(CameraInfo::class.java)
    ) { proxy, method, args ->
        when (method.name) {
            "getCameraSelector" -> selector
            "equals" -> proxy === args?.firstOrNull()
            "hashCode" -> System.identityHashCode(proxy)
            "toString" -> "FakeCameraInfo($selector)"
            else -> throw UnsupportedOperationException("Unexpected call: ${method.name}")
        }
    } as CameraInfo
}
