package com.worldtraveler.explorerstools.trail;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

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
