package com.worldtraveler.explorerstools.event;

import com.worldtraveler.explorerstools.advancement.Milestone;
import com.worldtraveler.explorerstools.advancement.MilestoneTrigger;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.mixin.AbstractHorseAccessor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A player who falls onto the back of a saddled horse ends up riding it, whoever it belongs to. As when getting on
 * in mid-air with a right click, the fall then hurts neither of them. Crouching falls past it, and gliding flies past.
 */
public final class SaddleLanding {

    private SaddleLanding() {
    }

    /** Called after a downward move, with how far it took the player. Returns whether they are now riding. */
    public static boolean tryMount(ServerPlayer player, double movedX, double movedY, double movedZ) {
        if (!Feature.SADDLE_LANDING.isEnabled() || !player.isAlive() || player.isSpectator() || player.isPassenger()
                || player.isShiftKeyDown() || player.getAbilities().flying || player.isFallFlying() || player.isInWater() || player.onClimbable()) {
            return false;
        }
        Vec3 to = player.position();
        Vec3 from = to.subtract(movedX, movedY, movedZ);
        for (AbstractHorse horse : player.level().getEntitiesOfClass(AbstractHorse.class, new AABB(from, to),
                horse -> canLandOn(horse) && crossesBack(horse.getBoundingBox(), from, to))) {
            // The fall so far doesn't include this move yet.
            float height = player.fallDistance + (float) (from.y - horse.getBoundingBox().maxY);
            ((AbstractHorseAccessor) horse).explorerstools$mount(player);
            // Not if another mod refused it.
            if (player.getVehicle() == horse) {
                player.resetFallDistance();
                PacketDistributor.sendToPlayer(player, new SaddleLandingPayload(height));
                MilestoneTrigger.award(player, Milestone.SADDLE_LANDING);
                return true;
            }
        }
        return false;
    }

    private static boolean canLandOn(AbstractHorse horse) {
        return horse.isAlive() && horse.isSaddled() && !horse.isBaby() && !horse.isVehicle();
    }

    /** Whether the player's feet came down through the top of the horse, rather than past its side. */
    private static boolean crossesBack(AABB horse, Vec3 from, Vec3 to) {
        if (from.y < horse.maxY || to.y > horse.maxY) {
            return false;
        }
        Vec3 at = from.lerp(to, (from.y - horse.maxY) / (from.y - to.y));
        return at.x >= horse.minX && at.x <= horse.maxX && at.z >= horse.minZ && at.z <= horse.maxZ;
    }
}
