package com.worldtraveler.explorerstools.compat;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Vanilla structures another mod has switched off, read from those mods' configs without
 * touching their classes.
 *
 * <p>YUNG's "Better" mods (and IDAS) add their own version of a vanilla structure and stop the
 * vanilla one generating with a mixin, but leave its placement registered. A structure search
 * that includes the vanilla structure then generates chunk after chunk looking for one that
 * never appears: with the Fortress Finder's radius that stalled the server for minutes. So
 * these are left out of every search.
 */
public final class SuppressedStructures {

    /** A mod's "disable vanilla X" switch, its default, and the vanilla structures it removes. */
    private record Switch(String modId, String configKey, boolean defaultValue, List<ResourceLocation> structures) {
    }

    private static final List<Switch> SWITCHES = List.of(
            new Switch("betterfortresses", "Disable Vanilla Nether Fortresses", true, List.of(vanilla("fortress"))),
            new Switch("betterdeserttemples", "Disable Vanilla Pyramids", true, List.of(vanilla("desert_pyramid"))),
            new Switch("idas", "Disable Vanilla Desert Pyramid", true, List.of(vanilla("desert_pyramid"))),
            new Switch("betterjungletemples", "Disable Vanilla Jungle Temples", true, List.of(vanilla("jungle_pyramid"))),
            new Switch("bettermineshafts", "Disable Vanilla Mineshafts", true,
                    List.of(vanilla("mineshaft"), vanilla("mineshaft_mesa"))),
            new Switch("betteroceanmonuments", "Disable Vanilla Ocean Monuments", true, List.of(vanilla("monument"))),
            new Switch("betterwitchhuts", "Disable Vanilla Witch Huts", true, List.of(vanilla("swamp_hut"))),
            new Switch("integrated_villages", "Disable Vanilla Villages", false, List.of(vanilla("village_plains"),
                    vanilla("village_desert"), vanilla("village_savanna"), vanilla("village_snowy"), vanilla("village_taiga"))));

    private SuppressedStructures() {
    }

    private static ResourceLocation vanilla(String path) {
        return ResourceLocation.withDefaultNamespace(path);
    }

    /** Every vanilla structure currently switched off by an installed mod. */
    public static Set<ResourceLocation> get() {
        Set<ResourceLocation> suppressed = new HashSet<>();
        for (Switch sw : SWITCHES) {
            if (ModList.get().isLoaded(sw.modId()) && read(sw)) {
                suppressed.addAll(sw.structures());
            }
        }
        return suppressed;
    }

    private static boolean read(Switch sw) {
        for (ModConfig config : ModConfigs.getModConfigs(sw.modId())) {
            if (config.getLoadedConfig() != null) {
                Boolean value = find(config.getLoadedConfig().config(), sw.configKey());
                if (value != null) {
                    return value;
                }
            }
        }
        return sw.defaultValue();
    }

    /** The setting wherever it sits (YUNG's nest it under a section named after the mod). */
    private static Boolean find(UnmodifiableConfig config, String key) {
        for (UnmodifiableConfig.Entry entry : config.entrySet()) {
            Object value = entry.getValue();
            if (key.equals(entry.getKey()) && value instanceof Boolean b) {
                return b;
            }
            if (value instanceof UnmodifiableConfig nested) {
                Boolean found = find(nested, key);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
