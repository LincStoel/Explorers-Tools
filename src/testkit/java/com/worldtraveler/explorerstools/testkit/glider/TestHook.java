package com.worldtraveler.explorerstools.testkit.glider;

import com.yyon.grapplinghook.content.item.type.IGlobalKeyObserver;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Does what the server does when a player presses the throw key: throws the held grappling hook, or takes it back. */
final class TestHook {

    private TestHook() {
    }

    static void press(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (stack.getItem() instanceof IGlobalKeyObserver hook) {
            hook.onCustomKeyDown(stack, player, IGlobalKeyObserver.Keys.THROW_BOTH_HOOKS, true);
        }
    }
}
