// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.world;

import italy.mlsac.net.crystal.events.WorldView;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class BlockCache implements WorldView {

    public static final int RADIUS_CHUNKS = 1;
    public static final long REFRESH_NS = 60_000_000_000L;
    public static final long EVICT_NS = 90_000_000_000L;
    public static final int MAX_PENDING_UPDATES = 4096;
    private static final int UNKNOWN_INDEX = 255;

    public interface ChunkSource {

        boolean sectionEmpty(int section);

        BlockShape shape(int x, int y, int z);
    }

    public record Grab(UUID world, int cx, int cz, int minY, int maxY, ChunkSource source) {
    }

    static final class Column {

        static final int MIN = -2048;
        static final int MAX = 2048;
        final int cx;
        final int cz;
        final int minY = MIN;
        final int maxY = MAX;
        final byte[][] data;
        final BlockShape[] palette = new BlockShape[256];
        int paletteSize = 1;
        volatile boolean ready;
        long installedNs;
        volatile long touchedNs;
        final List<long[]> pendingPos = new ArrayList<>();
        final List<BlockShape> pendingShape = new ArrayList<>();

        Column(int cx, int cz) {
            this.cx = cx;
            this.cz = cz;
            this.data = new byte[(MAX - MIN) >> 4][];
            this.palette[0] = BlockShape.AIR;
        }

        int index(BlockShape shape) {
            for (int i = 0; i < paletteSize; i++) {
                if (palette[i] == shape || palette[i].equals(shape)) {
                    return i;
                }
            }
            if (paletteSize >= UNKNOWN_INDEX) {
                return UNKNOWN_INDEX;
            }
            palette[paletteSize] = shape;
            return paletteSize++;
        }

        void set(int x, int y, int z, BlockShape shape) {
            if (y < minY || y >= maxY) {
                return;
            }
            int sec = (y - minY) >> 4;
            byte[] arr = data[sec];
            int idx = shape == null ? UNKNOWN_INDEX : index(shape);
            if (arr == null) {
                if (idx == 0) {
                    return;
                }
                arr = new byte[4096];
                data[sec] = arr;
            }
            arr[(((y - minY) & 15) << 8) | ((z & 15) << 4) | (x & 15)] = (byte) idx;
        }

        BlockShape get(int x, int y, int z) {
            if (y < minY || y >= maxY) {
                return BlockShape.AIR;
            }
            byte[] arr = data[(y - minY) >> 4];
            if (arr == null) {
                return BlockShape.AIR;
            }
            int idx = arr[(((y - minY) & 15) << 8) | ((z & 15) << 4) | (x & 15)] & 0xFF;
            return idx == UNKNOWN_INDEX ? null : palette[idx];
        }
    }

    private final ConcurrentHashMap<UUID, ConcurrentHashMap<Long, Column>> live = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, ConcurrentHashMap<Long, Column>> pending = new ConcurrentHashMap<>();
    private long installs;
    private long updates;
    private long evicted;
    private long installNs;

    static long chunkKey(int cx, int cz) {
        return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
    }

    private static ConcurrentHashMap<Long, Column> map(ConcurrentHashMap<UUID, ConcurrentHashMap<Long, Column>> m,
            UUID world) {
        return m.computeIfAbsent(world, w -> new ConcurrentHashMap<>());
    }

    public long[] plan(UUID world, int pcx, int pcz, long now) {
        if (world == null) {
            return null;
        }
        ConcurrentHashMap<Long, Column> lv = map(live, world);
        ConcurrentHashMap<Long, Column> pd = map(pending, world);
        long staleKey = Long.MIN_VALUE;
        long staleAge = REFRESH_NS;
        int staleX = 0;
        int staleZ = 0;
        for (int dx = -RADIUS_CHUNKS; dx <= RADIUS_CHUNKS; dx++) {
            for (int dz = -RADIUS_CHUNKS; dz <= RADIUS_CHUNKS; dz++) {
                int cx = pcx + dx;
                int cz = pcz + dz;
                long k = chunkKey(cx, cz);
                if (pd.containsKey(k)) {
                    continue;
                }
                Column c = lv.get(k);
                if (c == null) {
                    return new long[] {cx, cz};
                }
                long age = now - c.installedNs;
                if (age >= staleAge) {
                    staleAge = age;
                    staleKey = k;
                    staleX = cx;
                    staleZ = cz;
                }
            }
        }
        return staleKey == Long.MIN_VALUE ? null : new long[] {staleX, staleZ};
    }

    public void begin(UUID world, int cx, int cz) {
        map(pending, world).put(chunkKey(cx, cz), new Column(cx, cz));
    }

    public void abort(UUID world, int cx, int cz) {
        map(pending, world).remove(chunkKey(cx, cz));
    }

    public void install(Grab grab, long now) {
        long t0 = System.nanoTime();
        ConcurrentHashMap<Long, Column> pd = map(pending, grab.world());
        long k = chunkKey(grab.cx(), grab.cz());
        Column col = pd.get(k);
        if (col == null) {
            col = new Column(grab.cx(), grab.cz());
        }
        Map<BlockShape, Integer> local = new IdentityHashMap<>();
        int bx = grab.cx() << 4;
        int bz = grab.cz() << 4;
        ChunkSource src = grab.source();
        synchronized (col) {
            int sections = (grab.maxY() - grab.minY() + 15) >> 4;
            for (int sec = 0; sec < sections; sec++) {
                int y0 = grab.minY() + (sec << 4);
                if (src.sectionEmpty(sec) || y0 < col.minY || y0 + 16 > col.maxY || ((y0 - col.minY) & 15) != 0) {
                    continue;
                }
                byte[] arr = null;
                int target = (y0 - col.minY) >> 4;
                for (int y = 0; y < 16 && y0 + y < grab.maxY(); y++) {
                    for (int z = 0; z < 16; z++) {
                        for (int x = 0; x < 16; x++) {
                            BlockShape shape = src.shape(bx + x, y0 + y, bz + z);
                            int idx;
                            if (shape == null) {
                                idx = UNKNOWN_INDEX;
                            } else if (shape == BlockShape.AIR) {
                                idx = 0;
                            } else {
                                Integer known = local.get(shape);
                                if (known == null) {
                                    known = col.index(shape);
                                    local.put(shape, known);
                                }
                                idx = known;
                            }
                            if (idx != 0) {
                                if (arr == null) {
                                    arr = new byte[4096];
                                    col.data[target] = arr;
                                }
                                arr[(y << 8) | (z << 4) | x] = (byte) idx;
                            }
                        }
                    }
                }
            }
            for (int i = 0; i < col.pendingPos.size(); i++) {
                long[] p = col.pendingPos.get(i);
                col.set((int) p[0], (int) p[1], (int) p[2], col.pendingShape.get(i));
            }
            col.pendingPos.clear();
            col.pendingShape.clear();
            col.installedNs = now;
            col.touchedNs = now;
            col.ready = true;
        }
        map(live, grab.world()).put(k, col);
        pd.remove(k, col);
        synchronized (this) {
            installs++;
            installNs += System.nanoTime() - t0;
        }
    }

    public void update(UUID world, int x, int y, int z, BlockShape shape) {
        if (world == null) {
            return;
        }
        long k = chunkKey(x >> 4, z >> 4);
        ConcurrentHashMap<Long, Column> lv = live.get(world);
        Column c = lv == null ? null : lv.get(k);
        if (c != null) {
            synchronized (c) {
                c.set(x, y, z, shape);
            }
        }
        ConcurrentHashMap<Long, Column> pd = pending.get(world);
        Column p = pd == null ? null : pd.get(k);
        if (p != null) {
            synchronized (p) {
                if (p.ready) {
                    p.set(x, y, z, shape);
                } else if (p.pendingPos.size() < MAX_PENDING_UPDATES) {
                    p.pendingPos.add(new long[] {x, y, z});
                    p.pendingShape.add(shape);
                }
            }
        }
        if (c != null || p != null) {
            synchronized (this) {
                updates++;
            }
        }
    }

    public void touch(UUID world, int pcx, int pcz, long now) {
        ConcurrentHashMap<Long, Column> lv = live.get(world);
        if (lv == null) {
            return;
        }
        for (int dx = -RADIUS_CHUNKS; dx <= RADIUS_CHUNKS; dx++) {
            for (int dz = -RADIUS_CHUNKS; dz <= RADIUS_CHUNKS; dz++) {
                Column c = lv.get(chunkKey(pcx + dx, pcz + dz));
                if (c != null) {
                    c.touchedNs = now;
                }
            }
        }
    }

    public int evict(long now) {
        int n = 0;
        for (ConcurrentHashMap<Long, Column> lv : live.values()) {
            Iterator<Column> it = lv.values().iterator();
            while (it.hasNext()) {
                if (now - it.next().touchedNs > EVICT_NS) {
                    it.remove();
                    n++;
                }
            }
        }
        synchronized (this) {
            evicted += n;
        }
        return n;
    }

    public int columns() {
        int n = 0;
        for (ConcurrentHashMap<Long, Column> lv : live.values()) {
            n += lv.size();
        }
        return n;
    }

    public long bytes() {
        long b = 0;
        for (ConcurrentHashMap<Long, Column> lv : live.values()) {
            for (Column c : lv.values()) {
                b += 256 * 8 + c.data.length * 8L + 64;
                for (byte[] arr : c.data) {
                    if (arr != null) {
                        b += 4096 + 16;
                    }
                }
            }
        }
        return b;
    }

    public synchronized Map<String, Object> stats() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("columns", columns());
        m.put("installs", installs);
        m.put("updates", updates);
        m.put("evicted", evicted);
        m.put("install_ms_avg", installs == 0 ? 0.0 : installNs / 1e6 / installs);
        return m;
    }

    public void clear() {
        live.clear();
        pending.clear();
    }

    @Override
    public BlockShape shape(UUID world, int x, int y, int z) {
        ConcurrentHashMap<Long, Column> lv = world == null ? null : live.get(world);
        Column c = lv == null ? null : lv.get(chunkKey(x >> 4, z >> 4));
        if (c == null || !c.ready) {
            return null;
        }
        return c.get(x, y, z);
    }
}
