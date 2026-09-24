package com.worldtraveler.explorerstools.testkit.mixin.client;

import com.worldtraveler.explorerstools.testkit.client.ClientProbe;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets the harness render the Shift-gated tooltip without a real key press. */
@Mixin(Screen.class)
public abstract class ScreenMixin {

    @Inject(method = "hasShiftDown", at = @At("HEAD"), cancellable = true)
    private static void ettest$forceShift(CallbackInfoReturnable<Boolean> cir) {
        if (ClientProbe.forceShift) {
            cir.setReturnValue(true);
        }
    }
}
