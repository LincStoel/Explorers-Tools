package com.worldtraveler.explorerstools.cairn;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** The three sizes of a cairn's stone, in pixels. The depth is fixed; the width falls anywhere in a range. */
public enum StoneSize implements StringRepresentable {
    SMALL("small", 4, 4, 8),
    MEDIUM("medium", 8, 8, 12),
    LARGE("large", 12, 12, 14);

    public static final Codec<StoneSize> CODEC = StringRepresentable.fromEnum(StoneSize::values);

    private final String id;
    private final int depth;
    private final int minWidth;
    private final int maxWidth;

    StoneSize(String id, int depth, int minWidth, int maxWidth) {
        this.id = id;
        this.depth = depth;
        this.minWidth = minWidth;
        this.maxWidth = maxWidth;
    }

    /** Along the way the player faced when placing it. */
    public int depth() {
        return depth;
    }

    /** To the player's left and right. {@code roll} (0 to 1) is the stone's own, so it keeps its shape as it shrinks. */
    public int width(float roll) {
        return minWidth + Math.round(roll * (maxWidth - minWidth));
    }

    public boolean canShrink() {
        return this != SMALL;
    }

    public StoneSize smaller() {
        return this == LARGE ? MEDIUM : SMALL;
    }

    public boolean canGrow() {
        return this != LARGE;
    }

    public StoneSize larger() {
        return this == SMALL ? MEDIUM : LARGE;
    }

    @Override
    public String getSerializedName() {
        return id;
    }
}
