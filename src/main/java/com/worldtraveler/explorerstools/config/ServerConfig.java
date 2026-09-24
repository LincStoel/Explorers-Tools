package com.worldtraveler.explorerstools.config;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

/**
 * Tunables. A SERVER config: NeoForge 21.1 keeps it in
 * {@code config/explorerstools-server.toml}, and a copy in a world's
 * {@code serverconfig/} folder overrides it for that world. Read on the logical server.
 */
public final class ServerConfig {

    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.IntValue SURFACE_WARPER_LANDING_RING;

    public static final ModConfigSpec.IntValue FORTRESS_SEARCH_RADIUS;

    public static final ModConfigSpec.IntValue AFK_COUNTDOWN_TICKS;

    public static final ModConfigSpec.DoubleValue TRADER_SETTLE_CHANCE;
    public static final ModConfigSpec.DoubleValue TRADER_REFUSED_BONUS;

    public static final ModConfigSpec.IntValue EVOKER_GLOW_TICKS;
    public static final ModConfigSpec.IntValue EVOKER_GLOW_RADIUS;

    public static final ModConfigSpec.ConfigValue<List<? extends String>> PROTECTED_EFFECTS;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> PROTECTED_STRUCTURES;
    public static final ModConfigSpec.BooleanValue BLOCK_UNDER_MINING_FATIGUE;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push(Feature.SURFACE_WARPER.id());
        SURFACE_WARPER_LANDING_RING = builder
                .comment("When the column above the player has no safe landing spot (a lava lake, say),",
                        "the Surface Warper also tries columns up to this many blocks out. 0 = the player's own column only.")
                .defineInRange("landingRing", 2, 0, 4);
        builder.pop();

        builder.push(Feature.FORTRESS_FINDER.id());
        FORTRESS_SEARCH_RADIUS = builder
                .comment("Structure search radius, in structure-placement grid cells (not blocks). 100 matches /locate.")
                .defineInRange("searchRadius", 100, 1, 100);
        builder.pop();

        builder.push(Feature.AFK.id());
        AFK_COUNTDOWN_TICKS = builder
                .comment("Countdown before /afk takes effect, in ticks. Damage, moving or attacking during it cancels.")
                .defineInRange("countdownTicks", 60, 0, 600);
        builder.pop();

        builder.push(Feature.TRADER_CONVERSION.id());
        TRADER_SETTLE_CHANCE = builder
                .comment("Chance that a wandering trader offered an emerald block settles down as a villager.")
                .defineInRange("traderSettleChance", 0.05, 0.0, 1.0);
        TRADER_REFUSED_BONUS = builder
                .comment("Added to the chance once the trader has refused an offer.")
                .defineInRange("traderRefusedBonus", 0.35, 0.0, 1.0);
        builder.pop();

        builder.push(Feature.EVOKER_GLOW.id());
        EVOKER_GLOW_TICKS = builder
                .comment("How long an evoker glows after summoning vexes, in ticks. Another summon refreshes it.")
                .defineInRange("evokerGlowTicks", 200, 1, 12000);
        EVOKER_GLOW_RADIUS = builder
                .comment("When a vex has no owner, evokers within this many blocks of it glow.")
                .defineInRange("evokerGlowRadius", 15, 0, 64);
        builder.pop();

        builder.push(Feature.STRUCTURE_SPELL_PROTECTION.id());
        PROTECTED_EFFECTS = builder
                .comment("Ars Nouveau effect glyphs that cannot remove or move blocks inside the protected structures.",
                        "Only casts that hit a block are guarded: Pull on a mob, say, still works everywhere.")
                .defineListAllowEmpty("protectedEffects", List.of("ars_nouveau:glyph_break", "ars_nouveau:glyph_animate_block",
                                "ars_nouveau:glyph_intangible", "ars_nouveau:glyph_pull"),
                        () -> "ars_nouveau:glyph_break", ServerConfig::isResourceLocation);
        PROTECTED_STRUCTURES = builder
                .comment("Structures (ids, or #tags) whose pieces those effects cannot touch.",
                        "Entries that do not resolve (the mod that adds them is missing) are skipped with one log warning.")
                .defineListAllowEmpty("protectedStructures", List.of("minecraft:monument", "betterdeserttemples:desert_temple"),
                        () -> "minecraft:monument", ServerConfig::isIdOrTag);
        BLOCK_UNDER_MINING_FATIGUE = builder
                .comment("Also block those effects (on blocks) anywhere while the caster has Mining Fatigue.")
                .define("blockUnderMiningFatigue", false);
        builder.pop();

        SPEC = builder.build();
    }

    private ServerConfig() {
    }

    private static boolean isResourceLocation(Object value) {
        return value instanceof String s && ResourceLocation.tryParse(s) != null;
    }

    private static boolean isIdOrTag(Object value) {
        return value instanceof String s && ResourceLocation.tryParse(s.startsWith("#") ? s.substring(1) : s) != null;
    }
}
