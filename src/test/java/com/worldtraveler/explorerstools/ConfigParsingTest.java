package com.worldtraveler.explorerstools;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import com.worldtraveler.explorerstools.attunement.Attunement;
import com.worldtraveler.explorerstools.compat.ars.ProtectionConfig;
import com.worldtraveler.explorerstools.condition.FeatureEnabledCondition;
import com.worldtraveler.explorerstools.config.DimensionListMode;
import com.worldtraveler.explorerstools.config.Feature;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigParsingTest {

    @Test
    void protectedEffectsParseAndSkipJunk() {
        assertEquals(Set.of(ResourceLocation.parse("ars_nouveau:glyph_break"), ResourceLocation.parse("ars_nouveau:glyph_pull")),
                ProtectionConfig.parse(List.of("ars_nouveau:glyph_break", " ars_nouveau:glyph_pull ", "Not An Id!")));
    }

    @Test
    void defaultProtectedEffectsIncludeTheBlockMovers() {
        Set<ResourceLocation> defaults = ProtectionConfig.parse(ProtectionConfig.DEFAULT_EFFECTS);
        for (String glyph : List.of("glyph_break", "glyph_animate_block", "glyph_intangible", "glyph_pull", "glyph_explosion")) {
            assertTrue(defaults.contains(ResourceLocation.fromNamespaceAndPath("ars_nouveau", glyph)), glyph);
        }
    }

    @Test
    void attunementTargetsAreIdsOrTags() {
        Attunement.Target tag = Attunement.Target.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive("#minecraft:village")).getOrThrow();
        assertTrue(tag.tag());
        assertEquals("minecraft:village", tag.id().toString());
        assertEquals("#minecraft:village", tag.toString());
        Attunement.Target id = Attunement.Target.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive("minecraft:bastion_remnant")).getOrThrow();
        assertFalse(id.tag());
        assertTrue(Attunement.Target.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive("Not A Structure!")).isError());
    }

    @Test
    void featureConditionReadsKnownFeaturesAndRejectsUnknownOnes() {
        JsonObject known = new JsonObject();
        known.addProperty("feature", "compassAttunement");
        assertEquals(Feature.COMPASS_ATTUNEMENT,
                FeatureEnabledCondition.CODEC.codec().parse(JsonOps.INSTANCE, known).getOrThrow().feature());

        JsonObject unknown = new JsonObject();
        unknown.addProperty("feature", "fortressFinder");
        assertTrue(FeatureEnabledCondition.CODEC.codec().parse(JsonOps.INSTANCE, unknown).isError());
    }

    @Test
    void dimensionListModes() {
        ResourceLocation overworld = ResourceLocation.parse("minecraft:overworld");
        ResourceLocation end = ResourceLocation.parse("minecraft:the_end");
        List<String> list = List.of(" minecraft:overworld ", "Not An Id!");
        assertTrue(DimensionListMode.WHITELIST.allows(list, overworld));
        assertFalse(DimensionListMode.WHITELIST.allows(list, end));
        assertFalse(DimensionListMode.BLACKLIST.allows(list, overworld));
        assertTrue(DimensionListMode.BLACKLIST.allows(list, end));
        assertFalse(DimensionListMode.WHITELIST.allows(List.of(), overworld));
        assertTrue(DimensionListMode.BLACKLIST.allows(List.of(), overworld));
    }

    @Test
    void everyFeatureIdIsUnique() {
        assertEquals(Feature.values().length,
                java.util.Arrays.stream(Feature.values()).map(Feature::id).distinct().count());
    }
}
