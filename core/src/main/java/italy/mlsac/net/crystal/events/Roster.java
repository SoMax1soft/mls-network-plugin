// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.events;

import java.util.LinkedHashMap;
import java.util.Map;

public final class Roster {

    public static final int MAX_LIVE = 4096;
    public static final int MAX_FORMER = 1024;

    public static final class Tracked {

        final int id;
        final int entityClass;
        final double x;
        final double y;
        final double z;
        final boolean seeded;
        final Stimulus spawn;
        Stimulus destroy;
        boolean destroyed;

        Tracked(int id, int entityClass, double x, double y, double z, boolean seeded, Stimulus spawn) {
            this.id = id;
            this.entityClass = entityClass;
            this.x = x;
            this.y = y;
            this.z = z;
            this.seeded = seeded;
            this.spawn = spawn;
        }

        public int entityClass() {
            return entityClass;
        }

        public double x() {
            return x;
        }

        public double y() {
            return y;
        }

        public double z() {
            return z;
        }
    }

    private final Map<Integer, Tracked> live = bounded(MAX_LIVE);
    private final Map<Integer, Tracked> former = bounded(MAX_FORMER);

    private static Map<Integer, Tracked> bounded(int max) {
        return new LinkedHashMap<>(64, 0.75f, false) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Integer, Tracked> eldest) {
                return size() > max;
            }
        };
    }

    public void seed(int id, int entityClass, double x, double y, double z) {
        former.remove(id);
        live.put(id, new Tracked(id, entityClass, x, y, z, true, null));
    }

    public void spawn(int id, int entityClass, double x, double y, double z, Stimulus stimulus) {
        former.remove(id);
        live.put(id, new Tracked(id, entityClass, x, y, z, false, stimulus));
    }

    public Tracked destroy(int id, Stimulus stimulus) {
        Tracked entry = live.remove(id);
        if (entry == null) {
            return null;
        }
        entry.destroyed = true;
        entry.destroy = stimulus;
        former.put(id, entry);
        return entry;
    }

    public Tracked find(int id) {
        Tracked entry = live.get(id);
        return entry != null ? entry : former.get(id);
    }

    public boolean isLive(int id) {
        return live.containsKey(id);
    }

    public void clear() {
        for (Tracked entry : live.values()) {
            entry.destroyed = true;
            former.put(entry.id, entry);
        }
        live.clear();
    }

    public int liveCount() {
        return live.size();
    }

    public static int state(Tracked entry, long ackTxn) {
        if (entry == null) {
            return Codes.STATE_NEVER_SEEN;
        }
        if (entry.destroyed) {
            Stimulus d = entry.destroy;
            if (d == null) {
                return Codes.STATE_FORMER;
            }
            return d.probeTxn >= 0 && ackTxn >= d.probeTxn ? Codes.STATE_FORMER : Codes.STATE_DESTROY_SENT;
        }
        if (entry.seeded || entry.spawn == null) {
            return Codes.STATE_LIVE;
        }
        return entry.spawn.probeTxn >= 0 && ackTxn >= entry.spawn.probeTxn ? Codes.STATE_LIVE
                : Codes.STATE_SPAWN_SENT;
    }
}
