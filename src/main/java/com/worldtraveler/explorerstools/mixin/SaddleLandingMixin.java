package com.worldtraveler.explorerstools.mixin;

import com.worldtraveler.explorerstools.event.SaddleLanding;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Runs for each move a player's client reports, just before it can hurt them. A long fall covers several blocks in
 * one move, past the horse and into the ground, so waiting for the player's tick would be too late.
 */
@Mixin(ServerPlayer.class)
public abstract class SaddleLandingMixin {

    @Inject(method = "doCheckFallDamage", at = @At("HEAD"), cancellable = true)
    private void explorerstools$landInSaddle(double movementX, double movementY, double movementZ, boolean onGround, CallbackInfo ci) {
        if (movementY < 0 && SaddleLanding.tryMount((ServerPlayer) (Object) this, movementX, movementY, movementZ)) {
            ci.cancel();
        }
    }
}
