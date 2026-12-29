package com.worldtraveler.explorerstools.compat.grapple;

import com.worldtraveler.explorerstools.glider.Gliders;
import com.yyon.grapplinghook.api.GrappleModServerEvents;
import com.yyon.grapplinghook.content.entity.grapplinghook.GrapplinghookEntity;
import com.yyon.grapplinghook.physics.ServerHookEntityTracker;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Grappling Hook Mod: Skybound. Throwing a hook folds the glider, and it can't open again until the hook is back. */
public final class GrappleHooks {

    private GrappleHooks() {
    }

    public static void init() {
        GrappleModServerEvents.HOOK_THROW.register((thrower, hook) -> {
            if (thrower instanceof ServerPlayer player) {
                Gliders.fold(player);
            }
        });
    }

    /** Server only: whether a hook of this player's is in the air or caught on something. */
    public static boolean isOut(Player player) {
        for (GrapplinghookEntity hook : ServerHookEntityTracker.getHooksThrownBy(player)) {
            if (hook != null && hook.isAlive()) {
                return true;
            }
        }
        return false;
    }
}
