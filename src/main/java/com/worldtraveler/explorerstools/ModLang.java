package com.worldtraveler.explorerstools;

/**
 * Every translation key the code uses, so {@code LangKeysTest} can check each
 * one has an English value in {@code assets/explorerstools/lang/en_us.json}.
 */
public final class ModLang {

    private static final String MSG = "message." + ExplorersTools.MOD_ID + ".";
    private static final String TIP = "tooltip." + ExplorersTools.MOD_ID + ".";

    public static final String CREATIVE_TAB = "itemGroup." + ExplorersTools.MOD_ID;

    public static final String KEY_CATEGORY = "key.categories." + ExplorersTools.MOD_ID;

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

    // Compass attunement (the Fortress Finder's own texts live in its datapack file)
    public static final String CANNOT_USE_HERE = MSG + "cannot_use_here";
    public static final String FINDER_NEED_COMPASS = MSG + "fortress_finder.need_compass";
    public static final String ATTUNE_NONE_FOUND = MSG + "attune.none_found";
    public static final String ATTUNE_FOUND = MSG + "attune.found";
    public static final String TIP_CONSUMED = TIP + "attune.consumed";
    public static final String TIP_ATTUNED_DISTANCE = TIP + "attuned_compass.distance";
    public static final String TIP_ATTUNED_ELSEWHERE = TIP + "attuned_compass.elsewhere";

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
    public static final String AFK_AUTO = MSG + "afk.auto";
    public static final String AFK_NO_LONGER = MSG + "afk.no_longer";
    public static final String AFK_BLOCKED = MSG + "afk.blocked";
    public static final String AFK_PREFIX = MSG + "afk.prefix";
    public static final String AFK_TOGGLED_ON = MSG + "afk.toggled_on";
    public static final String AFK_TOGGLED_OFF = MSG + "afk.toggled_off";

    // Structure spell protection
    public static final String SPELL_FATIGUE = MSG + "spell_protection.fatigue";
    public static final String SPELL_RESISTED = MSG + "spell_protection.resisted";
    public static final String CAMPFIRE_SPAWN_LOST = MSG + "campfire_respawn.lost";

    // Void rescue
    public static final String VOID_RESCUED = MSG + "void_rescue.rescued";
    public static final String VOID_RESCUE_MOUNT_NAMED = MSG + "void_rescue.mount_elsewhere.named";
    public static final String VOID_RESCUE_MOUNT_UNNAMED = MSG + "void_rescue.mount_elsewhere.unnamed";
    public static final String VOID_RESCUE_MOUNT_IN_OVERWORLD = MSG + "void_rescue.mount_elsewhere.in_overworld";

    // Return Altar
    public static final String ALTAR_NO_DEATH = MSG + "return_altar.no_death";
    public static final String ALTAR_DEMAND = MSG + "return_altar.demand";
    public static final String ALTAR_NOT_ENOUGH = MSG + "return_altar.not_enough";
    public static final String ALTAR_NOWHERE_SAFE = MSG + "return_altar.nowhere_safe";

    // Cairn trails
    public static final String TRAIL_NEED_NAME = MSG + "trail.need_name";
    public static final String TRAIL_FOLLOWING = MSG + "trail.following";
    public static final String TRAIL_COMPASS_TAKEN = MSG + "trail.compass_taken";
    public static final String TRAIL_TOO_SHORT = MSG + "trail.too_short";
    public static final String TRAIL_STARTED = MSG + "trail.started";
    public static final String TRAIL_JOINED = MSG + "trail.joined";
    public static final String TRAIL_JOINED_ALONE = MSG + "trail.joined_alone";
    public static final String TRAIL_SELECTED = MSG + "trail.selected";
    public static final String TRAIL_DESELECTED = MSG + "trail.deselected";
    public static final String TRAIL_LINKED = MSG + "trail.linked";
    public static final String TRAIL_UNLINKED = MSG + "trail.unlinked";
    public static final String TRAIL_TOO_FAR = MSG + "trail.too_far";
    public static final String TRAIL_LEFT = MSG + "trail.left";
    public static final String TRAIL_NOT_ON = MSG + "trail.not_on";
    public static final String TRAIL_NOT_ALLOWED = MSG + "trail.not_allowed";

