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
import androidx.compose.ui.graphics.Color
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.sqrt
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
            val painter = painterRule.paintDocument {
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
            val pixels = painter.pixelsWhere(::isIndicator)
            assertWithMessage("sweep $sweepAngle").that(pixels).isNotEmpty()
            val centers = pixels.map { painter.pixelCenterPx(it) }
            return centers.map { it.x }.average().toFloat() to
                centers.map { it.y }.average().toFloat()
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

        painter.setFloat(sweepName, OpenArcSweepAngle)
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
        val startAngle = OpenArcStartAngle
        val capCenterInset = arcDegrees(StrokeWidthPx / 2f, RingRadiusPx)
        for (sweepAngle in listOf(90f, OpenArcSweepAngle, CapsNearlyMeetingSweepAngle)) {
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

    @Test
    fun progressZero_drawsTrackOverSweepAndNoIndicator() {
        data class ZeroProgressCase(
            val sweepAngle: Float,
            val dotCollapsible: Boolean = true,
            val reverseDirection: Boolean = false,
        )
        for (zeroProgressCase in
            listOf(
                ZeroProgressCase(sweepAngle = OpenArcSweepAngle),
                ZeroProgressCase(sweepAngle = 360f),
                ZeroProgressCase(sweepAngle = OpenArcSweepAngle, dotCollapsible = false),
                ZeroProgressCase(sweepAngle = 360f, dotCollapsible = false),
                ZeroProgressCase(sweepAngle = OpenArcSweepAngle, reverseDirection = true),
            )) {
            val painter = painterRule.paintDocument {
                RemoteCurvedProgressIndicator(
                    progress = 0f.rf,
                    modifier = RemoteModifier.fillMaxSize(),
                    startAngle = OpenArcStartAngle.rf,
                    sweepAngle = zeroProgressCase.sweepAngle.rf,
                    colors = testColors(),
                    strokeWidth = StrokeWidthDp.rdp,
                    padding = 0.rdp,
                    gapAngleDegrees = GapAngleDegrees.rf,
                    dotCollapsible = zeroProgressCase.dotCollapsible.rb,
                    reverseDirection = zeroProgressCase.reverseDirection.rb,
                )
            }

            val message = "$zeroProgressCase"
            assertWithMessage(message).that(painter.countPixels(::isIndicator)).isEqualTo(0)
            assertWithMessage(message)
                .that(
                    painter.countSamplesNotTrackClearOfEnds(
                        sweepAngle = zeroProgressCase.sweepAngle,
                        reverseDirection = zeroProgressCase.reverseDirection,
                    )
                )
                .isEqualTo(0)
        }
    }

    @Test
    fun openArc_progressZero_drawsNoTrackOutsideSweep() {
        val endAngle = OpenArcStartAngle + OpenArcSweepAngle
        val painter = painterRule.paintDocument {
            RemoteCurvedProgressIndicator(
                progress = 0f.rf,
                modifier = RemoteModifier.fillMaxSize(),
                startAngle = OpenArcStartAngle.rf,
                sweepAngle = OpenArcSweepAngle.rf,
                colors = testColors(),
                strokeWidth = StrokeWidthDp.rdp,
                padding = 0.rdp,
                gapAngleDegrees = GapAngleDegrees.rf,
            )
        }
        val beyondEndsDegrees = arcDegrees(px = StrokeWidthPx, radiusPx = RingRadiusPx)

        val trackBeforeStart =
            painter.countSamplesMatchingOnRing(
                isColor = ::isTrack,
                fromDegrees = OpenArcStartAngle - EdgeMarginDegrees - beyondEndsDegrees,
                toDegrees = OpenArcStartAngle - EdgeMarginDegrees,
            )
        val trackAfterEnd =
            painter.countSamplesMatchingOnRing(
                isColor = ::isTrack,
                fromDegrees = endAngle + EdgeMarginDegrees,
                toDegrees = endAngle + EdgeMarginDegrees + beyondEndsDegrees,
            )

        assertThat(trackBeforeStart).isEqualTo(0)
        assertThat(trackAfterEnd).isEqualTo(0)
    }

    @Test
    fun progressReachingAndLeavingZero_hidesAndShowsIndicator() {
        val painter = painterRule.paintDocument {
            RemoteCurvedProgressIndicator(
                progress = RemoteFloat.createNamedRemoteFloat(ProgressName, 0.5f),
                modifier = RemoteModifier.fillMaxSize(),
                startAngle = OpenArcStartAngle.rf,
                sweepAngle = OpenArcSweepAngle.rf,
                colors = testColors(),
                strokeWidth = StrokeWidthDp.rdp,
                padding = 0.rdp,
                gapAngleDegrees = GapAngleDegrees.rf,
                dotCollapsible = false.rb,
            )
        }
        val halfwayIndicatorPixels = painter.countPixels(::isIndicator)

        painter.setFloat(ProgressName, 0f)
        val zeroIndicatorPixels = painter.countPixels(::isIndicator)
        val zeroTrackMissing = painter.countSamplesNotTrackClearOfEnds(OpenArcSweepAngle)
        painter.setFloat(
            ProgressName,
            dotRangeFractionProgress(
                dotRangeFraction = NearEndOfDotRangeFraction,
                sweepAngle = OpenArcSweepAngle,
            ),
        )
        val leftZeroIndicatorPixels = painter.countPixels(::isIndicator)

        assertThat(halfwayIndicatorPixels).isGreaterThan(0)
        assertThat(zeroIndicatorPixels).isEqualTo(0)
        assertThat(zeroTrackMissing).isEqualTo(0)
        assertThat(leftZeroIndicatorPixels).isGreaterThan(0)
    }

    @Test
    fun introOutro_progressZero_drawsTrackOnlyOnceSettled() {
        for (countDown in listOf(false, true)) {
            val painter = painterRule.paintDocument {
                RemoteIntroOutroCurvedProgressIndicator(
                    progress = RemoteFloat.createNamedRemoteFloat(ProgressName, 0.5f),
                    modifier = RemoteModifier.fillMaxSize(),
                    startAngle = OpenArcStartAngle.rf,
                    sweepAngle = OpenArcSweepAngle.rf,
                    colors = testColors(),
                    strokeWidth = StrokeWidthDp.rdp,
                    padding = 0.rdp,
                    gapAngleDegrees = GapAngleDegrees.rf,
                    countDown = countDown.rb,
                )
            }
            painter.advanceTimeBy(SettledMillis)

            painter.setFloat(ProgressName, 0f)
            painter.advanceTimeBy(SettledMillis)

            val message = "countDown $countDown"
            assertWithMessage(message).that(painter.countPixels(::isIndicator)).isEqualTo(0)
            assertWithMessage(message)
                .that(painter.countSamplesNotTrackClearOfEnds(OpenArcSweepAngle))
                .isEqualTo(0)
        }
    }

    @Test
    fun progressBelowZero_drawsAsProgressZero() {
        for (sweepAngle in listOf(OpenArcSweepAngle, 360f)) {
            val painter = paintNamedProgressIndicator(progress = 0f, sweepAngle = sweepAngle)
            val zeroIndicatorPixels = painter.pixelsWhere(::isIndicator)
            val zeroTrackPixels = painter.pixelsWhere(::isTrack)

            painter.setFloat(ProgressName, BelowZeroProgress)

            val message = "sweep $sweepAngle"
            assertWithMessage(message)
                .that(painter.pixelsWhere(::isIndicator))
                .isEqualTo(zeroIndicatorPixels)
            assertWithMessage(message)
                .that(painter.pixelsWhere(::isTrack))
                .isEqualTo(zeroTrackPixels)
        }
    }

    @Test
    fun progressAboveOne_drawsAsProgressOne() {
        for (sweepAngle in listOf(OpenArcSweepAngle, 360f)) {
            val painter = paintNamedProgressIndicator(progress = 1f, sweepAngle = sweepAngle)
            val oneIndicatorPixels = painter.pixelsWhere(::isIndicator)
            val oneTrackPixels = painter.pixelsWhere(::isTrack)

            painter.setFloat(ProgressName, AboveOneProgress)

            val message = "sweep $sweepAngle"
            assertWithMessage(message)
                .that(painter.pixelsWhere(::isIndicator))
                .isEqualTo(oneIndicatorPixels)
            assertWithMessage(message)
                .that(painter.pixelsWhere(::isTrack))
                .isEqualTo(oneTrackPixels)
        }
    }

    @Test
    fun fullCircle_progressHalf_endsIndicatorAtHalfTheSweep() {
        val startAngle = 270f
        val progress = 0.5f
        for (sweepAngle in listOf(360f, OverFullCircleSweepAngle)) {
            val painter = painterRule.paintDocument {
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
            val endAngle =
                wearM3IndicatorEndAngle(
                    startAngle = startAngle,
                    progressSweep = sweepAngle * progress,
                )

            val message = "sweep $sweepAngle"
            assertWithMessage(message)
                .that(painter.isIndicatorOnRing(endAngle - EdgeMarginDegrees))
                .isTrue()
            assertWithMessage(message)
                .that(painter.isIndicatorOnRing(endAngle + EdgeMarginDegrees))
                .isFalse()
        }
    }

    @Test
    fun progressHalfwayThroughDotRange_drawsDotSmallerThanNearEndOfRange() {
        for (sweepAngle in listOf(OpenArcSweepAngle, 360f)) {
            val halfwayDotPixelDegrees =
                paintDotPixelDegrees(
                    progress =
                        dotRangeFractionProgress(dotRangeFraction = 0.5f, sweepAngle = sweepAngle),
                    sweepAngle = sweepAngle,
                )
            val nearEndDotPixelDegrees =
                paintDotPixelDegrees(
                    progress =
                        dotRangeFractionProgress(
                            dotRangeFraction = NearEndOfDotRangeFraction,
                            sweepAngle = sweepAngle,
                        ),
                    sweepAngle = sweepAngle,
                )

            assertWithMessage("sweep $sweepAngle").that(halfwayDotPixelDegrees).isNotEmpty()
            assertWithMessage("sweep $sweepAngle")
                .that(halfwayDotPixelDegrees.size)
                .isLessThan(nearEndDotPixelDegrees.size)
        }
    }

    @Test
    fun progressNearEndOfDotRange_drawsDotNearlyAsWideAsStroke() {
        for (sweepAngle in listOf(OpenArcSweepAngle, 360f)) {
            val dotPixelDegrees =
                paintDotPixelDegrees(
                    progress =
                        dotRangeFractionProgress(
                            dotRangeFraction = NearEndOfDotRangeFraction,
                            sweepAngle = sweepAngle,
                        ),
                    sweepAngle = sweepAngle,
                )

            assertWithMessage("sweep $sweepAngle").that(dotPixelDegrees).isNotEmpty()
            assertWithMessage("sweep $sweepAngle")
                .that(diameterOfDiscPx(areaPx = dotPixelDegrees.size))
                .isWithin(DotDiameterTolerancePx)
                .of(StrokeWidthPx * NearEndOfDotRangeFraction)
        }
    }

    @Test
    fun progressInDotRange_drawsDotWithinDotRangeFromStartAngle() {
        for (sweepAngle in listOf(OpenArcSweepAngle, 360f)) {
            for (dotRangeFraction in listOf(0.5f, NearEndOfDotRangeFraction)) {
                val dotPixelDegrees =
                    paintDotPixelDegrees(
                        progress =
                            dotRangeFractionProgress(
                                dotRangeFraction = dotRangeFraction,
                                sweepAngle = sweepAngle,
                            ),
                        sweepAngle = sweepAngle,
                    )

                val message = "sweep $sweepAngle, dot range fraction $dotRangeFraction"
                assertWithMessage(message).that(dotPixelDegrees).isNotEmpty()
                assertWithMessage(message).that(dotPixelDegrees.min()).isAtLeast(-EdgeMarginDegrees)
                assertWithMessage(message)
                    .that(dotPixelDegrees.max())
                    .isAtMost(DotRangeDegrees + EdgeMarginDegrees)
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

    /** Skips half a gap and an edge margin at each end, which Wear M3 leaves empty. */
    private fun DocumentPainterRule.DocumentPainter.countSamplesNotTrackClearOfEnds(
        sweepAngle: Float,
        reverseDirection: Boolean = false,
    ): Int {
        val endInsetDegrees = GapAngleDegrees / 2f + EdgeMarginDegrees
        val fromDegrees = OpenArcStartAngle + endInsetDegrees
        val toDegrees = OpenArcStartAngle + sweepAngle - endInsetDegrees
        return countRingSamplesMatching(
            isColor = { !isTrack(it) },
            fromDegrees = if (reverseDirection) MirrorAngle - toDegrees else fromDegrees,
            toDegrees = if (reverseDirection) MirrorAngle - fromDegrees else toDegrees,
            radiusPx = RingRadiusPx,
            strokeWidthPx = StrokeWidthPx,
        )
    }

    private fun DocumentPainterRule.DocumentPainter.countSamplesMatchingOnRing(
        isColor: (Color) -> Boolean,
        fromDegrees: Float,
        toDegrees: Float,
    ): Int =
        countRingSamplesMatching(
            isColor = isColor,
            fromDegrees = fromDegrees,
            toDegrees = toDegrees,
            radiusPx = RingRadiusPx,
            strokeWidthPx = StrokeWidthPx,
        )

    /**
     * Reads the pixels before the next paint replaces the document. Returns signed degrees from the
     * start angle.
     */
    private fun paintDotPixelDegrees(progress: Float, sweepAngle: Float): List<Float> {
        val painter = painterRule.paintDocument {
            RemoteCurvedProgressIndicator(
                progress = progress.rf,
                modifier = RemoteModifier.fillMaxSize(),
                startAngle = OpenArcStartAngle.rf,
                sweepAngle = sweepAngle.rf,
                colors = testColors(),
                strokeWidth = StrokeWidthDp.rdp,
                padding = 0.rdp,
                gapAngleDegrees = GapAngleDegrees.rf,
            )
        }
        return painter.pixelsWhere(::isIndicator).map { pixelIndex ->
            signedDegreesClockwise(
                from = OpenArcStartAngle,
                to = painter.degreesOfPixel(pixelIndex = pixelIndex),
            )
        }
    }

    private fun paintNamedProgressIndicator(
        progress: Float,
        sweepAngle: Float,
    ): DocumentPainterRule.DocumentPainter = painterRule.paintDocument {
        RemoteCurvedProgressIndicator(
            progress = RemoteFloat.createNamedRemoteFloat(ProgressName, progress),
            modifier = RemoteModifier.fillMaxSize(),
            startAngle = OpenArcStartAngle.rf,
            sweepAngle = sweepAngle.rf,
            colors = testColors(),
            strokeWidth = StrokeWidthDp.rdp,
            padding = 0.rdp,
            gapAngleDegrees = GapAngleDegrees.rf,
        )
    }

    /**
     * Where Wear M3 drawIndicatorSegment ends the round cap of an indicator of [progressSweep]:
     * half its gapSweep before the end of the progress, plus half the stroke.
     */
    private fun wearM3IndicatorEndAngle(startAngle: Float, progressSweep: Float): Float =
        startAngle + progressSweep - DotRangeDegrees / 2f +
            arcDegrees(px = StrokeWidthPx / 2f, radiusPx = RingRadiusPx)

    private fun dotRangeFractionProgress(dotRangeFraction: Float, sweepAngle: Float): Float =
        DotRangeDegrees * dotRangeFraction / sweepAngle

    private fun diameterOfDiscPx(areaPx: Int): Float = 2f * sqrt(areaPx / PI.toFloat())

    /** The clockwise angle from [from] to [to], in degrees, negative when [to] is before [from]. */
    private fun signedDegreesClockwise(from: Float, to: Float): Float =
        (to - from + 180f).mod(360f) - 180f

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

        /** An open arc, shorter than a full circle by much more than a round cap. */
        const val OpenArcSweepAngle = 300f

        /** An open arc whose round caps end about one stroke apart. */
        const val CapsNearlyMeetingSweepAngle = 355f

        /** The default `CurvedIndicatorStartAngle`, at the bottom left. */
        const val OpenArcStartAngle = 135f

        /** A reversed indicator mirrors its angles about the vertical axis, to 180 minus them. */
        const val MirrorAngle = 180f

        /** Wear M3 draws a dot up to its `gapSweep` (drawIndicatorSegment). */
        val DotRangeDegrees = wearM3GapSweepDegrees()

        /** Wear M3's gapSweep, with the gap angle as an arc length (gapSize). */
        private fun wearM3GapSweepDegrees(): Float {
            val gapPx = Math.toRadians(GapAngleDegrees.toDouble()) * RingRadiusPx
            val chordPx = StrokeWidthPx + gapPx
            return Math.toDegrees(2.0 * asin(chordPx / (2.0 * RingRadiusPx))).toFloat()
        }

        /** Inside the dot range by far more than float rounding. */
        const val NearEndOfDotRangeFraction = 0.99f

        /** Wear M3 coerces progress into 0..1, so this draws as progress 0. */
        const val BelowZeroProgress = -0.5f

        /** Wear M3 coerces progress into 0..1, so this draws as progress 1. */
        const val AboveOneProgress = 1.5f

        /**
         * More than a full circle, so that a sweep clamped to 360 would end 20 degrees short at
         * half progress. Extends the Wear M3 end-angle formula past 360, which M3 never draws.
         */
        const val OverFullCircleSweepAngle = 400f

        /** Edge pixels move the diameter derived from the dot's area by up to about a pixel. */
        const val DotDiameterTolerancePx = 1.5f
    }
}
