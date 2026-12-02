// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.windows;

final class CycleLog {

    static final int PLACED = 1;
    static final int SPAWNED = 2;
    static final int ATTACKED = 4;
    static final int DESTROYED = 8;
    static final int CHARGED = 16;
    static final int DETONATED = 32;
    static final int CRYSTAL_FULL = PLACED | SPAWNED | ATTACKED | DESTROYED;
    static final int ANCHOR_FULL = PLACED | CHARGED | DETONATED;

    private final int capacity;
    private final long[] seq;
    private final long[] time;
    private final long[] tick;
    private final long[] index;
    private final int[] enemy;
    private final double[] dist;
    private final int[] flags;
    private final long[] before;
    private long count;

    CycleLog(int capacity) {
        this.capacity = capacity;
        this.seq = new long[capacity];
        this.time = new long[capacity];
        this.tick = new long[capacity];
        this.index = new long[capacity];
        this.enemy = new int[capacity];
        this.dist = new double[capacity];
        this.flags = new int[capacity];
        this.before = new long[capacity * Counts.N];
    }

    void reset() {
        count = 0;
    }

    long add(Bound start, int enemyId, double enemyDist, int initialFlags) {
        int slot = (int) (count % capacity);
        seq[slot] = start.seq();
        time[slot] = start.ns();
        tick[slot] = start.tick();
        index[slot] = start.index();
        enemy[slot] = enemyId;
        dist[slot] = enemyDist;
        flags[slot] = initialFlags;
        System.arraycopy(start.counts(), 0, before, slot * Counts.N, Counts.N);
        return ++count;
    }

    long count() {
        return count;
    }

    long oldestNumber() {
        return Math.max(1, count - capacity + 1);
    }

    boolean has(long number) {
        return number >= 1 && number >= oldestNumber() && number <= count;
    }

    private int slot(long number) {
        return (int) ((number - 1) % capacity);
    }

    long time(long number) {
        return time[slot(number)];
    }

    int enemy(long number) {
        return enemy[slot(number)];
    }

    double dist(long number) {
        return dist[slot(number)];
    }

    int flags(long number) {
        return flags[slot(number)];
    }

    boolean mark(long number, int flag, int full) {
        if (!has(number)) {
            return false;
        }
        int s = slot(number);
        int old = flags[s];
        flags[s] = old | flag;
        return (old & full) != full && (flags[s] & full) == full;
    }

    Bound bound(long number) {
        int s = slot(number);
        long[] c = new long[Counts.N];
        System.arraycopy(before, s * Counts.N, c, 0, Counts.N);
        return new Bound(seq[s], time[s], tick[s], index[s], c);
    }
}
