package com.worldtraveler.explorerstools.compat.punchy;

import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.glider.Gliders;
import net.minecraft.client.Minecraft;
import punchy.api.PunchyApi;

/** Punchy! draws first-person arms of its own. While both hands are on the glider's bar, it draws none. */
public final class PunchyHands {

    private PunchyHands() {
    }

    public static void init() {
        try {
            PunchyApi.hideHands(ExplorersTools.MOD_ID, () -> {
                var player = Minecraft.getInstance().player;
                return player != null && Gliders.isGliding(player);
            });
        } catch (LinkageError e) {
            // hideHands came with version 3 of its API.
            ExplorersTools.LOGGER.warn("This version of Punchy! is too old to put its hands away while gliding. Update it to 3.2 or later.");
        }
    }
}
