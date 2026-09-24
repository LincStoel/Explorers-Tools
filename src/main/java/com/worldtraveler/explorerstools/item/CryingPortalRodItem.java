package com.worldtraveler.explorerstools.item;

import com.worldtraveler.explorerstools.ModLang;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.registry.ModDataComponents;
import com.worldtraveler.explorerstools.registry.ModItems;
import com.worldtraveler.explorerstools.util.Feedback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/**
 * A one-use way back to a bound nether portal: crouch-use anywhere in the Nether
 * to be dropped into that portal, which then carries the player home as normal.
 */
public class CryingPortalRodItem extends Item {

    public CryingPortalRodItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack rod = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown()) {
            return InteractionResultHolder.pass(rod);
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResultHolder.consume(rod);
        }
        if (!Feature.PORTAL_RODS.isEnabled()) {
            Feedback.disabled(player);
            return InteractionResultHolder.fail(rod);
        }
        GlobalPos bound = rod.get(ModDataComponents.BOUND_PORTAL.get());
        if (level.dimension() != Level.NETHER || (bound != null && bound.dimension() != level.dimension())) {
            Feedback.actionBar(player, ModLang.CANNOT_USE_HERE);
            return InteractionResultHolder.fail(rod);
        }
        if (bound == null) {
            Feedback.actionBar(player, ModLang.ROD_DISCONNECTED);
            return InteractionResultHolder.fail(unbind(player, hand));
        }
        BlockPos portal = bound.pos();
        // Never teleport into whatever replaced a broken portal.
        if (!serverLevel.getBlockState(portal).is(Blocks.NETHER_PORTAL)) {
            Feedback.actionBar(player, ModLang.ROD_PORTAL_GONE);
            return InteractionResultHolder.fail(unbind(player, hand));
        }

        Feedback.actionBar(player, ModLang.ROD_TELEPORTING);
        double x = portal.getX() + 0.5;
        double z = portal.getZ() + 0.5;
        player.stopRiding();
        player.teleportTo(x, portal.getY(), z);
        player.resetFallDistance();
        rod.consume(1, player);
        Feedback.teleportBurst(serverLevel, x, portal.getY(), z);
        return InteractionResultHolder.consume(rod);
    }

    /** Turns the rod back into a plain Portal Rod, so a dead binding isn't a wasted item. */
    private static ItemStack unbind(Player player, InteractionHand hand) {
        ItemStack plain = new ItemStack(ModItems.PORTAL_ROD.get());
        player.setItemInHand(hand, plain);
        return plain;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        GlobalPos bound = stack.get(ModDataComponents.BOUND_PORTAL.get());
        if (bound != null) {
            BlockPos pos = bound.pos();
            tooltip.add(Component.translatable(ModLang.TIP_BOUND_TO, pos.getX(), pos.getY(), pos.getZ())
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}
