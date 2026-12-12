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

import androidx.compose.runtime.BroadcastFrameClock
import com.google.common.truth.Truth.assertThat
import com.google.jetpackcamera.ui.uistate.capture.CaptureProgressUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * Tests the transitions of [CaptureProgressRingState] frame by frame.
 *
 * The tests send frames to a [BroadcastFrameClock] and advance the uptime clock that the state
 * reads by the same amount, so animations and time-based progress stay in step.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(JUnit4::class)
class CaptureProgressRingStateTest {

    private val frameClock = BroadcastFrameClock()
    private var nowMillis = START_UPTIME_MILLIS

    @Test
    fun initialProgress_startsInFinalState() {
        val determinate = CaptureProgressRingState(
            CaptureProgressUiState.Determinate(0.4f),
            nowMillis
        )
        val indeterminate = CaptureProgressRingState(
            CaptureProgressUiState.Indeterminate,
            nowMillis
        )
        val completeEstimate = CaptureProgressRingState(
            CaptureProgressUiState.Estimated(
                startedAtUptimeMillis = nowMillis - 2_000L,
                durationMillis = 1_000L
            ),
            nowMillis
        )

        assertThat(determinate.alpha.value).isEqualTo(1f)
        assertThat(determinate.strokeScale.value).isEqualTo(1f)
        assertThat(determinate.sweep.value).isEqualTo(0.4f)
        assertThat(determinate.isSpinning).isFalse()
        assertThat(indeterminate.isSpinning).isTrue()
        assertThat(indeterminate.sweep.value).isEqualTo(SPINNER_SWEEP)
        assertThat(completeEstimate.isSpinning).isTrue()
        assertThat(completeEstimate.sweep.value).isEqualTo(SPINNER_SWEEP)
    }

    @Test
    fun noProgress_isHidden() = runTest {
        val state = CaptureProgressRingState(null, nowMillis)

        state.show(null, this)
        advanceFrames(SETTLE_MILLIS)

        assertThat(state.alpha.value).isEqualTo(0f)
    }

    @Test
    fun indeterminate_spinsWithShortArc() = runTest {
        val state = CaptureProgressRingState(null, nowMillis)

        state.show(CaptureProgressUiState.Indeterminate, this)
        advanceFrames(SETTLE_MILLIS)

        assertThat(state.alpha.value).isEqualTo(1f)
        assertThat(state.strokeScale.value).isEqualTo(1f)
        assertThat(state.isSpinning).isTrue()
        assertThat(state.sweep.value).isEqualTo(SPINNER_SWEEP)
    }

    @Test
    fun determinate_fillsToReportedFraction() = runTest {
        val state = CaptureProgressRingState(null, nowMillis)

        state.show(CaptureProgressUiState.Determinate(0.4f), this)
        advanceFrames(SETTLE_MILLIS)

        assertThat(state.isSpinning).isFalse()
        assertThat(state.sweep.value).isWithin(TOLERANCE).of(0.4f)
    }

    @Test
    fun determinateComplete_fillsThenSpins() = runTest {
        val state = CaptureProgressRingState(null, nowMillis)

        state.show(CaptureProgressUiState.Determinate(1f), this)
        advanceFrames(SETTLE_MILLIS)

        assertThat(state.isSpinning).isTrue()
        assertThat(state.sweep.value).isEqualTo(SPINNER_SWEEP)
    }

    @Test
    fun estimated_followsClockThenSpins() = runTest {
        val state = CaptureProgressRingState(null, nowMillis)

        state.show(estimatedFromNow(durationMillis = 2_000L), this)
        advanceFrames(1_000L)

        assertThat(state.isSpinning).isFalse()
        assertThat(state.sweep.value).isWithin(0.05f).of(0.5f)

        advanceFrames(SETTLE_MILLIS)

        assertThat(state.isSpinning).isTrue()
        assertThat(state.sweep.value).isEqualTo(SPINNER_SWEEP)
    }

