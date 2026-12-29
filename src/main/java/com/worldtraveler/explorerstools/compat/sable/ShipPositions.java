package com.worldtraveler.explorerstools.compat.sable;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Where a ship's blocks really are: their own positions are in the ship's plot, far from the world. Only used with Sable loaded. */
public final class ShipPositions {

    private ShipPositions() {
    }

    /** The middle of this block in the world, wherever its ship is now. A block that isn't on a ship is where it says. */
    public static Vec3 inWorld(Level level, BlockPos pos) {
        return inWorld(level, Vec3.atCenterOf(pos));
    }

    /** Where a point of a ship's own space is in the world now. Any other point is where it says. */
    public static Vec3 inWorld(Level level, Vec3 pos) {
        return Sable.HELPER.projectOutOfSubLevel(level, pos);
    }

    /** A point in the world as one of this block's ship, to be found again with {@link #inWorld} however the ship moves. */
    public static Vec3 onShipOf(Level level, BlockPos block, Vec3 pos) {
        SubLevel ship = Sable.HELPER.getContaining(level, block);
        return ship == null ? pos : ship.logicalPose().transformPositionInverse(pos);
    }
}
