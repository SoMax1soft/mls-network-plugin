// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.grid;

import italy.mlsac.net.crystal.events.Codes;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

public final class TickGrid {

    public static final int DEFAULT_CAPACITY = 8192;
    public static final int MAX_SPAWNS = 2048;
    public static final int MAX_PENDING_SPAWNS = 4096;
    private static final int T = GridSpec.T;
    private static final int C = GridSpec.C;
    private static final int B_CLICK = 1;
    private static final int B_CLOSE = 1 << 1;
    private static final int B_SWAP40 = 1 << 2;
    private static final int B_SWAP_HOT = 1 << 3;
    private static final int B_QUICK = 1 << 4;
    private static final int B_PICKUP = 1 << 5;
    private static final int B_OTHER_CLICK = 1 << 6;
    private static final int B_FSWAP = 1 << 7;
    private static final int B_TO_OFF = 1 << 8;
    private static final int B_BEFORE = 1 << 9;
    private static final int B_NEW = 1 << 10;
    private static final int B_ACTION = 1 << 11;
    private static final int B_OFF_TOTEM = 1 << 12;
    private static final int B_MAIN_TOTEM = 1 << 13;
    private static final int B_CANCEL_DIG = 1 << 14;
    private static final int[] COUNT_BITS = {B_CLICK, B_CLOSE, B_SWAP40, B_SWAP_HOT, B_QUICK, B_PICKUP, B_OTHER_CLICK,
        B_FSWAP, B_TO_OFF, B_BEFORE};
    private static final int[] COUNT_CHANNELS = {GridSpec.INV_CLICK, GridSpec.INV_CLOSE, GridSpec.INV_SWAP40,
        GridSpec.INV_SWAP_HOT, GridSpec.INV_QUICK_MOVE, GridSpec.INV_PICKUP, GridSpec.INV_OTHER_CLICK,
        GridSpec.F_SWAP, GridSpec.TO_OFFHAND, GridSpec.BEFORE_ACK};

