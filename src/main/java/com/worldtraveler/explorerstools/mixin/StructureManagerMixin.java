package com.worldtraveler.explorerstools.mixin;

import com.worldtraveler.explorerstools.attunement.LocatedMarks;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets an attunement's search mark only the structure it ends up with. Every other search marks as before. */
@Mixin(StructureManager.class)
public abstract class StructureManagerMixin {

    @Inject(method = "addReference", at = @At("HEAD"), cancellable = true)
    private void explorerstools$holdMark(StructureStart structureStart, CallbackInfo ci) {
        if (LocatedMarks.hold(structureStart)) {
            ci.cancel();
        }
    }
}
