package com.worldtraveler.explorerstools.event;

import com.worldtraveler.explorerstools.advancement.Milestone;
import com.worldtraveler.explorerstools.advancement.MilestoneTrigger;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.config.ServerConfig;
import com.worldtraveler.explorerstools.registry.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Offer a wandering trader an emerald block and it may settle down as a villager.
 * A refusal makes it much more willing next time. Every offer costs one block.
 */
public final class TraderConversion {

    private TraderConversion() {
    }

    /**
     * Runs on both sides so the client doesn't open the trade screen. The event fires once
     * per hand; the first hand holding an emerald block claims the click, so the other
     * hand never fires and a player holding two is only charged once.
     */
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof WanderingTrader trader) || !event.getItemStack().is(Items.EMERALD_BLOCK)
                || !Feature.TRADER_CONVERSION.isEnabled()) {
            return;
        }
        boolean client = event.getLevel().isClientSide;
        event.setCancellationResult(InteractionResult.sidedSuccess(client));
        event.setCanceled(true);
        if (client || !trader.isAlive() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Player player = event.getEntity();
        event.getItemStack().consume(1, player);

        boolean refusedBefore = trader.getData(ModAttachments.TRADER_REFUSED);
        double chance = ServerConfig.TRADER_SETTLE_CHANCE.get() + (refusedBefore ? ServerConfig.TRADER_REFUSED_BONUS.get() : 0.0);
        if (trader.getRandom().nextDouble() < chance) {
            settle(level, trader);
            if (trader.isRemoved() && player instanceof ServerPlayer serverPlayer) {
                MilestoneTrigger.award(serverPlayer, Milestone.TRADER_SETTLED);
            }
        } else {
            refuse(level, trader, player);
        }
    }

    private static void refuse(ServerLevel level, WanderingTrader trader, Player player) {
        level.playSound(null, trader.getX(), trader.getY(), trader.getZ(), SoundEvents.WANDERING_TRADER_NO, SoundSource.NEUTRAL, 1.0F, 1.0F);
        trader.setData(ModAttachments.TRADER_REFUSED, true);
        level.sendParticles(ParticleTypes.ANGRY_VILLAGER, trader.getX(), trader.getY() + 2, trader.getZ(), 1, 0.3, 0.5, 0.3, 0.25);
        // The vanilla "no" head-shake, facing the player who asked.
        trader.getLookControl().setLookAt(player, 30.0F, 30.0F);
        trader.setUnhappyCounter(40);
    }

    /**
     * Same steps as vanilla's zombie-villager cure. {@code convertTo} carries the name, its
     * visibility and persistence, and discards the trader. Villager.finalizeSpawn does not pick
     * a biome type for CONVERSION spawns, so the type is set here explicitly.
     */
    private static void settle(ServerLevel level, WanderingTrader trader) {
        Villager villager = trader.convertTo(EntityType.VILLAGER, false);
        if (villager == null) {
            return;
        }
        BlockPos pos = villager.blockPosition();
        villager.setVillagerData(villager.getVillagerData().setType(VillagerType.byBiome(level.getBiome(pos))));
        villager.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.CONVERSION, null);
        EventHooks.onLivingConvert(trader, villager);

        level.playSound(null, villager.getX(), villager.getY(), villager.getZ(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, villager.getX(), villager.getY(), villager.getZ(), 14, 0.0, 0.0, 0.0, 0.03);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, villager.getX(), villager.getY() + 2, villager.getZ(), 10, 0.3, 0.5, 0.3, 0.75);
    }
}
