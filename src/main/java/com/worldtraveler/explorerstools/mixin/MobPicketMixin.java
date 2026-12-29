package com.worldtraveler.explorerstools.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.worldtraveler.explorerstools.picket.PicketLines;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Picket lines tie and untie an animal at the point where leads do: before the animal's own reaction, such as being mounted. */
@Mixin(Mob.class)
public abstract class MobPicketMixin {

    @WrapOperation(method = "interact", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;interact(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;"))
    private InteractionResult explorerstools$picket(Mob mob, Player player, InteractionHand hand, Operation<InteractionResult> original) {
        InteractionResult result = PicketLines.interact(mob, player, hand);
        return result != null ? result : original.call(mob, player, hand);
    }
}