    private final int capacity;
    private final GridSix six;
    private final long[] seq;
    private final long[] ct;
    private final int[] mask;
    private final float[] pending;
    private final long[] ctxSeq;
    private final float[] ang;
    private final float[] snap;
    private final float[] wall;
    private final boolean[] hidden;
    private final float[] react;
    private final boolean[] hasReact;
    private final int[] tbits;
    private final float[] closeGap;
    private final float[] clickGap;
    private final float[] sessionAge;
    private final long[] ackSeq;
    private final long[] ackCt;
    private long acks;
    private int popUnbound;
    private ArrayDeque<Long> popBound = new ArrayDeque<>();
    private long lastActionNs = Long.MIN_VALUE;
    private long sessionStartNs = Long.MIN_VALUE;
    private long count;
    private long evictedSeq = Long.MIN_VALUE;
    private boolean prevStim;
    private String prevType;
    private long prevCt = Long.MIN_VALUE;
    private final Map<Integer, Spawn> spawns = new LinkedHashMap<>(64, 0.75f, false) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Integer, Spawn> eldest) {
            return size() > MAX_SPAWNS;
        }
    };
    private ArrayDeque<Spawn> unbound = new ArrayDeque<>();
    private ArrayDeque<Spawn> bound = new ArrayDeque<>();
    private long rows;
    private long collapsed;
    private long contexts;
    private long contextMissed;
    private long builds;
    private long clippedBuilds;
    private long sixFallbacks;
    private long outOfOrder;
    private long lastSeq = Long.MIN_VALUE;

    public TickGrid() {
        this(DEFAULT_CAPACITY);
    }

    public TickGrid(int capacity) {
        this(capacity, false);
    }

    public TickGrid(int capacity, boolean six) {
        this.capacity = Math.max(256, capacity);
        this.six = six ? new GridSix(this.capacity) : null;
        this.seq = new long[this.capacity];
        this.ct = new long[this.capacity];
        this.mask = new int[this.capacity];
        this.pending = new float[this.capacity];
        this.ctxSeq = new long[this.capacity];
        this.ang = new float[this.capacity];
        this.snap = new float[this.capacity];
        this.wall = new float[this.capacity];
        this.hidden = new boolean[this.capacity];
        this.react = new float[this.capacity];
        this.hasReact = new boolean[this.capacity];
        this.tbits = new int[this.capacity];
        this.closeGap = new float[this.capacity];
        this.clickGap = new float[this.capacity];
        this.sessionAge = new float[this.capacity];
        this.ackSeq = new long[this.capacity];
        this.ackCt = new long[this.capacity];
    }

    public void accept(GridRow r) {
        if (r == null) {
            return;
        }
        rows++;
        switch (r.role) {
            case EVENT -> event(r);
            case CONTEXT -> context(r);
            case PING -> ping(r);
            case PONG -> pong(r);
            default -> {
            }
        }
    }

    private void event(GridRow r) {
        boolean same = r.stimulus && prevStim && r.type.equals(prevType) && r.ct == prevCt;
        prevStim = r.stimulus;
        prevType = r.type;
        prevCt = r.ct;
        if (r.spawnCrystal) {
            Spawn s = new Spawn();
            if (six != null) {
                s.six = six.spawn(r);
            }
            spawns.put(r.entityId, s);
            unbound.addLast(s);
            if (unbound.size() > MAX_PENDING_SPAWNS) {
                unbound.pollFirst();
            }
        }
        if (r.selfPop && popUnbound + popBound.size() < MAX_PENDING_SPAWNS) {
            popUnbound++;
        }
        if (same) {
            collapsed++;
            return;
        }
        if (lastSeq != Long.MIN_VALUE && r.seq <= lastSeq) {
            outOfOrder++;
            return;
        }
        lastSeq = r.seq;
        float tok = 0f;
        boolean hr = false;
        if (r.attackCrystal) {
            Spawn s = spawns.get(r.entityId);
            if (s != null) {
                hr = true;
                if (s.resolved) {
                    double ms = (r.elapsedNs - s.pongNs) / 1e6;
                    tok = (float) (Math.min(Math.max(ms, -1000.0), 1000.0) / 100.0);
                } else {
                    tok = GridSpec.REACT_NEG_TOKEN;
                }
            }
        }
        int bits = 0;
        float cg = 0f;
        float kg = 0f;
        float age = 0f;
        if (r.action) {
            bits |= B_ACTION;
            boolean hasGap = lastActionNs != Long.MIN_VALUE;
            long gap = hasGap ? r.elapsedNs - lastActionNs : 0;
            if (r.type.equals("a:window_click") && r.window == 0) {
                bits |= B_CLICK | clickMode(r);
                if (r.totemToOffhand) {
                    bits |= B_TO_OFF;
                }
                if (sessionStartNs == Long.MIN_VALUE) {
                    sessionStartNs = r.elapsedNs;
                    bits |= B_NEW;
                }
                age = (float) (1.0 / (1.0 + (Math.max(r.elapsedNs - sessionStartNs, 0) / 1e6)
                        / GridSpec.SESSION_AGE_MS));
                kg = hasGap ? gapValue(gap, GridSpec.CLICK_GAP_MS) : 0f;
            } else if (r.type.equals("a:close_window") && r.window == 0) {
                bits |= B_CLOSE;
                cg = hasGap ? gapValue(gap, GridSpec.CLOSE_GAP_MS) : 0f;
                sessionStartNs = Long.MIN_VALUE;
            } else if (r.type.equals("a:dig:swap_item_with_offhand")) {
                bits |= B_FSWAP;
                if (r.mainClass == Codes.ITEM_TOTEM) {
                    bits |= B_TO_OFF;
                }
            } else if (r.type.equals("a:dig:cancelled_digging")) {
                bits |= B_CANCEL_DIG;
            }
            if (popUnbound > 0 || !popBound.isEmpty()) {
                bits |= B_BEFORE;
            }
            if (r.offClass == Codes.ITEM_TOTEM) {
                bits |= B_OFF_TOTEM;
            }
            if (r.mainClass == Codes.ITEM_TOTEM) {
                bits |= B_MAIN_TOTEM;
            }
            lastActionNs = r.elapsedNs;
        }
        int i = (int) (count % capacity);
        if (count >= capacity) {
            evictedSeq = seq[i];
        }
        seq[i] = r.seq;
        ct[i] = r.ct;
        mask[i] = GridSpec.mask(r.type, r.item);
        pending[i] = r.pending;
        ctxSeq[i] = -1;
        ang[i] = 0f;
        snap[i] = 0f;
        wall[i] = 0f;
        hidden[i] = false;
        react[i] = tok;
        hasReact[i] = hr;
        tbits[i] = bits;
        closeGap[i] = cg;
        clickGap[i] = kg;
        sessionAge[i] = age;
        count++;
        if (six != null) {
            Spawn s = r.attackCrystal ? spawns.get(r.entityId) : null;
            six.event(r, s == null ? null : s.six);
        }
    }

    private static int clickMode(GridRow r) {
        switch (r.mode) {
            case "swap":
                if (r.button == 40) {
                    return B_SWAP40;
                }
                return r.button >= 0 && r.button <= 8 ? B_SWAP_HOT : 0;
            case "quick_move":
                return B_QUICK;
            case "pickup":
                return B_PICKUP;
            default:
                return B_OTHER_CLICK;
        }
    }

    private static float gapValue(long gapNs, double scaleMs) {
        double ms = Math.max(gapNs, 0) / 1e6;
        return (float) (1.0 / (1.0 + ms / scaleMs));
    }

    private void context(GridRow r) {
        if (six != null) {
            six.context(r);
        }
        int i = find(r.refSeq);
        if (i < 0) {
            contextMissed++;
            return;
        }
        if (ctxSeq[i] >= 0) {
            return;
        }
        contexts++;
        ctxSeq[i] = r.seq;
        ang[i] = r.angPost;
        snap[i] = r.snap;
        if ((tbits[i] & B_CANCEL_DIG) == 0) {
            wall[i] = r.wall;
            hidden[i] = r.faceHidden;
        }
    }

    private void ping(GridRow r) {
        if (six != null) {
            six.ping(r);
        }
        Spawn s;
        while ((s = unbound.pollFirst()) != null) {
            s.txn = r.txn;
            bound.addLast(s);
            if (bound.size() > MAX_PENDING_SPAWNS) {
                bound.pollFirst();
            }
        }
        while (popUnbound > 0) {
            popUnbound--;
            popBound.addLast(r.txn);
        }
    }

    private void pong(GridRow r) {
        if (six != null) {
            six.pong(r);
        }
        popPong(r);
        if (bound.isEmpty()) {
            return;
        }
        ArrayDeque<Spawn> keep = new ArrayDeque<>();
        Spawn s;
        while ((s = bound.pollFirst()) != null) {
            if (s.txn <= r.txn) {
                s.resolved = true;
                s.pongNs = r.elapsedNs;
            } else {
                keep.addLast(s);
            }
        }
        bound = keep;
    }

    private void popPong(GridRow r) {
        if (popBound.isEmpty()) {
            return;
        }
        boolean acked = false;
        ArrayDeque<Long> keep = new ArrayDeque<>();
        Long t;
        while ((t = popBound.pollFirst()) != null) {
            if (t <= r.txn) {
                acked = true;
            } else {
                keep.addLast(t);
            }
        }
        popBound = keep;
        if (acked) {
            int a = (int) (acks % capacity);
            ackSeq[a] = r.seq;
            ackCt[a] = r.ct;
            acks++;
        }
    }

    private long oldest() {
        return Math.max(0, count - capacity);
    }

    private int find(long target) {
        long lo = oldest();
        long hi = count - 1;
        while (lo <= hi) {
            long mid = (lo + hi) >>> 1;
            long v = seq[(int) (mid % capacity)];
            if (v < target) {
                lo = mid + 1;
            } else if (v > target) {
                hi = mid - 1;
            } else {
                return (int) (mid % capacity);
            }
        }
        return -1;
    }

    private long lowerBound(long target) {
        long lo = oldest();
        long hi = count;
        while (lo < hi) {
            long mid = (lo + hi) >>> 1;
            if (seq[(int) (mid % capacity)] < target) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    private long upperBound(long target) {
        long lo = oldest();
        long hi = count;
        while (lo < hi) {
            long mid = (lo + hi) >>> 1;
            if (seq[(int) (mid % capacity)] <= target) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    public Result build(long start, long end, long nomStart, long nomEnd) {
        builds++;
        float[] raw = new float[T * C];
        boolean clipped = evictedSeq != Long.MIN_VALUE && evictedSeq >= start;
        if (clipped) {
            clippedBuilds++;
        }
        long lo = lowerBound(start);
        long hi = upperBound(end);
        if (hi <= lo) {
            return new Result(raw, finish(raw), 0, 1, clipped, 0);
        }
        long ctFirst = ct[(int) (lo % capacity)];
        long ctLast = ct[(int) ((hi - 1) % capacity)];
        int tl = (int) Math.min(T, ctLast - ctFirst + 1);
        for (long k = lo; k < hi; k++) {
            int i = (int) (k % capacity);
            long b = ct[i] - ctLast + T - 1;
            if (b < 0 || b >= T) {
                continue;
            }
            int base = (int) b * C;
            int m = mask[i];
            for (int g = 0; g < GridSpec.NG; g++) {
                if (((m >> g) & 1) == 1) {
                    raw[base + g] += 1f;
                }
            }
            if (ctxSeq[i] >= 0 && ctxSeq[i] <= end) {
                raw[base + GridSpec.ANG] = Math.max(raw[base + GridSpec.ANG], ang[i] * 30f);
                raw[base + GridSpec.SNAP] = Math.max(raw[base + GridSpec.SNAP], snap[i] * 30f);
                raw[base + GridSpec.WALL] += wall[i];
                if (hidden[i]) {
                    raw[base + GridSpec.HIDDEN] += 1f;
                }
            }
            if (hasReact[i]) {
                float v = Math.max(react[i] * 100f, 0f);
                float val = 1f / (1f + v / 50f);
                raw[base + GridSpec.REACT_MIN] = Math.max(raw[base + GridSpec.REACT_MIN], val);
                if (react[i] < 0f) {
                    raw[base + GridSpec.REACT_NEG] += 1f;
                }
            }
            raw[base + GridSpec.PENDING] = Math.max(raw[base + GridSpec.PENDING], pending[i]);
            if (seq[i] >= nomStart && seq[i] <= nomEnd) {
                raw[base + GridSpec.NOMINAL] = 1f;
            }
            int tb = tbits[i];
            for (int c = 0; c < COUNT_BITS.length; c++) {
                if ((tb & COUNT_BITS[c]) != 0) {
                    raw[base + COUNT_CHANNELS[c]] += 1f;
                }
            }
            if ((tb & B_NEW) != 0) {
                raw[base + GridSpec.SESSION_NEW] = 1f;
            }
            if ((tb & B_CLOSE) != 0) {
                raw[base + GridSpec.CLOSE_GAP] = Math.max(raw[base + GridSpec.CLOSE_GAP], closeGap[i]);
            }
            if ((tb & B_CLICK) != 0) {
                raw[base + GridSpec.SESSION_AGE] = Math.max(raw[base + GridSpec.SESSION_AGE], sessionAge[i]);
                raw[base + GridSpec.CLICK_GAP] = Math.max(raw[base + GridSpec.CLICK_GAP], clickGap[i]);
            }
            if ((tb & B_ACTION) != 0) {
                raw[base + GridSpec.OFF_TOTEM] = (tb & B_OFF_TOTEM) != 0 ? 1f : 0f;
                raw[base + GridSpec.MAIN_TOTEM] = (tb & B_MAIN_TOTEM) != 0 ? 1f : 0f;
            }
        }
        long ackLo = Math.max(0, acks - capacity);
        for (long k = ackLo; k < acks; k++) {
            int a = (int) (k % capacity);
            if (ackSeq[a] < start || ackSeq[a] > end) {
                continue;
            }
            long b = ackCt[a] - ctLast + T - 1;
            if (b >= 0 && b < T) {
                raw[(int) b * C + GridSpec.POP_ACK] = 1f;
            }
        }
        for (int b = Math.max(0, T - tl); b < T; b++) {
            raw[b * C + GridSpec.PRESENT] = 1f;
        }
        return new Result(raw, finish(raw), tl, Math.max(tl, 1), clipped, (int) (hi - lo));
    }

    public boolean six() {
        return six != null;
    }

    public Result buildLive(long start, long end, long nomStart, long nomEnd) {
        Result two = build(start, end, nomStart, nomEnd);
        if (six == null || two.clipped()) {
            return two;
        }
        if (six.clipped(start)) {
            sixFallbacks++;
            return two;
        }
        return extend6(two, start, end);
    }

    public Result build6(long start, long end, long nomStart, long nomEnd) {
        return extend6(build(start, end, nomStart, nomEnd), start, end);
    }

    private Result extend6(Result two, long start, long end) {
        int c6 = GridSpec6.C;
        float[] raw = new float[T * c6];
        float[] x = new float[T * c6];
        float[] r2 = two.raw();
        float[] g2 = two.grid();
        for (int b = 0; b < T; b++) {
            System.arraycopy(r2, b * C, raw, b * c6, C);
            System.arraycopy(g2, b * C, x, b * c6, C);
        }
        boolean clipped = two.clipped() || six == null || six.clipped(start);
        if (six != null && two.tl() > 0) {
            long hi = upperBound(end);
            six.build(raw, x, start, end, ct[(int) ((hi - 1) % capacity)], two.tl());
        }
        return new Result(raw, x, two.tl(), two.length(), clipped, two.events(), GridSpec6.VERSION, c6);
    }

    static float[] finish(float[] raw) {
        float[] x = raw.clone();
        for (int b = 0; b < T; b++) {
            int base = b * C;
            for (int g = 0; g < GridSpec.NG; g++) {
                x[base + g] = (float) Math.log1p(x[base + g]);
            }
            x[base + GridSpec.ANG] = x[base + GridSpec.ANG] / 30f;
            x[base + GridSpec.SNAP] = x[base + GridSpec.SNAP] / 30f;
            for (int c : GridSpec.TOTEM_COUNTS) {
                x[base + c] = (float) Math.log1p(x[base + c]);
            }
        }
        return x;
    }

    public Map<String, Object> stats() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("grid_rows", rows);
        m.put("grid_events", count);
        m.put("grid_collapsed", collapsed);
        m.put("grid_contexts", contexts);
        m.put("grid_context_missed", contextMissed);
        m.put("grid_builds", builds);
        m.put("grid_clipped", clippedBuilds);
        m.put("grid_six_fallback", sixFallbacks);
        m.put("grid_out_of_order", outOfOrder);
        m.put("grid_capacity", capacity);
        return m;
    }

    public static long retainedBytes(int capacity, boolean six) {
        return retainedBytes(capacity) + (six ? GridSix.retainedBytes(Math.max(256, capacity)) : 0L);
    }

    public static long retainedBytes(int capacity) {
        return (long) capacity * (8 + 8 + 4 + 4 + 8 + 4 + 4 + 4 + 1 + 4 + 1 + 4 + 4 + 4 + 4 + 8 + 8);
    }

    public record Result(float[] raw, float[] grid, int tl, int length, boolean clipped, int events, String spec,
            int channels) {

        public Result(float[] raw, float[] grid, int tl, int length, boolean clipped, int events) {
            this(raw, grid, tl, length, clipped, events, GridSpec.VERSION, GridSpec.C);
        }

        public float[] input() {
            return Arrays.copyOfRange(grid, (T - length) * channels, T * channels);
        }
    }

    private static final class Spawn {

        long txn = -1;
        boolean resolved;
        long pongNs;
        GridSix.Ack six;
    }
}
