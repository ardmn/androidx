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

import androidx.compose.remote.creation.compose.layout.RemoteComposable
import androidx.compose.remote.creation.compose.state.rc
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** More than sqrt(2) px, so a sample this far inside a shape is in a fully covered pixel. */
internal const val AntiAliasMarginPx = 1.5f

/** Spacing between ring samples: half a pixel, so that no pixel of the stroke is skipped. */
internal const val RingSampleSpacingPx = 0.5f

@Composable
@RemoteComposable
internal fun testColors(): RemoteProgressIndicatorColors =
    RemoteProgressIndicatorDefaults.colors(
        indicatorColor = Color.Red.rc,
        trackColor = Color.Blue.rc,
    )

internal fun isIndicator(color: Color): Boolean = color.red > 0.5f && color.blue < 0.5f

internal fun isTrack(color: Color): Boolean = color.blue > 0.5f && color.red < 0.5f

internal fun arcDegrees(px: Float, radiusPx: Float): Float =
    Math.toDegrees(px / radiusPx.toDouble()).toFloat()

/**
 * Returns the color of the pixel containing the point at [degrees], clockwise from 3 o'clock, on a
 * circle around the canvas center.
 */
internal fun DocumentPainterRule.DocumentPainter.colorOnCircle(
    degrees: Float,
    radiusPx: Float,
): Color {
    val radians = Math.toRadians(degrees.toDouble())
    val x = floor(width / 2f + radiusPx * cos(radians)).toInt()
    val y = floor(height / 2f + radiusPx * sin(radians)).toInt()
    require(x in 0 until width && y in 0 until height) {
        "The point at $degrees degrees on a circle of $radiusPx px is outside the canvas"
    }
    return colorAt(x, y)
}

/**
 * Counts ring samples not in the indicator color, kept [antiAliasMarginPx] inside the stroke edges.
 */
internal fun DocumentPainterRule.DocumentPainter.countRingSamplesNotIndicator(
    fromDegrees: Float,
    toDegrees: Float,
    radiusPx: Float,
    strokeWidthPx: Float,
    antiAliasMarginPx: Float = AntiAliasMarginPx,
    sampleSpacingPx: Float = RingSampleSpacingPx,
): Int =
    countRingSamplesMatching(
        isColor = { !isIndicator(it) },
        fromDegrees = fromDegrees,
        toDegrees = toDegrees,
        radiusPx = radiusPx,
        strokeWidthPx = strokeWidthPx,
        antiAliasMarginPx = antiAliasMarginPx,
        sampleSpacingPx = sampleSpacingPx,
    )

/**
 * Counts ring samples whose color matches [isColor], kept [antiAliasMarginPx] inside the stroke
 * edges.
 */
internal fun DocumentPainterRule.DocumentPainter.countRingSamplesMatching(
    isColor: (Color) -> Boolean,
    fromDegrees: Float,
    toDegrees: Float,
    radiusPx: Float,
    strokeWidthPx: Float,
    antiAliasMarginPx: Float = AntiAliasMarginPx,
    sampleSpacingPx: Float = RingSampleSpacingPx,
): Int {
    require(toDegrees >= fromDegrees) { "No ring from $fromDegrees to $toDegrees degrees" }

    val halfDepthPx = strokeWidthPx / 2f - antiAliasMarginPx
    require(halfDepthPx >= 0f) { "A stroke of $strokeWidthPx px has no pixel clear of its edges" }

    val radialSteps = floor(halfDepthPx / sampleSpacingPx).toInt()
    val sampleRadiiPx = (-radialSteps..radialSteps).map { radiusPx + it * sampleSpacingPx }
    val angleStepDegrees = arcDegrees(px = sampleSpacingPx, radiusPx = radiusPx)
    val angleSteps = ceil((toDegrees - fromDegrees) / angleStepDegrees).toInt()
    val sampleDegrees =
        (0..angleSteps).map { minOf(fromDegrees + it * angleStepDegrees, toDegrees) }

    val samples = sampleDegrees.flatMap { degrees -> sampleRadiiPx.map { degrees to it } }
    return samples.count { (degrees, sampleRadiusPx) ->
        isColor(colorOnCircle(degrees = degrees, radiusPx = sampleRadiusPx))
    }
}

/** Returns the center of the pixel at [pixelIndex], in canvas pixels. */
internal fun DocumentPainterRule.DocumentPainter.pixelCenterPx(pixelIndex: Int): Offset =
    Offset(
        x = pixelIndex % width + PixelCenterOffsetPx,
        y = pixelIndex / width + PixelCenterOffsetPx,
    )

/**
 * Returns the angle of the center of the pixel at [pixelIndex], clockwise from 3 o'clock, from -180
 * to 180 degrees.
 */
internal fun DocumentPainterRule.DocumentPainter.degreesOfPixel(pixelIndex: Int): Float {
    val center = pixelCenterPx(pixelIndex)
    return Math.toDegrees(
            atan2(y = (center.y - height / 2f).toDouble(), x = (center.x - width / 2f).toDouble())
        )
        .toFloat()
}

private const val PixelCenterOffsetPx = 0.5f
