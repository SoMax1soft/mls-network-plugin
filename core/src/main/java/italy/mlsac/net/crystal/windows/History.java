// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.windows;

import java.util.ArrayList;
import java.util.List;

final class History {

    private final int capacity;
    private final Signal[] signals;
    private final long[] times;
    private final long[] before;
    private long count;

    History(int capacity) {
        this.capacity = capacity;
        this.signals = new Signal[capacity];
        this.times = new long[capacity];
        this.before = new long[capacity * Counts.N];
    }

    long push(Signal s, long time, long[] counts) {
        int slot = (int) (count % capacity);
        signals[slot] = s;
        times[slot] = time;
        System.arraycopy(counts, 0, before, slot * Counts.N, Counts.N);
        return count++;
    }

    long count() {
        return count;
    }

    long oldest() {
        return Math.max(0, count - capacity);
    }

    long latest() {
        return count - 1;
    }

    boolean has(long index) {
        return index >= oldest() && index < count;
    }

    Signal signal(long index) {
        return signals[(int) (index % capacity)];
    }

    long time(long index) {
        return times[(int) (index % capacity)];
    }

    long[] before(long index) {
        long[] out = new long[Counts.N];
        System.arraycopy(before, (int) (index % capacity) * Counts.N, out, 0, Counts.N);
        return out;
    }

    long[] after(long index, long[] current) {
        if (index >= latest()) {
            return current.clone();
        }
        return before(index + 1);
    }

    long firstAtOrAfter(long time) {
        long lo = oldest();
        long hi = count;
        while (lo < hi) {
            long mid = (lo + hi) >>> 1;
            if (time(mid) < time) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    long lastAtOrBefore(long time) {
        long lo = oldest();
        long hi = count;
        while (lo < hi) {
            long mid = (lo + hi) >>> 1;
            if (time(mid) <= time) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo - 1;
    }

    Bound start(long index, long ns) {
        Signal s = signal(index);
        return new Bound(s.seq, ns, s.serverTick, index, before(index));
    }

    Bound end(long index, long ns, long[] current) {
        Signal s = signal(index);
        return new Bound(s.seq, ns, s.serverTick, index, after(index, current));
    }

    List<Signal> range(long from, long to) {
        long a = Math.max(from, oldest());
        long b = Math.min(to, latest());
        List<Signal> out = new ArrayList<>((int) Math.max(0, b - a + 1));
        for (long i = a; i <= b; i++) {
            out.add(signal(i));
        }
        return out;
    }
}
