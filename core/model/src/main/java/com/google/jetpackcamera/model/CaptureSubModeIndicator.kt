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
 */
data class CaptureSubModeIndicator(
    val iconResId: Int,
    val contentDescriptionResId: Int
)

/**
 * Where a [CaptureSubModeIndicator] is shown while its capture sub-mode is active.
 *
 * Sub-modes provide only the indicator icon. Visibility is decided by the app that registers the
 * sub-mode: [SELECTED] applies when the user selects the sub-mode, and [DEFAULT_OVERRIDE] applies
 * when the sub-mode is bound as the default for its parent [CaptureMode]. The app can replace
 * either through a [CaptureSubModeIndicatorPolicy].
 *
 * @property topBar Whether the indicator is shown in the indicator row at the top of the preview.
 * @property captureButton Whether the indicator is shown on the capture button.
 */
data class CaptureSubModeIndicatorVisibility(
    val topBar: Boolean,
    val captureButton: Boolean
) {
    /** Whether the indicator is shown in at least one location. */
    val isVisible: Boolean get() = topBar || captureButton

    companion object {
        /**
         * Default visibility when the user selects the sub-mode. The indicator is shown on the
         * capture button only, since the capture mode carousel already shows the selected
         * sub-mode.
         */
        val SELECTED = CaptureSubModeIndicatorVisibility(topBar = false, captureButton = true)

        /**
         * Default visibility when the sub-mode is applied as the default for its parent
         * [CaptureMode]. The indicator is shown in the top indicator row only, since the user did
         * not select a different capture mode.
         */
        val DEFAULT_OVERRIDE =
            CaptureSubModeIndicatorVisibility(topBar = true, captureButton = false)

        /** Hides the indicator. */
        val HIDDEN = CaptureSubModeIndicatorVisibility(topBar = false, captureButton = false)
    }
}

/**
 * Where the app shows the indicators of its capture sub-modes.
 *
 * The capture UI reads this policy when it decides where to draw the indicator of the active
 * sub-mode. An empty policy uses the defaults for every sub-mode.
 *
 * @property selectedVisibility Where a sub-mode's indicator is shown when the user selects that
 *   sub-mode, by sub-mode ID. Sub-modes without an entry use
 *   [CaptureSubModeIndicatorVisibility.SELECTED].
 * @property defaultVisibility Where the indicator of a capture mode's default sub-mode is shown
 *   when that default is applied, by capture mode. Modes without an entry use
 *   [CaptureSubModeIndicatorVisibility.DEFAULT_OVERRIDE].
 */
data class CaptureSubModeIndicatorPolicy(
    val selectedVisibility: Map<CaptureSubModeId, CaptureSubModeIndicatorVisibility> = emptyMap(),
    val defaultVisibility: Map<CaptureMode, CaptureSubModeIndicatorVisibility> = emptyMap()
) {
    /** Returns where the indicator of [subModeId] is shown when the user selects that sub-mode. */
    fun visibilityWhenSelected(subModeId: CaptureSubModeId): CaptureSubModeIndicatorVisibility =
        selectedVisibility[subModeId] ?: CaptureSubModeIndicatorVisibility.SELECTED

    /**
     * Returns where the indicator of the default sub-mode of [captureMode] is shown when that
     * default is applied.
     */
    fun visibilityWhenDefault(captureMode: CaptureMode): CaptureSubModeIndicatorVisibility =
        defaultVisibility[captureMode] ?: CaptureSubModeIndicatorVisibility.DEFAULT_OVERRIDE
}
