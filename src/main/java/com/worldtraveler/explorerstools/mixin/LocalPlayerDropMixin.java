package com.worldtraveler.explorerstools.mixin;

import com.worldtraveler.explorerstools.registry.ModDataComponents;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The client drops an item before the server can refuse, so a picket line in use is refused here as well. */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerDropMixin {

    @Inject(method = "drop(Z)Z", at = @At("HEAD"), cancellable = true)
    private void explorerstools$keepPicketLine(boolean fullStack, CallbackInfoReturnable<Boolean> cir) {
        if (((LocalPlayer) (Object) this).getInventory().getSelected().has(ModDataComponents.PICKET_TIE.get())) {
            cir.setReturnValue(false);
        }
    }
}
