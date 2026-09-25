package com.worldtraveler.explorerstools.mixin;

import com.worldtraveler.explorerstools.afk.AfkManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.SleepStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * AFK players are left out of the sleep count, the way spectators are: a server doesn't wait for
 * someone parked with /afk before it can skip the night.
 */
@Mixin(SleepStatus.class)
public abstract class SleepStatusMixin {

    @Redirect(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;isSpectator()Z"))
    private boolean explorerstools$afkDoesNotCount(ServerPlayer player) {
        return player.isSpectator() || AfkManager.absentFromSleep(player);
    }
}
