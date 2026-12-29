package com.worldtraveler.explorerstools.mixin;

import com.worldtraveler.explorerstools.picket.PicketLines;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** An animal on a picket line gives up that line when its leash ends, not a lead. Every way a leash ends comes through here. */
@Mixin(Leashable.class)
public interface LeashableMixin {

    @ModifyVariable(method = "dropLeash(Lnet/minecraft/world/entity/Entity;ZZ)V", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private static boolean explorerstools$dropPicketLine(boolean dropItem, Entity entity) {
        return PicketLines.onLeashDropped(entity, dropItem);
    }
}
