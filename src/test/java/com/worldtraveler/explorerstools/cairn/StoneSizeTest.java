package com.worldtraveler.explorerstools.cairn;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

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

    private static CairnStone stone(StoneSize size, float yaw, float roll) {
        return new CairnStone(ResourceLocation.withDefaultNamespace("cobblestone"), size, yaw, roll);
    }

    @Test
    void theFixedSideFollowsTheYaw() {
        AABB box = stone(StoneSize.LARGE, 30, 1).box(3);
        assertEquals(14, box.getXsize());
        assertEquals(12, box.getZsize());
        assertEquals(16, box.maxY);
        assertArrayEquals(new int[]{2, 14}, stone(StoneSize.LARGE, 180, 1).row(1));
        assertNull(stone(StoneSize.LARGE, 180, 1).row(0));
        assertArrayEquals(new int[]{1, 15}, stone(StoneSize.LARGE, -90, 1).row(2));
        assertNull(stone(StoneSize.LARGE, -90, 1).row(1));
    }

    @Test
    void anyAngleTurnsTheShape() {
        // A 12 by 12 square on its corner: widest in the middle, nearly to a point at the edge.
        CairnStone diamond = stone(StoneSize.LARGE, 45, 0);
        assertArrayEquals(new int[]{0, 16}, diamond.row(7));
        assertArrayEquals(new int[]{7, 9}, diamond.row(0));
        // Yaw 60 faces west and somewhat south, so a long stone's sides lean one way and not the other.
        assertArrayEquals(new int[]{7, 12}, stone(StoneSize.SMALL, 60, 1).row(9));
        assertArrayEquals(new int[]{4, 9}, stone(StoneSize.SMALL, -60, 1).row(9));
    }

    @Test
    void savesTheYawAndReadsTheOldFacing() {
        CairnStone laid = stone(StoneSize.MEDIUM, 397.5F, 0.5F);
        assertEquals(37.5F, laid.yaw());
        JsonObject saved = CairnStone.CODEC.encodeStart(JsonOps.INSTANCE, laid).getOrThrow().getAsJsonObject();
        assertEquals(laid, CairnStone.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
        saved.remove("yaw");
        saved.addProperty("facing", "east");
        assertEquals(-90, CairnStone.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow().yaw());
    }
}
