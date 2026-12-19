package com.worldtraveler.explorerstools.compat.sable;

import com.worldtraveler.explorerstools.event.CampfireRespawn;
import com.worldtraveler.explorerstools.registry.ModAttachments;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.mixinterface.respawn_point.ServerPlayerRespawnExtension;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.HoldingSubLevel;
import it.unimi.dsi.fastutil.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Campfire spawn points on Sable ships (Create Aeronautics' and others). Sable keeps a spawn point set on a ship as a
 * point on that ship, so it follows the ship, and on respawn hands that point back without asking the block: on its
 * own that would wake the player in the fire, and keep doing so after the fire is put out or broken. This puts the
 * campfire's rules back, whether or not the ship is loaded (see {@link ShipCampfireRecords} for the unloaded case).
 * Only called with Sable loaded, so no Sable class is touched without it.
 */
public final class ShipCampfires {

    private ShipCampfires() {
    }

    /** The ship holding this position, if that ship is loaded with its blocks; otherwise null. */
    private static ServerSubLevel loadedShip(ServerLevel level, BlockPos pos) {
        return Sable.HELPER.getContaining(level, pos) instanceof ServerSubLevel ship && level.isLoaded(pos) ? ship : null;
    }

    /** Called when someone sets their spawn point at a campfire: one on a ship is remembered for when it unloads. */
    public static void onSpawnSet(ServerLevel level, BlockPos pos) {
        if (loadedShip(level, pos) != null) {
            ShipCampfireRecords.get(level).update(level, pos);
        }
    }

    /**
     * Whether the spawn point is a campfire on a ship. With the ship loaded: one standing there now (lit or not), or one
     * the player set it at that has since been broken; a bed or anchor put in its place since is left to Sable. With
     * the ship not loaded: one the player set it at, that explorerstools saw as the ship unloaded.
     */
    public static boolean isShipCampfire(ServerPlayer player, ServerLevel level, BlockPos pos) {
        if (loadedShip(level, pos) == null) {
            return CampfireRespawn.setHere(player, level, pos) && ShipCampfireRecords.get(level).lookup(pos).isPresent();
        }
        BlockState state = level.getBlockState(pos);
        if (state.is(BlockTags.CAMPFIRES)) {
            return true;
        }
        return CampfireRespawn.setHere(player, level, pos) && !state.isBed(level, pos, player)
                && !(state.getBlock() instanceof RespawnAnchorBlock);
    }

    /**
     * Where someone respawning at a campfire on a ship wakes: beside it, or nowhere if it is out, its dimension is off
     * the list, or there is no room beside it. {@code sable} is Sable's own answer, asked only when there is a spawn.
     */
    public static Optional<ServerPlayer.RespawnPosAngle> respawn(ServerPlayer player, ServerLevel level, BlockPos pos,
            Supplier<Optional<ServerPlayer.RespawnPosAngle>> sable) {
        ServerSubLevel ship = loadedShip(level, pos);
        Optional<Vec3> standAt;
        if (ship != null) {
            // Found in the ship's own coordinates, where the campfire's neighbours are.
            standAt = ShipCampfireRecords.standSpot(level, pos);
            ShipCampfireRecords.get(level).update(level, pos);
        } else {
            // The ship is away: the campfire is as it was when the ship unloaded, since nothing can change it meanwhile.
            standAt = ShipCampfireRecords.get(level).lookup(pos).flatMap(stand -> stand);
        }
        if (standAt.isEmpty()) {
            // No spawn, like a broken bed. Sable is not asked, as it would hold the player to the ship. Clearing the
            // spawn point lets Sable drop the point it was keeping; the player loses it either way.
            player.setRespawnPosition(level.dimension(), null, 0.0F, false, false);
            player.removeData(ModAttachments.CAMPFIRE_SPAWN);
            return Optional.empty();
        }
        Optional<ServerPlayer.RespawnPosAngle> found = sable.get();
        if (found.isEmpty()) {
            return found;
        }
        Vec3 local = standAt.get();
        // Sable holds the respawned player at this point on the ship until their game has the ship: out of the fire.
        UUID shipId = null;
        if (player instanceof ServerPlayerRespawnExtension extension) {
            Pair<UUID, Vector3d> freeze = extension.sable$getQueuedFreeze();
            if (freeze != null) {
                freeze.second().set(local.x, local.y, local.z);
                shipId = freeze.first();
            }
        }
        Pose3dc pose = ship != null ? ship.logicalPose() : storedPose(level, shipId);
        if (pose == null) {
            // Sable's answer is the campfire's centre; the hold above moves the player beside it once the ship is in.
            return found;
        }
        Vec3 at = pose.transformPosition(local);
        return Optional.of(new ServerPlayer.RespawnPosAngle(at, yawToward(at, pose.transformPosition(Vec3.atCenterOf(pos)))));
    }

    /** Where an unloaded ship last was, if Sable still has it in memory. */
    private static Pose3dc storedPose(ServerLevel level, UUID shipId) {
        if (shipId == null) {
            return null;
        }
        HoldingSubLevel holding = SubLevelContainer.getContainer(level).getHoldingChunkMap().getHoldingSubLevel(shipId);
        return holding != null ? holding.data().pose() : null;
    }

    /** The yaw that faces from one point toward another, as vanilla turns someone waking beside an anchor. */
    private static float yawToward(Vec3 from, Vec3 to) {
        Vec3 look = to.subtract(from);
        return (float) Mth.wrapDegrees(Mth.atan2(look.z, look.x) * Mth.RAD_TO_DEG - 90.0);
    }
}
