package com.worldtraveler.explorerstools.config;

import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.EnumMap;
import java.util.Map;

/**
 * Feature toggles. A COMMON config ({@code config/explorerstools-common.toml}),
 * because it loads at mod construction: recipe and loot-modifier conditions read
 * it while datapacks load, before any server config exists. Changes apply on restart.
 */
public final class CommonConfig {

    public static final ModConfigSpec SPEC;
    private static final Map<Feature, ModConfigSpec.BooleanValue> ENABLED = new EnumMap<>(Feature.class);

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        for (Feature feature : Feature.values()) {
            builder.push(feature.id());
            ENABLED.put(feature, builder
                    .comment(feature.description() + ". Set to false to switch the feature off completely.",
                            "Disabled items stay registered but leave the creative tab and do nothing; their recipes and drops are removed.",
                            "Takes effect on restart.")
                    .gameRestart()
                    .define("enabled", true));
            builder.pop();
        }
        SPEC = builder.build();
    }

    private CommonConfig() {
    }

    /** On a client joined to a server: the server's values (see {@link FeatureSync}). Null otherwise. */
    private static volatile Map<Feature, Boolean> synced;

    /**
     * True when the feature is switched on: the server's setting on a connected client, this side's
     * config otherwise. Before the config has loaded, every feature counts as on (the default).
     */
    public static boolean isEnabled(Feature feature) {
        Map<Feature, Boolean> fromServer = synced;
        if (fromServer != null && fromServer.containsKey(feature)) {
            return fromServer.get(feature);
        }
        return localValue(feature);
    }

    /** This side's own config value, ignoring anything a server sent. */
    public static boolean localValue(Feature feature) {
        return !SPEC.isLoaded() || ENABLED.get(feature).get();
    }

    public static void setSynced(Map<Feature, Boolean> values) {
        synced = Map.copyOf(values);
    }

    public static void clearSynced() {
        synced = null;
    }
}
