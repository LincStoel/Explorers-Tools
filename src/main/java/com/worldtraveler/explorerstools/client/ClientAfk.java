package com.worldtraveler.explorerstools.client;

import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.afk.AfkClientState;
import com.worldtraveler.explorerstools.config.CommonConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * Client half of the AFK lock: while the local player is AFK, no inventory or
 * container screen opens (survival and creative inventories, chests). Chat, the
 * pause menu, settings and disconnecting stay available.
 */
@EventBusSubscriber(modid = ExplorersTools.MOD_ID, value = Dist.CLIENT)
public final class ClientAfk {

    private ClientAfk() {
    }

    @SubscribeEvent
    public static void onScreenOpening(ScreenEvent.Opening event) {
        var player = Minecraft.getInstance().player;
        if (player != null && event.getNewScreen() instanceof AbstractContainerScreen<?> && AfkClientState.isAfk(player)) {
            event.setCanceled(true);
            AfkClientState.notifyBlocked(player);
        }
    }

    /** Leaving a server: forget its AFK players and its feature toggles. */
    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        AfkClientState.clear();
        CommonConfig.clearSynced();
    }

    @SubscribeEvent
    public static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        AfkClientState.clear();
    }
}