    @Test
    fun estimatedAlmostComplete_reachesSpinner() = runTest {
        val state = CaptureProgressRingState(null, nowMillis)
        // Less than one millisecond of the estimate remains once rounded to a fraction.
        val progress = CaptureProgressUiState.Estimated(
            startedAtUptimeMillis = nowMillis - 2_999L,
            durationMillis = 3_000L
        )

        state.show(progress, this)
        advanceFrames(SETTLE_MILLIS)

        assertThat(state.isSpinning).isTrue()
        assertThat(state.sweep.value).isEqualTo(SPINNER_SWEEP)
    }

    @Test
    fun estimateThatAlreadyEnded_spinsWithoutFillingFirst() = runTest {
        val state = CaptureProgressRingState(null, nowMillis)

        state.show(endedEstimate(), this)
        runCurrent()

        // The arc grows into the spinner from empty, instead of starting full and shortening.
        assertThat(state.isSpinning).isTrue()
        assertThat(state.sweep.value).isEqualTo(0f)

        advanceFrames(SETTLE_MILLIS)

        assertThat(state.sweep.value).isEqualTo(SPINNER_SWEEP)
    }

    @Test
    fun determinateAfterEstimateThatAlreadyEnded_showsReportedProgress() = runTest {
        val state = CaptureProgressRingState(null, nowMillis)
        state.show(endedEstimate(), this)
        advanceFrames(SETTLE_MILLIS)

        state.show(CaptureProgressUiState.Determinate(0.3f), this)
        advanceFrames(SETTLE_MILLIS)

        assertThat(state.isSpinning).isFalse()
        assertThat(state.sweep.value).isWithin(TOLERANCE).of(0.3f)
    }

    @Test
    fun determinateAfterInitialEstimateThatAlreadyEnded_showsReportedProgress() = runTest {
        val state = CaptureProgressRingState(endedEstimate(), nowMillis)

        state.show(CaptureProgressUiState.Determinate(0.3f), this)
        advanceFrames(SETTLE_MILLIS)

        assertThat(state.isSpinning).isFalse()
        assertThat(state.sweep.value).isWithin(TOLERANCE).of(0.3f)
    }

    @Test
    fun estimateThatEndsWhileShown_spinsAndIgnoresLaterProgress() = runTest {
        val state = CaptureProgressRingState(null, nowMillis)
        state.show(estimatedFromNow(durationMillis = 1_000L), this)
        advanceFrames(SETTLE_MILLIS)

        state.show(CaptureProgressUiState.Determinate(0.3f), this)
        advanceFrames(SETTLE_MILLIS)

        assertThat(state.isSpinning).isTrue()
        assertThat(state.sweep.value).isEqualTo(SPINNER_SWEEP)
    }

    @Test
    fun determinateAfterIndeterminate_showsReportedProgress() = runTest {
        val state = CaptureProgressRingState(null, nowMillis)
        state.show(CaptureProgressUiState.Indeterminate, this)
        advanceFrames(SETTLE_MILLIS)

        state.show(CaptureProgressUiState.Determinate(0.1f), this)
        advanceFrames(SETTLE_MILLIS)

        assertThat(state.isSpinning).isFalse()
        assertThat(state.sweep.value).isWithin(TOLERANCE).of(0.1f)
    }

    @Test
    fun estimatedAfterIndeterminate_followsClock() = runTest {
        val state = CaptureProgressRingState(null, nowMillis)
        state.show(CaptureProgressUiState.Indeterminate, this)
        advanceFrames(SETTLE_MILLIS)

        state.show(estimatedFromNow(durationMillis = 4_000L), this)
        advanceFrames(2_000L)

        assertThat(state.isSpinning).isFalse()
        assertThat(state.sweep.value).isWithin(0.05f).of(0.5f)
    }

    @Test
    fun determinateAfterEstimated_doesNotMoveBackwards() = runTest {
        val state = CaptureProgressRingState(null, nowMillis)
        state.show(estimatedFromNow(durationMillis = 10_000L), this)
        advanceFrames(6_000L)
        val sweepBeforeUpdate = state.sweep.value

        state.show(CaptureProgressUiState.Determinate(0.1f), this)
        advanceFrames(SETTLE_MILLIS)

        assertThat(sweepBeforeUpdate).isWithin(0.05f).of(0.6f)
        assertThat(state.sweep.value).isEqualTo(sweepBeforeUpdate)
        assertThat(state.isSpinning).isFalse()
    }

