package com.worldtraveler.explorerstools.trail;

/** Turns the ground heights along a path into a line the smoke can follow. */
public final class TrailProfile {

    private TrailProfile() {
    }

    /**
     * Rounds the steps off without ever dipping below the ground: each point is the mean, over {@code reach} samples to
     * either side, of the highest ground within {@code reach} of each.
     */
    public static float[] smooth(float[] ground, int reach) {
        float[] highest = new float[ground.length];
        for (int i = 0; i < ground.length; i++) {
            float high = Float.NEGATIVE_INFINITY;
            for (int j = Math.max(0, i - reach); j <= Math.min(ground.length - 1, i + reach); j++) {
                high = Math.max(high, ground[j]);
            }
            highest[i] = high;
        }
        float[] smooth = new float[ground.length];
        for (int i = 0; i < ground.length; i++) {
            float sum = 0;
            int from = Math.max(0, i - reach);
            int to = Math.min(ground.length - 1, i + reach);
            for (int j = from; j <= to; j++) {
                sum += highest[j];
            }
            smooth[i] = sum / (to - from + 1);
        }
        return smooth;
    }
}
