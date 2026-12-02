// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.events;

import italy.mlsac.net.crystal.session.Movement;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class EventRecorder {

    public static final int MAX_JOBS = 64;
    public static final int JOB_MAX_TICKS = 2;
    public static final double CRYSTAL_SIZE = 2.0;
    public static final double PLAYER_WIDTH = 0.6;
    public static final double PLAYER_HEIGHT = 1.8;
    public static final int STATUS_TOTEM = 35;
    public static final int STATUS_DEATH = 3;

    private final long startNanos;
    private final Settings settings;
    private final InventoryMirror mirror = new InventoryMirror();
    private final Roster roster = new Roster();
    private final BlockWatch watch = new BlockWatch();
    private final ProbeBook probes;
    private final ArrayDeque<EnrichJob> jobs = new ArrayDeque<>();
    private volatile Tap tap;
    private long seq;
    private long serverTick;
    private long clientTick = -1;
    private long moves;
    private long lastBoundary = Long.MIN_VALUE;
    private volatile long segment;
    private volatile int selfEntityId = -1;
    private volatile double[] center;
    private volatile double[] focus;
    private boolean hasPos;
    private double px;
    private double py;
    private double pz;
    private boolean hasRot;
    private float yaw;
    private float pitch;
    private boolean hasPrevRot;
    private float prevYaw;
    private float prevPitch;
    private boolean mirrorSeeded;
    private boolean closed;
    private long jobsDropped;
    private long jobsDone;

    public EventRecorder(long startNanos, Settings settings) {
        this.startNanos = startNanos;
        this.settings = settings == null ? Settings.DEFAULTS : settings;
        this.probes = new ProbeBook(new ProbeBook.Out() {
            @Override
            public void ping(ProbeBook.Ping ping) {
            }

            @Override
            public void stimulus(Stimulus stimulus) {
            }
        }, this.settings.stimulusPingsPerTick());
    }

    public Settings settings() {
        return settings;
    }

    private Stamp stamp(long nanos) {
        long phase = lastBoundary == Long.MIN_VALUE ? -1 : Math.max(-1, nanos - lastBoundary);
        return new Stamp(++seq, segment, nanos - startNanos, serverTick, clientTick, moves, phase,
                probes.sentTxn(), probes.ackTxn());
    }

    public void setTap(Tap tap) {
        this.tap = tap;
    }

    private void tap(EventRow row) {
        Tap t = tap;
        if (t != null) {
            t.row(row);
        }
    }

    public synchronized void emit(EventRow row, long nanos) {
        if (closed) {
            return;
        }
        row.stamp(stamp(nanos));
        tap(row);
    }

    public synchronized void marker(String source, String text, String operator, long nanos) {
        emit(EventTable.MARKERS.row()
                .set("source", source)
                .set("text", text == null ? "" : text)
                .set("operator", operator == null ? "" : operator), nanos);
    }

    public void setSegment(long segmentId) {
        this.segment = segmentId;
    }

    public void setSelf(int entityId) {
        this.selfEntityId = entityId;
    }

    public int self() {
        return selfEntityId;
    }

    public void setFocus(double x, double y, double z) {
        this.focus = new double[]{x, y, z};
    }

    public void clearFocus() {
        this.focus = null;
    }

    public boolean near(int bx, int by, int bz) {
        double r = settings.blockRadius();
        return within(center, bx, by, bz, r) || within(focus, bx, by, bz, r);
    }

    private static boolean within(double[] c, int bx, int by, int bz, double r) {
        return c != null
                && Math.abs(bx + 0.5 - c[0]) <= r
                && Math.abs(by + 0.5 - c[1]) <= r
                && Math.abs(bz + 0.5 - c[2]) <= r;
    }

    public synchronized void seedRoster(Map<Integer, double[]> entities) {
        for (Map.Entry<Integer, double[]> e : entities.entrySet()) {
            double[] v = e.getValue();
            if (v != null && v.length >= 4) {
                roster.seed(e.getKey(), (int) v[0], v[1], v[2], v[3]);
            }
        }
    }

    public synchronized boolean mirrorSeeded() {
        return mirrorSeeded;
    }

    public synchronized void seedMirror(String[] keys, int[] counts, int selected) {
        mirrorSeeded = true;
        for (int i = 0; i < InventoryMirror.SLOTS && i < keys.length; i++) {
            if (mirror.key(i) == null && keys[i] != null) {
                mirror.set(i, keys[i], counts[i]);
            }
        }
        if (mirror.selected() < 0) {
            mirror.select(selected);
        }
    }

    public synchronized void onServerTick() {
        serverTick++;
        probes.tick();
    }

    public synchronized void onMovement(Movement m, boolean tickEndClient) {
        if (closed) {
            return;
        }
        EventRow move = EventTable.MOVES.row()
                .stamp(stamp(m.nanos()))
                .set("kind", "move")
                .set("has_rot", m.hasRotation())
                .set("has_pos", m.hasPosition());
        if (m.hasRotation()) {
            move.set("yaw", m.yaw()).set("pitch", m.pitch());
        }
        if (m.hasPosition()) {
            move.set("x", m.x()).set("y", m.y()).set("z", m.z());
        }
        move.set("on_ground", m.onGround()).set("cancelled", m.cancelled());
        tap(move);
        if (m.hasRotation()) {
            if (hasRot) {
                hasPrevRot = true;
                prevYaw = yaw;
                prevPitch = pitch;
            }
            hasRot = true;
            yaw = m.yaw();
            pitch = m.pitch();
        }
        if (m.hasPosition()) {
            hasPos = true;
            px = m.x();
            py = m.y();
            pz = m.z();
            center = new double[]{px, py, pz};
        }
        moves++;
        boolean boundary = !tickEndClient && clientTick < 0;
        for (EnrichJob job : jobs) {
            if (job.postSource != EnrichJob.POST_NONE) {
                continue;
            }
            if (m.hasRotation()) {
                job.post(EnrichJob.POST_PACKET, m.yaw(), m.pitch(), m.hasPosition(), m.x(), m.y(), m.z());
            } else if (boundary) {
                job.carry();
            }
        }
        if (boundary) {
            lastBoundary = m.nanos();
        }
    }

    public synchronized void onTickEnd(long nanos) {
        if (closed) {
            return;
        }
        EventRow end = EventTable.MOVES.row().stamp(stamp(nanos)).set("kind", "tick_end");
        tap(end);
        clientTick = (clientTick < 0 ? 0 : clientTick) + 1;
        lastBoundary = nanos;
        for (EnrichJob job : jobs) {
            if (job.postSource == EnrichJob.POST_NONE) {
                job.carry();
            }
        }
    }

    public boolean onAction(Action a, long nanos, boolean cancelled, Seen seen) {
        synchronized (this) {
            if (closed) {
                return false;
            }
            Stamp st = stamp(nanos);
            EventRow row = EventTable.ACTIONS.row().stamp(st);
            row.set("kind", a.kind.code())
                    .set("cancelled", cancelled)
                    .set("hand", a.hand)
                    .set("x", a.x)
                    .set("y", a.y)
                    .set("z", a.z)
                    .set("face", a.face)
                    .set("cursor_x", a.cursorX)
                    .set("cursor_y", a.cursorY)
                    .set("cursor_z", a.cursorZ)
                    .set("inside_block", a.insideBlock)
                    .set("border_hit", a.borderHit)
                    .set("sequence", a.sequence)
                    .set("action", a.action)
                    .set("hit_x", a.hitX)
                    .set("hit_y", a.hitY)
                    .set("hit_z", a.hitZ)
                    .set("sneaking", a.sneaking)
                    .set("slot", a.slot)
                    .set("button", a.button)
                    .set("mode", a.mode)
                    .set("window", a.window)
                    .set("state_id", a.stateId)
                    .set("changed_count", a.changedCount)
                    .set("changed", a.changedText())
                    .set("input_flags", a.inputFlags)
                    .set("value", a.value)
                    .set("use_yaw", a.useYaw)
                    .set("use_pitch", a.usePitch);
            if (a.carried != null) {
                row.set("carried", a.carried).set("carried_class", Codes.item(a.carried));
            }
            row.set("main_class", mirror.mainClass())
                    .set("off_class", mirror.offClass())
                    .set("held_slot", mirror.selected());
            String item = itemFor(a);
            row.set("item", item).set("item_class", item == null ? Codes.UNKNOWN : Codes.item(item));
            if (a.kind == Action.Kind.HELD_SLOT) {
                row.set("prev_slot", mirror.selected());
            }

            HitBox box = null;
            int entityClass = Codes.UNKNOWN;
            if (a.entityId != null) {
                Roster.Tracked entry = roster.find(a.entityId);
                entityClass = entry != null ? entry.entityClass : (seen != null ? seen.entityClass() : Codes.UNKNOWN);
                int state = Roster.state(entry, probes.ackTxn());
                if (entry == null && seen != null) {
                    state = Codes.STATE_LIVE;
                }
                long ageNs = -1;
                long ageTicks = -1;
                if (entry != null && entry.spawn != null) {
                    long born = entry.spawn.writeNs >= 0 ? entry.spawn.writeNs : entry.spawn.encodeNs;
                    ageNs = st.elapsedNs() - born;
                    if (entry.spawn.pongClientTick >= 0 && clientTick >= 0) {
                        ageTicks = clientTick - entry.spawn.pongClientTick;
                    }
                }
                row.set("entity_id", a.entityId)
                        .set("entity_class", entityClass)
                        .set("entity_state", state)
                        .set("entity_age_ns", ageNs)
                        .set("entity_age_ticks", ageTicks);
                if (seen != null) {
                    row.set("entity_x", seen.x()).set("entity_y", seen.y()).set("entity_z", seen.z());
                    box = seen.box();
                } else if (entry != null) {
                    row.set("entity_x", entry.x).set("entity_y", entry.y).set("entity_z", entry.z);
                    box = entry.entityClass == Codes.ENTITY_END_CRYSTAL
                            ? HitBox.hitbox(entry.x, entry.y, entry.z, CRYSTAL_SIZE, CRYSTAL_SIZE)
                            : HitBox.hitbox(entry.x, entry.y, entry.z, PLAYER_WIDTH, PLAYER_HEIGHT);
                }
            }

            boolean combat = false;
            if (a.kind == Action.Kind.PLACE) {
                int used = mirror.handClass(a.hand == null || a.hand < 0 ? Codes.HAND_MAIN : a.hand);
                combat = used == Codes.ITEM_END_CRYSTAL
                        || used == Codes.ITEM_RESPAWN_ANCHOR
                        || used == Codes.ITEM_GLOWSTONE;
            } else if (a.kind == Action.Kind.INTERACT) {
                combat = entityClass == Codes.ENTITY_END_CRYSTAL;
            }
            row.set("combat", combat);
            tap(row);
            apply(a);
            if (a.blockTarget() || a.entityTarget()) {
                if (jobs.size() >= MAX_JOBS) {
                    jobs.pollFirst();
                    jobsDropped++;
                }
                jobs.addLast(new EnrichJob(st.seq(), st.elapsedNs(), serverTick, a, hasPos, px, py, pz,
                        hasRot, yaw, pitch, hasPrevRot, prevYaw, prevPitch, box));
            }
            return combat;
        }
    }

    private String itemFor(Action a) {
        switch (a.kind) {
            case PLACE, USE_ITEM:
                return mirror.handKey(a.hand == null || a.hand < 0 ? Codes.HAND_MAIN : a.hand);
            case INTERACT:
                return a.isAttack() || a.hand == null || a.hand < 0 ? mirror.mainKey() : mirror.handKey(a.hand);
            case SWING:
                return mirror.handKey(a.hand == null || a.hand < 0 ? Codes.HAND_MAIN : a.hand);
            case HELD_SLOT:
                return a.slot == null ? null : mirror.key(InventoryMirror.HOTBAR_FIRST + a.slot);
            case WINDOW_CLICK:
                return a.window != null && a.window == 0 && a.slot != null ? mirror.key(a.slot) : null;
            default:
                return mirror.mainKey();
        }
    }

    private void apply(Action a) {
        if (a.kind == Action.Kind.HELD_SLOT && a.slot != null) {
            mirror.select(a.slot);
        } else if (a.kind == Action.Kind.WINDOW_CLICK && a.window != null && a.window == 0) {
            for (Action.SlotItem item : a.changed) {
                mirror.set(item.slot(), item.key(), item.count());
            }
            if (a.carried != null && !a.carried.isEmpty()) {
                mirror.carried(a.carried);
            }
        } else if (a.isDig("swap_item_with_offhand")) {
            mirror.swapHands();
        }
    }

    public List<Stimulus> onOutbound(Outbound o, long nanos) {
        synchronized (this) {
            if (closed || o == null) {
                return List.of();
            }
            List<Stimulus> out = new ArrayList<>(2);
            int self = selfEntityId;
            switch (o.kind) {
                case SPAWN -> {
                    int cls = Codes.entity(o.key);
                    if (cls != Codes.ENTITY_END_CRYSTAL && cls != Codes.ENTITY_PLAYER) {
                        break;
                    }
                    EventRow row = base(o, nanos)
                            .set("entity_id", o.entityId)
                            .set("entity_class", cls)
                            .set("x", o.x)
                            .set("y", o.y)
                            .set("z", o.z)
                            .set("key", o.key)
                            .set("value", o.value);
                    Stimulus s = add(row, cls == Codes.ENTITY_END_CRYSTAL, out);
                    roster.spawn(o.entityId, cls, o.x, o.y, o.z, s);
                }
                case DESTROY -> {
                    for (int id : o.ids) {
                        Roster.Tracked entry = roster.destroy(id, null);
                        if (entry == null) {
                            continue;
                        }
                        EventRow row = base(o, nanos)
                                .set("entity_id", id)
                                .set("entity_class", entry.entityClass)
                                .set("x", entry.x)
                                .set("y", entry.y)
                                .set("z", entry.z)
                                .set("value", o.ids.length);
                        entry.destroy = add(row, entry.entityClass == Codes.ENTITY_END_CRYSTAL, out);
                    }
                }
                case BLOCK -> {
                    for (Outbound.BlockChange b : o.blocks) {
                        int cls = b.blockClass();
                        int old = watch.put(b.x(), b.y(), b.z(), cls);
                        EventRow row = base(o, nanos)
                                .set("x", b.x())
                                .set("y", b.y())
                                .set("z", b.z())
                                .set("block_old", old)
                                .set("block_new", cls)
                                .set("charges", b.charges())
                                .set("key", b.key())
                                .set("value", o.blocks.size());
                        add(row, true, out);
                    }
                }
                case EXPLOSION -> add(base(o, nanos)
                        .set("x", o.x)
                        .set("y", o.y)
                        .set("z", o.z)
                        .set("power", o.power)
                        .set("vx", o.vx)
                        .set("vy", o.vy)
                        .set("vz", o.vz)
                        .set("value", o.value), true, out);
                case STATUS -> {
                    if (o.value != STATUS_TOTEM && o.value != STATUS_DEATH) {
                        break;
                    }
                    boolean isSelf = o.entityId == self;
                    Roster.Tracked entry = roster.find(o.entityId);
                    if (!isSelf && entry == null) {
                        break;
                    }
                    add(base(o, nanos)
                            .set("entity_id", o.entityId)
                            .set("self", isSelf)
                            .set("entity_class", isSelf ? Codes.ENTITY_PLAYER : entry.entityClass)
                            .set("value", o.value), o.value == STATUS_TOTEM, out);
                }
                case HEALTH -> add(base(o, nanos)
                        .set("health", o.health)
                        .set("food", o.food)
                        .set("saturation", o.saturation), true, out);
                case VELOCITY -> {
                    if (o.entityId != self) {
                        break;
                    }
                    add(base(o, nanos)
                            .set("entity_id", o.entityId)
                            .set("self", true)
                            .set("vx", o.vx)
                            .set("vy", o.vy)
                            .set("vz", o.vz), true, out);
                }
                case DAMAGE -> {
                    boolean isSelf = o.entityId == self;
                    Roster.Tracked entry = roster.find(o.entityId);
                    if (!isSelf && (entry == null || entry.entityClass != Codes.ENTITY_PLAYER)) {
                        break;
                    }
                    add(base(o, nanos)
                            .set("entity_id", o.entityId)
                            .set("self", isSelf)
                            .set("entity_class", Codes.ENTITY_PLAYER)
                            .set("key", o.key)
                            .set("value", o.value)
                            .set("value2", o.value2)
                            .set("x", o.x)
                            .set("y", o.y)
                            .set("z", o.z), isSelf, out);
                }
                case SLOT -> slot(o, nanos, out);
                case WINDOW_ITEMS -> windowItems(o, nanos, out);
                case CURSOR -> {
                    mirror.carried(o.key);
                    add(base(o, nanos)
                            .set("key", o.key)
                            .set("item_class", Codes.item(o.key))
                            .set("count", o.count), true, out);
                }
                case HELD_SLOT -> {
                    mirror.select(o.slot);
                    String key = mirror.key(InventoryMirror.HOTBAR_FIRST + o.slot);
                    add(base(o, nanos)
                            .set("slot", o.slot)
                            .set("key", key)
                            .set("item_class", key == null ? Codes.UNKNOWN : Codes.item(key)), true, out);
                }
                case OPEN_WINDOW -> add(base(o, nanos)
                        .set("window", o.window)
                        .set("value", o.value)
                        .set("key", o.key), false, out);
                case CLOSE_WINDOW -> add(base(o, nanos).set("window", o.window), false, out);
                case ACK -> add(base(o, nanos)
                        .set("value", o.value)
                        .set("value2", o.value2)
                        .set("x", o.x)
                        .set("y", o.y)
                        .set("z", o.z)
                        .set("key", o.key), false, out);
                case BREAK_PROGRESS -> add(base(o, nanos)
                        .set("entity_id", o.entityId)
                        .set("self", o.entityId == self)
                        .set("x", o.x)
                        .set("y", o.y)
                        .set("z", o.z)
                        .set("value", o.value), false, out);
                default -> {
                }
            }
            return out;
        }
    }

    public synchronized void onRespawnOrJoin(long nanos) {
        if (closed) {
            return;
        }
        roster.clear();
        watch.clear();
    }

    private void slot(Outbound o, long nanos, List<Stimulus> out) {
        int protocolSlot;
        if (o.window == 0) {
            protocolSlot = o.slot;
        } else if (o.window == -2) {
            protocolSlot = InventoryMirror.fromInventoryIndex(o.slot);
        } else {
            if (o.window == -1 && o.slot == -1) {
                mirror.carried(o.key);
                add(base(o, nanos)
                        .set("window", o.window)
                        .set("slot", o.slot)
                        .set("key", o.key)
                        .set("item_class", Codes.item(o.key))
                        .set("count", o.count)
                        .set("value2", 3), true, out);
                return;
            }
            return;
        }
        if (protocolSlot >= 0) {
            mirror.set(protocolSlot, o.key, o.count);
        }
        add(base(o, nanos)
                .set("window", o.window)
                .set("slot", protocolSlot)
                .set("state_id", o.stateId)
                .set("key", o.key)
                .set("item_class", Codes.item(o.key))
                .set("count", o.count)
                .set("value", o.window == -2 ? o.slot : o.value)
                .set("value2", o.value2 < 0 ? 0 : o.value2), true, out);
    }

    private void windowItems(Outbound o, long nanos, List<Stimulus> out) {
        add(base(o, nanos)
                .set("window", o.window)
                .set("state_id", o.stateId)
                .set("count", o.count)
                .set("key", o.key)
                .set("value", o.value), true, out);
        if (o.window != 0) {
            return;
        }
        for (Outbound.Item item : o.items) {
            if (item.slot() >= InventoryMirror.SLOTS) {
                break;
            }
            String before = mirror.key(item.slot());
            int beforeCount = mirror.count(item.slot());
            String key = Codes.normalize(item.key());
            if (key.equals(before) && beforeCount == item.count()) {
                continue;
            }
            mirror.set(item.slot(), key, item.count());
            Outbound kind = new Outbound(Outbound.Kind.SLOT);
            add(base(kind, nanos)
                    .set("window", 0)
                    .set("slot", item.slot())
                    .set("state_id", o.stateId)
                    .set("key", key)
                    .set("item_class", Codes.item(key))
                    .set("count", item.count())
                    .set("value2", 2), true, out);
        }
        if (o.key != null) {
            mirror.carried(o.key);
        }
    }

    private EventRow base(Outbound o, long nanos) {
        return EventTable.STIMULI.row().stamp(stamp(nanos)).set("kind", o.kind.code());
    }

    private Stimulus add(EventRow row, boolean wantsProbe, List<Stimulus> out) {
        Stimulus s = new Stimulus(row, wantsProbe, (Long) row.get("elapsed_ns"));
        tap(row);
        probes.add(s);
        out.add(s);
        return s;
    }

    public boolean written(List<Stimulus> stimuli, long nanos) {
        synchronized (this) {
            if (closed) {
                return false;
            }
            for (Stimulus s : stimuli) {
                s.writeNs = nanos - startNanos;
            }
            return probes.wantProbe(stimuli);
        }
    }

    public synchronized void probeRequested(int id) {
        probes.probeRequested(id);
    }

    public synchronized void probeFailed() {
        probes.probeFailed();
    }

    public synchronized void pingQueued(int id, long nanos) {
        if (!closed) {
            Stamp st = stamp(nanos);
            ProbeBook.Ping ping = probes.queued(id, st);
            tap(EventTable.PINGS.row()
                    .stamp(st)
                    .set("txn", ping.txn())
                    .set("ping_id", id)
                    .set("reason", ping.reason()));
        }
    }

    public synchronized void pingWritten(int id, long nanos) {
        if (!closed) {
            probes.written(id, nanos - startNanos);
        }
    }

    public synchronized void pongReceived(int id, long nanos) {
        if (!closed) {
            long lostBefore = probes.lost();
            if (probes.answered(id, nanos - startNanos, clientTick, moves)) {
                EventRow row = EventTable.PONGS.row()
                        .stamp(stamp(nanos))
                        .set("txn", probes.ackTxn())
                        .set("ping_id", id)
                        .set("closed", probes.lost() - lostBefore + 1);
                tap(row);
            }
        }
    }

    public synchronized void viewerReset() {
        if (!closed) {
            probes.reset();
        }
    }

    public synchronized List<EnrichJob> takeReady(boolean all) {
        List<EnrichJob> ready = new ArrayList<>();
        Iterator<EnrichJob> it = jobs.iterator();
        while (it.hasNext()) {
            EnrichJob job = it.next();
            if (all || job.postSource != EnrichJob.POST_NONE || serverTick - job.createdTick >= JOB_MAX_TICKS) {
                ready.add(job);
                it.remove();
            }
        }
        jobsDone += ready.size();
        return ready;
    }

    public synchronized int pendingJobs() {
        return jobs.size();
    }

    public synchronized void close() {
        if (closed) {
            return;
        }
        probes.close();
        jobsDropped += jobs.size();
        jobs.clear();
        closed = true;
    }

    public synchronized boolean isClosed() {
        return closed;
    }

    public synchronized InventoryMirror mirrorView() {
        return mirror;
    }

    public synchronized long ackTxn() {
        return probes.ackTxn();
    }

    public synchronized long sentTxn() {
        return probes.sentTxn();
    }

    public synchronized long clientTick() {
        return clientTick;
    }

    public synchronized Map<String, Object> stats() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("stimuli_without_probe", probes.unprobed());
        m.put("stimulus_pings_sent", probes.extraSent());
        m.put("pings_unanswered", probes.lost());
        m.put("pings_in_flight_at_stop", probes.inFlight());
        m.put("context_jobs_done", jobsDone);
        m.put("context_jobs_dropped", jobsDropped);
        m.put("roster_live", roster.liveCount());
        return m;
    }

    public record Seen(int entityClass, double x, double y, double z, HitBox box) {
    }

    public record Settings(int stimulusPingsPerTick, double blockRadius, double playerRadius, double nearRadius) {
        public static final Settings DEFAULTS = new Settings(1, 8.0, 24.0, 16.0);

        public Settings {
            stimulusPingsPerTick = Math.max(0, Math.min(20, stimulusPingsPerTick));
            blockRadius = Math.max(1.0, Math.min(64.0, blockRadius));
            playerRadius = Math.max(1.0, Math.min(128.0, playerRadius));
            nearRadius = Math.max(1.0, Math.min(64.0, nearRadius));
        }
    }

    @FunctionalInterface
    public interface Tap {
        void row(EventRow row);
    }
}