    @Test
    fun determinateWhileEstimateShortensIntoSpinner_keepsShortening() = runTest {
        val state = CaptureProgressRingState(null, nowMillis)
        state.show(estimatedFromNow(durationMillis = 1_000L), this)
        advanceFrames(1_200L)
        // The estimate is complete, and the full ring is part way through shortening.
        assertThat(state.isSpinning).isTrue()
        assertThat(state.sweep.value).isGreaterThan(SPINNER_SWEEP)
        assertThat(state.sweep.value).isLessThan(1f)

        state.show(CaptureProgressUiState.Determinate(0.9f), this)
        advanceFrames(SETTLE_MILLIS)

        assertThat(state.isSpinning).isTrue()
        assertThat(state.sweep.value).isEqualTo(SPINNER_SWEEP)
    }

    @Test
    fun progressAfterComplete_isIgnored() = runTest {
        val state = CaptureProgressRingState(null, nowMillis)
        state.show(CaptureProgressUiState.Determinate(1f), this)
        advanceFrames(SETTLE_MILLIS)

        state.show(CaptureProgressUiState.Determinate(0.5f), this)
        advanceFrames(SETTLE_MILLIS)

        assertThat(state.isSpinning).isTrue()
        assertThat(state.sweep.value).isEqualTo(SPINNER_SWEEP)
    }

    @Test
    fun indeterminateAfterKnownProgress_keepsArc() = runTest {
        val state = CaptureProgressRingState(null, nowMillis)
        state.show(CaptureProgressUiState.Determinate(0.4f), this)
        advanceFrames(SETTLE_MILLIS)

        state.show(CaptureProgressUiState.Indeterminate, this)
        advanceFrames(SETTLE_MILLIS)

        assertThat(state.isSpinning).isFalse()
        assertThat(state.sweep.value).isWithin(TOLERANCE).of(0.4f)
    }

    @Test
    fun indeterminateWhileArcIsFilling_doesNotInterruptIt() = runTest {
        val state = CaptureProgressRingState(null, nowMillis)
        state.show(CaptureProgressUiState.Determinate(0.8f), this)
        advanceFrames(100L)
        assertThat(state.sweep.value).isLessThan(0.8f)

        state.show(CaptureProgressUiState.Indeterminate, this)
        advanceFrames(SETTLE_MILLIS)

        assertThat(state.isSpinning).isFalse()
        assertThat(state.sweep.value).isWithin(TOLERANCE).of(0.8f)
    }

    @Test
    fun captureEnds_fadesOut() = runTest {
        val state = CaptureProgressRingState(null, nowMillis)
        state.show(CaptureProgressUiState.Determinate(0.4f), this)
        advanceFrames(SETTLE_MILLIS)

        state.show(null, this)
        advanceFrames(SETTLE_MILLIS)

        assertThat(state.alpha.value).isEqualTo(0f)
    }

    @Test
    fun newCaptureAfterFadeOut_growsStrokeFromZero() = runTest {
        val state = CaptureProgressRingState(null, nowMillis)
        state.show(CaptureProgressUiState.Determinate(1f), this)
        advanceFrames(SETTLE_MILLIS)
        state.show(null, this)
        advanceFrames(SETTLE_MILLIS)

        state.show(CaptureProgressUiState.Determinate(0.1f), this)
        runCurrent()

        assertThat(state.strokeScale.value).isEqualTo(0f)
        assertThat(state.isSpinning).isFalse()
        assertThat(state.sweep.value).isEqualTo(0f)

        advanceFrames(SETTLE_MILLIS)

        assertThat(state.alpha.value).isEqualTo(1f)
        assertThat(state.strokeScale.value).isEqualTo(1f)
        assertThat(state.sweep.value).isWithin(TOLERANCE).of(0.1f)
    }

