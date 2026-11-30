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
package androidx.compose.remote.core.operations;

import static androidx.compose.remote.core.operations.utilities.easing.Easing.CUBIC_ANTICIPATE;

import static com.google.common.truth.Truth.assertThat;

import androidx.compose.remote.core.RemoteComposeState;
import androidx.compose.remote.core.operations.utilities.AnimatedFloatExpression;
import androidx.compose.remote.core.operations.utilities.easing.FloatAnimation;
import androidx.compose.remote.core.testing.HeadlessRemoteContext;

import org.junit.Test;

/**
 * Tests that a tween {@link FloatExpression} over {@code done / total} settles on the next finite
 * value after frames where the quotient is NaN or infinite, and that a finite frame works the same
 * for a tween and a spring.
 */
public class FloatExpressionNonFiniteValueTest {

    @Test
    public void tween_positiveInfinityFrame_settlesOnNextFiniteValue() {
        Settled settled = playThenRecover(tween(), SETTLED_INPUTS, inputs(1f, 0f));

        assertThat(settled.mProgress).isWithin(TOLERANCE).of(RECOVERED_VALUE);
        assertThat(settled.mRepaintRequests).isEqualTo(0);
    }

    @Test
    public void tween_negativeInfinityFrame_settlesOnNextFiniteValue() {
        Settled settled = playThenRecover(tween(), SETTLED_INPUTS, inputs(-1f, 0f));

        assertThat(settled.mProgress).isWithin(TOLERANCE).of(RECOVERED_VALUE);
        assertThat(settled.mRepaintRequests).isEqualTo(0);
    }

    @Test
    public void tween_nanFrame_settlesOnNextFiniteValue() {
        Settled settled = playThenRecover(tween(), SETTLED_INPUTS, inputs(0f, 0f));

        assertThat(settled.mProgress).isWithin(TOLERANCE).of(RECOVERED_VALUE);
        assertThat(settled.mRepaintRequests).isEqualTo(0);
    }

    @Test
    public void tween_positiveThenNegativeInfinityFrames_settlesOnNextFiniteValue() {
        Settled settled = playThenRecover(tween(), SETTLED_INPUTS, inputs(1f, 0f), inputs(-1f, 0f));

        assertThat(settled.mProgress).isWithin(TOLERANCE).of(RECOVERED_VALUE);
        assertThat(settled.mRepaintRequests).isEqualTo(0);
    }

    @Test
    public void tween_nanThenInfinityFrames_settlesOnNextFiniteValue() {
        Settled settled = playThenRecover(tween(), SETTLED_INPUTS, inputs(0f, 0f), inputs(1f, 0f));

        assertThat(settled.mProgress).isWithin(TOLERANCE).of(RECOVERED_VALUE);
        assertThat(settled.mRepaintRequests).isEqualTo(0);
    }

    @Test
    public void tween_infinityFromStartup_settlesOnFirstFiniteValue() {
        Settled settled = playThenRecover(tween(), inputs(1f, 0f));

        assertThat(settled.mProgress).isWithin(TOLERANCE).of(RECOVERED_VALUE);
        assertThat(settled.mRepaintRequests).isEqualTo(0);
    }

    @Test
    public void tweenWithEasingBelowZero_infinityFrame_settlesOnNextFiniteValue() {
        float[] anticipateTween =
                FloatAnimation.packToFloatArray(
                        TWEEN_DURATION_SECONDS, CUBIC_ANTICIPATE, null, Float.NaN, Float.NaN);
        FloatExpression expression =
                new FloatExpression(PROGRESS_ID, doneOverTotal(), anticipateTween);

        Settled settled = playThenRecover(expression, SETTLED_INPUTS, inputs(1f, 0f));

        assertThat(settled.mProgress).isWithin(TOLERANCE).of(RECOVERED_VALUE);
        assertThat(settled.mRepaintRequests).isEqualTo(0);
    }

    @Test
    public void tween_finiteFrame_settlesOnNextFiniteValue() {
        Settled settled = playThenRecover(tween(), SETTLED_INPUTS, FINITE_FRAME_INPUTS);

        assertThat(settled.mProgress).isWithin(TOLERANCE).of(RECOVERED_VALUE);
        assertThat(settled.mRepaintRequests).isEqualTo(0);
    }

    @Test
    public void spring_finiteFrame_settlesOnNextFiniteValue() {
        // SpringStopEngine(float[]): a 0 marker, stiffness, damping, stop threshold, boundary bits.
        float stiffness = 1400f;
        float criticalDamping = (float) (2 * Math.sqrt(stiffness));
        float stopThreshold = 0.001f;
        int noBoundary = 0;
        float[] springParameters = {
            0f, stiffness, criticalDamping, stopThreshold, Float.intBitsToFloat(noBoundary)
        };
        FloatExpression expression =
                new FloatExpression(PROGRESS_ID, doneOverTotal(), springParameters);

        Settled settled = playThenRecover(expression, SETTLED_INPUTS, FINITE_FRAME_INPUTS);

        assertThat(settled.mProgress).isWithin(TOLERANCE).of(RECOVERED_VALUE);
        assertThat(settled.mRepaintRequests).isEqualTo(0);
    }

