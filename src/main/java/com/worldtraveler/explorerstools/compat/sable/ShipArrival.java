package com.worldtraveler.explorerstools.compat.sable;

import com.worldtraveler.explorerstools.event.VoidRescue;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.mixinterface.entity.entity_sublevel_collision.EntityMovementExtension;
import dev.ryanhcode.sable.mixinterface.player_freezing.PlayerFreezeExtension;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * The ship someone is respawning on, for bringing their animal aboard. Sable holds a player who respawns on a ship until
 * the ship has loaded, but knows nothing of the animal. {@code anchor} is where the player wakes, in the ship's plot.
 * Only used with Sable loaded.
 */
public record ShipArrival(ServerLevel level, UUID shipId, Vec3 anchor) {

    /** The ship Sable is holding this just-respawned player for, or null if they didn't respawn on one. */
    public static ShipArrival of(ServerPlayer player) {
        if (player instanceof PlayerFreezeExtension frozen && frozen.sable$getFrozenToSubLevel() != null
                && frozen.sable$getFrozenToSubLevelAnchor() != null) {
            var at = frozen.sable$getFrozenToSubLevelAnchor();
            return new ShipArrival(player.serverLevel(), frozen.sable$getFrozenToSubLevel(), new Vec3(at.x(), at.y(), at.z()));
        }
        return null;
    }

    /** Whether Sable is still holding the player, so that they aren't on the deck yet. */
    public static boolean isHeld(ServerPlayer player) {
        return player instanceof PlayerFreezeExtension frozen && frozen.sable$getFrozenToSubLevel() != null;
    }

    public boolean isLoaded() {
        return ship() != null;
    }

    /**
     * The nearest place on the ship with room for the animal, in world coordinates, or null. Searched for in the plot,
     * where the ship's blocks are.
     */
    public Vec3 findSpot(EntityType<?> type, int radius, int height) {
        ServerSubLevel ship = ship();
        if (ship == null) {
            return null;
        }
        for (BlockPos pos : BlockPos.withinManhattan(BlockPos.containing(anchor), radius, height, radius)) {
            // Not past the edge of the plot, where asking for a block would load a chunk that isn't the ship's.
            if (level.isLoaded(pos) && Sable.HELPER.getContaining(level, pos) == ship) {
                Vec3 spot = DismountHelper.findSafeDismountLocation(type, level, pos, true);
                if (spot != null && VoidRescue.isClearOfPlayer(type, spot, anchor)) {
                    return ship.logicalPose().transformPosition(spot);
                }
            }
        }
        return null;
    }

    /** Has the entity move with the ship from the start, as Sable does for the player. */
    public void ride(Entity entity) {
        ServerSubLevel ship = ship();
        if (ship != null && entity instanceof EntityMovementExtension extension) {
            extension.sable$setTrackingSubLevel(ship);
        }
    }

    private ServerSubLevel ship() {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        return container != null && container.getSubLevel(shipId) instanceof ServerSubLevel ship && level.isLoaded(BlockPos.containing(anchor))
                ? ship : null;
    }
}
