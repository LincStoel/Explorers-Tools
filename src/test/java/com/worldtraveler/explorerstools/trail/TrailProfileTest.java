package com.worldtraveler.explorerstools.trail;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertTrue;

class TrailProfileTest {

    @Test
    void neverDipsBelowTheGround() {
        Random random = new Random(3);
        float[] ground = new float[200];
        for (int i = 0; i < ground.length; i++) {
            ground[i] = random.nextInt(12);
        }
        float[] smooth = TrailProfile.smooth(ground, 2);
        for (int i = 0; i < ground.length; i++) {
            assertTrue(smooth[i] >= ground[i] - 1e-4, "at " + i);
        }
    }

    @Test
    void unloadedGroundLeavesAGap() {
        float[] smooth = TrailProfile.smooth(new float[]{1, 1, 1, 1, Float.NaN, 1, 1, 1, 1, 1, 1}, 1);
        assertTrue(Float.isNaN(smooth[4]));
        assertTrue(smooth[0] == 1 && smooth[10] == 1);
    }
}
