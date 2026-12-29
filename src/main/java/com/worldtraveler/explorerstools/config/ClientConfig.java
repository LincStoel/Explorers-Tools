package com.worldtraveler.explorerstools.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Each player's own preferences. A CLIENT config ({@code config/explorerstools-client.toml}), never loaded on a
 * dedicated server. Changes apply as soon as the file is saved.
 */
public final class ClientConfig {

    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue SADDLE_LANDING_CAMERA_BOUNCE;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push(Feature.SADDLE_LANDING.id());
        SADDLE_LANDING_CAMERA_BOUNCE = builder
                .comment("The camera dips and bounces when you fall into a saddle. Vanilla's View Bobbing setting being off also stops it.")
                .define("cameraBounce", true);
        builder.pop();

        SPEC = builder.build();
    }

    private ClientConfig() {
    }
}
