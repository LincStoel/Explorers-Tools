package com.worldtraveler.explorerstools.altar;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReturnPriceTest {

    @Test
    void risesWithDistanceUpToTheLimit() {
        assertEquals(1, ReturnPrice.forDistance(0, 64, 32));
        assertEquals(1, ReturnPrice.forDistance(64, 64, 32));
        assertEquals(2, ReturnPrice.forDistance(64.1, 64, 32));
        assertEquals(15, ReturnPrice.forDistance(950, 64, 32));
        assertEquals(32, ReturnPrice.forDistance(1_000_000, 64, 32));
        assertEquals(1, ReturnPrice.forDistance(500, 64, 1));
    }
}
