package com.worldtraveler.explorerstools.compat.sable;

import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Where a ship's blocks really are: their own positions are in the ship's plot, far from the world. Only used with Sable loaded. */
public final class ShipPositions {

    private ShipPositions() {
    }

    /** The middle of this block in the world, wherever its ship is now. A block that isn't on a ship is where it says. */
    public static Vec3 inWorld(Level level, BlockPos pos) {
        return Sable.HELPER.projectOutOfSubLevel(level, Vec3.atCenterOf(pos));
    }
}
