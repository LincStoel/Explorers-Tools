package com.worldtraveler.explorerstools.altar;

import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.ModLang;
import com.worldtraveler.explorerstools.ModTags;
import com.worldtraveler.explorerstools.advancement.Milestone;
import com.worldtraveler.explorerstools.advancement.MilestoneTrigger;
import com.worldtraveler.explorerstools.afk.AfkManager;
import com.worldtraveler.explorerstools.compat.sable.ShipPositions;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.config.ServerConfig;
import com.worldtraveler.explorerstools.event.CampfireRespawn;
import com.worldtraveler.explorerstools.registry.ModAttachments;
import com.worldtraveler.explorerstools.util.Feedback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Returning to where you died, by an offering at a Return Altar. The player glows and rises for a few seconds, then is
 * moved. The offering is only taken once the move has happened, so nothing ever has to be given back.
 */
public final class Returns {

    public static final TagKey<Item> OFFERINGS = TagKey.create(Registries.ITEM, ExplorersTools.id("return_offering"));

    /** Under the 80 ticks after which a server without allow-flight kicks a floating player. */
    private static final int RISE_TICKS = 60;
    private static final double RISE_SPEED = 1.0 / RISE_TICKS;
    private static final double LEASH = 4;
    private static final int PROTECTION_TICKS = 200;
    private static final int FOOTING_INTERVAL = 10;
    private static final int NEAR_RADIUS = 4;
    private static final int WIDE_RADIUS = 12;

