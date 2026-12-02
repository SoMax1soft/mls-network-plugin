// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.features.server.animation;

import italy.mlsac.net.banimation.Point;
import java.util.OptionalInt;

/**
 * Tells whether a player can be reached from the sky, from the tops of the block columns around him. He is under
 * cover when a block is over his head (cave, tunnel, trap, building, under water, the Nether), or when he stands
 * between walls on nearly every side (pit, shaft, a trap without a roof). A wall on one or two sides (a house, a
 * street, a cliff) is still open ground.
 */
public final class SkyCover {

    /** A column top this far over the feet is over the head, also for a player who crawls or swims. */
    static final double OVERHEAD = 0.9;
    /** A column counts as a wall when its top is at least this many blocks over the block the player stands in. */
    static final int WALL_RISE = 1;
    /** Of the eight columns two blocks away, this many walls make a pit. A street between two walls has six. */
    static final int WALLS_FOR_A_PIT = 7;
    private static final int[][] AROUND = {{2, 0}, {-2, 0}, {0, 2}, {0, -2}, {2, 2}, {2, -2}, {-2, 2}, {-2, -2}};

    /** The Y of the highest block of a column that blocks movement; empty when the column cannot be read here. */
    @FunctionalInterface
    public interface ColumnTops {

        OptionalInt top(int x, int z);
    }

    private SkyCover() {
    }

    public static boolean covers(Point feet, ColumnTops tops) {
        int x = (int) Math.floor(feet.x());
        int z = (int) Math.floor(feet.z());
        OptionalInt own = tops.top(x, z);
        if (own.isEmpty()) {
            return false;
        }
        if (own.getAsInt() > feet.y() + OVERHEAD) {
            return true;
        }
        int standsIn = (int) Math.floor(feet.y() + 1e-6);
        int walls = 0;
        for (int[] step : AROUND) {
            OptionalInt top = tops.top(x + step[0], z + step[1]);
            if (top.isPresent() && top.getAsInt() >= standsIn + WALL_RISE) {
                walls++;
            }
        }
        return walls >= WALLS_FOR_A_PIT;
    }
}
