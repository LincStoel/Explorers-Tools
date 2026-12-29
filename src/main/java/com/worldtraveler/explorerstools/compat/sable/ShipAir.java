package com.worldtraveler.explorerstools.compat.sable;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.mixinhelpers.CanFallAtleastHelper;
import dev.ryanhcode.sable.mixinhelpers.entity.sublevels_block_sky.SubLevelsBlockSkyMixinHelper;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.LivingEntityMovementExtension;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Sable ships as a glider meets them. Their blocks are kept far away, so looking around the player doesn't find them. */
public final class ShipAir {

    private ShipAir() {
    }

    /** For each ship in the box, the way from a point in the world to the ship's block there. */
    public static List<Function<Vec3, BlockPos>> shipsIn(Level level, AABB box) {
        List<Function<Vec3, BlockPos>> ships = new ArrayList<>();
        for (SubLevel ship : Sable.HELPER.getAllIntersecting(level, new BoundingBox3d(box))) {
            Pose3dc pose = ship.logicalPose();
            ships.add(point -> BlockPos.containing(pose.transformPositionInverse(point)));
        }
        return ships;
    }

    /** Whether no ship has anything solid in the box. */
    public static boolean isClear(Level level, AABB box) {
        return CanFallAtleastHelper.canFallAtleastWithSubLevels(level, box) == null;
    }

    /** Whether a ship keeps the rain off this spot. */
    public static boolean isOverhead(Level level, BlockPos pos) {
        return SubLevelsBlockSkyMixinHelper.checkSkyWithSublevels(level, pos);
    }

    /** Someone who leaves a moving ship keeps its speed for a while. A glider keeps the push forward, but not the sinking. */
    public static void catchFall(Player player) {
        Vector3d fromShip = ((LivingEntityMovementExtension) player).sable$getInheritedVelocity();
        fromShip.y = Math.max(0, fromShip.y);
    }
}
