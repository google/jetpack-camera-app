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
package com.google.jetpackcamera.ui.components.capture

import android.view.OrientationEventListener.ORIENTATION_UNKNOWN
import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.model.DeviceRotation
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class DebouncedOrientationFlowTest {

    @Test
    fun debounceOrientation_staysWithinHysteresisBandOfCurrentQuadrant() {
        assertThat(debounceOrientation(DeviceRotation.Natural, 49))
            .isEqualTo(DeviceRotation.Natural)
        assertThat(debounceOrientation(DeviceRotation.Natural, 311))
            .isEqualTo(DeviceRotation.Natural)
        assertThat(debounceOrientation(DeviceRotation.Rotated90, 41))
            .isEqualTo(DeviceRotation.Rotated90)
        assertThat(debounceOrientation(DeviceRotation.Rotated90, 139))
            .isEqualTo(DeviceRotation.Rotated90)
    }

    @Test
    fun debounceOrientation_snapsToNearestQuadrantOnceOutsideHysteresisBand() {
        assertThat(debounceOrientation(DeviceRotation.Natural, 50))
            .isEqualTo(DeviceRotation.Rotated90)
        assertThat(debounceOrientation(DeviceRotation.Natural, 310))
            .isEqualTo(DeviceRotation.Rotated270)
        assertThat(debounceOrientation(DeviceRotation.Rotated90, 40))
            .isEqualTo(DeviceRotation.Natural)
        assertThat(debounceOrientation(DeviceRotation.Rotated90, 140))
            .isEqualTo(DeviceRotation.Rotated180)
    }

    @Test
    fun debounceOrientation_snapsFromFarAwayDiagonalReadings() {
        // Picking the device up from flat at a diagonal must snap to the nearest quadrant rather
        // than staying stuck at the old one.
        for (degrees in 131..134) {
            assertThat(debounceOrientation(DeviceRotation.Natural, degrees))
                .isEqualTo(DeviceRotation.Rotated90)
        }
        for (degrees in 135..139) {
            assertThat(debounceOrientation(DeviceRotation.Natural, degrees))
                .isEqualTo(DeviceRotation.Rotated180)
        }
        for (degrees in 221..224) {
            assertThat(debounceOrientation(DeviceRotation.Natural, degrees))
                .isEqualTo(DeviceRotation.Rotated180)
        }
        for (degrees in 225..229) {
            assertThat(debounceOrientation(DeviceRotation.Natural, degrees))
                .isEqualTo(DeviceRotation.Rotated270)
        }
    }

    @Test
    fun debounceOrientation_keepsPreviousRotationWhenOrientationIsUnknown() {
        for (rotation in DeviceRotation.entries) {
            assertThat(debounceOrientation(rotation, ORIENTATION_UNKNOWN)).isEqualTo(rotation)
        }
    }
}
