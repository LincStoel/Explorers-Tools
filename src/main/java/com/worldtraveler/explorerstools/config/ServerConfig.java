package com.worldtraveler.explorerstools.config;

import com.worldtraveler.explorerstools.compat.ars.ProtectionConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;
import java.util.Locale;

/**
 * Tunables. A SERVER config: NeoForge 21.1 keeps it in
 * {@code config/explorerstools-server.toml}, and a copy in a world's
 * {@code serverconfig/} folder overrides it for that world. Read on the logical server.
 */
public final class ServerConfig {

    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.IntValue SURFACE_WARPER_LANDING_RING;

    public static final ModConfigSpec.IntValue ATTUNEMENT_SEARCH_RADIUS;

    public static final ModConfigSpec.IntValue AFK_COUNTDOWN_TICKS;
    public static final ModConfigSpec.DoubleValue AFK_AUTO_MINUTES;
    public static final ModConfigSpec.BooleanValue AFK_SUPPRESS_SPAWNS;
    public static final ModConfigSpec.BooleanValue AFK_EXCLUDE_FROM_SLEEP;

    public static final ModConfigSpec.DoubleValue TRADER_SETTLE_CHANCE;
    public static final ModConfigSpec.DoubleValue TRADER_REFUSED_BONUS;

    public static final ModConfigSpec.IntValue EVOKER_GLOW_TICKS;
    public static final ModConfigSpec.IntValue EVOKER_GLOW_RADIUS;

    public static final ModConfigSpec.DoubleValue HORSE_TRAMPLE_DAMAGE;
    public static final ModConfigSpec.DoubleValue HORSE_TRAMPLE_KNOCKBACK;

    public static final ModConfigSpec.ConfigValue<List<? extends String>> CAMPFIRE_RESPAWN_DIMENSIONS;

    public static final ModConfigSpec.IntValue VOID_RESCUE_BLOCKS_BELOW;
    public static final ModConfigSpec.EnumValue<DimensionListMode> VOID_RESCUE_LIST_MODE;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> VOID_RESCUE_DIMENSIONS;

    public static final ModConfigSpec.IntValue RETURN_ALTAR_BLOCKS_PER_OFFERING;
    public static final ModConfigSpec.IntValue RETURN_ALTAR_MAX_PRICE;

    public static final ModConfigSpec.IntValue CAIRN_MAX_SPACING;
    public static final ModConfigSpec.IntValue CAIRN_MIN_STONES;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> CAIRN_GAME_MODES;
    public static final ModConfigSpec.BooleanValue CAIRN_ROAD_CROSSINGS;
    public static final ModConfigSpec.IntValue CAIRN_ROAD_CROSSING_MIN_WIDTH;

    public static final ModConfigSpec.IntValue GLIDER_TICKS_PER_DURABILITY;
    public static final ModConfigSpec.DoubleValue GLIDER_RAIN_WEAR;
    public static final ModConfigSpec.DoubleValue GLIDER_HEAT_WEAR;
    public static final ModConfigSpec.BooleanValue GLIDER_LIGHTNING;
    public static final ModConfigSpec.IntValue GLIDER_UPDRAFT_HEIGHT;

    public static final ModConfigSpec.ConfigValue<List<? extends String>> PROTECTED_EFFECTS;
    public static final ModConfigSpec.BooleanValue BLOCK_UNDER_MINING_FATIGUE;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push(Feature.SURFACE_WARPER.id());
        SURFACE_WARPER_LANDING_RING = builder
                .comment("When the column above the player has no safe landing spot (a lava lake, say),",
                        "the Surface Warper also tries columns up to this many blocks out. 0 = the player's own column only.")
                .defineInRange("landingRing", 2, 0, 4);
        builder.pop();

