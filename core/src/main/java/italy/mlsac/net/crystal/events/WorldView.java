// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.events;

import java.util.UUID;

@FunctionalInterface
public interface WorldView {

    BlockShape shape(UUID world, int x, int y, int z);

    record BlockShape(String key, int blockClass, int charges, boolean solid, double[] boxes) {

        public static final double[] FULL = {0, 0, 0, 1, 1, 1};
        public static final double[] NONE = new double[0];
        public static final BlockShape AIR = new BlockShape("air", Codes.BLOCK_AIR, Codes.UNKNOWN, false, NONE);

        public static BlockShape full(String key) {
            return new BlockShape(key, Codes.block(key, true), Codes.UNKNOWN, true, FULL);
        }

        public int boxCount() {
            return boxes == null ? 0 : boxes.length / 6;
        }
    }
}
