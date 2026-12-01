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
 * The composition grid drawn over the camera preview.
 *
 * The grid is a preview-only guide and is never drawn into captured photos or videos.
 */
enum class GridType {
    /** No grid is drawn. */
    NONE,

    /** Two vertical and two horizontal lines that divide the preview into nine equal cells. */
    THREE_BY_THREE,

    /** Three vertical and three horizontal lines that divide the preview into 16 equal cells. */
    FOUR_BY_FOUR,

    /**
     * Two vertical and two horizontal lines placed at the golden ratio of the preview, so that the
     * center cell is narrower than the outer cells.
     */
    GOLDEN_RATIO
}
