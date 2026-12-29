package com.worldtraveler.explorerstools.client;

import net.minecraft.world.entity.Entity;

/**
 * The camera's bounce on landing in a saddle: it sinks with the fall, comes back up a little too far, and settles.
 * Holds no client-only classes, so the packet that starts it is safe to register on a dedicated server.
 */
public final class SaddleBounce {

    /** How deep the camera sinks, in blocks: this much for a 1 block fall, growing with the speed of the landing. */
    private static final double DEPTH = 0.07;
    private static final double MAX_DEPTH = 0.3;
    /** Ticks for one sink and rise. */
    private static final double PERIOD = 12;
    /** Ticks for the bounce to fade to about a third. */
    private static final double FADE = 4;
    private static final double DURATION = 24;
    private static final double SPEED = 2 * Math.PI / PERIOD;
    /** What the wave reaches at its lowest, so that the depth is the real depth. */
    private static final double LOWEST = wave(Math.atan(SPEED * FADE) / SPEED);

    private static int startTick;
    private static double depth;

    private SaddleBounce() {
    }

    public static void start(Entity player, float height) {
        startTick = player.tickCount;
        // Landing speed goes with the square root of the height.
        depth = Math.min(MAX_DEPTH, DEPTH * Math.sqrt(Math.max(0, height)));
    }

    /** How far to move the camera up, in blocks. Negative is down. */
    public static double offset(Entity player, float partialTick) {
        double time = player.tickCount - startTick + partialTick;
        return depth == 0 || time < 0 || time >= DURATION ? 0 : -depth * wave(time) / LOWEST;
    }

    private static double wave(double time) {
        return Math.exp(-time / FADE) * Math.sin(SPEED * time);
    }
}
