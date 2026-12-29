package com.worldtraveler.explorerstools.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Each player's own preferences. A CLIENT config ({@code config/explorerstools-client.toml}), never loaded on a
 * dedicated server. Changes apply as soon as the file is saved.
 */
public final class ClientConfig {

    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue SADDLE_LANDING_CAMERA_BOUNCE;
    public static final ModConfigSpec.BooleanValue GLIDER_THIRD_PERSON;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push(Feature.SADDLE_LANDING.id());
        SADDLE_LANDING_CAMERA_BOUNCE = builder
                .comment("The camera dips and bounces when you fall into a saddle. Vanilla's View Bobbing setting being off also stops it.")
                .define("cameraBounce", true);
        builder.pop();

        builder.push(Feature.GLIDER.id());
        GLIDER_THIRD_PERSON = builder
                .comment("Opening a glider in first person moves the camera behind you until you fold it. If false, the camera stays as it is.",
                        "A key in Controls switches this in game (Alt + G by default).")
                .define("thirdPerson", true);
        builder.pop();

        SPEC = builder.build();
    }

    private ClientConfig() {
    }
}
