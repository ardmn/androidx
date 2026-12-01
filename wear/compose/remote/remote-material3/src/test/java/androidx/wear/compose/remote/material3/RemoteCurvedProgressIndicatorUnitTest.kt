/*
 * Copyright 2026 The Android Open Source Project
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

package androidx.wear.compose.remote.material3

import androidx.compose.remote.creation.compose.modifier.RemoteModifier
import androidx.compose.remote.creation.compose.modifier.fillMaxSize
import androidx.compose.remote.creation.compose.state.RemoteFloat
import androidx.compose.remote.creation.compose.state.rb
import androidx.compose.remote.creation.compose.state.rdp
import androidx.compose.remote.creation.compose.state.rf
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(sdk = [35], qualifiers = "w1000dp-h500dp-mdpi")
@RunWith(RobolectricTestRunner::class)
class RemoteCurvedProgressIndicatorUnitTest {

    @get:Rule val painterRule = DocumentPainterRule(canvasSize = CanvasSizePx)

    @Test
    fun fullCircle_progressOne_drawsWholeRingInIndicatorColor() {
        data class FullCircleCase(
            val startAngle: Float,
            val sweepAngle: Float = 360f,
            val gapAngleDegrees: Float = GapAngleDegrees,
            val dotCollapsible: Boolean = true,
            val reverseDirection: Boolean = false,
        )
        for (fullCircleCase in
            listOf(
                FullCircleCase(startAngle = 270f),
                FullCircleCase(startAngle = OffAxisStartAngle, gapAngleDegrees = 0f),
                FullCircleCase(startAngle = 0f, reverseDirection = true),
                FullCircleCase(startAngle = 135f, dotCollapsible = false),
                FullCircleCase(startAngle = 270f, sweepAngle = 362f),
            )) {
            val painter = painterRule.paintDocument {
                RemoteCurvedProgressIndicator(
                    progress = 1f.rf,
                    modifier = RemoteModifier.fillMaxSize(),
                    startAngle = fullCircleCase.startAngle.rf,
                    sweepAngle = fullCircleCase.sweepAngle.rf,
                    colors = testColors(),
                    strokeWidth = StrokeWidthDp.rdp,
                    padding = 0.rdp,
                    gapAngleDegrees = fullCircleCase.gapAngleDegrees.rf,
                    dotCollapsible = fullCircleCase.dotCollapsible.rb,
                    reverseDirection = fullCircleCase.reverseDirection.rb,
                )
            }

            assertWithMessage("$fullCircleCase").that(painter.countPixels(::isTrack)).isEqualTo(0)
            assertWithMessage("$fullCircleCase")
                .that(painter.countSamplesNotIndicatorOnRing(0f, 360f))
                .isEqualTo(0)
        }
    }

    @Test
    fun fullCircle_progressLeavingAndReturningToOne_opensAndClosesRingAtStartAngle() {
        val startAngle = 270f
        val painter = painterRule.paintDocument {
            RemoteCurvedProgressIndicator(
                progress = RemoteFloat.createNamedRemoteFloat(ProgressName, 1f),
                modifier = RemoteModifier.fillMaxSize(),
                startAngle = startAngle.rf,
                sweepAngle = 360f.rf,
                colors = testColors(),
                strokeWidth = StrokeWidthDp.rdp,
                padding = 0.rdp,
            )
        }
        val closedMissingSamples = painter.countPinchSamplesNotIndicator(aroundDegrees = startAngle)

        painter.setFloat(ProgressName, JustShortOfFullProgress)
        val reopenedMissingSamples =
            painter.countPinchSamplesNotIndicator(aroundDegrees = startAngle)
        painter.setFloat(ProgressName, 1f)
        val closedAgainMissingSamples =
            painter.countPinchSamplesNotIndicator(aroundDegrees = startAngle)

        assertThat(closedMissingSamples).isEqualTo(0)
        assertThat(reopenedMissingSamples).isGreaterThan(0)
        assertThat(closedAgainMissingSamples).isEqualTo(0)
    }

    @Test
    fun fullCircle_dotNotCollapsible_closesRingOnlyAtProgressOne() {
        val startAngle = 270f
        val painter = painterRule.paintDocument {
            RemoteCurvedProgressIndicator(
                progress = RemoteFloat.createNamedRemoteFloat(ProgressName, NearlyFullProgress),
                modifier = RemoteModifier.fillMaxSize(),
                startAngle = startAngle.rf,
                sweepAngle = 360f.rf,
                colors = testColors(),
                strokeWidth = StrokeWidthDp.rdp,
                padding = 0.rdp,
                gapAngleDegrees = GapAngleDegrees.rf,
                dotCollapsible = false.rb,
            )
        }
        val nearOneMissingSamples =
            painter.countPinchSamplesNotIndicator(aroundDegrees = startAngle)

        painter.setFloat(ProgressName, 1f)
        val oneMissingSamples = painter.countPinchSamplesNotIndicator(aroundDegrees = startAngle)

        assertThat(nearOneMissingSamples).isGreaterThan(0)
        assertThat(oneMissingSamples).isEqualTo(0)
    }

    @Test
    fun fullCircle_tooShortForGapAndThickness_drawsDotLikeOpenArc() {
        // A 30 px stroke on a ring of radius 4 px is about 430 degrees thick. Moving its start by
        // half a thickness would move the dot by about 8 px.
        val strokeDp = 30
        val paddingDp = 81
        fun indicatorCentroid(sweepAngle: Float): Pair<Float, Float> {
            val pixels =
                painterRule
                    .paintDocument {
                        RemoteCurvedProgressIndicator(
                            progress = 1f.rf,
                            modifier = RemoteModifier.fillMaxSize(),
                            startAngle = 270f.rf,
                            sweepAngle = sweepAngle.rf,
                            colors = testColors(),
                            strokeWidth = strokeDp.rdp,
                            padding = paddingDp.rdp,
                            gapAngleDegrees = GapAngleDegrees.rf,
                        )
                    }
                    .pixelsWhere(::isIndicator)
            assertWithMessage("sweep $sweepAngle").that(pixels).isNotEmpty()
            val width = CanvasSizePx.toInt()
            return pixels.map { it % width }.average().toFloat() to
                pixels.map { it / width }.average().toFloat()
        }

        val (fullCircleX, fullCircleY) = indicatorCentroid(sweepAngle = 360f)
        val (openArcX, openArcY) = indicatorCentroid(sweepAngle = 359f)

        assertThat(fullCircleX).isWithin(CentroidTolerancePx).of(openArcX)
        assertThat(fullCircleY).isWithin(CentroidTolerancePx).of(openArcY)
    }

    @Test
    fun progressOne_sweepChangingAcross360_closesRingOnlyForFullCircle() {
        val startAngle = 270f
        val sweepName = "sweep"
        val painter = painterRule.paintDocument {
            RemoteCurvedProgressIndicator(
                progress = 1f.rf,
                modifier = RemoteModifier.fillMaxSize(),
                startAngle = startAngle.rf,
                sweepAngle = RemoteFloat.createNamedRemoteFloat(sweepName, 360f),
                colors = testColors(),
                strokeWidth = StrokeWidthDp.rdp,
                padding = 0.rdp,
            )
        }
        val fullCircleMissing = painter.countSamplesNotIndicatorOnRing(0f, 360f)

        painter.setFloat(sweepName, 300f)
        val openArcInsideStart = painter.isIndicatorOnRing(startAngle + EdgeMarginDegrees)
        val openArcBeforeStart = painter.isIndicatorOnRing(startAngle - EdgeMarginDegrees)
        painter.setFloat(sweepName, 360f)
        val fullCircleAgainMissing = painter.countSamplesNotIndicatorOnRing(0f, 360f)

        assertThat(fullCircleMissing).isEqualTo(0)
        assertThat(openArcInsideStart).isTrue()
        assertThat(openArcBeforeStart).isFalse()
        assertThat(fullCircleAgainMissing).isEqualTo(0)
    }

    @Test
    fun introOutroFullCircle_countingUpToOne_closesRingOnceSettled() {
        data class IntroOutroCase(
            val strokeDp: Int,
            val paddingDp: Int,
            val gapAngleDegrees: Float = 0f,
        )
        // With the old sum e * intro + (1 - 2e) * bar + e * outro, the last three strokes and
        // paddings settle 1 ulp under 1.
        for (introOutroCase in
            listOf(
                IntroOutroCase(strokeDp = 8, paddingDp = 0, gapAngleDegrees = GapAngleDegrees),
                IntroOutroCase(strokeDp = 13, paddingDp = 3),
                IntroOutroCase(strokeDp = 19, paddingDp = 11),
                IntroOutroCase(strokeDp = 26, paddingDp = 7),
            )) {
            val painter = painterRule.paintDocument {
                RemoteIntroOutroCurvedProgressIndicator(
                    progress = RemoteFloat.createNamedRemoteFloat(ProgressName, 0.5f),
                    modifier = RemoteModifier.fillMaxSize(),
                    startAngle = 270f.rf,
                    sweepAngle = 360f.rf,
                    colors = testColors(),
                    strokeWidth = introOutroCase.strokeDp.rdp,
                    padding = introOutroCase.paddingDp.rdp,
                    gapAngleDegrees = introOutroCase.gapAngleDegrees.rf,
                )
            }
            painter.advanceTimeBy(SettledMillis)

            painter.setFloat(ProgressName, 1f)
            painter.advanceTimeBy(SettledMillis)

            val strokePx = introOutroCase.strokeDp * PxPerDp
            assertWithMessage("$introOutroCase")
                .that(
                    painter.countRingSamplesNotIndicator(
                        fromDegrees = 0f,
                        toDegrees = 360f,
                        radiusPx =
                            ringRadiusPx(strokePx, paddingPx = introOutroCase.paddingDp * PxPerDp),
                        strokeWidthPx = strokePx,
                    )
                )
                .isEqualTo(0)
        }
    }

    @Test
    fun introOutroFullCircle_countingDownFromOne_isClosedRingFromFirstFrame() {
        val painter = painterRule.paintDocument {
            RemoteIntroOutroCurvedProgressIndicator(
                progress = 1f.rf,
                modifier = RemoteModifier.fillMaxSize(),
                startAngle = 270f.rf,
                sweepAngle = 360f.rf,
                colors = testColors(),
                strokeWidth = StrokeWidthDp.rdp,
                padding = 0.rdp,
                countDown = true.rb,
            )
        }
        val firstFrameMissing = painter.countSamplesNotIndicatorOnRing(0f, 360f)
        painter.advanceTimeBy(SettledMillis)
        val settledMissing = painter.countSamplesNotIndicatorOnRing(0f, 360f)

        assertThat(firstFrameMissing).isEqualTo(0)
        assertThat(settledMissing).isEqualTo(0)
        assertThat(painter.countPixels(::isTrack)).isEqualTo(0)
    }

    @Test
    fun introOutroFullCircle_countingDownBelowOne_opensRingAtStartAngle() {
        val startAngle = 270f
        val painter = painterRule.paintDocument {
            RemoteIntroOutroCurvedProgressIndicator(
                progress = RemoteFloat.createNamedRemoteFloat(ProgressName, 1f),
                modifier = RemoteModifier.fillMaxSize(),
                startAngle = startAngle.rf,
                sweepAngle = 360f.rf,
                colors = testColors(),
                strokeWidth = StrokeWidthDp.rdp,
                padding = 0.rdp,
                countDown = true.rb,
            )
        }
        painter.advanceTimeBy(SettledMillis)
        val closedMissingSamples = painter.countPinchSamplesNotIndicator(aroundDegrees = startAngle)

        painter.setFloat(ProgressName, JustShortOfFullProgress)
        painter.advanceTimeBy(SettledMillis)

        assertThat(closedMissingSamples).isEqualTo(0)
        assertThat(painter.isIndicatorOnRing(startAngle + EdgeMarginDegrees)).isTrue()
        assertThat(painter.isIndicatorOnRing(startAngle - EdgeMarginDegrees)).isFalse()
    }

    @Test
    fun introOutroFullCircle_countingDownBackToOne_closesRingOnceSettled() {
        val painter = painterRule.paintDocument {
            RemoteIntroOutroCurvedProgressIndicator(
                progress = RemoteFloat.createNamedRemoteFloat(ProgressName, 1f),
                modifier = RemoteModifier.fillMaxSize(),
                startAngle = 270f.rf,
                sweepAngle = 360f.rf,
                colors = testColors(),
                strokeWidth = StrokeWidthDp.rdp,
                padding = 0.rdp,
                countDown = true.rb,
            )
        }
        painter.advanceTimeBy(SettledMillis)
        painter.setFloat(ProgressName, PartlyCountedDownProgress)
        painter.advanceTimeBy(SettledMillis)

        painter.setFloat(ProgressName, 1f)
        painter.advanceTimeBy(SettledMillis)

        assertThat(painter.countSamplesNotIndicatorOnRing(0f, 360f)).isEqualTo(0)
        assertThat(painter.countPixels(::isTrack)).isEqualTo(0)
    }

    @Test
    fun fullCircle_progressApproachingOne_closesPinchContinuously() {
        val startAngle = 270f
        fun paintIndicator(progress: Float, sweepAngle: Float) = painterRule.paintDocument {
            RemoteCurvedProgressIndicator(
                progress = progress.rf,
                modifier = RemoteModifier.fillMaxSize(),
                startAngle = startAngle.rf,
                sweepAngle = sweepAngle.rf,
                colors = testColors(),
                strokeWidth = StrokeWidthDp.rdp,
                padding = 0.rdp,
                gapAngleDegrees = GapAngleDegrees.rf,
            )
        }
        val touchingCapsMissingSamples =
            paintIndicator(progress = 1f, sweepAngle = NearlyFullSweepAngle)
                .countPinchSamplesNotIndicator(aroundDegrees = startAngle)
        val progresses = (ProgressStepsBeforeFull downTo 0).map { 1f - it * ClosingProgressStep }

        val missingSamples = progresses.map { progress ->
            paintIndicator(progress = progress, sweepAngle = 360f)
                .countPinchSamplesNotIndicator(aroundDegrees = startAngle)
        }

        assertThat(touchingCapsMissingSamples).isGreaterThan(0)
        assertThat(missingSamples).isInOrder(Comparator.reverseOrder<Int>())
        assertThat(missingSamples.first()).isGreaterThan(0)
        assertThat(missingSamples[missingSamples.lastIndex - 1])
            .isLessThan(touchingCapsMissingSamples)
        assertThat(missingSamples.last()).isEqualTo(0)
    }

    @Test
    fun fullCircle_progressHalf_startsIndicatorAtStartAngle() {
        val startAngle = 270f
        val painter = painterRule.paintDocument {
            RemoteCurvedProgressIndicator(
                progress = 0.5f.rf,
                modifier = RemoteModifier.fillMaxSize(),
                startAngle = startAngle.rf,
                sweepAngle = 360f.rf,
                colors = testColors(),
                strokeWidth = StrokeWidthDp.rdp,
                padding = 0.rdp,
            )
        }

        assertThat(painter.isIndicatorOnRing(startAngle + EdgeMarginDegrees)).isTrue()
        assertThat(painter.isIndicatorOnRing(startAngle - EdgeMarginDegrees)).isFalse()
    }

    @Test
    fun openArc_progressOne_fillsSweepWithRoundCapsInsideIt() {
        val startAngle = 135f
        val capCenterInset = arcDegrees(StrokeWidthPx / 2f, RingRadiusPx)
        for (sweepAngle in listOf(90f, 300f, 355f)) {
            val endAngle = startAngle + sweepAngle
            val painter = painterRule.paintDocument {
                RemoteCurvedProgressIndicator(
                    progress = 1f.rf,
                    modifier = RemoteModifier.fillMaxSize(),
                    startAngle = startAngle.rf,
                    sweepAngle = sweepAngle.rf,
                    colors = testColors(),
                    strokeWidth = StrokeWidthDp.rdp,
                    padding = 0.rdp,
                )
            }

            val message = "sweep $sweepAngle"
            assertWithMessage(message).that(painter.countPixels(::isTrack)).isEqualTo(0)
            assertWithMessage(message)
                .that(
                    painter.countSamplesNotIndicatorOnRing(
                        fromDegrees = startAngle + capCenterInset,
                        toDegrees = endAngle - capCenterInset,
                    )
                )
                .isEqualTo(0)
            for (inside in listOf(startAngle + EdgeMarginDegrees, endAngle - EdgeMarginDegrees)) {
                assertWithMessage("$message, $inside")
                    .that(painter.isIndicatorOnRing(inside))
                    .isTrue()
            }
            for (outside in listOf(startAngle - EdgeMarginDegrees, endAngle + EdgeMarginDegrees)) {
                assertWithMessage("$message, $outside")
                    .that(painter.isIndicatorOnRing(outside))
                    .isFalse()
            }
        }
    }

    private fun DocumentPainterRule.DocumentPainter.countSamplesNotIndicatorOnRing(
        fromDegrees: Float,
        toDegrees: Float,
    ): Int =
        countRingSamplesNotIndicator(
            fromDegrees = fromDegrees,
            toDegrees = toDegrees,
            radiusPx = RingRadiusPx,
            strokeWidthPx = StrokeWidthPx,
        )

    /** Within two stroke widths of [aroundDegrees], which covers both round caps meeting there. */
    private fun DocumentPainterRule.DocumentPainter.countPinchSamplesNotIndicator(
        aroundDegrees: Float
    ): Int {
        val twoStrokesDegrees = arcDegrees(2f * StrokeWidthPx, RingRadiusPx)
        return countSamplesNotIndicatorOnRing(
            fromDegrees = aroundDegrees - twoStrokesDegrees,
            toDegrees = aroundDegrees + twoStrokesDegrees,
        )
    }

    private fun DocumentPainterRule.DocumentPainter.isIndicatorOnRing(degrees: Float): Boolean =
        isIndicator(colorOnCircle(degrees, RingRadiusPx))

    private companion object {
        const val CanvasSizePx = 200f
        /** Pixels per dp at the mdpi density of the test [Config]. */
        const val PxPerDp = 1f
        const val StrokeWidthDp = 8f
        const val StrokeWidthPx = StrokeWidthDp * PxPerDp
        const val GapAngleDegrees = 2f
        /** Under a pixel, and well under the move of a dot whose start is shifted. */
        const val CentroidTolerancePx = 0.5f
        /** Several times the settling time of the progress animations. */
        const val SettledMillis = 3000L
        const val ProgressName = "progress"

        /** Just under 360, so the two round caps only touch at the start angle. */
        const val NearlyFullSweepAngle = 359.9f

        /** On no axis or diagonal, so that the ends of the ring meet across pixels at a slant. */
        const val OffAxisStartAngle = 297f

        fun ringRadiusPx(strokeWidthPx: Float, paddingPx: Float = 0f): Float =
            (CanvasSizePx - strokeWidthPx) / 2f - paddingPx

        val RingRadiusPx = ringRadiusPx(StrokeWidthPx)

        /** An angle clear of the anti-aliased edge of a round cap ending on a ring sample. */
        val EdgeMarginDegrees = arcDegrees(AntiAliasMarginPx, RingRadiusPx)

        /** Short of full by far more than float rounding, so the ring is open at the start. */
        const val JustShortOfFullProgress = 0.99f

        /** Close enough to full that a collapsible dot would already have merged the caps. */
        const val NearlyFullProgress = 0.999f

        /** Partway back from full, to count down and return to full from. */
        const val PartlyCountedDownProgress = 0.95f

        /** A step of 1/this is 0.18 degrees of the sweep, under a pixel along this ring. */
        const val ProgressStepsPerFullSweep = 2000f

        /** The step before progress 1 is within the merge of the caps. */
        const val ClosingProgressStep = 1f / ProgressStepsPerFullSweep

        /** Steps up to progress 1 that the ring closes over. */
        const val ProgressStepsBeforeFull = 20
    }
}
