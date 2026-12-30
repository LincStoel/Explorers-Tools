package com.worldtraveler.explorerstools.compat;

import net.neoforged.fml.ModList;

/**
 * Which of the mods the glider works with are here. Kept apart from the classes that use them: merely asking one of those
 * would load it, and it can't load without its mod.
 */
public final class LoadedMods {

    public static final boolean SABLE = ModList.get().isLoaded("sable");
    public static final boolean ACCESSORIES = ModList.get().isLoaded("accessories");
    public static final boolean CURIOS = ModList.get().isLoaded("curios");
    /** Grappling Hook Mod: Skybound. */
    public static final boolean GRAPPLE = ModList.get().isLoaded("grapplemod");
    /** Ziplines Rezipped. */
    public static final boolean ZIPLINE = ModList.get().isLoaded("zipline");
    public static final boolean PUNCHY = ModList.get().isLoaded("punchy");
    public static final boolean PUNCHY_MOVES = ModList.get().isLoaded("punchy_moves");

    private LoadedMods() {
    }
}