    @Test
    fun newCaptureWhileCompletedRingFadesOut_showsItsOwnProgress() = runTest {
        val state = CaptureProgressRingState(null, nowMillis)
        state.show(CaptureProgressUiState.Determinate(1f), this)
        advanceFrames(SETTLE_MILLIS)
        state.show(null, this)
        advanceFrames(2 * FRAME_MILLIS)
        // The previous ring is still fading out.
        assertThat(state.alpha.value).isGreaterThan(0f)
        assertThat(state.alpha.value).isLessThan(1f)

        state.show(CaptureProgressUiState.Determinate(0.1f), this)
        advanceFrames(SETTLE_MILLIS)

        assertThat(state.alpha.value).isEqualTo(1f)
        assertThat(state.strokeScale.value).isEqualTo(1f)
        assertThat(state.isSpinning).isFalse()
        assertThat(state.sweep.value).isWithin(TOLERANCE).of(0.1f)
    }

    @Test
    fun newCaptureWhilePartialRingFadesOut_doesNotInheritItsProgress() = runTest {
        val state = CaptureProgressRingState(null, nowMillis)
        state.show(CaptureProgressUiState.Determinate(0.8f), this)
        advanceFrames(SETTLE_MILLIS)
        state.show(null, this)
        advanceFrames(2 * FRAME_MILLIS)
        assertThat(state.alpha.value).isGreaterThan(0f)

        state.show(CaptureProgressUiState.Determinate(0.1f), this)
        advanceFrames(SETTLE_MILLIS)

        assertThat(state.sweep.value).isWithin(TOLERANCE).of(0.1f)
    }

    @Test
    fun withoutAnimation_appliesProgressImmediately() = runTest {
        val state = CaptureProgressRingState(null, nowMillis)

        state.show(CaptureProgressUiState.Determinate(0.4f), this, animate = false)
        runCurrent()

        assertThat(state.alpha.value).isEqualTo(1f)
        assertThat(state.strokeScale.value).isEqualTo(1f)
        assertThat(state.sweep.value).isEqualTo(0.4f)

        state.show(CaptureProgressUiState.Determinate(1f), this, animate = false)
        runCurrent()

        assertThat(state.isSpinning).isTrue()
        assertThat(state.sweep.value).isEqualTo(SPINNER_SWEEP)

        state.show(null, this, animate = false)
        runCurrent()

        assertThat(state.alpha.value).isEqualTo(0f)
    }

    @Test
    fun estimatedWithoutAnimation_staysAtCurrentTime() = runTest {
        val state = CaptureProgressRingState(null, nowMillis)
        val progress = CaptureProgressUiState.Estimated(
            startedAtUptimeMillis = nowMillis - 2_000L,
            durationMillis = 4_000L
        )

        state.show(progress, this, animate = false)
        advanceFrames(SETTLE_MILLIS)

        assertThat(state.isSpinning).isFalse()
        assertThat(state.sweep.value).isEqualTo(0.5f)
    }

    /** An estimate that ended before the ring first shows it. */
    private fun endedEstimate() = CaptureProgressUiState.Estimated(
        startedAtUptimeMillis = nowMillis - 1_000L,
        durationMillis = 500L
    )

    private fun estimatedFromNow(durationMillis: Long) = CaptureProgressUiState.Estimated(
        startedAtUptimeMillis = nowMillis,
        durationMillis = durationMillis
    )

    private fun CaptureProgressRingState.show(
        progress: CaptureProgressUiState?,
        testScope: TestScope,
        animate: Boolean = true
    ) = update(
        progress = progress,
        scope = CoroutineScope(testScope.backgroundScope.coroutineContext + frameClock),
        animate = animate,
        uptimeMillis = { nowMillis }
    )

    /** Runs pending work, then sends frames for [durationMillis] of uptime. */
    private fun TestScope.advanceFrames(durationMillis: Long) {
        runCurrent()
        var elapsedMillis = 0L
        while (elapsedMillis < durationMillis) {
            elapsedMillis += FRAME_MILLIS
            nowMillis += FRAME_MILLIS
            frameClock.sendFrame(nowMillis * NANOS_PER_MILLI)
            runCurrent()
        }
    }

    private companion object {
        const val START_UPTIME_MILLIS = 100_000L
        const val FRAME_MILLIS = 16L
        const val NANOS_PER_MILLI = 1_000_000L

        /** Longer than any animation of the ring, so that it reaches its resting state. */
        const val SETTLE_MILLIS = 5_008L
        const val TOLERANCE = 0.001f
        const val SPINNER_SWEEP = 0.25f
    }
}