        builder.push(Feature.COMPASS_ATTUNEMENT.id());
        ATTUNEMENT_SEARCH_RADIUS = builder
                .comment("How far an attunement (the Fortress Finder, or a datapack finder) searches, in",
                        "structure-placement grid cells (not blocks). 100 matches /locate.")
                .defineInRange("searchRadius", 100, 1, 100);
        builder.pop();

        builder.push(Feature.AFK.id());
        AFK_COUNTDOWN_TICKS = builder
                .comment("Countdown before /afk takes effect, in ticks. Damage, moving or attacking during it cancels.")
                .defineInRange("countdownTicks", 60, 0, 600);
        AFK_AUTO_MINUTES = builder
                .comment("Put players AFK after this many minutes without moving, looking around or acting. 0 = off.",
                        "An idle player is never put AFK within 10 seconds of taking damage. Automatic AFK ends on any",
                        "activity (looking around, a click, chat); AFK from the command still needs /afk to end.")
                .defineInRange("autoAfkMinutes", 0.0, 0.0, 1440.0);
        AFK_SUPPRESS_SPAWNS = builder
                .comment("No natural mob spawning around a player who is AFK (unless someone active is also nearby).")
                .define("suppressMobSpawning", true);
        AFK_EXCLUDE_FROM_SLEEP = builder
                .comment("AFK players don't count toward the players needed to sleep through the night.")
                .define("excludeFromSleep", true);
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

        builder.push(Feature.HORSE_TRAMPLE.id());
        HORSE_TRAMPLE_DAMAGE = builder
                .comment("Damage an armored horse at full speed deals to a hostile mob it runs over. 1 is half a heart.")
                .defineInRange("damage", 1.0, 0.0, 100.0);
        HORSE_TRAMPLE_KNOCKBACK = builder
                .comment("How hard the mob is pushed away from the horse. An ordinary hit is 0.4.")
                .defineInRange("knockback", 0.15, 0.0, 5.0);
        builder.pop();

        builder.push(Feature.CAMPFIRE_RESPAWN.id());
        CAMPFIRE_RESPAWN_DIMENSIONS = builder
                .comment("Dimensions where using a lit campfire (any block in #minecraft:campfires) with an empty hand sets your respawn point.",
                        "A spawn point set at a campfire stops working if its dimension is later taken off this list.",
                        "A dimension that doesn't exist (the Aether without the Aether mod) is simply never matched.")
                .defineListAllowEmpty("dimensions", List.of("minecraft:overworld", "aether:the_aether"),
                        () -> "minecraft:overworld", ServerConfig::isResourceLocation);
        builder.pop();

        builder.push(Feature.VOID_RESCUE.id());
        VOID_RESCUE_BLOCKS_BELOW = builder
                .comment("Bring a player back to their spawn point once they are this many blocks below the bottom of the world.",
                        "The void itself starts to hurt at 64.")
                .defineInRange("blocksBelowWorld", 6, 1, 64);
        VOID_RESCUE_LIST_MODE = builder
                .comment("WHITELIST: rescue only in the dimensions listed below. BLACKLIST: rescue everywhere except in them.")
                .defineEnum("dimensionListMode", DimensionListMode.WHITELIST);
        VOID_RESCUE_DIMENSIONS = builder
                .comment("The dimensions the mode above applies to.")
                .defineListAllowEmpty("dimensions", List.of("minecraft:overworld"),
                        () -> "minecraft:overworld", ServerConfig::isResourceLocation);
        builder.pop();

        builder.push(Feature.RETURN_ALTAR.id());
        RETURN_ALTAR_BLOCKS_PER_OFFERING = builder
                .comment("A return costs one offering (an item in the explorerstools:return_offering tag) for every this many blocks",
                        "between the altar and where you died.")
                .defineInRange("blocksPerOffering", 64, 1, 100000);
        RETURN_ALTAR_MAX_PRICE = builder
                .comment("The most a return can cost. Returning to another dimension always costs this much.")
                .defineInRange("maxPrice", 32, 1, 2304);
        builder.pop();

