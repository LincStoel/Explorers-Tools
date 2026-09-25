package com.worldtraveler.explorerstools.compat.ars;

import com.worldtraveler.explorerstools.ModTags;
import com.worldtraveler.explorerstools.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What structure spell protection guards: the Ars effects listed in the server config, inside the
 * pieces of structures in the {@code explorerstools:spell_protected} structure tag. Touches no Ars
 * class, so it loads without Ars installed.
 */
public final class ProtectionConfig {

    public static final List<String> DEFAULT_EFFECTS = List.of("ars_nouveau:glyph_break", "ars_nouveau:glyph_animate_block",
            "ars_nouveau:glyph_intangible", "ars_nouveau:glyph_pull", "ars_nouveau:glyph_explosion");

    private static volatile Set<ResourceLocation> effects = parse(DEFAULT_EFFECTS);

    private ProtectionConfig() {
    }

    /** Re-reads the effect list from the server config. Called on config load and reload. */
    public static void reload() {
        if (ServerConfig.SPEC.isLoaded()) {
            effects = parse(ServerConfig.PROTECTED_EFFECTS.get());
        }
    }

    public static Set<ResourceLocation> parse(List<? extends String> entries) {
        Set<ResourceLocation> parsed = new HashSet<>();
        for (String entry : entries) {
            ResourceLocation id = ResourceLocation.tryParse(entry.trim());
            if (id != null) {
                parsed.add(id);
            }
        }
        return Set.copyOf(parsed);
    }

    public static boolean isProtectedEffect(ResourceLocation effectId) {
        return effects.contains(effectId);
    }

    /** True when {@code pos} lies inside an actual piece of a protected structure (not just its bounding box). */
    public static boolean isProtected(ServerLevel level, BlockPos pos) {
        return level.structureManager().getStructureWithPieceAt(pos, ModTags.SPELL_PROTECTED).isValid();
    }
}
