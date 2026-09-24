package com.worldtraveler.explorerstools.item;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The landing scan against synthetic worlds. Sky light is modelled simply: 15 where
 * nothing solid is above in the column, 0 under a roof, unless a test sets it
 * (sky light spreading sideways under a floating island, say).
 */
class LandingScanTest {

    private static final int MAX_Y = 320;
    private static final int GROUND_TOP = 63;
    private static final BlockPos CAVE_FEET = new BlockPos(0, 20, 0);

    /** Stone from y=0 to 63 everywhere within 3 blocks, with a 2-high cave at the player. */
    private static final class World implements LandingScan.ColumnView {
        final Set<BlockPos> solid = new HashSet<>();
        final Set<BlockPos> water = new HashSet<>();
        final Set<BlockPos> lava = new HashSet<>();
        final Set<BlockPos> unsafe = new HashSet<>();
        final Map<BlockPos, Integer> light = new HashMap<>();

        World() {
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    for (int y = 0; y <= GROUND_TOP; y++) {
                        solid.add(new BlockPos(x, y, z));
                    }
                }
            }
            solid.remove(CAVE_FEET);
            solid.remove(CAVE_FEET.above());
        }

        void set(Set<BlockPos> kind, int x, int y, int z) {
            BlockPos pos = new BlockPos(x, y, z);
            solid.remove(pos);
            kind.add(pos);
        }

        @Override
        public boolean blocksMotion(int x, int y, int z) {
            return solid.contains(new BlockPos(x, y, z)) || unsafe.contains(new BlockPos(x, y, z));
        }

        @Override
        public boolean isWater(int x, int y, int z) {
            return water.contains(new BlockPos(x, y, z));
        }

        @Override
        public boolean isLava(int x, int y, int z) {
            return lava.contains(new BlockPos(x, y, z));
        }

        @Override
        public boolean isUnsafeFooting(int x, int y, int z) {
            return unsafe.contains(new BlockPos(x, y, z));
        }

        @Override
        public int skyLight(int x, int y, int z) {
            Integer set = light.get(new BlockPos(x, y, z));
            if (set != null) {
                return set;
            }
            for (int above = y + 1; above < MAX_Y; above++) {
                if (solid.contains(new BlockPos(x, above, z))) {
                    return 0;
                }
            }
            return 15;
        }
    }

    private static Optional<BlockPos> scan(World world, int ring) {
        return LandingScan.find(world, CAVE_FEET, MAX_Y, ring);
    }

    @Test
    void landsOnTheSurfaceDirectlyAbove() {
        assertEquals(Optional.of(new BlockPos(0, 64, 0)), scan(new World(), 0));
    }

    @Test
    void terrainWinsOverAFloatingIsland() {
        World world = new World();
        for (int y = 100; y <= 102; y++) {
            world.solid.add(new BlockPos(0, y, 0));
        }
        // Under the island the ground still gets sky light from the side.
        world.light.put(new BlockPos(0, 64, 0), 14);
        assertEquals(Optional.of(new BlockPos(0, 64, 0)), scan(world, 0));
    }

    @Test
    void skipsASealedAirPocketOnTheWayUp() {
        World world = new World();
        // A 2-high pocket at y=40..41 with a floor: dark, so not the surface.
        world.solid.remove(new BlockPos(0, 40, 0));
        world.solid.remove(new BlockPos(0, 41, 0));
        assertEquals(Optional.of(new BlockPos(0, 64, 0)), scan(world, 0));
    }

    @Test
    void acceptsShadeUnderTrees() {
        World world = new World();
        for (int y = 67; y <= 69; y++) {
            world.solid.add(new BlockPos(0, y, 0));
        }
        world.light.put(new BlockPos(0, 64, 0), 8);
        assertEquals(Optional.of(new BlockPos(0, 64, 0)), scan(world, 0));
    }

    @Test
    void waterCountsAsFooting() {
        World world = new World();
        world.set(world.water, 0, GROUND_TOP, 0);
        assertEquals(Optional.of(new BlockPos(0, 64, 0)), scan(world, 0));
    }

    @Test
    void neverLandsInWaterOrUnderLava() {
        World world = new World();
        // Two-deep water: the lower water block would be the feet position; the scan must climb out of it.
        world.set(world.water, 0, GROUND_TOP, 0);
        world.set(world.water, 0, GROUND_TOP - 1, 0);
        assertEquals(Optional.of(new BlockPos(0, 64, 0)), scan(world, 0));
    }

    @Test
    void lavaLakeFallsBackToTheRing() {
        World world = new World();
        world.set(world.lava, 0, GROUND_TOP, 0);
        world.set(world.lava, 0, GROUND_TOP - 1, 0);
        assertEquals(Optional.empty(), scan(world, 0));
        Optional<BlockPos> landing = scan(world, 2);
        assertTrue(landing.isPresent());
        BlockPos pos = landing.get();
        assertEquals(64, pos.getY());
        // A direct neighbour, the nearest ring.
        assertEquals(1, Math.abs(pos.getX()) + Math.abs(pos.getZ()));
    }

    @Test
    void unsafeFootingIsSkipped() {
        World world = new World();
        world.set(world.unsafe, 0, GROUND_TOP, 0);
        // Standing on magma at y=64 is rejected; y=65 has no footing; the own column has nothing.
        assertEquals(Optional.empty(), scan(world, 0));
        assertTrue(scan(world, 1).isPresent());
    }

    @Test
    void noSurfaceWhenEverythingAboveIsSolid() {
        World world = new World();
        for (int y = GROUND_TOP + 1; y < MAX_Y; y++) {
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    world.solid.add(new BlockPos(x, y, z));
                }
            }
        }
        assertEquals(Optional.empty(), scan(world, 2));
    }

    @Test
    void ringTriesTheOwnColumnFirstThenNearestOut() {
        List<int[]> offsets = LandingScan.offsets(2);
        assertEquals(25, offsets.size());
        assertEquals(0, offsets.get(0)[0]);
        assertEquals(0, offsets.get(0)[1]);
        int previous = 0;
        for (int[] offset : offsets) {
            int distance = offset[0] * offset[0] + offset[1] * offset[1];
            assertTrue(distance >= previous);
            previous = distance;
        }
    }
}
