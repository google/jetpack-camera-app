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
package com.google.jetpackcamera.ui.uistate.capture

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.google.jetpackcamera.model.CaptureSubModeIndicatorVisibility

/**
 * UI state for the icon that identifies the active capture sub-mode.
 */
sealed interface CaptureSubModeIndicatorUiState {
    /** No capture sub-mode indicator is shown. */
    data object Hidden : CaptureSubModeIndicatorUiState

    /**
     * The active capture sub-mode's indicator is shown.
     *
     * @property iconResId Android drawable resource ID for the indicator icon.
     * @property contentDescriptionResId Android string resource ID describing the indicator.
     * @property visibility Where the indicator is shown.
     */
    data class Shown(
        @param:DrawableRes val iconResId: Int,
        @param:StringRes val contentDescriptionResId: Int,
        val visibility: CaptureSubModeIndicatorVisibility
    ) : CaptureSubModeIndicatorUiState

    companion object
}
