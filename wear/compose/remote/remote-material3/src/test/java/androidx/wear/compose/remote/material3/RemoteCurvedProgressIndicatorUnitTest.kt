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

/**
 * Pixel tests of the `sweepAngle` KDoc: a sweep of 360 degrees or more is a full ring at progress
 * 1f, and a shorter sweep keeps the indicator and its round caps inside it. Also pins the indicator
 * at and close to progress 0, as set or reached while playing, against Wear M3
 * CircularProgressIndicator.
 */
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
        for (case in
            listOf(
                FullCircleCase(startAngle = 270f),
                FullCircleCase(startAngle = 297f, gapAngleDegrees = 0f),
                FullCircleCase(startAngle = 0f, reverseDirection = true),
                FullCircleCase(startAngle = 135f, dotCollapsible = false),
                FullCircleCase(startAngle = 270f, sweepAngle = 362f),
            )) {
            val painter = painterRule.paintDocument {
                RemoteCurvedProgressIndicator(
                    progress = 1f.rf,
                    modifier = RemoteModifier.fillMaxSize(),
                    startAngle = case.startAngle.rf,
                    sweepAngle = case.sweepAngle.rf,
                    colors = testColors(),
                    strokeWidth = StrokeWidthDp.rdp,
                    padding = 0.rdp,
                    gapAngleDegrees = case.gapAngleDegrees.rf,
                    dotCollapsible = case.dotCollapsible.rb,
                    reverseDirection = case.reverseDirection.rb,
                )
            }

            assertWithMessage("$case").that(painter.countPixels(::isTrack)).isEqualTo(0)
            assertWithMessage("$case")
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

        painter.setFloat(ProgressName, 0.99f)
        val reopenedMissingSamples =
            painter.countPinchSamplesNotIndicator(aroundDegrees = startAngle)
        painter.setFloat(ProgressName, 1f)
        val closedAgainMissingSamples =
            painter.countPinchSamplesNotIndicator(aroundDegrees = startAngle)

        assertThat(closedMissingSamples).isEqualTo(0)
        assertThat(reopenedMissingSamples).isGreaterThan(0)
        assertThat(closedAgainMissingSamples).isEqualTo(0)
    }

    /** Without the collapsible dot there is no outro slide, so the ring closes only at 1f. */
    @Test
    fun fullCircle_dotNotCollapsible_closesRingOnlyAtProgressOne() {
        val startAngle = 270f
        val painter = painterRule.paintDocument {
            RemoteCurvedProgressIndicator(
                progress = RemoteFloat.createNamedRemoteFloat(ProgressName, 0.999f),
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

    /**
     * A full circle too short for its gap and thickness stays under the min progress even at 1f, so
     * its dot is drawn where an open arc draws it rather than moved to close a ring.
     */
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
        // Stroke widths and paddings set the length of the intro and the outro, and so the eased
        // progress, which must still reach 1 once its animations settle.
        data class IntroOutroCase(
            val strokeDp: Int,
            val paddingDp: Int,
            val gapAngleDegrees: Float = 0f,
        )
        for (case in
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
                    strokeWidth = case.strokeDp.rdp,
                    padding = case.paddingDp.rdp,
                    gapAngleDegrees = case.gapAngleDegrees.rf,
                )
            }
            painter.advanceTimeBy(SettledMillis)

            painter.setFloat(ProgressName, 1f)
            painter.advanceTimeBy(SettledMillis)

            val strokePx = case.strokeDp * PxPerDp
            assertWithMessage("$case")
                .that(
                    painter.countRingSamplesNotIndicator(
                        fromDegrees = 0f,
                        toDegrees = 360f,
                        radiusPx = ringRadiusPx(strokePx, paddingPx = case.paddingDp * PxPerDp),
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

        painter.setFloat(ProgressName, 0.99f)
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
        painter.setFloat(ProgressName, 0.95f)
        painter.advanceTimeBy(SettledMillis)

        painter.setFloat(ProgressName, 1f)
        painter.advanceTimeBy(SettledMillis)

        assertThat(painter.countSamplesNotIndicatorOnRing(0f, 360f)).isEqualTo(0)
        assertThat(painter.countPixels(::isTrack)).isEqualTo(0)
    }

    /**
     * With a gap and a collapsible dot, the two ends merge before progress 1f rather than snapping
     * closed at 1f, as [RemoteCircularProgressIndicator] closes its gap.
     */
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
        // An open arc just under 360 degrees at progress 1 draws two round caps that just touch at
        // the start angle.
        val touchingCapsMissingSamples =
            paintIndicator(progress = 1f, sweepAngle = 359.9f)
                .countPinchSamplesNotIndicator(aroundDegrees = startAngle)
        // A step of 1/2000 is 0.18 degrees of the sweep, under a pixel along this ring, so that the
        // step before progress 1 is within the merge.
        val progressStep = 1f / 2000f
        val progresses = (20 downTo 0).map { 1f - it * progressStep }

        val missingSamples = progresses.map { progress ->
            paintIndicator(progress = progress, sweepAngle = 360f)
                .countPinchSamplesNotIndicator(aroundDegrees = startAngle)
        }

        assertThat(touchingCapsMissingSamples).isGreaterThan(0)
        assertThat(missingSamples).isInOrder(Comparator.reverseOrder<Int>())
        assertThat(missingSamples.first()).isGreaterThan(0)
        // A ring that snaps closed at progress 1 would still have touching caps here.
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

    /**
     * At progress 0, as Wear M3 CircularProgressIndicator, no indicator is drawn and the track
     * covers the sweep. Wear M3 leaves half a gap at each end, so the ends are not checked.
     */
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

    /** At progress 0, an open arc draws no track past either end of its sweep. */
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

    /**
     * A progress that reaches 0 while the document plays hides the indicator, and shows it again.
     */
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

    /**
     * Going from 0.5 to 0, counting up or down, an indicator with intro and outro animations draws
     * only its track once settled.
     */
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

    /**
     * Halfway through the dot range the dot is at most half a stroke wide. Wear M3 draws exactly
     * half a stroke; this indicator draws less, as its dot grows only after the track slides back.
     */
    @Test
    fun progressHalfwayThroughDotRange_drawsDotAtMostHalfStrokeWide() {
        for (sweepAngle in listOf(OpenArcSweepAngle, 360f)) {
            val dotPixelDegrees =
                paintDotPixelDegrees(
                    progress =
                        dotRangeFractionProgress(dotRangeFraction = 0.5f, sweepAngle = sweepAngle),
                    sweepAngle = sweepAngle,
                )

            assertWithMessage("sweep $sweepAngle").that(dotPixelDegrees).isNotEmpty()
            assertWithMessage("sweep $sweepAngle")
                .that(diameterOfDiscPx(areaPx = dotPixelDegrees.size))
                .isAtMost(StrokeWidthPx / 2f + DotDiameterTolerancePx)
        }
    }

    /**
     * Near the end of the dot range, Wear M3 draws a dot whose width is that fraction of the
     * stroke, as its dot grows with the progress.
     */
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

    /**
     * In the dot range, as in Wear M3, the dot stays between the start angle and the range's end.
     */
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

    /**
     * Counts the samples not in the indicator color from [fromDegrees] to [toDegrees] on the ring
     * of [StrokeWidthPx] and no padding.
     */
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

    /**
     * Counts the samples not in the indicator color on the ring of [StrokeWidthPx] and no padding,
     * within two stroke widths of [aroundDegrees], which covers both round caps meeting there.
     */
    private fun DocumentPainterRule.DocumentPainter.countPinchSamplesNotIndicator(
        aroundDegrees: Float
    ): Int {
        val twoStrokesDegrees = arcDegrees(2f * StrokeWidthPx, RingRadiusPx)
        return countSamplesNotIndicatorOnRing(
            fromDegrees = aroundDegrees - twoStrokesDegrees,
            toDegrees = aroundDegrees + twoStrokesDegrees,
        )
    }

    /** Whether the middle of the stroke of the default ring at [degrees] is the indicator. */
    private fun DocumentPainterRule.DocumentPainter.isIndicatorOnRing(degrees: Float): Boolean =
        isIndicator(colorOnCircle(degrees, RingRadiusPx))

    /**
     * Counts the samples not in the track color on the ring of [StrokeWidthPx] and no padding, over
     * a sweep from [OpenArcStartAngle] less half a gap and an edge margin at each end, which Wear
     * M3 leaves empty and this indicator fills. [reverseDirection] mirrors the sweep as drawn.
     */
    private fun DocumentPainterRule.DocumentPainter.countSamplesNotTrackClearOfEnds(
        sweepAngle: Float,
        reverseDirection: Boolean = false,
    ): Int {
        val endInsetDegrees = GapAngleDegrees / 2f + EdgeMarginDegrees
        val fromDegrees = OpenArcStartAngle + endInsetDegrees
        val toDegrees = OpenArcStartAngle + sweepAngle - endInsetDegrees
        return countRingSamplesNotMatching(
            isExpectedColor = ::isTrack,
            fromDegrees = if (reverseDirection) MirrorAngle - toDegrees else fromDegrees,
            toDegrees = if (reverseDirection) MirrorAngle - fromDegrees else toDegrees,
            radiusPx = RingRadiusPx,
            strokeWidthPx = StrokeWidthPx,
        )
    }

    /**
     * Counts the samples in a color matching [isColor] from [fromDegrees] to [toDegrees] on the
     * ring of [StrokeWidthPx] and no padding.
     */
    private fun DocumentPainterRule.DocumentPainter.countSamplesMatchingOnRing(
        isColor: (Color) -> Boolean,
        fromDegrees: Float,
        toDegrees: Float,
    ): Int =
        countRingSamplesNotMatching(
            isExpectedColor = { !isColor(it) },
            fromDegrees = fromDegrees,
            toDegrees = toDegrees,
            radiusPx = RingRadiusPx,
            strokeWidthPx = StrokeWidthPx,
        )

    /**
     * Paints the indicator at [progress] on [sweepAngle] from [OpenArcStartAngle], and returns the
     * signed angles of its indicator pixels from the start angle. The pixels are read before the
     * next paint replaces the document.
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
        return painter.pixelsWhere(::isIndicator).map { pixel ->
            signedDegreesClockwise(from = OpenArcStartAngle, to = painter.degreesOfPixel(pixel))
        }
    }

    /** The progress at [dotRangeFraction] of the dot range on [sweepAngle]. */
    private fun dotRangeFractionProgress(dotRangeFraction: Float, sweepAngle: Float): Float =
        DotRangeDegrees * dotRangeFraction / sweepAngle

    /** The diameter of a disc of [areaPx] pixels. */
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
        /**
         * Several times the settling time of the progress animations, so that the tests don't
         * depend on their exact springs.
         */
        const val SettledMillis = 3000L
        const val ProgressName = "progress"

        /**
         * The radius of the middle of the stroke, inset by the [paddingPx] from the edge of the
         * canvas, as the `padding` KDoc states.
         */
        fun ringRadiusPx(strokeWidthPx: Float, paddingPx: Float = 0f): Float =
            (CanvasSizePx - strokeWidthPx) / 2f - paddingPx

        val RingRadiusPx = ringRadiusPx(StrokeWidthPx)

        /** An angle clear of the anti-aliased edge of a round cap ending on a ring sample. */
        val EdgeMarginDegrees = arcDegrees(AntiAliasMarginPx, RingRadiusPx)

        /** An open arc, shorter than a full circle by much more than a round cap. */
        const val OpenArcSweepAngle = 300f

        /** An open arc whose round caps end about one stroke apart. */
        const val CapsNearlyMeetingSweepAngle = 355f

        /** The default `CurvedIndicatorStartAngle`, at the bottom left. */
        const val OpenArcStartAngle = 135f

        /** A reversed indicator mirrors its angles about the vertical axis, to 180 minus them. */
        const val MirrorAngle = 180f

        /**
         * Wear M3 draws an indicator no longer than its `gapSweep` as a dot (`sweep <= gapSweep` in
         * drawIndicatorSegment, ProgressIndicator.kt), with `gapSweep = 2 * asin((stroke + gap) /
         * (size - stroke))` in degrees (CircularProgressIndicator.kt).
         */
        val DotRangeDegrees = wearM3GapSweepDegrees()

        /**
         * Wear M3's gapSweep for this ring, with the gap angle taken as an arc length (gapSize).
         */
        private fun wearM3GapSweepDegrees(): Float {
            val gapPx = Math.toRadians(GapAngleDegrees.toDouble()) * RingRadiusPx
            val chordPx = StrokeWidthPx + gapPx
            return Math.toDegrees(2.0 * asin(chordPx / (2.0 * RingRadiusPx))).toFloat()
        }

        /** Inside the dot range by far more than float rounding, so the dot is nearly full size. */
        const val NearEndOfDotRangeFraction = 0.99f

        /**
         * An anti-aliased edge pixel counts in a dot's area or not by its coverage, which moves the
         * diameter derived from that area by up to about a pixel.
         */
        const val DotDiameterTolerancePx = 1.5f
    }
}