    // Ids of the two inputs and of the animated output, above the reserved system ids.
    private static final int DONE_ID = RemoteComposeState.START_ID;
    private static final int TOTAL_ID = RemoteComposeState.START_ID + 1;
    private static final int PROGRESS_ID = RemoteComposeState.START_ID + 2;

    /** Inputs the expression settles on before the frames under test. */
    private static final float[] SETTLED_INPUTS = inputs(1f, 1f);

    /** A finite frame that differs from both {@link #SETTLED_INPUTS} and the recovered inputs. */
    private static final float[] FINITE_FRAME_INPUTS = inputs(1f, 4f);

    // Finite inputs that follow the frames under test, and the value they settle on.
    private static final float RECOVERED_DONE = 1f;
    private static final float RECOVERED_TOTAL = 2f;
    private static final float RECOVERED_VALUE = RECOVERED_DONE / RECOVERED_TOTAL;

    /** The player's typical frame rate. */
    private static final float FRAMES_PER_SECOND = 60f;

    private static final float FRAME_SECONDS = 1f / FRAMES_PER_SECOND;

    /** Longer than the tween and than the spring needs to come to rest. */
    private static final float SETTLE_SECONDS = 2f;

    /** How long a settled expression is watched for repaint requests. */
    private static final float QUIET_SECONDS = 0.5f;

    private static final float TWEEN_DURATION_SECONDS = 0.3f;

    /** Settled value checks allow for float rounding only. */
    private static final float TOLERANCE = 1e-4f;

    /** A context that counts {@link #needsRepaint()} calls. */
    private static class RepaintCountingContext extends HeadlessRemoteContext {
        int mRepaintRequests = 0;

        @Override
        public void needsRepaint() {
            mRepaintRequests++;
        }
    }

    /** The output once settled, and the repaint requests while it was watched after that. */
    private static class Settled {
        final float mProgress;
        final int mRepaintRequests;

        Settled(float progress, int repaintRequests) {
            mProgress = progress;
            mRepaintRequests = repaintRequests;
        }
    }

    /** {@code done / total}, as a tween with the default easing. */
    private static FloatExpression tween() {
        return new FloatExpression(
                PROGRESS_ID, doneOverTotal(), new float[] {TWEEN_DURATION_SECONDS});
    }

    private static float[] doneOverTotal() {
        return new float[] {
            Utils.asNan(DONE_ID), Utils.asNan(TOTAL_ID), AnimatedFloatExpression.DIV
        };
    }

    /** The values of {@code done} and {@code total} for one frame. */
    private static float[] inputs(float done, float total) {
        return new float[] {done, total};
    }

    /**
     * Plays {@code expression} on {@code startInputs} for {@link #SETTLE_SECONDS}, then one frame
     * of each of {@code frames}, then the recovered inputs for {@link #SETTLE_SECONDS}, and then
     * watches it for {@link #QUIET_SECONDS}.
     */
    private static Settled playThenRecover(
            FloatExpression expression, float[] startInputs, float[]... frameInputs) {
        RepaintCountingContext context = new RepaintCountingContext();
        setInputs(context, startInputs);
        float time = play(expression, context, 0f, SETTLE_SECONDS);
        for (float[] frame : frameInputs) {
            setInputs(context, frame);
            time = play(expression, context, time, FRAME_SECONDS);
        }
        setInputs(context, inputs(RECOVERED_DONE, RECOVERED_TOTAL));
        time = play(expression, context, time, SETTLE_SECONDS);
        context.mRepaintRequests = 0;
        play(expression, context, time, QUIET_SECONDS);
        return new Settled(context.getFloat(PROGRESS_ID), context.mRepaintRequests);
    }

    private static void setInputs(HeadlessRemoteContext context, float[] inputs) {
        context.loadFloat(DONE_ID, inputs[0]);
        context.loadFloat(TOTAL_ID, inputs[1]);
    }

    /**
     * Calls {@code updateVariables} and {@code apply} once per frame of {@link #FRAME_SECONDS} for
     * {@code seconds} after {@code startTime}, and returns the time of the last frame.
     */
    private static float play(
            FloatExpression expression,
            HeadlessRemoteContext context,
            float startTime,
            float seconds) {
        int frames = Math.round(seconds / FRAME_SECONDS);
        float time = startTime;
        for (int frame = 0; frame < frames; frame++) {
            time += FRAME_SECONDS;
            context.setAnimationTime(time);
            expression.updateVariables(context);
            expression.apply(context);
        }
        return time;
    }
}
