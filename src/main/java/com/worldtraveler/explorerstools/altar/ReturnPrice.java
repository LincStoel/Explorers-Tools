package com.worldtraveler.explorerstools.altar;

/** What a return costs: more the further it is, up to a limit. */
public final class ReturnPrice {

    private ReturnPrice() {
    }

    /** One offering for each {@code blocksPerOffering} blocks or part of them, from 1 to {@code max}. */
    public static int forDistance(double blocks, int blocksPerOffering, int max) {
        return (int) Math.max(1, Math.min(max, Math.ceil(blocks / blocksPerOffering)));
    }
}
