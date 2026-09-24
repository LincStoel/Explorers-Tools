package com.worldtraveler.explorerstools.item;

import com.worldtraveler.explorerstools.ModLang;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.registry.ModDataComponents;
import com.worldtraveler.explorerstools.registry.ModItems;
import com.worldtraveler.explorerstools.util.Feedback;
import com.worldtraveler.explorerstools.util.ItemGiving;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/** Used on a nether portal in the Nether: binds one rod to that portal, making a Crying Portal Rod. */
public class PortalRodItem extends Item {

    public PortalRodItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos clicked = context.getClickedPos();
        if (player == null || context.getHand() != InteractionHand.MAIN_HAND || !level.getBlockState(clicked).is(Blocks.NETHER_PORTAL)) {
            return InteractionResult.PASS;
        }
        if (!Feature.PORTAL_RODS.isEnabled()) {
            if (!level.isClientSide) {
                Feedback.disabled(player);
            }
            return InteractionResult.FAIL;
        }
        if (level.dimension() != Level.NETHER) {
            if (!level.isClientSide) {
                Feedback.actionBar(player, ModLang.CANNOT_USE_HERE);
            }
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            // Bind the bottom block of the column, so the warp always lands the player standing in the portal.
            BlockPos bottom = clicked;
            while (level.getBlockState(bottom.below()).is(Blocks.NETHER_PORTAL)) {
                bottom = bottom.below();
            }
            ItemStack bound = new ItemStack(ModItems.CRYING_PORTAL_ROD.get());
            bound.set(ModDataComponents.BOUND_PORTAL.get(), GlobalPos.of(level.dimension(), bottom));
            ItemGiving.convertOne(player, InteractionHand.MAIN_HAND, bound);
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.PORTAL_TRIGGER, SoundSource.PLAYERS, 0.5F, 1.0F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
