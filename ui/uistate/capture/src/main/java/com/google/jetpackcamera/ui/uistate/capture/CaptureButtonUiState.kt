/*
 * Copyright (C) 2025 The Android Open Source Project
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
import com.google.jetpackcamera.model.CaptureMode

/**
 * Defines the UI state for the capture button.
 *
 * This sealed interface represents all possible states of the main capture button in the camera UI.
 * It is used to control the button's appearance and behavior, such as whether it is enabled,
 * what action it performs (photo vs. video), and its visual state during video recording.
 */
sealed interface CaptureButtonUiState {
    /**
     * Whether the capture button is enabled and can be interacted with.
     */
    val isEnabled: Boolean

    /**
     * The capture button is unavailable and should not be shown or interacted with.
     */
    data object Unavailable : CaptureButtonUiState {
        override val isEnabled: Boolean = false
    }

    /**
     * The capture button is enabled and ready for user interaction.
     */
    sealed interface Enabled : CaptureButtonUiState {
        override val isEnabled: Boolean get() = true

        /**
         * The button is in an idle state, ready to start a capture.
         *
         * @param captureMode The current [CaptureMode] (e.g., [CaptureMode.IMAGE] or
         *   [CaptureMode.VIDEO]) to indicate the button's primary action.
         * @property isEnabled Whether the button is enabled for interaction.
         * @property debounceVisualDisable Whether to delay transitioning to the visually disabled
         *   appearance when [isEnabled] becomes `false`. Defaults to `true` to avoid flicker
         *   during brief disabled periods; set to `false` when the button should appear disabled
         *   immediately.
         * @property icon The icon drawn at the center of the button, or `null` for none. The
         *   button announces the icon's description as its state description.
         */
        data class Idle(
            val captureMode: CaptureMode,
            override val isEnabled: Boolean = true,
            val debounceVisualDisable: Boolean = true,
            val icon: CaptureButtonIconUiState? = null
        ) : Enabled

        /**
         * A photo capture is in progress and cannot be interrupted. The button shows the capture
         * progress and does not accept input.
         *
         * @param progress The progress of the capture.
         * @property icon The icon drawn at the center of the button, or `null` for none. The
         *   button keeps drawing the icon during the capture, but announces that a capture is in
         *   progress instead of the icon's description.
         */
        data class Capturing(
            val progress: CaptureProgressUiState,
            val icon: CaptureButtonIconUiState? = null
        ) : Enabled {
            override val isEnabled: Boolean get() = false
        }

        /**
         * The button is in a video recording state.
         */
        sealed interface Recording : Enabled {
            override val isEnabled: Boolean get() = true

            /**
             * The video recording request has been sent and is starting.
             */
            data object Starting : Recording

            /**
             * The user is actively pressing the button to record video (press-and-hold).
             */
            data object PressedRecording : Recording

            /**
             * The video recording has been locked and will continue until the user
             * explicitly stops it.
             */
            data object LockedRecording : Recording
        }
    }

    companion object
}

/**
 * An icon drawn at the center of the capture button, for example the icon of the capture mode
 * that the button captures with.
 *
 * @property iconResId Android drawable resource ID of the icon.
 * @property descriptionResId Android string resource ID that describes what the icon shows. The
 *   idle capture button announces it as its state description, so it must read as a state on its
 *   own, for example "Night mode on".
 */
data class CaptureButtonIconUiState(
    @param:DrawableRes val iconResId: Int,
    @param:StringRes val descriptionResId: Int
) {
    companion object
}
