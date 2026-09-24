package com.worldtraveler.explorerstools.item;

import com.worldtraveler.explorerstools.ModLang;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.registry.ModItems;
import com.worldtraveler.explorerstools.util.Feedback;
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
import net.minecraft.world.level.Level;

/**
 * Hold use (main hand) to infuse 3 experience levels and turn one Mossy Amethyst into a
 * Surface Warper. Like the warper, the server decides whether the charge starts: the level
 * check runs at once, so a player without the levels never wastes a charge.
 */
public class MossyAmethystItem extends Item {

    public static final int INFUSION_LEVELS = 3;
    public static final int CHARGE_TICKS = 40;
    private static final int FAIL_COOLDOWN = 15;
    private static final int CANCEL_COOLDOWN = 10;

    public MossyAmethystItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResultHolder.pass(stack);
        }
        if (level.isClientSide) {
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
        if (!canAfford(player)) {
            refuse(player);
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

    /** A rising chime each second, and enchanting glyphs drawn in toward the player. */
    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseDuration) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        int elapsed = CHARGE_TICKS - remainingUseDuration;
        if (elapsed % 20 == 0) {
            level.playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 0.9F + 0.3F * (elapsed / 20));
        }
        if (elapsed % 2 == 0) {
            serverLevel.sendParticles(ParticleTypes.ENCHANT, entity.getX(), entity.getY() + 1.2, entity.getZ(),
                    2 + elapsed / 10, 0.6, 0.6, 0.6, 0.6);
        }
    }

    /** Let go early: nothing is spent. */
    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (!level.isClientSide && entity instanceof ServerPlayer player) {
            Feedback.actionBar(player, ModLang.INFUSE_ABORTED);
            Feedback.fizzle(level, player);
            player.getCooldowns().addCooldown(this, CANCEL_COOLDOWN);
        }
    }

    /**
     * Charge complete. The returned stack goes back into the hand: a lone Mossy Amethyst
     * becomes the warper; from a larger stack one is used up and the warper goes to the
     * inventory (or the ground, when full).
     */
    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (level.isClientSide || !(entity instanceof ServerPlayer player)) {
            return stack;
        }
        // The levels may have been spent during the charge.
        if (!canAfford(player)) {
            refuse(player);
            return stack;
        }
        if (!player.hasInfiniteMaterials()) {
            player.giveExperienceLevels(-INFUSION_LEVELS);
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1.0F, 1.0F);
        ItemStack warper = new ItemStack(ModItems.SURFACE_WARPER.get());
        if (stack.getCount() <= 1) {
            return warper;
        }
        stack.shrink(1);
        if (!player.getInventory().add(warper)) {
            player.drop(warper, false);
        }
        return stack;
    }

    private static boolean canAfford(Player player) {
        return player.hasInfiniteMaterials() || player.experienceLevel >= INFUSION_LEVELS;
    }

    private void refuse(Player player) {
        Feedback.actionBar(player, ModLang.INFUSE_NEED_LEVELS, INFUSION_LEVELS);
        player.getCooldowns().addCooldown(this, FAIL_COOLDOWN);
        Feedback.fizzle(player.level(), player);
    }
}
