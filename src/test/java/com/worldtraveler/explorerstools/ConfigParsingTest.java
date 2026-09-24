package com.worldtraveler.explorerstools;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import com.worldtraveler.explorerstools.compat.ars.ProtectionConfig;
import com.worldtraveler.explorerstools.condition.FeatureEnabledCondition;
import com.worldtraveler.explorerstools.config.Feature;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigParsingTest {

    @Test
    void protectedStructuresSplitIntoIdsAndTags() {
        ProtectionConfig.StructureList list = ProtectionConfig.StructureList.parse(List.of(
                "minecraft:monument", " betterdeserttemples:desert_temple ", "#c:guarded", "Not An Id!"));
        assertEquals(Set.of(ResourceLocation.parse("minecraft:monument"), ResourceLocation.parse("betterdeserttemples:desert_temple")),
                list.ids());
        assertEquals(Set.of(ResourceLocation.parse("c:guarded")), list.tags());
        assertEquals(List.of("Not An Id!"), list.invalid());
    }

    @Test
    void featureConditionReadsKnownFeaturesAndRejectsUnknownOnes() {
        JsonObject known = new JsonObject();
        known.addProperty("feature", "surfaceWarper");
        assertEquals(Feature.SURFACE_WARPER,
                FeatureEnabledCondition.CODEC.codec().parse(JsonOps.INSTANCE, known).getOrThrow().feature());

        JsonObject unknown = new JsonObject();
        unknown.addProperty("feature", "noSuchFeature");
        assertTrue(FeatureEnabledCondition.CODEC.codec().parse(JsonOps.INSTANCE, unknown).isError());
    }

    @Test
    void everyFeatureIdIsUnique() {
        assertEquals(Feature.values().length,
                java.util.Arrays.stream(Feature.values()).map(Feature::id).distinct().count());
    }
}
