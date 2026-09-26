package com.restoreit.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArenaRegionTest {

    @Test
    void normalisesCornersAndCountsBlocks() {
        ArenaRegion region = new ArenaRegion("world", 9, -51, 9, 0, -60, 0);
        assertEquals(0, region.getMinX());
        assertEquals(-60, region.getMinY());
        assertEquals(-51, region.getMaxY());
        assertEquals(1000, region.getVolume());
        assertEquals("10x10x10", region.getSizeString());
    }

    @Test
    void volumeDoesNotOverflowForHugeRegions() {
        ArenaRegion region = new ArenaRegion("world", 0, -64, 0, 29_999, 319, 29_999);
        assertEquals(30_000L * 384 * 30_000, region.getVolume());
    }

    @Test
    void overlapNeedsSameWorldAndSharedBlock() {
        ArenaRegion a = new ArenaRegion("world", 0, 0, 0, 10, 10, 10);
        assertTrue(a.overlaps(new ArenaRegion("world", 10, 10, 10, 20, 20, 20)));
        assertFalse(a.overlaps(new ArenaRegion("world", 11, 0, 0, 20, 10, 10)));
        assertFalse(a.overlaps(new ArenaRegion("nether", 0, 0, 0, 10, 10, 10)));
    }

    @Test
    void distanceIsZeroInsideAndToNearestFaceOutside() {
        ArenaRegion a = new ArenaRegion("world", 0, 0, 0, 10, 10, 10);
        assertEquals(0.0, a.getDistanceFrom(5, 5, 5));
        assertEquals(5.0, a.getDistanceFrom(15, 5, 5));
    }
}
