package com.worldtraveler.explorerstools.trail;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TrailGraphTest {

    private static BlockPos at(int x, int z) {
        return new BlockPos(x, 64, z);
    }

    @Test
    void aLineOfCairnsStaysALine() {
        TrailGraph trail = new TrailGraph();
        assertEquals(0, trail.join(at(0, 0), 64));
        assertEquals(1, trail.join(at(20, 0), 64));
        assertEquals(1, trail.join(at(40, 0), 64), "20 and 0 are linked, so 40 needs only 20");
        assertFalse(trail.linked(at(0, 0), at(40, 0)));
        assertEquals(2, trail.links().size());
    }

    @Test
    void linksToBothNeighboursThatHaveNoLink() {
        TrailGraph trail = new TrailGraph();
        trail.join(at(0, 0), 30);
        trail.join(at(50, 0), 30);
        assertEquals(2, trail.join(at(25, 0), 30), "bridges the gap");
    }

    @Test
    void spacingIsLimited() {
        TrailGraph trail = new TrailGraph();
        trail.join(at(0, 0), 64);
        assertEquals(0, trail.join(at(65, 0), 64));
        assertTrue(trail.contains(at(65, 0)));
        assertEquals(1, trail.join(at(0, 64), 64));
    }

    @Test
    void addingACairnKeepsOldLinks() {
        TrailGraph trail = new TrailGraph();
        trail.join(at(0, 0), 64);
        trail.join(at(60, 0), 64);
        for (int i = 1; i < 5; i++) {
            trail.join(at(-i, 0), 64);
        }
        assertTrue(trail.linked(at(0, 0), at(60, 0)));
    }

    @Test
    void togglingAndRemoving() {
        TrailGraph trail = new TrailGraph();
        trail.join(at(0, 0), 64);
        trail.join(at(10, 0), 64);
        assertFalse(trail.toggle(at(0, 0), at(10, 0)));
        assertTrue(trail.toggle(at(0, 0), at(10, 0)));
        assertTrue(trail.remove(at(0, 0)));
        assertTrue(trail.links().isEmpty());
        assertFalse(trail.remove(at(0, 0)));
    }

    @Test
    void removingACairnClosesTheGapHoweverWide() {
        TrailGraph trail = new TrailGraph();
        for (int x = 0; x <= 240; x += 60) {
            trail.join(at(x, 0), 64);
        }
        trail.remove(at(120, 0));
        assertTrue(trail.linked(at(60, 0), at(180, 0)));
        trail.remove(at(180, 0));
        assertTrue(trail.linked(at(60, 0), at(240, 0)), "and again, over the healed link");
        assertEquals(2, trail.links().size());
        trail.remove(at(240, 0));
        assertEquals(1, trail.links().size(), "an end leaves no gap");
    }

    @Test
    void removingAJunctionKeepsEveryBranchByTheShortestLinks() {
        TrailGraph trail = new TrailGraph();
        BlockPos hub = at(0, 0);
        BlockPos west = at(-30, 0);
        BlockPos east = at(30, 0);
        BlockPos south = at(0, 10);
        for (BlockPos pos : new BlockPos[]{hub, west, east, south}) {
            trail.joinAlone(pos);
        }
        trail.toggle(hub, west);
        trail.toggle(hub, east);
        trail.toggle(hub, south);
        trail.remove(hub);
        assertTrue(trail.linked(west, south));
        assertTrue(trail.linked(south, east));
        assertFalse(trail.linked(west, east));
    }

    @Test
    void removingACairnAddsNothingWhereTheTrailStillLeadsRound() {
        TrailGraph trail = new TrailGraph();
        BlockPos[] ring = {at(0, 0), at(20, 0), at(20, 20), at(0, 20)};
        for (BlockPos pos : ring) {
            trail.joinAlone(pos);
        }
        for (int i = 0; i < ring.length; i++) {
            trail.toggle(ring[i], ring[(i + 1) % ring.length]);
        }
        trail.remove(ring[0]);
        assertEquals(2, trail.links().size());
        assertFalse(trail.linked(ring[1], ring[3]));
    }

    @Test
    void aCairnBuiltAgainGetsItsPlaceBack() {
        TrailGraph trail = new TrailGraph();
        for (int x = 0; x <= 180; x += 60) {
            trail.join(at(x, 0), 64);
        }
        var before = Set.copyOf(trail.links());
        trail.remove(at(60, 0));
        assertEquals(2, trail.join(at(60, 0), 64));
        assertEquals(before, Set.copyOf(trail.links()));
    }

    @Test
    void theNearestIsByGroundDistanceAndCanLeaveOneOut() {
        TrailGraph trail = new TrailGraph();
        BlockPos high = new BlockPos(3, 120, 0);
        trail.joinAlone(high);
        trail.joinAlone(at(8, 0));
        assertEquals(high, trail.nearest(at(0, 0), 10, null));
        assertEquals(at(8, 0), trail.nearest(at(0, 0), 10, high));
        assertEquals(null, trail.nearest(at(40, 0), 10, null));
    }

    @Test
    void aLinkCanBeAnyLength() {
        TrailGraph trail = new TrailGraph();
        trail.joinAlone(at(0, 0));
        trail.joinAlone(at(900, 0));
        trail.link(at(0, 0), at(900, 0));
        trail.link(at(900, 0), at(0, 0));
        assertEquals(1, trail.links().size());
    }

    @Test
    void survivesSaving() {
        TrailGraph trail = new TrailGraph();
        trail.join(at(0, 0), 64);
        trail.join(at(10, 0), 64);
        trail.join(at(500, 0), 64);
        JsonElement saved = TrailGraph.CODEC.encodeStart(JsonOps.INSTANCE, trail).getOrThrow();
        TrailGraph loaded = TrailGraph.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();
        assertEquals(3, loaded.size());
        assertEquals(trail.links(), loaded.links());
    }
}
