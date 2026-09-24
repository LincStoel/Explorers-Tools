package com.worldtraveler.explorerstools.compat;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;

/**
 * YUNG's Better Nether Fortresses, read without touching any of its classes.
 *
 * <p>YUNG's adds its own fortress in its own structure set and, by default, stops vanilla
 * fortresses generating with a mixin. Vanilla's fortress placement is still registered, so a
 * structure search that includes {@code minecraft:fortress} happily "finds" vanilla fortresses
 * that were never built. When YUNG's disables them, they must be left out of the search.
 */
public final class BetterFortresses {

    public static final String MOD_ID = "betterfortresses";
    private static final String DISABLE_VANILLA_KEY = "Disable Vanilla Nether Fortresses";

    private BetterFortresses() {
    }

    /**
     * True when YUNG's is installed and has vanilla fortresses switched off (its default, and
     * assumed if its config can't be read).
     */
    public static boolean vanillaFortressesDisabled() {
        if (!ModList.get().isLoaded(MOD_ID)) {
            return false;
        }
        for (ModConfig config : ModConfigs.getModConfigs(MOD_ID)) {
            if (config.getLoadedConfig() != null) {
                Boolean value = find(config.getLoadedConfig().config());
                if (value != null) {
                    return value;
                }
            }
        }
        return true;
    }

    /** The setting wherever it sits (it's nested under a section named after the mod). */
    private static Boolean find(UnmodifiableConfig config) {
        for (UnmodifiableConfig.Entry entry : config.entrySet()) {
            Object value = entry.getValue();
            if (DISABLE_VANILLA_KEY.equals(entry.getKey()) && value instanceof Boolean b) {
                return b;
            }
            if (value instanceof UnmodifiableConfig nested) {
                Boolean found = find(nested);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
