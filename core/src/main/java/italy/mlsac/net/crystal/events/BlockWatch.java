// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.events;

import java.util.LinkedHashMap;
import java.util.Map;

public final class BlockWatch {

    public static final int MAX = 4096;

    private final Map<Long, Integer> last = new LinkedHashMap<>(256, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, Integer> eldest) {
            return size() > MAX;
        }
    };

    static long pack(int x, int y, int z) {
        return (x & 0x3FFFFFFL) << 38 | (z & 0x3FFFFFFL) << 12 | y & 0xFFFL;
    }

    public int put(int x, int y, int z, int blockClass) {
        Integer previous = last.put(pack(x, y, z), blockClass);
        return previous == null ? -1 : previous;
    }

    public int get(int x, int y, int z) {
        Integer value = last.get(pack(x, y, z));
        return value == null ? -1 : value;
    }

    public void clear() {
        last.clear();
    }

    public int size() {
        return last.size();
    }
}