    private static final ResourceLocation WEIGHTLESS_ID = ExplorersTools.id("return_rise");
    private static final AttributeModifier WEIGHTLESS =
            new AttributeModifier(WEIGHTLESS_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

    private static final class Rising {
        final DeathRecord death;
        final Item offering;
        final int price;
        /** Where they stood. With the altar on a ship, in the ship's own space, so that it moves along. */
        final Vec3 from;
        final ServerLevel level;
        int ticks;

        Rising(DeathRecord death, Item offering, int price, Vec3 from, ServerLevel level) {
            this.death = death;
            this.offering = offering;
            this.price = price;
            this.from = from;
            this.level = level;
        }
    }

    private static final Map<UUID, Rising> RISING = new HashMap<>();

    private Returns() {
    }

    // --- Remembering deaths

    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        stop(player);
        if (!Feature.RETURN_ALTAR.isEnabled()) {
            return;
        }
        GlobalPos at = GlobalPos.of(player.level().dimension(), player.blockPosition());
        Optional<BlockPos> footing = player.getExistingData(ModAttachments.LAST_FOOTING)
                .filter(last -> last.dimension() == at.dimension()).map(GlobalPos::pos);
        player.setData(ModAttachments.LAST_DEATH, new DeathRecord(at, footing));
    }

    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            stop(player);
        }
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !Feature.RETURN_ALTAR.isEnabled()) {
            return;
        }
        Rising rising = RISING.get(player.getUUID());
        if (rising != null) {
            tick(player, rising);
        } else if (player.tickCount % FOOTING_INTERVAL == 0 && player.isAlive() && player.onGround() && !player.isSpectator()
                && standingSpot(player.serverLevel(), player.blockPosition()) != null) {
            player.setData(ModAttachments.LAST_FOOTING, GlobalPos.of(player.level().dimension(), player.blockPosition()));
        }
    }

    // --- The price

    /** What a return from this altar costs the player, or 0 if they have nowhere to return to. */
    public static int quote(ServerPlayer player, BlockPos altar) {
        return Feature.RETURN_ALTAR.isEnabled() ? player.getExistingData(ModAttachments.LAST_DEATH)
                .map(death -> price(player.serverLevel(), altar, death)).orElse(0) : 0;
    }

    private static int price(ServerLevel level, BlockPos altar, DeathRecord death) {
        int max = ServerConfig.RETURN_ALTAR_MAX_PRICE.get();
        if (death.at().dimension() != level.dimension()) {
            return max;
        }
        Vec3 from = CampfireRespawn.SABLE_LOADED ? ShipPositions.inWorld(level, altar) : Vec3.atCenterOf(altar);
        return ReturnPrice.forDistance(from.distanceTo(Vec3.atCenterOf(death.at().pos())), ServerConfig.RETURN_ALTAR_BLOCKS_PER_OFFERING.get(), max);
    }

    private static int count(ServerPlayer player, Item offering) {
        return player.getInventory().countItem(offering);
    }

    // --- Making the offering

    /** An empty hand, or something that isn't an offering. */
    public static void explain(ServerPlayer player, BlockPos altar) {
        if (!Feature.RETURN_ALTAR.isEnabled()) {
            Feedback.disabled(player);
            return;
        }
        int price = quote(player, altar);
        if (price == 0) {
            Feedback.actionBar(player, ModLang.ALTAR_NO_DEATH);
        } else {
            Feedback.actionBar(player, ModLang.ALTAR_PRICE, price);
        }
    }

    public static void offer(ServerPlayer player, BlockPos altar, Item offering) {
        if (RISING.containsKey(player.getUUID())) {
            return;
        }
        int price = quote(player, altar);
        if (price == 0) {
            explain(player, altar);
            return;
        }
        if (!player.hasInfiniteMaterials() && count(player, offering) < price) {
            tooFew(player, offering, price);
            return;
        }
        AfkManager.cancelCountdown(player);
        player.stopRiding();
        Vec3 from = CampfireRespawn.SABLE_LOADED ? ShipPositions.onShipOf(player.level(), altar, player.position()) : player.position();
        RISING.put(player.getUUID(), new Rising(player.getData(ModAttachments.LAST_DEATH), offering, price, from, player.serverLevel()));
        AttributeInstance gravity = player.getAttribute(Attributes.GRAVITY);
        if (gravity != null) {
            gravity.addOrUpdateTransientModifier(WEIGHTLESS);
        }
        player.addEffect(new MobEffectInstance(MobEffects.GLOWING, RISE_TICKS + 10, 0, true, false));
        player.level().playSound(null, altar, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.0F, 1.2F);
    }

    private static void tooFew(ServerPlayer player, Item offering, int price) {
        Feedback.actionBar(player, ModLang.ALTAR_NOT_ENOUGH, price, offering.getDescription(), count(player, offering));
        Feedback.fizzle(player.level(), player);
    }

    private static void tick(ServerPlayer player, Rising rising) {
        // Someone who goes AFK on the way up is held where they are, and would be pulled back here after paying.
        if (AfkManager.isAfk(player) || !player.isAlive() || player.serverLevel() != rising.level
                || player.position().distanceToSqr(leashedTo(rising)) > LEASH * LEASH) {
            stop(player);
            return;
        }
        player.resetFallDistance();
        if (++rising.ticks < RISE_TICKS) {
            // The client moves its own player, so it has to be told; this also holds them over one spot.
            player.connection.send(new ClientboundSetEntityMotionPacket(player.getId(), new Vec3(0, RISE_SPEED, 0)));
            if (rising.ticks % 2 == 0) {
                rising.level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 0.1, player.getZ(),
                        1 + rising.ticks / 15, 0.4, 0.1, 0.4, 0.05); // at the feet, clear of the player's own view
            }
            return;
        }
        stop(player);
        complete(player, rising);
    }

    private static Vec3 leashedTo(Rising rising) {
        return CampfireRespawn.SABLE_LOADED ? ShipPositions.inWorld(rising.level, rising.from) : rising.from;
    }

    /** Ends the rise, however it ended. */
    private static void stop(ServerPlayer player) {
        if (RISING.remove(player.getUUID()) == null) {
            return;
        }
        AttributeInstance gravity = player.getAttribute(Attributes.GRAVITY);
        if (gravity != null) {
            gravity.removeModifier(WEIGHTLESS_ID);
        }
        player.removeEffect(MobEffects.GLOWING);
    }

    private static void complete(ServerPlayer player, Rising rising) {
        // The offering may have been dropped or spent on the way up.
        if (!player.hasInfiniteMaterials() && count(player, rising.offering) < rising.price) {
            tooFew(player, rising.offering, rising.price);
            return;
        }
        ServerLevel level = player.server.getLevel(rising.death.at().dimension());
        Vec3 to = level == null ? null : findLanding(level, rising.death);
        if (to == null) {
            Feedback.actionBar(player, ModLang.ALTAR_NOWHERE_SAFE);
            Feedback.fizzle(player.level(), player);
            return;
        }
        player.teleportTo(level, to.x, to.y, to.z, player.getYRot(), player.getXRot());
        if (player.serverLevel() != level || player.position().distanceToSqr(to) > 1) {
            return; // another mod stopped the move
        }
        if (!player.hasInfiniteMaterials()) {
            take(player, rising.offering, rising.price);
        }
        player.removeData(ModAttachments.LAST_DEATH);
        player.resetFallDistance();
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, PROTECTION_TICKS, 2));
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, PROTECTION_TICKS, 0));
        Feedback.teleportBurst(level, to.x, to.y, to.z);
        MilestoneTrigger.award(player, Milestone.RETURNED);
    }

    private static void take(ServerPlayer player, Item offering, int price) {
        int left = price;
        for (int slot = 0; slot < player.getInventory().getContainerSize() && left > 0; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(offering)) {
                int taken = Math.min(left, stack.getCount());
                stack.shrink(taken);
                left -= taken;
            }
        }
        player.getInventory().setChanged();
    }

    // --- Somewhere to stand

    /** Beside the death if possible, else the last ground the player stood on, else further around the death. Or null. */
    static Vec3 findLanding(ServerLevel level, DeathRecord death) {
        BlockPos at = death.at().pos();
        Vec3 spot = nearestSpot(level, at, NEAR_RADIUS);
        if (spot == null && death.footing().isPresent()) {
            spot = nearestSpot(level, death.footing().get(), NEAR_RADIUS);
        }
        return spot != null ? spot : nearestSpot(level, at, WIDE_RADIUS);
    }

    private static Vec3 nearestSpot(ServerLevel level, BlockPos around, int radius) {
        if (around.getY() < level.getMinBuildHeight() - radius || around.getY() > level.getMaxBuildHeight() + radius) {
            return null;
        }
        for (BlockPos pos : BlockPos.withinManhattan(around, radius, radius, radius)) {
            Vec3 spot = standingSpot(level, pos);
            if (spot != null) {
                return spot;
            }
        }
        return null;
    }

    private static Vec3 standingSpot(ServerLevel level, BlockPos pos) {
        if (!level.getFluidState(pos).isEmpty() || !level.getFluidState(pos.above()).isEmpty()
                || level.getBlockState(pos.below()).is(ModTags.UNSAFE_LANDING)) {
            return null;
        }
        return DismountHelper.findSafeDismountLocation(EntityType.PLAYER, level, pos, true);
    }
}
