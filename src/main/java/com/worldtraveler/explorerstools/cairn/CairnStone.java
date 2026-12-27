package com.worldtraveler.explorerstools.cairn;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

/** One stone of a cairn: the block it was chipped from (which colours it), its size, and which way it was laid. */
public record CairnStone(ResourceLocation source, StoneSize size, Direction facing, float roll) {

    /** Every stone is this tall, so four fill a block. */
    public static final int HEIGHT = 4;
    public static final int PER_BLOCK = 16 / HEIGHT;

    public static final Codec<CairnStone> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("source").forGetter(CairnStone::source),
            StoneSize.CODEC.fieldOf("size").forGetter(CairnStone::size),
            Direction.CODEC.fieldOf("facing").forGetter(CairnStone::facing),
            Codec.floatRange(0, 1).fieldOf("roll").forGetter(CairnStone::roll)).apply(instance, CairnStone::new));

    public CairnStone shrunk() {
        return new CairnStone(source, size.smaller(), facing, roll);
    }

    /** Its box in pixels, as the {@code index}th stone of a block. */
    public AABB box(int index) {
        boolean alongX = facing.getAxis() == Direction.Axis.X;
        double halfX = (alongX ? size.depth() : size.width(roll)) / 2.0;
        double halfZ = (alongX ? size.width(roll) : size.depth()) / 2.0;
        return new AABB(8 - halfX, index * HEIGHT, 8 - halfZ, 8 + halfX, (index + 1) * HEIGHT, 8 + halfZ);
    }
}
