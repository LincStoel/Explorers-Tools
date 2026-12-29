package com.worldtraveler.explorerstools.config;

import java.util.Arrays;
import java.util.Optional;

/**
 * The mod's switchable features. Each one owns a {@code <id>.enabled} key in
 * the COMMON config, which loads at mod construction, so recipe and loot
 * conditions can read it while datapacks load. A change takes effect on restart.
 */
public enum Feature {
    SURFACE_WARPER("surfaceWarper", "Surface Warper and Mossy Amethyst"),
    COMPASS_ATTUNEMENT("compassAttunement", "Compass attunement: the Fortress Finder and any datapack-defined finders"),
    PORTAL_RODS("portalRods", "Portal Rod and Crying Portal Rod"),
    WITHER_SKULL_FRAGMENT("witherSkullFragment", "Wither Skull Fragment item, drop and skull recipe"),
    AFK("afk", "The /afk command"),
    TRADER_CONVERSION("traderConversion", "Wandering trader to villager conversion"),
    EVOKER_GLOW("evokerGlow", "Evokers glow when they summon vexes"),
    HORSE_DEATH_CHEST("horseDeathChest", "Horses, donkeys, llamas and other saddlebag animals leave a chest of their belongings when they die"),
    HORSE_TRAMPLE("horseTrample", "Armored horses at full speed trample hostile mobs"),
    SADDLE_LANDING("saddleLanding", "Falling onto the back of a saddled horse puts you in the saddle"),
    CAMPFIRE_RESPAWN("campfireRespawn", "Lit campfires set your respawn point, in the dimensions the server config lists"),
    VOID_RESCUE("voidRescue", "Players who end up below the world are brought back to their spawn point, with the animal they are riding"),
    RETURN_ALTAR("returnAltar", "Return Altar: an offering takes you back to where you last died"),
    CAIRNS("cairns", "Small Stones, cairns, and the trails a named compass marks between them"),
    GLIDER("glider", "The glider"),
    PICKET_LINE("picketLine", "Picket Pin and Picket Line"),
    STRUCTURE_SPELL_PROTECTION("structureSpellProtection", "Structure spell protection (also needs Ars Nouveau)");

    private final String id;
    private final String description;

    Feature(String id, String description) {
        this.id = id;
        this.description = description;
    }

    /** The config section and the {@code feature} value used by the {@code explorerstools:feature_enabled} condition. */
    public String id() {
        return id;
    }

    public String description() {
        return description;
    }

    public boolean isEnabled() {
        return CommonConfig.isEnabled(this);
    }

    public static Optional<Feature> byId(String id) {
        return Arrays.stream(values()).filter(feature -> feature.id.equals(id)).findFirst();
    }
}
