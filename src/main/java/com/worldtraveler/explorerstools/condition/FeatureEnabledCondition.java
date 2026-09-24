package com.worldtraveler.explorerstools.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.worldtraveler.explorerstools.config.Feature;
import net.neoforged.neoforge.common.conditions.ICondition;

/**
 * {@code {"type": "explorerstools:feature_enabled", "feature": "surfaceWarper"}}: true while the
 * feature's COMMON-config toggle is on. Attached to every recipe and to the loot modifier.
 */
public record FeatureEnabledCondition(Feature feature) implements ICondition {

    private static final Codec<Feature> FEATURE_CODEC = Codec.STRING.comapFlatMap(
            id -> Feature.byId(id).map(DataResult::success)
                    .orElseGet(() -> DataResult.error(() -> "Unknown explorerstools feature: " + id)),
            Feature::id);

    public static final MapCodec<FeatureEnabledCondition> CODEC =
            FEATURE_CODEC.fieldOf("feature").xmap(FeatureEnabledCondition::new, FeatureEnabledCondition::feature);

    @Override
    public boolean test(IContext context) {
        return feature.isEnabled();
    }

    @Override
    public MapCodec<? extends ICondition> codec() {
        return CODEC;
    }
}
