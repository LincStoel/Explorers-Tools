package com.worldtraveler.explorerstools.mixin;

import com.worldtraveler.explorerstools.registry.ModAttachments;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.item.LeadItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** A click on a fence ties every animal the player leads to it. Not those on picket lines, whose line is still in the player's inventory. */
@Mixin(LeadItem.class)
public abstract class LeadItemMixin {

    @Inject(method = "leashableInArea", at = @At("RETURN"), cancellable = true)
    private static void explorerstools$skipPicketed(CallbackInfoReturnable<List<Leashable>> cir) {
        cir.setReturnValue(cir.getReturnValue().stream()
                .filter(leashable -> !(leashable instanceof Entity entity && entity.hasData(ModAttachments.PICKETED))).toList());
    }
}
