package com.worldtraveler.explorerstools.cairn;

import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StoneSizeTest {

    private static void sizes(StoneSize size, int depth, int narrowest, int widest) {
        assertEquals(depth, size.depth());
        assertEquals(narrowest, size.width(0));
        assertEquals(widest, size.width(1));
    }

    @Test
    void sizesInPixels() {
        sizes(StoneSize.SMALL, 4, 4, 8);
        sizes(StoneSize.MEDIUM, 8, 8, 12);
        sizes(StoneSize.LARGE, 12, 12, 14);
    }

    @Test
    void theFixedSideFollowsTheFacing() {
        ResourceLocation source = ResourceLocation.withDefaultNamespace("cobblestone");
        AABB north = new CairnStone(source, StoneSize.LARGE, Direction.NORTH, 1).box(3);
        assertEquals(14, north.getXsize());
        assertEquals(12, north.getZsize());
        assertEquals(16, north.maxY);
        AABB east = new CairnStone(source, StoneSize.SMALL, Direction.EAST, 1).box(0);
        assertEquals(4, east.getXsize());
        assertEquals(8, east.getZsize());
    }
}
