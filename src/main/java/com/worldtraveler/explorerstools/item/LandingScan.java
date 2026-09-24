package com.worldtraveler.explorerstools.item;

import com.worldtraveler.explorerstools.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Finds where the Surface Warper lands: walking up a column from just above the
 * player's feet, the lowest spot with safe footing, room to stand and real sky
 * above. Bottom-up means the terrain surface always wins over anything floating
 * higher in the same column.
 *
 * <p>The scan reads the world only through {@link ColumnView}, so it can be
 * tested against synthetic columns.
 */
public final class LandingScan {

    /** Sky light at the feet needed to count as "the surface": skips sealed air pockets, still accepts shade under trees. */
    public static final int MIN_SKY_LIGHT = 8;

    /** What the scan needs to know about one block position. */
    public interface ColumnView {
        boolean blocksMotion(int x, int y, int z);

        boolean isWater(int x, int y, int z);

        boolean isLava(int x, int y, int z);

        /** Footing that holds a player but hurts: magma, cactus, campfires ({@code explorerstools:unsafe_landing}). */
        boolean isUnsafeFooting(int x, int y, int z);

        int skyLight(int x, int y, int z);
    }

    private LandingScan() {
    }

    /**
     * The landing position (block coordinates of the feet), or empty. Tries the player's own column
     * first, then every column up to {@code ring} blocks out, nearest first.
     */
    public static Optional<BlockPos> find(ColumnView view, BlockPos feet, int maxY, int ring) {
        for (int[] offset : offsets(ring)) {
            int x = feet.getX() + offset[0];
            int z = feet.getZ() + offset[1];
            for (int y = feet.getY() + 1; y < maxY; y++) {
                if (isLanding(view, x, y, z)) {
                    return Optional.of(new BlockPos(x, y, z));
                }
            }
        }
        return Optional.empty();
    }

    static boolean isLanding(ColumnView view, int x, int y, int z) {
        boolean footing = view.blocksMotion(x, y - 1, z) || view.isWater(x, y - 1, z);
        if (!footing || view.isUnsafeFooting(x, y - 1, z)) {
            return false;
        }
        if (view.blocksMotion(x, y, z) || view.blocksMotion(x, y + 1, z)) {
            return false;
        }
        if (view.isWater(x, y, z) || view.isLava(x, y, z) || view.isLava(x, y + 1, z)) {
            return false;
        }
        return view.skyLight(x, y, z) >= MIN_SKY_LIGHT;
    }

    /** (0,0) first, then the square ring out to {@code ring}, sorted by distance so the nearest columns are tried first. */
    static List<int[]> offsets(int ring) {
        List<int[]> offsets = new ArrayList<>();
        for (int dx = -ring; dx <= ring; dx++) {
            for (int dz = -ring; dz <= ring; dz++) {
                offsets.add(new int[]{dx, dz});
            }
        }
        offsets.sort(Comparator.comparingInt((int[] o) -> o[0] * o[0] + o[1] * o[1])
                .thenComparingInt(o -> o[0]).thenComparingInt(o -> o[1]));
        return offsets;
    }

    /** A live view of a level. */
    public static ColumnView of(Level level) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        return new ColumnView() {
            private BlockState state(int x, int y, int z) {
                return level.getBlockState(cursor.set(x, y, z));
            }

            @Override
            @SuppressWarnings("deprecation") // BlockState#blocksMotion: vanilla still uses it for exactly this
            public boolean blocksMotion(int x, int y, int z) {
                return state(x, y, z).blocksMotion();
            }

            @Override
            public boolean isWater(int x, int y, int z) {
                return level.getFluidState(cursor.set(x, y, z)).is(FluidTags.WATER);
            }

            @Override
            public boolean isLava(int x, int y, int z) {
                return level.getFluidState(cursor.set(x, y, z)).is(FluidTags.LAVA);
            }

            @Override
            public boolean isUnsafeFooting(int x, int y, int z) {
                return state(x, y, z).is(ModTags.UNSAFE_LANDING);
            }

            @Override
            public int skyLight(int x, int y, int z) {
                return level.getBrightness(LightLayer.SKY, cursor.set(x, y, z));
            }
        };
    }
}
