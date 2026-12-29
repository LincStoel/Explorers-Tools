package com.worldtraveler.explorerstools.compat.zipline;

import com.evandev.zipline.duck.ZiplinePlayerDuck;
import net.minecraft.world.entity.player.Player;

/** Ziplines Rezipped. Only the rider's own game knows they are on a cable, so this is for the client. */
public final class Ziplines {

    private Ziplines() {
    }

    public static boolean isRiding(Player player) {
        return ((ZiplinePlayerDuck) player).zipline$isActuallyUsing();
    }
}
