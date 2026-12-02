// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.world;

import italy.mlsac.net.crystal.events.WorldView;
import org.bukkit.ChunkSnapshot;
import org.bukkit.World;

public final class BukkitChunks {

    private BukkitChunks() {
    }

    public static BlockCache.Grab grab(World world, int cx, int cz) {
        try {
            if (world == null || !world.isChunkLoaded(cx, cz)) {
                return null;
            }
            ChunkSnapshot snap = world.getChunkAt(cx, cz).getChunkSnapshot(false, false, false);
            int minY = minHeight(world);
            int maxY = world.getMaxHeight();
            return new BlockCache.Grab(world.getUID(), cx, cz, minY, maxY, new Source(snap));
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    private static int minHeight(World world) {
        try {
            return world.getMinHeight();
        } catch (LinkageError e) {
            return 0;
        }
    }

    private record Source(ChunkSnapshot snap) implements BlockCache.ChunkSource {

        @Override
        public boolean sectionEmpty(int section) {
            try {
                return snap.isSectionEmpty(section);
            } catch (RuntimeException | LinkageError e) {
                return false;
            }
        }

        @Override
        public WorldView.BlockShape shape(int x, int y, int z) {
            try {
                return BlockShapes.of(snap.getBlockData(x & 15, y, z & 15));
            } catch (RuntimeException | LinkageError e) {
                return null;
            }
        }
    }
}
