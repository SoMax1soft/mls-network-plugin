// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.windows;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import italy.mlsac.net.crystal.events.Codes;

public final class WindowEngine {
    public static final int MAX_PENDING_PLACES = 64;
    public static final int MAX_CRYSTALS = 256;
    public static final int MAX_RINGS = 64;
    public static final long PLACE_CONFIRM_NS = 1_000_000_000L;
    private static final long NO_CELL = Long.MIN_VALUE;
    public static final long CRYSTAL_CONTEXT_NS = 15_000_000_000L;
    public static final int MAX_ANCHORS = 128;
    public static final double TARGET_RADIUS = 8.0;
    public static final int TAIL_MIN_COMPLETE = 2;
    public static final int MAX_MARKERS = 32;
    public static final int MAX_ENEMY_IDS = 4;

    public interface Out {
        void window(Window window);

        void episode(Episode episode);
    }

    private enum AnchorAct {
        PLACE("anchor_place", CycleLog.PLACED), CHARGE("anchor_charge", CycleLog.CHARGED),
        DETONATE("anchor_detonate", CycleLog.DETONATED);

        final String reason;
        final int flag;

        AnchorAct(String reason, int flag) {
            this.reason = reason;
            this.flag = flag;
        }
    }

    private record Anchored(AnchorAct act, long cell, int x, int y, int z) {
    }

    private static final class AnchorCell {
        int charges;
        long episode = -1;
        long cycle;

        AnchorCell(int charges) {
            this.charges = charges;
        }
    }

    private record PendingPlace(long cell, long ns, long cycle) {
    }

    private record Marker(long seq, String text) {
    }

    private final class Track {
        final Kind kind;
        final WindowConfig.Cycles c;
        final CycleLog log;
        final int full;
        Episode ep;
        Bound lastAction;
        long sinceWindow;
        long completeSinceWindow;
        long memNom = 1;
        long memSto = 1;

        Track(Kind kind, WindowConfig.Cycles c, int full) {
            this.kind = kind;
            this.c = c;
            this.full = full;
            this.log = new CycleLog(cfg.cycleCapacity());
        }
    }

    private static final class Burst {
        final Episode ep;
        final Bound first;
        Bound last;

        Burst(Episode ep, Bound first) {
            this.ep = ep;
            this.first = first;
            this.last = first;
        }
    }

    private record Ring(long cell, long clicked, Bound start, Bound end, long t, long seq, Enemies.Near near, long parent,
            long segment) {
    }

    private static final class Pending {
        final Window w;
        final Episode ep;
        long nomStartNs;
        long nomEndNs;
        long stoStartNs;
        long stoEndNs;
        Bound fixedNomStart;
        Bound fixedNomEnd;
        boolean fixedStored;
        boolean done;

        Pending(Window w, Episode ep) {
            this.w = w;
            this.ep = ep;
        }
    }

