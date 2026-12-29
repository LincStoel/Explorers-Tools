package com.worldtraveler.explorerstools.event;

import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.advancement.Milestone;
import com.worldtraveler.explorerstools.advancement.MilestoneTrigger;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.config.ServerConfig;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Map;
import java.util.WeakHashMap;

/** An armored horse ridden at full speed hurts the hostile mobs it runs over, and nudges them aside. */
public final class HorseTrample {

    /** In the {@code no_knockback} tag, so that the only push is the small one given here. */
    private static final ResourceKey<DamageType> TRAMPLE = ResourceKey.create(Registries.DAMAGE_TYPE, ExplorersTools.id("trample"));

    /** Blocks per tick a ridden horse settles at on open ground, for each point of its movement speed attribute. */
    private static final double TOP_SPEED_PER_ATTRIBUTE = 2.158;
    /** How close to that counts as full speed: a gallop only gets there gradually, and turning costs a little. */
    private static final double FULL_SPEED = 0.9;
    /** How far past the horse's sides it still catches a mob, in blocks. */
    private static final double REACH = 0.2;
    /** Ticks before the same mob can be trampled again, so that one pass is one hit. */
    private static final int COOLDOWN = 20;

    /** The game time each mob was last trampled at. Server thread only. */
    private static final Map<LivingEntity, Long> LAST_TRAMPLED = new WeakHashMap<>();

    private HorseTrample() {
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.getVehicle() instanceof AbstractHorse horse)
                || !Feature.HORSE_TRAMPLE.isEnabled() || horse.getControllingPassenger() != player
                || !horse.isWearingBodyArmor() || !atFullSpeed(player, horse)) {
            return;
        }
        long now = horse.level().getGameTime();
        AABB reach = horse.getBoundingBox().inflate(REACH, 0, REACH);
        for (LivingEntity mob : horse.level().getEntitiesOfClass(LivingEntity.class, reach, mob -> isTarget(mob, player))) {
            Long last = LAST_TRAMPLED.get(mob);
            if (last == null || now - last >= COOLDOWN) {
                trample(player, horse, mob, now);
            }
        }
    }

    /**
     * The rider's client moves the horse, so the server's own velocity for it is zero. The rider's known movement is
     * how far the last of those moves took it: one client tick's worth, whatever the network does to their timing.
     */
    private static boolean atFullSpeed(ServerPlayer player, AbstractHorse horse) {
        double topSpeed = horse.getAttributeValue(Attributes.MOVEMENT_SPEED) * TOP_SPEED_PER_ATTRIBUTE;
        return topSpeed > 0 && player.getKnownMovement().horizontalDistance() >= topSpeed * FULL_SPEED;
    }

    /** Hostile mobs. Endermen, zombified piglins and the like only count once they are after the rider. */
    private static boolean isTarget(LivingEntity mob, ServerPlayer rider) {
        return mob instanceof Enemy && mob.isAlive() && !mob.isPassengerOfSameVehicle(rider) && !rider.isAlliedTo(mob)
                && (!(mob instanceof NeutralMob neutral) || neutral.isAngryAt(rider));
    }

    private static void trample(ServerPlayer player, AbstractHorse horse, LivingEntity mob, long now) {
        // The horse deals it, on the rider's behalf: the rider gets the kill, and the blame.
        DamageSource source = horse.damageSources().source(TRAMPLE, horse, player);
        if (!mob.hurt(source, ServerConfig.HORSE_TRAMPLE_DAMAGE.get().floatValue())) {
            return;
        }
        LAST_TRAMPLED.put(mob, now);
        mob.knockback(ServerConfig.HORSE_TRAMPLE_KNOCKBACK.get(), horse.getX() - mob.getX(), horse.getZ() - mob.getZ());
        MilestoneTrigger.award(player, Milestone.TRAMPLED);
    }
}
