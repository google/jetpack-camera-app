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

/**
 * UI state for the top-bar icon that identifies an active default capture sub-mode.
 */
sealed interface CaptureSubModeIndicatorUiState {
    /** No top-bar capture sub-mode indicator is shown. */
    data object Hidden : CaptureSubModeIndicatorUiState

    /**
     * The active default capture sub-mode's indicator is shown in the top bar.
     *
     * @property iconResId Android drawable resource ID for the indicator icon.
     * @property contentDescriptionResId Android string resource ID describing the indicator.
     */
    data class Shown(
        @param:DrawableRes val iconResId: Int,
        @param:StringRes val contentDescriptionResId: Int
    ) : CaptureSubModeIndicatorUiState

    companion object
}
