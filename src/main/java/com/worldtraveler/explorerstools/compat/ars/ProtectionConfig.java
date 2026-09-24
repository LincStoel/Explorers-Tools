package com.worldtraveler.explorerstools.compat.ars;

import com.worldtraveler.explorerstools.ExplorersTools;
import com.worldtraveler.explorerstools.config.ServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The parsed {@code structureSpellProtection} lists: which Ars effects are guarded, and
 * which structures' pieces they can't break. Touches no Ars class, so it loads (and is
 * unit-tested) without Ars installed.
 *
 * <p>The lists are parsed once per config load. Structure ids and tags are checked against
 * the registry once they exist (server start, and after every tag reload); an entry that
 * doesn't resolve, because the mod that adds it is missing, is skipped with one warning.
 */
public final class ProtectionConfig {

    /** A parsed {@code protectedStructures} list. {@code invalid} holds entries that aren't ids at all. */
    public record StructureList(Set<ResourceLocation> ids, Set<ResourceLocation> tags, List<String> invalid) {

        public static StructureList parse(List<? extends String> entries) {
            Set<ResourceLocation> ids = new LinkedHashSet<>();
            Set<ResourceLocation> tags = new LinkedHashSet<>();
            List<String> invalid = new java.util.ArrayList<>();
            for (String raw : entries) {
                String entry = raw.trim();
                boolean tag = entry.startsWith("#");
                ResourceLocation id = ResourceLocation.tryParse(tag ? entry.substring(1) : entry);
                if (id == null) {
                    invalid.add(raw);
                } else if (tag) {
                    tags.add(id);
                } else {
                    ids.add(id);
                }
            }
            return new StructureList(Set.copyOf(ids), Set.copyOf(tags), List.copyOf(invalid));
        }
    }

    private static volatile Set<ResourceLocation> effects = Set.of(ResourceLocation.parse("ars_nouveau:glyph_break"),
            ResourceLocation.parse("ars_nouveau:glyph_animate_block"), ResourceLocation.parse("ars_nouveau:glyph_intangible"),
            ResourceLocation.parse("ars_nouveau:glyph_pull"));
    private static volatile StructureList structures = StructureList.parse(List.of());
    private static volatile Predicate<Holder<Structure>> matcher = holder -> false;
    private static volatile boolean resolved;
    /** Entries already warned about, so a /reload doesn't repeat the warning. */
    private static final Set<String> WARNED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private ProtectionConfig() {
    }

    /** Re-reads both lists from the server config. Called on config load and reload. */
    public static void reload() {
        if (!ServerConfig.SPEC.isLoaded()) {
            return;
        }
        Set<ResourceLocation> parsedEffects = new HashSet<>();
        for (String entry : ServerConfig.PROTECTED_EFFECTS.get()) {
            ResourceLocation id = ResourceLocation.tryParse(entry.trim());
            if (id != null) {
                parsedEffects.add(id);
            }
        }
        effects = Set.copyOf(parsedEffects);
        structures = StructureList.parse(ServerConfig.PROTECTED_STRUCTURES.get());
        for (String bad : structures.invalid()) {
            warnOnce("protectedStructures entry '" + bad + "' is not a structure id or #tag; skipping it");
        }
        resolved = false;
    }

    /** Tags were rebound (server start, /reload): resolve again on next use. */
    public static void invalidate() {
        resolved = false;
    }

    public static boolean isProtectedEffect(ResourceLocation effectId) {
        return effects.contains(effectId);
    }

    /** True when {@code pos} lies inside an actual piece of a protected structure (not just its bounding box). */
    public static boolean isProtected(ServerLevel level, BlockPos pos) {
        if (!resolved) {
            resolve(level.registryAccess());
        }
        return level.structureManager().getStructureWithPieceAt(pos, matcher).isValid();
    }

    /** Builds the matcher, warning once for each id or tag that doesn't exist in this game. */
    public static synchronized void resolve(RegistryAccess access) {
        Registry<Structure> registry = access.registryOrThrow(Registries.STRUCTURE);
        StructureList list = structures;
        Set<ResourceLocation> ids = new HashSet<>();
        for (ResourceLocation id : list.ids()) {
            if (registry.containsKey(id)) {
                ids.add(id);
            } else {
                warnOnce("protectedStructures: no structure '" + id + "' (is the mod that adds it installed?); skipping it");
            }
        }
        List<TagKey<Structure>> tags = new java.util.ArrayList<>();
        for (ResourceLocation id : list.tags()) {
            TagKey<Structure> key = TagKey.create(Registries.STRUCTURE, id);
            if (registry.getTag(key).isPresent()) {
                tags.add(key);
            } else {
                warnOnce("protectedStructures: no structure tag '#" + id + "' (is the mod that adds it installed?); skipping it");
            }
        }
        Set<ResourceLocation> finalIds = Set.copyOf(ids);
        List<TagKey<Structure>> finalTags = List.copyOf(tags);
        matcher = holder -> holder.unwrapKey().map(key -> finalIds.contains(key.location())).orElse(false)
                || finalTags.stream().anyMatch(holder::is);
        resolved = true;
    }

    private static void warnOnce(String message) {
        if (WARNED.add(message)) {
            ExplorersTools.LOGGER.warn(message);
        }
    }
}
