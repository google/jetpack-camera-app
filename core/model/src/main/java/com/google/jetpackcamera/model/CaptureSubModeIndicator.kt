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
package com.google.jetpackcamera.model

/**
 * Icon that identifies a capture sub-mode while it is active.
 *
 * @property iconResId Android drawable resource ID for the indicator icon.
 * @property contentDescriptionResId Android string resource ID describing the indicator for
 *   accessibility services (e.g. "Night mode on").
 * @property variants Indicators for the variants that the sub-mode can switch to on its own while
 *   it runs, by variant. While the running sub-mode reports one of these variants, the variant's
 *   indicator is shown on the capture button in place of this indicator, even when the sub-mode is
 *   applied as a default override.
 */
data class CaptureSubModeIndicator(
    val iconResId: Int,
    val contentDescriptionResId: Int,
    val variants: Map<CaptureSubModeVariantId, CaptureSubModeIndicator> = emptyMap()
)
