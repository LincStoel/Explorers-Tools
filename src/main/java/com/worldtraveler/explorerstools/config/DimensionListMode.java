package com.worldtraveler.explorerstools.config;

import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** How a dimension list in the config is read: only the dimensions on it, or every dimension but those. */
public enum DimensionListMode {
    WHITELIST,
    BLACKLIST;

    public boolean allows(List<? extends String> dimensions, ResourceLocation dimension) {
        boolean listed = dimensions.stream().anyMatch(id -> dimension.equals(ResourceLocation.tryParse(id.trim())));
        return listed == (this == WHITELIST);
    }
}
