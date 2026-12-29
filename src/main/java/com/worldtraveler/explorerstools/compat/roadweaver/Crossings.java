package com.worldtraveler.explorerstools.compat.roadweaver;

import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Finds where a road stops at water and goes on across it. Holds no RoadWeaver classes, so it can be tested alone. */
public final class Crossings {

    /** RoadWeaver never paves the first nine points of a road, or the last six. */
    private static final int UNPAVED_START = 9;
    private static final int UNPAVED_END = 6;

    /** The last point of the road before a gap, and the first one after it. */
    public record Crossing(int near, int far) {
    }

    private Crossings() {
    }

    /** The gaps with road on both sides whose banks are at least {@code minWidth} apart. {@code open} marks the points without road. */
    public static List<Crossing> find(List<BlockPos> middles, boolean[] open, int minWidth) {
        List<Crossing> found = new ArrayList<>();
        int last = middles.size() - 1 - UNPAVED_END;
        for (int i = UNPAVED_START + 1; i <= last; i++) {
            if (!open[i] || open[i - 1]) {
                continue;
            }
            int far = i;
            while (far <= last && open[far]) {
                far++;
            }
            if (far <= last && horizontalSqr(middles.get(i - 1), middles.get(far)) >= (double) minWidth * minWidth) {
                found.add(new Crossing(i - 1, far));
            }
            i = far;
        }
        return found;
    }

    /**
     * Marks in {@code open} the water RoadWeaver leaves unbridged because the bridge would be too long, by its own rules:
     * bridges with no more than {@code mergeGap} points between them count as one. Each bridge is its first and last point.
     */
    public static void markUnbridged(List<BlockPos> middles, List<int[]> bridges, int mergeGap, int minLength, int maxLength, boolean[] open) {
        if (maxLength <= 0) {
            return;
        }
        List<int[]> merged = new ArrayList<>();
        bridges.stream().sorted(Comparator.comparingInt(bridge -> bridge[0])).forEach(bridge -> {
            if (!merged.isEmpty() && bridge[0] <= merged.getLast()[1] + mergeGap) {
                merged.getLast()[1] = Math.max(merged.getLast()[1], bridge[1]);
            } else {
                merged.add(bridge.clone());
            }
        });
        for (int[] bridge : merged) {
            if (bridge[1] - bridge[0] + 1 < minLength) {
                continue;
            }
            double length = 0;
            for (int i = bridge[0]; i < bridge[1]; i++) {
                length += Math.sqrt(horizontalSqr(middles.get(i), middles.get(i + 1)));
            }
            if (Math.round(length) > maxLength) {
                for (int i = bridge[0]; i <= bridge[1]; i++) {
                    open[i] = true;
                }
            }
        }
    }

    static double horizontalSqr(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }
}
