package com.worldtraveler.explorerstools;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.Structure;

public final class ModTags {

    /** Blocks that hold a player up but hurt to stand on; the Surface Warper never lands on them. */
    public static final TagKey<Block> UNSAFE_LANDING =
            TagKey.create(Registries.BLOCK, ExplorersTools.id("unsafe_landing"));

    /** What the Fortress Finder points at: the vanilla fortress, plus YUNG's replacement when installed. */
    public static final TagKey<Structure> FORTRESS_FINDER_TARGETS =
            TagKey.create(Registries.STRUCTURE, ExplorersTools.id("fortress_finder_targets"));

    /** Structures whose pieces guarded Ars effects can't break or move (structure spell protection). */
    public static final TagKey<Structure> SPELL_PROTECTED =
            TagKey.create(Registries.STRUCTURE, ExplorersTools.id("spell_protected"));

    private ModTags() {
    }
}