    // Cairns as travel points, with Via Romana
    public static final String ROAD_NONE_NEAR = MSG + "road.none_near";
    public static final String ROAD_NOT_READY = MSG + "road.not_ready";
    public static final String ROAD_NOT_ALLOWED = MSG + "road.not_allowed";

    // Glider (each upgrade's tooltip line is GliderUpgrade.translationKey)
    public static final String GLIDER_WORN_OUT = MSG + "glider.worn_out";
    public static final String GLIDER_STORM = MSG + "glider.storm";
    public static final String GLIDER_CAMERA_ON = MSG + "glider.camera.on";
    public static final String GLIDER_CAMERA_OFF = MSG + "glider.camera.off";
    public static final String KEY_GLIDER_CAMERA = "key." + ExplorersTools.MOD_ID + ".glider_camera";
    public static final String TIP_GLIDER = TIP + "glider";
    public static final String TIP_GLIDER_CRAFTING = TIP + "glider.crafting";
    public static final String TIP_GLIDER_COPPER = TIP + "glider.copper_lined";
    public static final String TIP_GLIDER_WAXED = TIP + "glider.waxed";
    public static final String TIP_GLIDER_FIREPROOF = TIP + "glider.fireproof";
    public static final String TIP_GLIDER_COPPER_HOW = TIP + "glider.copper_lined.how";
    public static final String TIP_GLIDER_WAXED_HOW = TIP + "glider.waxed.how";
    public static final String TIP_GLIDER_FIREPROOF_HOW = TIP + "glider.fireproof.how";

    // Picket lines
    public static final String PICKET_TOO_FAR = MSG + "picket_line.too_far";
    public static final String PICKET_NO_ROOM = MSG + "picket_line.no_room";
    public static final String PICKET_LINE_TIED = "item." + ExplorersTools.MOD_ID + ".picket_line.tied";
    public static final String TIP_PICKET_PIN = TIP + "picket_pin";
    public static final String TIP_PICKET_LINE = TIP + "picket_line";
    public static final String TIP_PICKET_LINE_TIED = TIP + "picket_line.tied";

    // Advancements (named in data/explorerstools/advancement, listed here so LangKeysTest checks them)
    public static final String ADVANCEMENT_CAMPFIRE_TITLE = "advancement." + ExplorersTools.MOD_ID + ".campfire_respawn.title";
    public static final String ADVANCEMENT_CAMPFIRE_DESCRIPTION = "advancement." + ExplorersTools.MOD_ID + ".campfire_respawn.description";

    // JEI pages
    private static final String JEI = "jei." + ExplorersTools.MOD_ID + ".";
    public static final String JEI_INFUSION = JEI + "infusion";
    public static final String JEI_INFUSION_HOW = JEI + "infusion.how";
    public static final String JEI_INFUSION_COST = JEI + "infusion.cost";
    public static final String JEI_PORTAL_BINDING = JEI + "portal_binding";
    public static final String JEI_PORTAL_BINDING_HOW = JEI + "portal_binding.how";
    public static final String JEI_PORTAL_BINDING_WHERE = JEI + "portal_binding.where";
    public static final String JEI_ATTUNEMENT = JEI + "attunement";
    public static final String JEI_ATTUNEMENT_ANYWHERE = JEI + "attunement.anywhere";
    public static final String JEI_ATTUNEMENT_ONLY_IN = JEI + "attunement.only_in";
    public static final String JEI_ATTUNEMENT_CONSUMED = JEI + "attunement.consumed";
    public static final String JEI_ATTUNEMENT_KEPT = JEI + "attunement.kept";
    public static final String JEI_ATTUNEMENT_TARGETS = JEI + "attunement.targets";

    private ModLang() {
    }
}
