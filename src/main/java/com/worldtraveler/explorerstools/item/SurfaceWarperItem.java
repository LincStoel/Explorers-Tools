package com.worldtraveler.explorerstools.item;

import com.worldtraveler.explorerstools.ModLang;
import com.worldtraveler.explorerstools.advancement.Milestone;
import com.worldtraveler.explorerstools.advancement.MilestoneTrigger;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.config.ServerConfig;
import com.worldtraveler.explorerstools.registry.ModDataMaps;
import com.worldtraveler.explorerstools.registry.ModItems;
import com.worldtraveler.explorerstools.util.Feedback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.util.Optional;

/**
 * A limited-use escape from deep caves to the surface directly overhead. Hold use
 * for three seconds; releasing early or taking damage cancels the charge.
 *
 * <p>The server decides whether a charge starts: the client never starts one on
 * its own, and the server's {@code startUsingItem} reaches it through the synced
 * living-entity flags. So a charge the server rejected never plays on the client.
 */
public class SurfaceWarperItem extends Item {

    /** Used when no datapack sets {@link ModDataMaps#SURFACE_WARPER_USES}. */
    public static final int DEFAULT_USES = 3;
    public static final int CHARGE_TICKS = 60;
    private static final int FAIL_COOLDOWN = 15;
    private static final int CANCEL_COOLDOWN = 20;
    private static final int WARP_COOLDOWN = 20;

    public SurfaceWarperItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResultHolder.pass(stack);
        }
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.consume(stack);
        }
        if (!Feature.SURFACE_WARPER.isEnabled()) {
            Feedback.disabled(player);
            return InteractionResultHolder.fail(stack);
        }
        // A held use key re-sends use every few ticks until the client learns the charge started.
        if (player.isUsingItem() && player.getUseItem() == stack) {
            return InteractionResultHolder.consume(stack);
        }
        if (findLanding(serverLevel, serverPlayer).isEmpty()) {
            player.getCooldowns().addCooldown(this, FAIL_COOLDOWN);
            Feedback.fizzle(level, player);
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return CHARGE_TICKS;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    /** A rising amethyst chime each second, and sparks drifting up around the player. */
    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseDuration) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        int elapsed = CHARGE_TICKS - remainingUseDuration;
        if (elapsed % 20 == 0) {
            float pitch = 0.8F + 0.35F * (elapsed / 20);
            level.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2F, pitch);
        }
        if (elapsed % 2 == 0) {
            var random = entity.getRandom();
            for (int i = 0; i < 1 + elapsed / 20; i++) {
                double angle = random.nextDouble() * Math.PI * 2;
                double radius = 0.6 + random.nextDouble() * 0.4;
                // count 0: the three "spread" values are the particle's velocity.
                serverLevel.sendParticles(ParticleTypes.END_ROD,
                        entity.getX() + Math.cos(angle) * radius, entity.getY() + random.nextDouble() * 0.5,
                        entity.getZ() + Math.sin(angle) * radius, 0, 0.0, 1.0, 0.0, 0.06 + elapsed * 0.002);
            }
        }
    }

    /** Let go early: the charge is lost. */
    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (!level.isClientSide && entity instanceof ServerPlayer player) {
            cancel(player, ModLang.WARP_ABORTED);
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!(level instanceof ServerLevel serverLevel) || !(entity instanceof ServerPlayer player)) {
            return stack;
        }
        // The terrain may have changed during the charge: check again.
        Optional<BlockPos> landing = findLanding(serverLevel, player);
        if (landing.isEmpty()) {
            player.getCooldowns().addCooldown(this, WARP_COOLDOWN);
            Feedback.fizzle(level, player);
            return stack;
        }
        BlockPos to = landing.get();
        double x = to.getX() + 0.5;
        double z = to.getZ() + 0.5;
        player.stopRiding();
        player.teleportTo(x, to.getY(), z);
        player.resetFallDistance();
        Feedback.teleportBurst(serverLevel, x, to.getY(), z);
        MilestoneTrigger.award(player, Milestone.SURFACE_WARP);
        player.getCooldowns().addCooldown(this, WARP_COOLDOWN);
        // Plays the break sound itself on the last use; creative players take no damage.
        stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(player.getUsedItemHand()));
        return stack;
    }

    /**
     * Runs the dimension and cave checks and the landing scan, telling the player why it failed.
     * Empty when the warp can't happen.
     */
    private static Optional<BlockPos> findLanding(ServerLevel level, ServerPlayer player) {
        if (level.dimension() != Level.OVERWORLD) {
            Feedback.actionBar(player, ModLang.WARP_WRONG_DIMENSION);
            return Optional.empty();
        }
        BlockPos feet = player.blockPosition();
        // Sky light spreads sideways, so this one test also rejects cave mouths and standing under a floating island.
        if (level.getBrightness(LightLayer.SKY, feet) > 0) {
            Feedback.actionBar(player, ModLang.WARP_NOT_UNDERGROUND);
            return Optional.empty();
        }
        Optional<BlockPos> landing = LandingScan.find(LandingScan.of(level), feet, level.getMaxBuildHeight(),
                ServerConfig.SURFACE_WARPER_LANDING_RING.get());
        if (landing.isEmpty()) {
            Feedback.actionBar(player, ModLang.WARP_NO_SURFACE);
        }
        return landing;
    }

    private static void cancel(ServerPlayer player, String messageKey) {
        Feedback.actionBar(player, messageKey);
        Feedback.fizzle(player.level(), player);
        player.getCooldowns().addCooldown(ModItems.SURFACE_WARPER.get(), CANCEL_COOLDOWN);
    }

    /** Taking damage mid-charge cancels it, so the warper is no mid-fight escape. */
    public static void onLivingDamage(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.isUsingItem()
                && player.getUseItem().getItem() instanceof SurfaceWarperItem) {
            cancel(player, ModLang.WARP_INTERRUPTED);
            player.stopUsingItem();
        }
    }

    /** The uses come from a data map, so a datapack can change them; every durability check reads this. */
    @Override
    public int getMaxDamage(ItemStack stack) {
        ModDataMaps.WarperUses uses = stack.getItemHolder().getData(ModDataMaps.SURFACE_WARPER_USES);
        return uses != null ? uses.uses() : super.getMaxDamage(stack);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    // Durability is the number of uses, so no Unbreaking or Mending: not enchantable by any route.
    @Override
    public boolean isEnchantable(ItemStack stack) {
        return false;
    }

    @Override
    public boolean isBookEnchantable(ItemStack stack, ItemStack book) {
        return false;
    }

    @Override
    public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
        return false;
    }
}
