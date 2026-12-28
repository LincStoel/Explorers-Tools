package com.worldtraveler.explorerstools.cairn;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/** One stone of a cairn: the block it was chipped from (which colours it), its size, and the yaw of the player who laid it, in degrees. */
public record CairnStone(ResourceLocation source, StoneSize size, float yaw, float roll) {

    /** Every stone is this tall, so four fill a block. */
    public static final int HEIGHT = 4;
    public static final int PER_BLOCK = 16 / HEIGHT;

    /** The exact yaw. Stones laid by earlier builds have one of the four directions instead. */
    private static final MapCodec<Float> YAW = Codec.mapEither(Codec.FLOAT.fieldOf("yaw"),
            Direction.CODEC.fieldOf("facing").xmap(Direction::toYRot, yaw -> Direction.fromYRot(yaw))).xmap(Either::unwrap, Either::left);

    public static final Codec<CairnStone> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("source").forGetter(CairnStone::source),
            StoneSize.CODEC.fieldOf("size").forGetter(CairnStone::size),
            YAW.forGetter(CairnStone::yaw),
            Codec.floatRange(0, 1).fieldOf("roll").forGetter(CairnStone::roll)).apply(instance, CairnStone::new));

    public CairnStone {
        yaw = Mth.wrapDegrees(yaw);
    }

    public CairnStone shrunk() {
        return new CairnStone(source, size.smaller(), yaw, roll);
    }

    public CairnStone grown() {
        return new CairnStone(source, size.larger(), yaw, roll);
    }

    /** Its box in pixels as the {@code index}th stone of a block, before it is turned by its yaw about the block's middle. */
    public AABB box(int index) {
        double halfWidth = size.width(roll) / 2.0;
        double halfDepth = size.depth() / 2.0;
        return new AABB(8 - halfWidth, index * HEIGHT, 8 - halfDepth, 8 + halfWidth, (index + 1) * HEIGHT, 8 + halfDepth);
    }

    /** Its shape as the {@code index}th stone of a block. Shapes can't be turned, so this is the turned stone in rows a pixel wide. */
    public VoxelShape shape(int index) {
        VoxelShape shape = Shapes.empty();
        for (int x = 0; x < 16; x++) {
            int[] row = row(x);
            if (row != null) {
                shape = Shapes.or(shape, Shapes.box(x / 16.0, (double) index / PER_BLOCK, row[0] / 16.0,
                        (x + 1) / 16.0, (index + 1.0) / PER_BLOCK, row[1] / 16.0));
            }
        }
        return shape;
    }

    /** From where to where the turned stone reaches along Z, in the row of pixels at {@code x}. Null if it isn't in that row. */
    @Nullable
    int[] row(int x) {
        double fromMiddle = x + 0.5 - 8;
        double cos = Math.cos(Math.toRadians(yaw));
        double sin = Math.sin(Math.toRadians(yaw));
        double[] span = {-8, 8};
        // Inside both pairs of sides: its width runs along (cos, sin), its depth along (-sin, cos).
        if (!clip(span, fromMiddle * cos, sin, size.width(roll) / 2.0) || !clip(span, -fromMiddle * sin, cos, size.depth() / 2.0)) {
            return null;
        }
        int from = (int) Math.round(span[0] + 8);
        int to = (int) Math.round(span[1] + 8);
        return from < to ? new int[]{from, to} : null;
    }

    /** Narrows {@code span} to the z for which {@code start + slope * z} is within {@code half} of 0. False if there are none. */
    private static boolean clip(double[] span, double start, double slope, double half) {
        if (Math.abs(slope) < 1.0E-6) {
            return Math.abs(start) <= half;
        }
        double a = (-half - start) / slope;
        double b = (half - start) / slope;
        span[0] = Math.max(span[0], Math.min(a, b));
        span[1] = Math.min(span[1], Math.max(a, b));
        return span[0] < span[1];
    }
}