    private final WindowConfig cfg;
    private final WindowConfig.Mode mode;
    private final Out out;
    private final History history;
    private final long[] counts = new long[Counts.N];
    private final Enemies enemies = new Enemies();
    private final Track crystal;
    private final Track anchor;
    private final ArrayDeque<PendingPlace> pendingPlaces = new ArrayDeque<>();
    private final LinkedHashMap<Integer, Long> crystalCycles = new LinkedHashMap<>(64, 0.75f, false) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Integer, Long> eldest) {
            return size() > MAX_CRYSTALS;
        }
    };
    private final LinkedHashMap<Long, AnchorCell> anchors = new LinkedHashMap<>(64, 0.75f, false) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, AnchorCell> eldest) {
            return size() > MAX_ANCHORS;
        }
    };
    private final List<Pending> pending = new ArrayList<>();
    private final ArrayDeque<Marker> markers = new ArrayDeque<>();
    private final Map<Kind, Long> windowsByKind = new EnumMap<>(Kind.class);
    private final Map<Kind, Long> episodesByKind = new EnumMap<>(Kind.class);
    private Burst burst;
    private Bound candFirst;
    private long candLastNs;
    private int candCount;
    private Enemies.Near candNear;
    private long candParent = -1;
    private long candSegment;
    private long surroundShort;
    private final ArrayDeque<Ring> rings = new ArrayDeque<>();
    private long ringsUnconfirmed;
    private long ringsRejected;
    private long lastCrystalNs = Long.MIN_VALUE;
    private long surroundNoCrystal;
    private long webNoCrystal;
    private Pending webPending;
    private long webLastNs;
    private long websMerged;

    private long lastSeq = Long.MIN_VALUE;
    private long now = Long.MIN_VALUE;
    private long lastSegment = Long.MIN_VALUE;
    private long lastCombatNs = Long.MIN_VALUE;
    private long nextEpisode = 1;
    private long nextWindow = 1;
    private long dropped;
    private boolean finished;

    private Signal cur;
    private long curIdx;
    private long[] curBefore;

    private long signals;
    private long outOfOrder;
    private long totemsInCombat;
    private long totemsIgnored;
    private long websIgnored;
    private long pendingForced;

    public WindowEngine(WindowConfig cfg, Out out) {
        this.cfg = cfg == null ? WindowConfig.DEFAULTS : cfg;
        this.mode = this.cfg.mode();
        this.out = out;
        this.history = new History(this.cfg.historyCapacity());
        this.crystal = new Track(Kind.CRYSTAL, this.cfg.crystal(), CycleLog.CRYSTAL_FULL);
        this.anchor = new Track(Kind.ANCHOR, this.cfg.anchor(), CycleLog.ANCHOR_FULL);
    }

    public WindowConfig config() {
        return cfg;
    }

    public void setDropped(long dropped) {
        this.dropped = dropped;
    }

    public void accept(Signal s) {
        if (finished || s == null || !s.type.engine()) {
            return;
        }
        signals++;
        if (lastSeq != Long.MIN_VALUE && s.seq <= lastSeq) {
            outOfOrder++;
            return;
        }
        lastSeq = s.seq;
        if (s.type == Signal.Type.OTHER) {
            enemies.other(s);
            return;
        }
        long t = now == Long.MIN_VALUE ? s.elapsedNs : Math.max(now, s.elapsedNs);
        now = t;
        advance(t);
        long[] before = counts.clone();
        long idx = history.push(s, t, before);
        cur = s;
        curIdx = idx;
        curBefore = before;
        if (lastSegment != Long.MIN_VALUE && s.segment != lastSegment) {
            counts[Counts.SEGMENT_CHANGES]++;
        }
        lastSegment = s.segment;
        switch (s.type) {
            case ACTION -> action(s, t);
            case SPAWN -> spawn(s, t);
            case DESTROY -> destroy(s);
            case BLOCK -> block(s);
            case SELF -> enemies.self(s);
            case DAMAGE -> damage(s, t);
            case RESURRECT -> resurrect(s, t);
            case MARKER -> marker(s);
            default -> {
            }
        }
        cur = null;
    }

    public void finish() {
        if (finished) {
            return;
        }
        if (history.count() > 0) {
            Bound end = history.end(history.latest(), now, counts);
            close(crystal, "session_end", end);
            close(anchor, "session_end", end);
            if (burst != null) {
                closeBurst("session_end", end);
            }
        }
        while (!pending.isEmpty()) {
            finalizePending(pending.remove(0), "session_end");
        }
        finished = true;
    }

    private Bound curStart() {
        return new Bound(cur.seq, now, cur.serverTick, curIdx, curBefore);
    }

    private Bound curEnd() {
        return new Bound(cur.seq, now, cur.serverTick, curIdx, counts.clone());
    }

    private Bound startAt(long time) {
        long i = history.firstAtOrAfter(time);
        if (i > history.latest()) {
            i = history.latest();
        }
        return history.start(i, time);
    }

    private Bound endAt(long time) {
        long j = history.lastAtOrBefore(time);
        if (j < history.oldest()) {
            j = history.oldest();
        }
        return history.end(j, time, counts);
    }

    private boolean before(long time) {
        return history.count() == 0 || time < history.time(history.oldest());
    }

    private void advance(long t) {
        idle(crystal, t);
        idle(anchor, t);
        if (burst != null && t > burst.last.ns() + cfg.surround().idleNs()) {
            closeBurst("idle", endAt(burst.last.ns() + cfg.surround().idleNs()));
        }
        Iterator<Pending> it = pending.iterator();
        List<Pending> due = null;
        while (it.hasNext()) {
            Pending p = it.next();
            if (p.stoEndNs < t) {
                it.remove();
                if (due == null) {
                    due = new ArrayList<>(2);
                }
                due.add(p);
            }
        }
        if (due != null) {
            for (Pending p : due) {
                finalizePending(p, null);
            }
        }
    }

    private void idle(Track tr, long t) {
        if (tr.ep != null && t > tr.lastAction.ns() + tr.c.idleNs()) {
            close(tr, "idle", endAt(tr.lastAction.ns() + tr.c.idleNs()));
        }
    }

    private Episode open(Kind kind, Bound at, String reason, Enemies.Near near) {
        Episode ep = new Episode(nextEpisode++, kind, mode, at, reason, cur == null ? -1 : cur.segment,
                markerAt(at.seq()).text());
        if (near != null) {
            ep.enemyId = near.id();
            ep.enemyDist = near.dist();
        }
        episodesByKind.merge(kind, 1L, Long::sum);
        return ep;
    }

    private Window window(Kind kind, Episode ep, String reason, Bound trigger) {
        long segment = history.has(trigger.index()) ? history.signal(trigger.index()).segment : lastSegment;
        Window w = new Window(nextWindow++, ep.id, kind, mode, ep.windows + 1, reason, trigger, segment);
        w.history = history;
        return w;
    }

    private void emit(Window w, Episode ep) {
        Marker m = markerAt(w.nomEnd == null ? w.trigger.seq() : w.nomEnd.seq());
        w.markerSeq = m.seq();
        w.markerText = m.text();
        w.dropped = dropped;
        ep.windows++;
        windowsByKind.merge(w.kind, 1L, Long::sum);
        if (out != null) {
            out.window(w);
        }
    }

    private void episodeDone(Episode ep) {
        if (out != null) {
            out.episode(ep);
        }
    }

    private Marker markerAt(long seq) {
        Iterator<Marker> it = markers.descendingIterator();
        while (it.hasNext()) {
            Marker m = it.next();
            if (m.seq() <= seq) {
                return m;
            }
        }
        return new Marker(-1, "");
    }

    private long parentId() {
        if (crystal.ep != null) {
            return crystal.ep.id;
        }
        return anchor.ep != null ? anchor.ep.id : -1;
    }

    private static long key(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFFL);
    }

    private static int[] normal(int face) {
        return switch (face) {
            case 0 -> new int[] {0, -1, 0};
            case 1 -> new int[] {0, 1, 0};
            case 2 -> new int[] {0, 0, -1};
            case 3 -> new int[] {0, 0, 1};
            case 4 -> new int[] {-1, 0, 0};
            case 5 -> new int[] {1, 0, 0};
            default -> null;
        };
    }

    private void action(Signal s, long t) {
        counts[Counts.ACTIONS]++;
        boolean swap = s.kind.equals("held_slot")
                || (s.kind.equals("dig") && s.action.equals("swap_item_with_offhand"))
                || (s.kind.equals("window_click") && s.mode.equals("swap"));
        if (swap) {
            counts[Counts.SWAPS]++;
        }
        boolean place = s.kind.equals("place") && s.hasBlock;
        Anchored anchored = place ? classifyAnchor(s) : null;
        boolean consumed = anchored != null && anchored.act() != AnchorAct.PLACE;
        boolean crystalPlace = place && !consumed && s.itemClass == Codes.ITEM_END_CRYSTAL;
        boolean crystalAttack = s.kind.equals("interact") && s.action.equals("attack")
                && s.entityClass == Codes.ENTITY_END_CRYSTAL && s.entityId >= 0;
        if (crystalPlace) {
            counts[Counts.CRYSTAL_PLACES]++;
            s.role |= Signal.ROLE_CRYSTAL_PLACE;
        }
        if (crystalAttack) {
            counts[Counts.CRYSTAL_ATTACKS]++;
            s.role |= Signal.ROLE_CRYSTAL_ATTACK;
        }
        if (anchored != null) {
            AnchorCell known = anchors.get(anchored.cell());
            s.anchorCell = anchored.cell();
            s.anchorCharges = known == null ? -1 : known.charges;
            switch (anchored.act()) {
                case PLACE -> {
                    counts[Counts.ANCHOR_PLACES]++;
                    s.role |= Signal.ROLE_ANCHOR_PLACE;
                }
                case CHARGE -> {
                    counts[Counts.ANCHOR_CHARGES]++;
                    s.role |= Signal.ROLE_ANCHOR_CHARGE;
                }
                default -> {
                    counts[Counts.ANCHOR_DETONATIONS]++;
                    s.role |= Signal.ROLE_ANCHOR_DETONATE;
                }
            }
        }
        if (crystalPlace || crystalAttack || anchored != null) {
            lastCrystalNs = t;
        }
        if (crystalPlace) {
            crystalPlace(s, t);
        }
        if (crystalAttack) {
            crystalAttack(s);
        }
        if (anchored != null) {
            anchorAct(anchored);
        }
        if (place && !consumed) {
            surround(s, t);
            web(s, t);
        }
    }

    private Anchored classifyAnchor(Signal s) {
        long clicked = key(s.bx, s.by, s.bz);
        AnchorCell c = anchors.get(clicked);
        if (c != null) {
            if (s.itemClass == Codes.ITEM_GLOWSTONE && c.charges < 4) {
                return new Anchored(AnchorAct.CHARGE, clicked, s.bx, s.by, s.bz);
            }
            if (c.charges > 0) {
                return new Anchored(AnchorAct.DETONATE, clicked, s.bx, s.by, s.bz);
            }
        }
        if (s.itemClass == Codes.ITEM_RESPAWN_ANCHOR) {
            int[] n = normal(s.face);
            if (n != null) {
                return new Anchored(AnchorAct.PLACE, key(s.bx + n[0], s.by + n[1], s.bz + n[2]), s.bx + n[0],
                        s.by + n[1], s.bz + n[2]);
            }
        }
        return null;
    }

    private long newCycle(Track tr, int flags, Enemies.Near near) {
        long n = tr.log.add(curStart(), near == null ? -1 : near.id(), near == null ? Double.NaN : near.dist(),
                flags);
        tr.ep.cycles++;
        if ((flags & tr.full) == tr.full) {
            tr.ep.complete++;
        }
        return n;
    }

    private void openTrack(Track tr, String reason, Enemies.Near near) {
        tr.ep = open(tr.kind, curStart(), reason, near);
        tr.log.reset();
        tr.sinceWindow = 0;
        tr.completeSinceWindow = 0;
        tr.memNom = 1;
        tr.memSto = 1;
    }

    private void acted(Track tr, boolean newCycle) {
        tr.lastAction = curEnd();
        tr.ep.lastActionSeq = cur.seq;
        tr.ep.lastActionNs = now;
        if (newCycle) {
            tr.sinceWindow++;
        }
    }

    private void completed(Track tr) {
        tr.ep.complete++;
        tr.completeSinceWindow++;
        if (tr.completeSinceWindow >= tr.c.step()) {
            cycleWindow(tr, curEnd(), "cycle");
        }
    }

    private void crystalPlace(Signal s, long t) {
        Track tr = crystal;
        Enemies.Near near = enemies.nearestToPoint(s.bx + 0.5, s.by + 1.0, s.bz + 0.5, TARGET_RADIUS);
        if (near == null) {
            return;
        }
        if (tr.ep == null) {
            openTrack(tr, "crystal_place", near);
        }
        long cycle = newCycle(tr, CycleLog.PLACED, near);
        tr.ep.places++;
        while (!pendingPlaces.isEmpty() && (t - pendingPlaces.peekFirst().ns() > cfg.spawnMatchNs()
                || pendingPlaces.size() >= MAX_PENDING_PLACES)) {
            pendingPlaces.pollFirst();
        }
        pendingPlaces.addLast(new PendingPlace(key(s.bx, s.by + 1, s.bz), t, cycle));
        acted(tr, true);
    }

    private void crystalAttack(Signal s) {
        Track tr = crystal;
        Enemies.Near near = enemies.nearest(cfg.enemyRadius());
        Long known = tr.ep == null ? null : crystalCycles.get(s.entityId);
        if (tr.ep == null) {
            if (near == null) {
                return;
            }
            openTrack(tr, "crystal_attack", near);
        }
        tr.ep.attacks++;
        if (known != null && tr.log.has(known)) {
            acted(tr, false);
            if (tr.log.mark(known, CycleLog.ATTACKED, tr.full)) {
                completed(tr);
            }
            return;
        }
        long cycle = newCycle(tr, CycleLog.ATTACKED, near);
        crystalCycles.put(s.entityId, cycle);
        acted(tr, true);
    }

    private void spawn(Signal s, long t) {
        if (crystal.ep == null || !Double.isFinite(s.x) || !Double.isFinite(s.y) || !Double.isFinite(s.z)) {
            return;
        }
        long cell = key((int) Math.floor(s.x), (int) Math.floor(s.y), (int) Math.floor(s.z));
        Iterator<PendingPlace> it = pendingPlaces.iterator();
        while (it.hasNext()) {
            PendingPlace p = it.next();
            if (p.cell() == cell && t - p.ns() <= cfg.spawnMatchNs()) {
                it.remove();
                crystalCycles.put(s.entityId, p.cycle());
                if (crystal.log.mark(p.cycle(), CycleLog.SPAWNED, crystal.full)) {
                    completed(crystal);
                }
                return;
            }
        }
    }

    private void destroy(Signal s) {
        if (crystal.ep == null) {
            return;
        }
        Long cycle = crystalCycles.remove(s.entityId);
        if (cycle != null && crystal.log.mark(cycle, CycleLog.DESTROYED, crystal.full)) {
            completed(crystal);
        }
    }

    private void block(Signal s) {
        long k = key(s.bx, s.by, s.bz);
        if (s.blockNew == Codes.BLOCK_RESPAWN_ANCHOR) {
            AnchorCell c = anchors.get(k);
            int charges = Math.max(0, s.charges);
            if (c == null) {
                anchors.put(k, new AnchorCell(charges));
            } else {
                c.charges = Math.max(c.charges, charges);
            }
        } else {
            anchors.remove(k);
        }
    }

    private void anchorAct(Anchored a) {
        AnchorCell cell = anchors.get(a.cell());
        switch (a.act()) {
            case PLACE -> {
                cell = new AnchorCell(0);
                anchors.put(a.cell(), cell);
            }
            case CHARGE -> cell.charges++;
            default -> {
            }
        }
        Track tr = anchor;
        Enemies.Near near = enemies.nearestToPoint(a.x() + 0.5, a.y() + 0.5, a.z() + 0.5, TARGET_RADIUS);
        if (near == null) {
            if (a.act() == AnchorAct.DETONATE) {
                anchors.remove(a.cell());
            }
            return;
        }
        if (tr.ep == null) {
            openTrack(tr, a.act().reason, near);
        }
        switch (a.act()) {
            case PLACE -> tr.ep.places++;
            case CHARGE -> tr.ep.charges++;
            default -> tr.ep.detonations++;
        }
        boolean linked = cell != null && cell.episode == tr.ep.id && cell.cycle > 0 && tr.log.has(cell.cycle);
        boolean fresh = false;
        boolean done = false;
        if (linked) {
            done = tr.log.mark(cell.cycle, a.act().flag, tr.full);
        } else {
            long n = newCycle(tr, a.act().flag, near);
            if (cell != null) {
                cell.cycle = n;
                cell.episode = tr.ep.id;
            }
            fresh = true;
        }
        if (a.act() == AnchorAct.DETONATE) {
            anchors.remove(a.cell());
        }
        acted(tr, fresh);
        if (done) {
            completed(tr);
        }
    }

    private void cycleWindow(Track tr, Bound end, String reason) {
        CycleLog log = tr.log;
        long n = log.count();
        if (n == 0) {
            return;
        }
        WindowConfig.Cycles c = tr.c;
        long nomFirst = firstCycle(log, n, c.cycles(), c.capNs(), end.ns());
        long stoFirst = firstCycle(log, n, c.storedCycles(mode), c.storedCapNs(mode), end.ns());
        Window w = window(tr.kind, tr.ep, reason, end);
        w.nomStart = log.bound(nomFirst);
        w.nomEnd = end;
        w.stoStart = log.bound(stoFirst);
        w.stoEnd = end;
        w.lastCycle = n;
        w.nomFirst = nomFirst;
        w.stoFirst = stoFirst;
        w.nomCycles = n - nomFirst + 1;
        w.stoCycles = n - stoFirst + 1;
        long nomComplete = 0;
        long stoComplete = 0;
        for (long k = stoFirst; k <= n; k++) {
            if ((log.flags(k) & tr.full) == tr.full) {
                stoComplete++;
                if (k >= nomFirst) {
                    nomComplete++;
                }
            }
        }
        w.nomComplete = nomComplete;
        w.stoComplete = stoComplete;
        long memMin = end.ns() - c.memoryNs();
        long stoMemMin = end.ns() - c.storedMemoryNs(mode);
        tr.memNom = memPointer(log, tr.memNom, n, memMin);
        tr.memSto = memPointer(log, tr.memSto, n, stoMemMin);
        w.memStart = log.bound(tr.memNom);
        w.stoMemStart = log.bound(tr.memSto);
        w.memCycles = n - tr.memNom + 1;
        w.stoMemCycles = n - tr.memSto + 1;
        long oldest = log.oldestNumber();
        w.memClipped = oldest > 1 && tr.memSto == oldest && log.time(oldest) >= stoMemMin;
        w.clipped = !history.has(w.stoStart.index());
        w.enemyId = log.enemy(n);
        w.enemyDist = log.dist(n);
        StringBuilder ids = new StringBuilder();
        List<Integer> seen = new ArrayList<>(MAX_ENEMY_IDS);
        for (long k = n; k >= nomFirst && seen.size() < MAX_ENEMY_IDS; k--) {
            int id = log.enemy(k);
            if (id >= 0 && !seen.contains(id)) {
                seen.add(id);
                if (ids.length() > 0) {
                    ids.append(';');
                }
                ids.append(id);
            }
        }
        w.enemyIds = ids.toString();
        emit(w, tr.ep);
        tr.sinceWindow = 0;
        tr.completeSinceWindow = 0;
    }

    private static long firstCycle(CycleLog log, long n, int cycles, long capNs, long endNs) {
        long k = Math.max(log.oldestNumber(), n - cycles + 1);
        while (k < n && log.time(k) < endNs - capNs) {
            k++;
        }
        return k;
    }

    private static long memPointer(CycleLog log, long ptr, long n, long minTime) {
        long p = Math.max(ptr, log.oldestNumber());
        while (p < n && log.time(p) < minTime) {
            p++;
        }
        return p;
    }

    private void close(Track tr, String reason, Bound at) {
        if (tr.ep == null) {
            return;
        }
        if (cfg.tailWindows() && tr.completeSinceWindow >= TAIL_MIN_COMPLETE && tr.lastAction != null) {
            cycleWindow(tr, tr.lastAction, "episode_close");
        }
        tr.ep.close = at;
        tr.ep.closeReason = reason;
        episodeDone(tr.ep);
        tr.ep = null;
        tr.lastAction = null;
        tr.sinceWindow = 0;
        tr.completeSinceWindow = 0;
        if (tr == crystal) {
            pendingPlaces.clear();
            crystalCycles.clear();
        } else {
            for (AnchorCell c : anchors.values()) {
                c.cycle = 0;
                c.episode = -1;
            }
        }
    }

    private boolean surroundCell(int cx, int cy, int cz) {
        double hw = enemies.selfWidth() / 2.0;
        double sx = enemies.selfX();
        double sz = enemies.selfZ();
        int minX = (int) Math.floor(sx - hw + 1e-6);
        int maxX = (int) Math.floor(sx + hw - 1e-6);
        int minZ = (int) Math.floor(sz - hw + 1e-6);
        int maxZ = (int) Math.floor(sz + hw - 1e-6);
        int fy = (int) Math.floor(enemies.selfY() + 1e-6);
        boolean inX = cx >= minX && cx <= maxX;
        boolean inZ = cz >= minZ && cz <= maxZ;
        if (cy == fy) {
            if (inX && inZ) {
                return false;
            }
            return (inX && (cz == minZ - 1 || cz == maxZ + 1)) || (inZ && (cx == minX - 1 || cx == maxX + 1));
        }
        return cfg.surround().includeBelow() && cy == fy - 1 && inX && inZ;
    }

    private void surround(Signal s, long t) {
        if (!enemies.hasSelf()) {
            return;
        }
        int[] n = normal(s.face);
        if (n == null) {
            return;
        }
        boolean side = surroundCell(s.bx + n[0], s.by + n[1], s.bz + n[2]);
        boolean inside = surroundCell(s.bx, s.by, s.bz);
        if (side && cfg.surround().blocks().contains(s.item)) {
            s.role |= Signal.ROLE_RING;
        }
        if (!side && !inside) {
            return;
        }
        rings.addLast(new Ring(side ? key(s.bx + n[0], s.by + n[1], s.bz + n[2]) : NO_CELL,
                inside ? key(s.bx, s.by, s.bz) : NO_CELL, curStart(), curEnd(), t, s.seq,
                enemies.nearest(cfg.enemyRadius()), parentId(), cur.segment));
        while (rings.size() > MAX_RINGS) {
            rings.pollFirst();
            ringsUnconfirmed++;
        }
    }

    private boolean crystalPvp(long from) {
        return lastCrystalNs != Long.MIN_VALUE && lastCrystalNs >= from;
    }

    public void placed(Signal p) {
        if (finished || p == null || p.type != Signal.Type.PLACED || !p.hasBlock) {
            return;
        }
        long cell = key(p.bx, p.by, p.bz);
        Ring match = null;
        Iterator<Ring> it = rings.iterator();
        while (it.hasNext()) {
            Ring r = it.next();
            if (p.elapsedNs - r.t() > PLACE_CONFIRM_NS) {
                it.remove();
                ringsUnconfirmed++;
            } else if (match == null && (r.cell() == cell || r.clicked() == cell)) {
                it.remove();
                match = r;
            }
        }
        if (match == null) {
            return;
        }
        if (p.cancelled || !cfg.surround().blocks().contains(p.item)) {
            ringsRejected++;
            return;
        }
        ring(match);
    }

    private void ring(Ring r) {
        long t = r.t();
        if (burst != null && t - burst.first.ns() > cfg.surround().maxNs()) {
            closeBurst("max_length", burst.last);
        }
        if (burst == null) {
            if (candFirst != null && t - candLastNs <= cfg.surround().minGapNs()) {
                candCount++;
                candLastNs = Math.max(candLastNs, t);
            } else {
                if (candFirst != null) {
                    surroundShort++;
                }
                candFirst = r.start();
                candLastNs = t;
                candCount = 1;
                candNear = r.near();
                candParent = r.parent();
                candSegment = r.segment();
            }
            if (candCount < cfg.surround().minBlocks()) {
                return;
            }
            Episode ep = new Episode(nextEpisode++, Kind.SURROUND, mode, candFirst, "surround_place", candSegment,
                    markerAt(candFirst.seq()).text());
            if (candNear != null) {
                ep.enemyId = candNear.id();
                ep.enemyDist = candNear.dist();
            }
            episodesByKind.merge(Kind.SURROUND, 1L, Long::sum);
            ep.parent = candParent;
            ep.blocks = candCount - 1;
            burst = new Burst(ep, candFirst);
            candFirst = null;
        }
        if (burst.last == null || r.end().seq() >= burst.last.seq()) {
            burst.last = r.end();
            burst.ep.lastActionSeq = r.seq();
            burst.ep.lastActionNs = t;
        }
        burst.ep.blocks++;
    }

    private void closeBurst(String reason, Bound at) {
        Burst b = burst;
        burst = null;
        b.ep.close = at;
        b.ep.closeReason = reason;
        Window w = window(Kind.SURROUND, b.ep, "burst_end", b.last);
        w.enemyId = b.ep.enemyId;
        w.enemyDist = b.ep.enemyDist;
        w.enemyIds = b.ep.enemyId >= 0 ? Integer.toString(b.ep.enemyId) : "";
        Pending p = new Pending(w, b.ep);
        long pad = cfg.surround().storedPadNs(mode);
        p.fixedNomStart = b.first;
        p.fixedNomEnd = b.last;
        p.nomStartNs = b.first.ns();
        p.nomEndNs = b.last.ns();
        p.stoStartNs = b.first.ns() - pad;
        p.stoEndNs = b.last.ns() + pad;
        p.fixedStored = pad == 0;
        addPending(p);
    }

    private void web(Signal s, long t) {
        if (s.itemClass != Codes.ITEM_COBWEB) {
            return;
        }
        int[] n = normal(s.face);
        if (n == null) {
            return;
        }
        double cx = s.bx + n[0] + 0.5;
        double cy = s.by + n[1] + 0.5;
        double cz = s.bz + n[2] + 0.5;
        Enemies.Near near = enemies.nearestToPoint(cx, cy, cz, cfg.webRadius());
        if (near == null) {
            websIgnored++;
            return;
        }
        s.role |= Signal.ROLE_WEB;
        if (webPending != null && !webPending.done && t - webLastNs <= cfg.webMergeNs()) {
            Pending p = webPending;
            p.ep.blocks++;
            p.ep.lastActionSeq = s.seq;
            p.ep.lastActionNs = t;
            p.nomEndNs = t + cfg.web().postNs();
            p.stoEndNs = t + cfg.web().storedPostNs(mode);
            webLastNs = t;
            websMerged++;
            return;
        }
        Episode ep = open(Kind.WEB, curStart(), "web_place", near);
        ep.parent = parentId();
        ep.blocks = 1;
        ep.lastActionSeq = s.seq;
        ep.lastActionNs = t;
        webPending = sample(Kind.WEB, cfg.web(), ep, near, t);
        webLastNs = t;
    }

    private void damage(Signal s, long t) {
        if (s.cancelled) {
            return;
        }
        boolean byPlayer = s.otherType.equals("player") && !s.otherSelf;
        boolean explosion = s.cause.equals("entity_explosion") || s.cause.equals("block_explosion");
        if (byPlayer || explosion) {
            lastCombatNs = t;
        }
        if (explosion) {
            lastCrystalNs = t;
        }
    }

    private void resurrect(Signal s, long t) {
        if (s.cancelled) {
            return;
        }
        String reason;
        if (crystal.ep != null) {
            reason = "pop_crystal_episode";
        } else if (anchor.ep != null) {
            reason = "pop_anchor_episode";
        } else if (lastCombatNs != Long.MIN_VALUE && t - lastCombatNs <= cfg.combatMemoryNs()) {
            reason = "pop_after_damage";
        } else {
            totemsIgnored++;
            return;
        }
        totemsInCombat++;
        Enemies.Near near = enemies.nearest(cfg.enemyRadius());
        Episode ep = open(Kind.TOTEM, curStart(), reason, near);
        ep.parent = parentId();
        ep.lastActionSeq = s.seq;
        ep.lastActionNs = t;
        sample(Kind.TOTEM, cfg.totem(), ep, near, t);
    }

    private Pending sample(Kind kind, WindowConfig.Sample sc, Episode ep, Enemies.Near near, long t) {
        Window w = window(kind, ep, "event", curEnd());
        if (near != null) {
            w.enemyId = near.id();
            w.enemyDist = near.dist();
        }
        StringBuilder ids = new StringBuilder();
        if (near != null) {
            ids.append(near.id());
        }
        int added = near == null ? 0 : 1;
        for (Enemies.Near e : enemies.within(cfg.enemyRadius())) {
            if (added >= MAX_ENEMY_IDS) {
                break;
            }
            if (near != null && e.id() == near.id()) {
                continue;
            }
            if (ids.length() > 0) {
                ids.append(';');
            }
            ids.append(e.id());
            added++;
        }
        w.enemyIds = ids.toString();
        Pending p = new Pending(w, ep);
        p.nomStartNs = t - sc.preNs();
        p.nomEndNs = t + sc.postNs();
        p.stoStartNs = t - sc.storedPreNs(mode);
        p.stoEndNs = t + sc.storedPostNs(mode);
        addPending(p);
        return p;
    }

    private void addPending(Pending p) {
        while (pending.size() >= cfg.maxPending()) {
            pendingForced++;
            finalizePending(pending.remove(0), "forced");
        }
        pending.add(p);
    }

    private void finalizePending(Pending p, String earlyReason) {
        p.done = true;
        Window w = p.w;
        w.nomStart = p.fixedNomStart != null ? p.fixedNomStart : startAt(p.nomStartNs);
        w.nomEnd = p.fixedNomEnd != null ? p.fixedNomEnd : endAt(p.nomEndNs);
        if (p.fixedStored) {
            w.stoStart = w.nomStart;
            w.stoEnd = w.nomEnd;
        } else {
            w.stoStart = startAt(p.stoStartNs);
            w.stoEnd = endAt(p.stoEndNs);
            if (w.stoStart.index() > w.nomStart.index()) {
                w.stoStart = w.nomStart.withNs(p.stoStartNs);
            }
            if (w.stoEnd.index() < w.nomEnd.index()) {
                w.stoEnd = w.nomEnd.withNs(p.stoEndNs);
            }
        }
        w.truncated = now < p.stoEndNs;
        w.clipped = before(p.stoStartNs) || !history.has(w.stoStart.index());
        if ((p.ep.kind == Kind.SURROUND || p.ep.kind == Kind.WEB) && !crystalPvp(p.ep.open.ns() - CRYSTAL_CONTEXT_NS)) {
            if (p.ep.kind == Kind.SURROUND) {
                surroundNoCrystal++;
            } else {
                webNoCrystal++;
                p.ep.close = w.stoEnd;
            }
            p.ep.closeReason = "no_crystal_pvp";
            episodeDone(p.ep);
            return;
        }
        emit(w, p.ep);
        if (p.ep.kind != Kind.SURROUND) {
            p.ep.close = w.stoEnd;
            p.ep.closeReason = w.truncated ? (earlyReason == null ? "truncated" : earlyReason) : "sample_end";
        }
        episodeDone(p.ep);
    }

    private void marker(Signal s) {
        if (s.kind.equals("operator")) {
            counts[Counts.MARKERS]++;
            markers.addLast(new Marker(s.seq, s.text));
            while (markers.size() > MAX_MARKERS) {
                markers.pollFirst();
            }
            return;
        }
        if (!s.kind.equals("system")) {
            return;
        }
        String word = s.text;
        int space = word.indexOf(' ');
        if (space >= 0) {
            word = word.substring(0, space);
        }
        switch (word) {
            case "teleport" -> {
                counts[Counts.TELEPORTS]++;
                s.role |= Signal.ROLE_TELEPORT;
            }
            case "death", "quit", "world_change", "respawn" -> {
                if (candFirst != null) {
                    surroundShort++;
                    candFirst = null;
                }
                ringsUnconfirmed += rings.size();
                rings.clear();
                Bound at = curEnd();
                close(crystal, word, at);
                close(anchor, word, at);
                if (burst != null) {
                    closeBurst(word, at);
                }
                if (!word.equals("quit")) {
                    anchors.clear();
                }
                if (word.equals("world_change")) {
                    enemies.clear();
                }
            }
            default -> {
            }
        }
    }

    public boolean quiet() {
        return crystal.ep == null && anchor.ep == null && burst == null && pending.isEmpty();
    }

    public Map<String, Object> stats() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("signals", signals);
        m.put("out_of_order", outOfOrder);
        m.put("history_rows", history.count());
        m.put("totem_pops_in_combat", totemsInCombat);
        m.put("totem_pops_ignored", totemsIgnored);
        m.put("web_places_without_enemy", websIgnored);
        m.put("pending_forced", pendingForced);
        m.put("surround_short_runs", surroundShort + (candFirst != null ? 1 : 0));
        m.put("surround_places_unconfirmed", ringsUnconfirmed);
        m.put("surround_places_rejected", ringsRejected);
        m.put("surround_without_crystal_pvp", surroundNoCrystal);
        m.put("webs_without_crystal_pvp", webNoCrystal);
        m.put("webs_merged", websMerged);
        m.put("pending", pending.size());
        Map<String, Object> w = new LinkedHashMap<>();
        Map<String, Object> e = new LinkedHashMap<>();
        for (Kind k : Kind.values()) {
            w.put(k.code(), windowsByKind.getOrDefault(k, 0L));
            e.put(k.code(), episodesByKind.getOrDefault(k, 0L));
        }
        m.put("windows", w);
        m.put("episodes", e);
        return m;
    }
}
