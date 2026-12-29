package com.worldtraveler.explorerstools.glider;

import com.worldtraveler.explorerstools.ModTags;
import com.worldtraveler.explorerstools.compat.LoadedMods;
import com.worldtraveler.explorerstools.compat.sable.ShipAir;
import com.worldtraveler.explorerstools.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Function;

/** Columns of rising smoke: a lit campfire, a fire or magma, on the ground or on a Sable ship. */
public final class Updrafts {

    /** Blocks around the player's own column whose smoke still reaches them. */
    private static final int SPREAD = 1;

    private Updrafts() {
    }

    /** Whether smoke rises to the player from something below, with no floor in between. */
    public static boolean lifts(Player player) {
        Level level = player.level();
        int height = ServerConfig.GLIDER_UPDRAFT_HEIGHT.get();
        if (height == 0) {
            return false;
        }
        BlockPos feet = player.blockPosition();
        // From a point in the world to the block of a ship that is there.
        List<Function<Vec3, BlockPos>> ships = LoadedMods.SABLE
                ? ShipAir.shipsIn(level, new AABB(feet).inflate(SPREAD, 0, SPREAD).expandTowards(0, -height, 0)) : List.of();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -SPREAD; dx <= SPREAD; dx++) {
            for (int dz = -SPREAD; dz <= SPREAD; dz++) {
                if (columnLifts(level, pos.set(feet).move(dx, 0, dz), height, ships)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean columnLifts(Level level, BlockPos.MutableBlockPos pos, int height, List<Function<Vec3, BlockPos>> ships) {
        for (int depth = 0; depth <= height; depth++, pos.move(Direction.DOWN)) {
            BlockState state = level.getBlockState(pos);
            if (isUpdraft(state)) {
                return true;
            }
            boolean blocked = blocksSmoke(level, pos, state);
            for (Function<Vec3, BlockPos> ship : ships) {
                BlockPos onShip = ship.apply(Vec3.atCenterOf(pos));
                BlockState shipState = level.getBlockState(onShip);
                if (isUpdraft(shipState)) {
                    return true;
                }
                blocked |= blocksSmoke(level, onShip, shipState);
            }
            if (blocked) {
                return false;
            }
        }
        return false;
    }

    private static boolean isUpdraft(BlockState state) {
        return state.is(ModTags.UPDRAFTS) && state.getOptionalValue(BlockStateProperties.LIT).orElse(true);
    }

    private static boolean blocksSmoke(Level level, BlockPos pos, BlockState state) {
        return !state.isAir() && state.isFaceSturdy(level, pos, Direction.UP);
    }
}
