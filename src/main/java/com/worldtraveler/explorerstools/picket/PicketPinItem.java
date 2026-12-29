package com.worldtraveler.explorerstools.picket;

import com.worldtraveler.explorerstools.advancement.Milestone;
import com.worldtraveler.explorerstools.advancement.MilestoneTrigger;
import com.worldtraveler.explorerstools.config.Feature;
import com.worldtraveler.explorerstools.util.Feedback;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Goes into any full, solid face or the top of a fence post, where leads can be tied to it as to a fence post. */
public class PicketPinItem extends Item {

    public PicketPinItem(Properties properties) {
        super(properties);
    }

    /** On top of a fence post the pin goes in before the fence can take the player's leads. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        return PicketPinEntity.isOnFencePost(context) ? useOn(context) : InteractionResult.PASS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (!Feature.PICKET_LINE.isEnabled()) {
            if (player != null && !level.isClientSide) {
                Feedback.disabled(player);
            }
            return InteractionResult.FAIL;
        }
        if (!PicketPinEntity.canPlace(context)) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            PicketPinEntity pin = PicketPinEntity.at(context);
            level.addFreshEntity(pin);
            pin.playSound(SoundEvents.CHAIN_PLACE);
            context.getItemInHand().consume(1, player);
            if (player instanceof ServerPlayer placer && PicketPinEntity.isOnFencePost(context)) {
                MilestoneTrigger.award(placer, Milestone.PICKET_ON_FENCE);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
