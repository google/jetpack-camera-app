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

import com.google.jetpackcamera.core.camera.submode.CaptureSubModeFeatureKey
import com.google.jetpackcamera.model.CaptureSubModeId
import com.google.jetpackcamera.model.CaptureSubModeVariantId

/** Identifier for the Auto CameraX extension capture sub-mode. */
val AUTO_SUB_MODE_ID: CaptureSubModeId = CaptureSubModeId("auto")

/** Variant reported while the Auto extension uses its Night mode. */
internal val AUTO_NIGHT_VARIANT_ID: CaptureSubModeVariantId = CaptureSubModeVariantId("night")

/** Variant reported while the Auto extension uses its Bokeh mode. */
internal val AUTO_BOKEH_VARIANT_ID: CaptureSubModeVariantId = CaptureSubModeVariantId("bokeh")

/** Variant reported while the Auto extension uses its Face retouch mode. */
internal val AUTO_FACE_RETOUCH_VARIANT_ID: CaptureSubModeVariantId =
    CaptureSubModeVariantId("face_retouch")

/**
 * [CaptureSubModeFeatureKey] identifying the Auto CameraX extension capture sub-mode in
 * Dagger multibindings.
 */
object AutoCaptureSubModeKey : CaptureSubModeFeatureKey {
    override val id: CaptureSubModeId = AUTO_SUB_MODE_ID
}
