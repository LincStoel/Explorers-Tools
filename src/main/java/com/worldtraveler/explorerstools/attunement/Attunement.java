package com.worldtraveler.explorerstools.attunement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.worldtraveler.explorerstools.ExplorersTools;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.List;
import java.util.Optional;

/**
 * A datapack-defined compass attunement: using {@code item} with a compass in the off hand points
 * that compass at the nearest of {@code structures}. One JSON file per attunement, in
 * {@code data/<namespace>/explorerstools/attunement/<name>.json}:
 *
 * <pre>{@code
 * {
 *   "item": "explorerstools:fortress_finder",          // what the player uses (main hand)
 *   "structures": "#explorerstools:fortress_finder_targets",  // a #tag, an id, or a list of either
 *   "target_name": "Nether Fortresses",                 // optional: what JEI says it finds
 *   "name": "Nether Fortress Compass",                  // text or a text component
 *   "name_color": "gold",                               // optional: a colour name or "#RRGGBB"
 *   "consume": true,                                    // optional, default true
 *   "skip_located": false,                              // optional: pass over structures already located this way
 *   "dimensions": ["minecraft:the_nether"],             // optional: where it works; empty = anywhere
 *   "description": "...",                               // optional tooltip line for the item
 *   "found_message": "...",                             // optional action-bar texts
 *   "not_found_message": "..."
 * }
 * }</pre>
 *
 * <p>Structures are kept as ids and tag keys (resolved on use), because worldgen registries never
 * reach the client, and this registry is synced there for tooltips and JEI.
 */
public record Attunement(Holder<Item> item, List<Target> structures, Optional<Component> targetName, Component name,
                         Optional<TextColor> nameColor, boolean consume, boolean skipLocated, List<ResourceKey<Level>> dimensions,
                         Optional<Component> description, Optional<Component> foundMessage, Optional<Component> notFoundMessage) {

    public static final ResourceKey<Registry<Attunement>> REGISTRY = ResourceKey.createRegistryKey(ExplorersTools.id("attunement"));

    /** One structure entry: {@code "namespace:id"} or {@code "#namespace:tag"}. */
    public record Target(ResourceLocation id, boolean tag) {

        public static final Codec<Target> CODEC = Codec.STRING.comapFlatMap(Target::parse, Target::toString);

        private static DataResult<Target> parse(String raw) {
            boolean tag = raw.startsWith("#");
            ResourceLocation id = ResourceLocation.tryParse(tag ? raw.substring(1) : raw);
            return id == null ? DataResult.error(() -> "Not a structure id or #tag: " + raw) : DataResult.success(new Target(id, tag));
        }

        public TagKey<Structure> tagKey() {
            return TagKey.create(Registries.STRUCTURE, id);
        }

        public ResourceKey<Structure> key() {
            return ResourceKey.create(Registries.STRUCTURE, id);
        }

        @Override
        public String toString() {
            return (tag ? "#" : "") + id;
        }
    }

    private static final Codec<List<Target>> TARGETS =
            Codec.withAlternative(Target.CODEC.listOf(1, Integer.MAX_VALUE), Target.CODEC, List::of);

    public static final Codec<Attunement> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BuiltInRegistries.ITEM.holderByNameCodec().fieldOf("item").forGetter(Attunement::item),
            TARGETS.fieldOf("structures").forGetter(Attunement::structures),
            ComponentSerialization.CODEC.optionalFieldOf("target_name").forGetter(Attunement::targetName),
            ComponentSerialization.CODEC.fieldOf("name").forGetter(Attunement::name),
            TextColor.CODEC.optionalFieldOf("name_color").forGetter(Attunement::nameColor),
            Codec.BOOL.optionalFieldOf("consume", true).forGetter(Attunement::consume),
            Codec.BOOL.optionalFieldOf("skip_located", false).forGetter(Attunement::skipLocated),
            Level.RESOURCE_KEY_CODEC.listOf().optionalFieldOf("dimensions", List.of()).forGetter(Attunement::dimensions),
            ComponentSerialization.CODEC.optionalFieldOf("description").forGetter(Attunement::description),
            ComponentSerialization.CODEC.optionalFieldOf("found_message").forGetter(Attunement::foundMessage),
            ComponentSerialization.CODEC.optionalFieldOf("not_found_message").forGetter(Attunement::notFoundMessage)
    ).apply(instance, Attunement::new));

    /** True when it may be used in {@code dimension} (an empty whitelist means anywhere). */
    public boolean worksIn(ResourceKey<Level> dimension) {
        return dimensions.isEmpty() || dimensions.contains(dimension);
    }
}
