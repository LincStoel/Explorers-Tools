package com.worldtraveler.explorerstools;

/**
 * Every translation key the code uses, so {@code LangKeysTest} can check each
 * one has an English value in {@code assets/explorerstools/lang/en_us.json}.
 */
public final class ModLang {

    private static final String MSG = "message." + ExplorersTools.MOD_ID + ".";
    private static final String TIP = "tooltip." + ExplorersTools.MOD_ID + ".";

    public static final String CREATIVE_TAB = "itemGroup." + ExplorersTools.MOD_ID;

    public static final String ITEM_DISABLED = MSG + "item_disabled";

    // Shift hint shared by every usage tooltip.
    public static final String HOLD_SHIFT_CRAFTING = TIP + "hold_shift.crafting";
    public static final String SHIFT_KEY = TIP + "hold_shift.key";

    // Surface Warper and Mossy Amethyst
    public static final String INFUSE_NEED_LEVELS = MSG + "infuse.need_levels";
    public static final String INFUSE_ABORTED = MSG + "infuse.aborted";
    public static final String WARP_WRONG_DIMENSION = MSG + "surface_warper.wrong_dimension";
    public static final String WARP_NOT_UNDERGROUND = MSG + "surface_warper.not_underground";
    public static final String WARP_NO_SURFACE = MSG + "surface_warper.no_surface";
    public static final String WARP_ABORTED = MSG + "surface_warper.aborted";
    public static final String WARP_INTERRUPTED = MSG + "surface_warper.interrupted";
    public static final String TIP_MOSSY_AMETHYST_USAGE = TIP + "mossy_amethyst.usage";
    public static final String TIP_EXPERIENCE = TIP + "experience";
    public static final String TIP_SURFACE_WARPER = TIP + "surface_warper";
    public static final String TIP_SURFACE_WARPER_CRAFTING = TIP + "surface_warper.crafting";

    // Fortress Finder
    public static final String CANNOT_USE_HERE = MSG + "cannot_use_here";
    public static final String FINDER_NEED_COMPASS = MSG + "fortress_finder.need_compass";
    public static final String FINDER_NONE_FOUND = MSG + "fortress_finder.none_found";
    public static final String FINDER_ATTUNED = MSG + "fortress_finder.attuned";
    public static final String FORTRESS_COMPASS_NAME = "item." + ExplorersTools.MOD_ID + ".nether_fortress_compass";
    public static final String TIP_FORTRESS_FINDER_1 = TIP + "fortress_finder.use_in";
    public static final String TIP_FORTRESS_FINDER_NETHER = TIP + "fortress_finder.nether";
    public static final String TIP_FORTRESS_FINDER_COMPASS = TIP + "fortress_finder.compass";
    public static final String TIP_FORTRESS_FINDER_CONSUMED = TIP + "fortress_finder.consumed";

    // Portal rods
    public static final String ROD_DISCONNECTED = MSG + "portal_rod.disconnected";
    public static final String ROD_PORTAL_GONE = MSG + "portal_rod.portal_gone";
    public static final String ROD_TELEPORTING = MSG + "portal_rod.teleporting";
    public static final String TIP_BOUND_TO = TIP + "crying_portal_rod.bound_to";
    public static final String TIP_PORTAL_ROD = TIP + "portal_rod";
    public static final String TIP_PORTAL_ROD_CRAFTING = TIP + "portal_rod.crafting";
    public static final String TIP_CRYING_PORTAL_ROD = TIP + "crying_portal_rod";
    public static final String TIP_CRYING_PORTAL_ROD_CRAFTING = TIP + "crying_portal_rod.crafting";

    // /afk
    public static final String AFK_COUNTDOWN = MSG + "afk.countdown";
    public static final String AFK_CANCELLED = MSG + "afk.cancelled";
    public static final String AFK_NOW = MSG + "afk.now";
    public static final String AFK_NO_LONGER = MSG + "afk.no_longer";
    public static final String AFK_BLOCKED = MSG + "afk.blocked";
    public static final String AFK_PREFIX = MSG + "afk.prefix";
    public static final String AFK_TOGGLED_ON = MSG + "afk.toggled_on";
    public static final String AFK_TOGGLED_OFF = MSG + "afk.toggled_off";

    // Structure spell protection
    public static final String SPELL_FATIGUE = MSG + "spell_protection.fatigue";
    public static final String SPELL_RESISTED = MSG + "spell_protection.resisted";

    private ModLang() {
    }
}