        builder.push(Feature.CAIRNS.id());
        CAIRN_MAX_SPACING = builder
                .comment("The furthest apart two linked cairns can be, in blocks. Links already made stay if this is lowered,",
                        "and a link that closes the gap left by a removed cairn can be longer.")
                .defineInRange("maxSpacing", 64, 4, 160);
        CAIRN_MIN_STONES = builder
                .comment("How many stones tall a cairn has to be to join a trail. Once on it, it stays until its last stone is gone.")
                .defineInRange("minStones", 3, 1, 64);
        CAIRN_GAME_MODES = builder
                .comment("The game modes whose players can shape cairns and change trails: survival, creative, adventure.",
                        "Anyone else can still follow a trail. Spectators can never change one.",
                        "Laying and mining stones is up to the game's own rules, as for any block.")
                .defineListAllowEmpty("gameModes", List.of("creative", "survival"), () -> "adventure", ServerConfig::isPlayingMode);
        CAIRN_ROAD_CROSSINGS = builder
                .comment("With RoadWeaver: where a road stops at water and goes on across it, build a cairn on each bank, linked on a",
                        "trail named Crossings. Only in chunks generated from then on.")
                .define("roadCrossings", true);
        CAIRN_ROAD_CROSSING_MIN_WIDTH = builder
                .comment("Leave out crossings narrower than this many blocks, where the road is easy to see across the water.")
                .defineInRange("roadCrossingMinWidth", 24, 16, 1000);
        builder.pop();

        builder.push(Feature.GLIDER.id());
        GLIDER_TICKS_PER_DURABILITY = builder
                .comment("How long a glider flies for each point of its durability, in ticks. It has 200.")
                .defineInRange("ticksPerDurability", 100, 1, 72000);
        GLIDER_RAIN_WEAR = builder
                .comment("How many times faster a glider wears in the rain, unless it is waxed.")
                .defineInRange("rainWear", 3.0, 1.0, 100.0);
        GLIDER_HEAT_WEAR = builder
                .comment("How many times faster a glider wears in the Nether and other dimensions as hot, unless it is fireproof.")
                .defineInRange("netherWear", 5.0, 1.0, 100.0);
        GLIDER_LIGHTNING = builder
                .comment("Lightning strikes players who glide in the rain for more than 10 seconds, unless their glider is lined with copper.")
                .define("lightning", true);
        GLIDER_UPDRAFT_HEIGHT = builder
                .comment("How far up the smoke of a lit campfire, a fire or magma (the explorerstools:updrafts block tag) lifts a glider,",
                        "in blocks. 0 = never.")
                .defineInRange("updraftHeight", 20, 0, 64);
        builder.pop();

        builder.push(Feature.STRUCTURE_SPELL_PROTECTION.id());
        PROTECTED_EFFECTS = builder
                .comment("Ars Nouveau effect glyphs that cannot remove or move blocks inside protected structures:",
                        "the pieces of the structures in the explorerstools:spell_protected structure tag (add more by datapack).",
                        "Only blocks are guarded: Pull on a mob, or an explosion's damage, still works everywhere.")
                .defineListAllowEmpty("protectedEffects", ProtectionConfig.DEFAULT_EFFECTS,
                        () -> "ars_nouveau:glyph_break", ServerConfig::isResourceLocation);
        BLOCK_UNDER_MINING_FATIGUE = builder
                .comment("Also stop those effects touching blocks anywhere while the caster has Mining Fatigue.")
                .define("blockUnderMiningFatigue", false);
        builder.pop();

        SPEC = builder.build();
    }

    private ServerConfig() {
    }

    private static boolean isPlayingMode(Object value) {
        GameType mode = value instanceof String s ? GameType.byName(s.trim().toLowerCase(Locale.ROOT), null) : null;
        return mode != null && mode != GameType.SPECTATOR;
    }

    private static boolean isResourceLocation(Object value) {
        return value instanceof String s && ResourceLocation.tryParse(s) != null;
    }

}
