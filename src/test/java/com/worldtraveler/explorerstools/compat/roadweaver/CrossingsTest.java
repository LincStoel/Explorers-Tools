package com.worldtraveler.explorerstools.compat.roadweaver;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class CrossingsTest {

    private static final List<BlockPos> ROAD = IntStream.range(0, 100).mapToObj(x -> new BlockPos(x, 64, 0)).toList();

    private static boolean[] open(int from, int to) {
        boolean[] open = new boolean[ROAD.size()];
        for (int i = from; i <= to; i++) {
            open[i] = true;
        }
        return open;
    }

    @Test
    void theBanksAreTheRoadEitherSideOfTheGap() {
        assertEquals(List.of(new Crossings.Crossing(39, 61)), Crossings.find(ROAD, open(40, 60), 16));
    }

    @Test
    void aNarrowGapIsNoCrossing() {
        assertEquals(1, Crossings.find(ROAD, open(40, 54), 16).size());
        assertEquals(0, Crossings.find(ROAD, open(40, 53), 16).size());
    }

    @Test
    void waterWithoutRoadOnBothSidesIsNoCrossing() {
        assertEquals(0, Crossings.find(ROAD, open(0, 40), 16).size());
        assertEquals(0, Crossings.find(ROAD, open(60, 99), 16).size());
        // RoadWeaver leaves the ends of every road unpaved.
        assertEquals(0, Crossings.find(ROAD, open(9, 40), 16).size());
        assertEquals(1, Crossings.find(ROAD, open(10, 40), 16).size());
        assertEquals(1, Crossings.find(ROAD, open(60, 92), 16).size());
        assertEquals(0, Crossings.find(ROAD, open(60, 93), 16).size());
    }

    @Test
    void anIslandIsTheBankOfTwoCrossings() {
        boolean[] open = open(20, 70);
        open[45] = false;
        assertEquals(List.of(new Crossings.Crossing(19, 45), new Crossings.Crossing(45, 71)), Crossings.find(ROAD, open, 16));
    }

    @Test
    void theShortestRoadsHaveNone() {
        assertEquals(0, Crossings.find(ROAD.subList(0, 5), new boolean[]{true, true, true, true, true}, 1).size());
    }

    @Test
    void onlyBridgesTooLongToBuildAreOpen() {
        boolean[] open = new boolean[ROAD.size()];
        List<int[]> bridges = new ArrayList<>(List.of(new int[]{70, 80}, new int[]{20, 45}));
        Crossings.markUnbridged(ROAD, bridges, 8, 5, 24, open);
        assertArrayEquals(open(20, 45), open);
    }

    @Test
    void bridgesCloseTogetherCountAsOne() {
        boolean[] open = new boolean[ROAD.size()];
        Crossings.markUnbridged(ROAD, List.of(new int[]{20, 32}, new int[]{40, 50}), 8, 5, 24, open);
        assertArrayEquals(open(20, 50), open);
    }

    @Test
    void noLimitMeansEveryBridgeIsBuilt() {
        boolean[] open = new boolean[ROAD.size()];
        Crossings.markUnbridged(ROAD, List.of(new int[]{10, 90}), 8, 5, 0, open);
        assertArrayEquals(new boolean[ROAD.size()], open);
    }
}
