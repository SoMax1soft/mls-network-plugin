// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.features.server.animation;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import italy.mlsac.net.banimation.Point;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class SkyCoverTest {

    private static final int GROUND = 63;

    // The player stands on the block at y 63, so his feet are at y 64.
    private final Point feet = new Point(10.5, 64, -3.5);
    private final Map<Long, Integer> tops = new HashMap<>();
    private final Map<Long, Boolean> unreadable = new HashMap<>();

    private OptionalInt top(int x, int z) {
        long key = key(x, z);
        if (unreadable.containsKey(key)) {
            return OptionalInt.empty();
        }
        return OptionalInt.of(tops.getOrDefault(key, GROUND));
    }

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    private void column(int dx, int dz, int top) {
        tops.put(key(10 + dx, -4 + dz), top);
    }

    private boolean covered(Point at) {
        return SkyCover.covers(at, this::top);
    }

    @Test
    void flatGroundIsOpen() {
        assertFalse(covered(feet));
    }

    @Test
    void aRoofOverTheHeadIsCover() {
        column(0, 0, GROUND + 3);
        assertTrue(covered(feet));
        column(0, 0, GROUND + 60);
        assertTrue(covered(feet), "deep in a cave");
    }

    @Test
    void aCrawlSpaceIsCover() {
        column(0, 0, GROUND + 2);
        assertTrue(covered(feet));
    }

    @Test
    void standingInShallowWaterOrOnASlabIsOpen() {
        column(0, 0, GROUND + 1);
        assertFalse(covered(new Point(10.5, 64, -3.5)), "water at the feet, nothing over the head");
        column(0, 0, GROUND);
        assertFalse(covered(new Point(10.5, 63.5, -3.5)), "on a bottom slab");
        assertFalse(covered(new Point(10.5, 65.2, -3.5)), "in a jump");
    }

    @Test
    void aWallOnOneSideIsOpen() {
        for (int dz = -2; dz <= 2; dz++) {
            column(2, dz, GROUND + 6);
        }
        assertFalse(covered(feet));
    }

    @Test
    void aStreetBetweenTwoWallsIsOpen() {
        for (int dz = -2; dz <= 2; dz++) {
            column(2, dz, GROUND + 6);
            column(-2, dz, GROUND + 6);
        }
        assertFalse(covered(feet));
    }

    @Test
    void aPitAShaftAndARooflessTrapAreCover() {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) == 2) {
                    column(dx, dz, GROUND + 2);
                }
            }
        }
        assertTrue(covered(feet));
    }

    @Test
    void aDeadEndIsCover() {
        for (int d = -2; d <= 2; d++) {
            column(2, d, GROUND + 4);
            column(-2, d, GROUND + 4);
            column(d, 2, GROUND + 4);
        }
        assertTrue(covered(feet));
    }

    @Test
    void aKneeHighRimIsOpen() {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) == 2) {
                    column(dx, dz, GROUND + 1);
                }
            }
        }
        assertFalse(covered(feet), "blocks one high around the player are not walls");
    }

    @Test
    void anUnreadableColumnNeverMakesCover() {
        unreadable.put(key(10, -4), true);
        assertFalse(covered(feet), "the player's own column cannot be read: the animation plays in full");
        unreadable.clear();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) == 2) {
                    column(dx, dz, GROUND + 5);
                }
            }
        }
        unreadable.put(key(12, -4), true);
        unreadable.put(key(8, -4), true);
        assertFalse(covered(feet), "two of eight columns are in another region: six walls are not a pit");
    }

    @Test
    void negativeCoordinatesUseTheBlockThePlayerIsIn() {
        column(0, 0, GROUND + 3);
        assertTrue(covered(new Point(10.01, 64, -3.99)));
        assertFalse(covered(new Point(9.99, 64, -3.99)), "one block to the west the sky is open");
    }
}
