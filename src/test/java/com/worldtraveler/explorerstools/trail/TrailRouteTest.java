package com.worldtraveler.explorerstools.trail;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TrailRouteTest {

    @Test
    void twoPointsMakeAStraightEvenLine() {
        TrailRoute route = TrailRoute.through(List.of(new BlockPos(10, 60, 5), new BlockPos(40, 90, 45)));
        assertEquals(101, route.samples());
        for (int i = 0; i < route.samples(); i++) {
            double t = i / 100.0;
            assertEquals(10.5 + 30 * t, route.x[i], 1e-6);
            assertEquals(60 + 30 * t, route.y[i], 1e-6);
            assertEquals(5.5 + 40 * t, route.z[i], 1e-6);
        }
    }

    @Test
    void aBendIsRoundedAndTheEndsStay() {
        TrailRoute route = TrailRoute.through(List.of(BlockPos.ZERO, new BlockPos(20, 0, 0), new BlockPos(20, 0, 20)));
        int last = route.samples() - 1;
        assertEquals(0.5, route.x[0]);
        assertEquals(0.5, route.z[0]);
        assertEquals(20.5, route.x[last], 1e-6);
        assertEquals(20.5, route.z[last], 1e-6);
        double nearest = Double.MAX_VALUE;
        for (int i = 0; i <= last; i++) {
            nearest = Math.min(nearest, Math.hypot(route.x[i] - 20.5, route.z[i] - 0.5));
        }
        assertTrue(nearest > 0.5 && nearest < 2, "cuts the corner by " + nearest);
    }

    @Test
    void repeatedPointsAndOneColumnAreFine() {
        BlockPos a = new BlockPos(3, 60, 3);
        for (TrailRoute route : List.of(TrailRoute.through(List.of(a, a.above(9))),
                TrailRoute.through(List.of(a, a, new BlockPos(9, 60, 3), new BlockPos(9, 60, 3))))) {
            for (int i = 0; i < route.samples(); i++) {
                assertTrue(Double.isFinite(route.x[i]) && Double.isFinite(route.y[i]) && Double.isFinite(route.z[i]));
            }
        }
    }
}
