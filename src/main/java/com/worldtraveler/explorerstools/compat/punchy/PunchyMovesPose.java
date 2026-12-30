package com.worldtraveler.explorerstools.compat.punchy;

import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.glider.Gliders;
import punchymoves.api.client.AnimationIntent;

/** Punchy Moves animates players in third person. While one is gliding, it leaves them in the glider's own pose. */
public final class PunchyMovesPose {

    private PunchyMovesPose() {
    }

    public static void init() {
        try {
            // Kept for as long as the game runs, so what it returns, for taking it back, isn't needed.
            AnimationIntent.register(player ->
                    Gliders.isGliding(player) ? AnimationIntent.Kind.SPECIAL_ACTION : AnimationIntent.Kind.UNSPECIFIED);
        } catch (LinkageError e) {
            ExplorersTools.LOGGER.warn("This version of Punchy Moves can't be told about gliding, so it will animate gliding players as falling.");
        }
    }
}
