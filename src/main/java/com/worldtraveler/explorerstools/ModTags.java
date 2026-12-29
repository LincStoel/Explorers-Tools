package com.worldtraveler.explorerstools;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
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

    /** What small stones can be chipped from. */
    public static final TagKey<Item> CAIRN_STONES = TagKey.create(Registries.ITEM, ExplorersTools.id("cairn_stones"));

    /** What a cairn trail passes over in looking for the ground: trees, mostly. */
    public static final TagKey<Block> TRAIL_IGNORES = TagKey.create(Registries.BLOCK, ExplorersTools.id("trail_ignores"));

    /** What sends up smoke that lifts a glider. Only while lit, if it can be put out. */
    public static final TagKey<Block> UPDRAFTS = TagKey.create(Registries.BLOCK, ExplorersTools.id("updrafts"));

    /** Items that still work with both hands on a glider: the ones that take the player off it. */
    public static final TagKey<Item> USABLE_WHILE_GLIDING = TagKey.create(Registries.ITEM, ExplorersTools.id("usable_while_gliding"));

    private ModTags() {
    }
}
