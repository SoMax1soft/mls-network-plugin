// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.session;

import italy.mlsac.net.crystal.events.EnrichJob;
import italy.mlsac.net.crystal.events.Enricher;
import italy.mlsac.net.crystal.events.EventRecorder;
import italy.mlsac.net.crystal.events.EventRow;
import italy.mlsac.net.crystal.events.EventTable;
import italy.mlsac.net.crystal.events.PlayerFacts;
import italy.mlsac.net.crystal.features.FeatureConfig;
import italy.mlsac.net.crystal.live.CrystalSightings;
import italy.mlsac.net.crystal.windows.WindowConfig;
import italy.mlsac.net.crystal.world.BlockCache;
import italy.mlsac.net.crystal.world.BlockShapes;
import italy.mlsac.net.crystal.world.BukkitChunks;
import italy.mlsac.net.detection.ViewedBodies;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;
import java.util.logging.Logger;
import org.bukkit.World;
import org.bukkit.entity.Player;

public class CrystalSessions {

    public static final String REASON_QUIT = "quit";
    public static final String REASON_DISABLE = "plugin_disable";
    public static final String REASON_OFF = "module_off";
    public static final String AUTO_START = "session_start UNLABELED shadow";
    public static final double RELEVANT_MARGIN = 8.0;
    public static final long STALE_SNAPSHOT_NS = 5000000000L;

    private final Map<UUID, CrystalSession> activeSessions = new ConcurrentHashMap<>();
    private final BlockCache blockCache = new BlockCache();
    private final Map<UUID, Set<Integer>> relevantBy = new ConcurrentHashMap<>();
    private volatile Set<Integer> relevant;
    private volatile boolean relevantDirty;
    private volatile boolean relevantOff;
    private volatile FlareWorker worker = FlareWorker.INLINE;
    private volatile ChunkGrabber chunkGrabber = BukkitChunks::grab;
    private volatile LongSupplier clock = System::nanoTime;
    private final AtomicLong recordedTicks = new AtomicLong();
    private final AtomicLong recordedNs = new AtomicLong();
    private volatile long recordedMaxNs;
    private final AtomicLong otherTicks = new AtomicLong();
    private final AtomicLong otherNs = new AtomicLong();
    private final AtomicLong skippedTicks = new AtomicLong();
    private final AtomicLong grabs = new AtomicLong();
    private final AtomicLong workerDropped = new AtomicLong();
    private final AtomicLong started = new AtomicLong();
    private long evictCounter;
    private final Map<UUID, PlayerSnapshot> playerSnapshots = new ConcurrentHashMap<>();
    private final Logger logger;
    public static final EventRecorder.Settings LIVE_EVENTS = new EventRecorder.Settings(0,
            EventRecorder.Settings.DEFAULTS.blockRadius(), EventRecorder.Settings.DEFAULTS.playerRadius(),
            EventRecorder.Settings.DEFAULTS.nearRadius());
    private final ViewedBodies bodies;
    private final CrystalSightings crystals;
    private volatile EventRecorder.Settings eventSettings = LIVE_EVENTS;
    private volatile WindowConfig windowConfig = WindowConfig.DEFAULTS.withMode(WindowConfig.Mode.RECORD);
    private volatile FeatureConfig featureConfig = FeatureConfig.DEFAULTS;
    private volatile CrystalSession.GridHook gridHook;
    private volatile int gridCapacity;

    public CrystalSessions(Logger logger, ViewedBodies bodies, CrystalSightings crystals) {
        this.logger = logger;
        this.bodies = bodies;
        this.crystals = crystals;
    }

    public void setGridHook(CrystalSession.GridHook hook, int capacity) {
        gridHook = hook;
        gridCapacity = capacity;
    }

    public void setEventSettings(EventRecorder.Settings settings) {
        if (settings != null) {
            eventSettings = settings;
        }
    }

    public EventRecorder.Settings eventSettings() {
        return eventSettings;
    }

    public void setWindowConfig(WindowConfig config) {
        if (config != null) {
            windowConfig = config.withMode(WindowConfig.Mode.RECORD);
        }
    }

    public void setFeatureConfig(FeatureConfig config) {
        if (config != null) {
            featureConfig = config;
        }
    }

    public CrystalSightings crystals() {
        return crystals;
    }

    public synchronized boolean startSession(Player player) {
        UUID playerId = player.getUniqueId();
        if (activeSessions.containsKey(playerId)) {
            return false;
        }
        CrystalSession session = new CrystalSession(playerId, player.getName(), clock.getAsLong(), eventSettings,
                windowConfig, featureConfig, gridHook, gridCapacity);
        EventRecorder events = session.events();
        try {
            events.setSelf(player.getEntityId());
        } catch (RuntimeException ignored) {
        }
        Map<Integer, double[]> seed = new HashMap<>();
        bodies.acknowledgedPlayers(playerId)
                .ifPresent(players -> players.forEach((id, at) -> seed.put(id, new double[]{2.0, at[0], at[1], at[2]})));
        crystals.crystals(playerId).forEach((id, at) -> seed.put(id, new double[]{1.0, at[0], at[1], at[2]}));
        if (!seed.isEmpty()) {
            events.seedRoster(seed);
        }
        events.marker("system", AUTO_START, "", clock.getAsLong());
        activeSessions.put(playerId, session);
        started.incrementAndGet();
        return true;
    }

    public void handlePlayerQuit(UUID playerId) {
        if (activeSessions.containsKey(playerId)) {
            stopSession(playerId, REASON_QUIT);
        }
        playerSnapshots.remove(playerId);
    }

    public synchronized void stopSession(UUID playerId, String reason) {
        CrystalSession session = activeSessions.remove(playerId);
        if (session == null) {
            return;
        }
        relevantBy.remove(playerId);
        if (relevantBy.isEmpty()) {
            relevantOff = true;
        }
        relevantDirty = true;
        worker.call(() -> {
            session.close(reason);
            return null;
        });
    }

    public synchronized void stopAllSessions(String reason) {
        for (CrystalSession session : activeSessions.values().toArray(new CrystalSession[0])) {
            stopSession(session.getUuid(), reason);
        }
        playerSnapshots.clear();
    }

    public boolean hasActiveSession(UUID playerId) {
        return activeSessions.containsKey(playerId);
    }

    public boolean noSessions() {
        return activeSessions.isEmpty();
    }

    public CrystalSession getSession(UUID playerId) {
        return activeSessions.get(playerId);
    }

    public Collection<CrystalSession> getActiveSessions() {
        return Collections.unmodifiableCollection(activeSessions.values());
    }

    public int getActiveSessionCount() {
        return activeSessions.size();
    }

    public long sessionsStarted() {
        return started.get();
    }

    public void onTeleport(Player player) {
        playerSnapshots.remove(player.getUniqueId());
    }

    public void onClientTickEnd(Player player, long nanos) {
        CrystalSession session = activeSessions.get(player.getUniqueId());
        if (session != null) {
            session.onTickEnd(nanos);
        }
    }

    public void onTeleportConfirm(Player player) {
        CrystalSession session = activeSessions.get(player.getUniqueId());
        if (session != null) {
            session.onTeleportConfirm();
        }
    }

    public boolean needsMovementEvents(Player player) {
        return activeSessions.containsKey(player.getUniqueId());
    }

    public void onMovement(Player player, Movement movement) {
        CrystalSession session = activeSessions.get(player.getUniqueId());
        if (session != null) {
            session.processMovement(movement, playerSnapshots.get(player.getUniqueId()));
        }
    }

    public void onServerTick(Player player) {
        if (activeSessions.isEmpty()) {
            return;
        }
        long start = System.nanoTime();
        long t0 = clock.getAsLong();
        UUID playerId = player.getUniqueId();
        CrystalSession session = activeSessions.get(playerId);
        if (session == null) {
            Set<Integer> rel = relevant();
            if (rel != null && !rel.contains(player.getEntityId())) {
                skippedTicks.incrementAndGet();
                return;
            }
        }
        PlayerSnapshot snapshot = PlayerSnapshot.capture(player, t0, false);
        PlayerSnapshot previous = playerSnapshots.put(playerId, snapshot);
        if (session == null) {
            otherTicks.incrementAndGet();
            otherNs.addAndGet(System.nanoTime() - start);
            return;
        }
        TickFacts facts = TickFacts.capture(player, !session.events().mirrorSeeded());
        BlockCache.Grab grab = null;
        if (snapshot.worldId() != null) {
            int pcx = (int) Math.floor(snapshot.x()) >> 4;
            int pcz = (int) Math.floor(snapshot.z()) >> 4;
            long[] want = blockCache.plan(snapshot.worldId(), pcx, pcz, t0);
            if (want != null) {
                int cx = (int) want[0];
                int cz = (int) want[1];
                blockCache.begin(snapshot.worldId(), cx, cz);
                try {
                    grab = chunkGrabber.grab(player.getWorld(), cx, cz);
                } catch (RuntimeException | LinkageError ignored) {
                    grab = null;
                }
                if (grab == null) {
                    blockCache.abort(snapshot.worldId(), cx, cz);
                } else {
                    grabs.incrementAndGet();
                }
            }
        }
        BlockCache.Grab chunk = grab;
        if (!worker.submit(() -> tickWork(playerId, session, snapshot, previous, facts, chunk, t0))) {
            workerDropped.incrementAndGet();
            if (chunk != null) {
                blockCache.abort(snapshot.worldId(), chunk.cx(), chunk.cz());
            }
        }
        long dt = System.nanoTime() - start;
        recordedTicks.incrementAndGet();
        recordedNs.addAndGet(dt);
        if (dt > recordedMaxNs) {
            recordedMaxNs = dt;
        }
    }

    private void tickWork(UUID playerId, CrystalSession session, PlayerSnapshot snapshot, PlayerSnapshot previous,
            TickFacts facts, BlockCache.Grab grab, long now) {
        if (grab != null) {
            blockCache.install(grab, now);
        }
        if (session.isClosed()) {
            return;
        }
        if (previous != null
                && (!previous.worldId().equals(snapshot.worldId()) || previous.alive() != snapshot.alive())) {
            session.onDiscontinuity();
        }
        session.onServerTick();
        serverTickEvents(playerId, session, snapshot, facts, now);
        session.pumpWindows();
        if (snapshot.worldId() != null) {
            blockCache.touch(snapshot.worldId(), (int) Math.floor(snapshot.x()) >> 4,
                    (int) Math.floor(snapshot.z()) >> 4, now);
            if ((++evictCounter & 255L) == 0L) {
                blockCache.evict(now);
            }
        }
        updateRelevant(playerId, snapshot);
    }

    private void updateRelevant(UUID playerId, PlayerSnapshot self) {
        Map<Integer, double[]> seen = bodies.acknowledgedPlayers(playerId).orElse(null);
        if (seen == null) {
            relevantBy.remove(playerId);
            relevantOff = true;
            relevantDirty = true;
            return;
        }
        double radius = eventSettings.playerRadius() + RELEVANT_MARGIN;
        double r2 = radius * radius;
        Set<Integer> near = new HashSet<>();
        seen.forEach((id, at) -> {
            double dx = at[0] - self.x();
            double dy = at[1] - self.y();
            double dz = at[2] - self.z();
            if (dx * dx + dy * dy + dz * dz <= r2) {
                near.add(id);
            }
        });
        relevantBy.put(playerId, near);
        relevantOff = false;
        relevantDirty = true;
    }

    Set<Integer> relevant() {
        return relevantDirty ? rebuildRelevant() : relevant;
    }

    private synchronized Set<Integer> rebuildRelevant() {
        if (relevantDirty) {
            relevantDirty = false;
            if (relevantOff) {
                relevant = null;
            } else {
                Set<Integer> all = new HashSet<>();
                for (Set<Integer> s : relevantBy.values()) {
                    all.addAll(s);
                }
                relevant = all;
            }
        }
        return relevant;
    }

    public void onBlockChange(UUID viewerId, int x, int y, int z, String key, boolean solid, int charges) {
        PlayerSnapshot snap = playerSnapshots.get(viewerId);
        if (snap != null) {
            blockCache.update(snap.worldId(), x, y, z, BlockShapes.of(key, solid, charges));
        }
    }

    public BlockCache blockCache() {
        return blockCache;
    }

    public void setWorker(FlareWorker worker) {
        this.worker = worker == null ? FlareWorker.INLINE : worker;
    }

    public FlareWorker worker() {
        return worker;
    }

    public void setClock(LongSupplier clock) {
        this.clock = clock == null ? System::nanoTime : clock;
    }

    public void setChunkGrabber(ChunkGrabber grabber) {
        if (grabber != null) {
            chunkGrabber = grabber;
        }
    }

    public Map<String, Object> mainThreadStats() {
        Map<String, Object> m = new LinkedHashMap<>();
        long ticks = recordedTicks.get();
        long others = otherTicks.get();
        m.put("recorded_ticks", ticks);
        m.put("recorded_avg_us", ticks == 0L ? 0.0 : recordedNs.get() / 1000.0 / ticks);
        m.put("recorded_max_us", recordedMaxNs / 1000.0);
        m.put("nearby_ticks", others);
        m.put("nearby_avg_us", others == 0L ? 0.0 : otherNs.get() / 1000.0 / others);
        m.put("skipped_ticks", skippedTicks.get());
        m.put("chunk_grabs", grabs.get());
        m.put("worker_dropped", workerDropped.get());
        m.put("sessions_started", started.get());
        m.put("worker", worker.stats());
        m.put("block_cache", blockCache.stats());
        return m;
    }

    private void serverTickEvents(UUID playerId, CrystalSession session, PlayerSnapshot self, TickFacts facts,
            long now) {
        EventRecorder events = session.events();
        if (events.isClosed()) {
            return;
        }
        if (facts.entityId() >= 0) {
            events.setSelf(facts.entityId());
        }
        if (!events.mirrorSeeded() && facts.inventory() != null) {
            PlayerFacts.Inventory inv = facts.inventory();
            events.seedMirror(inv.keys(), inv.counts(), inv.selected());
        }
        Map<Integer, double[]> seenPlayers = bodies.acknowledgedPlayers(playerId).orElse(Map.of());
        double radius = events.settings().playerRadius();
        List<Enricher.Enemy> enemies = new ArrayList<>();
        PlayerSnapshot nearest = null;
        double nearestDist = Double.POSITIVE_INFINITY;
        EventRow selfRow = playerRow(self, true, 0.0, null);
        try {
            selfRow.set("health", facts.health()).set("absorption", facts.absorption());
        } catch (RuntimeException | LinkageError ignored) {
        }
        events.emit(selfRow, now);
        for (PlayerSnapshot other : playerSnapshots.values()) {
            if (other == null || other.playerId().equals(self.playerId()) || !other.worldId().equals(self.worldId())
                    || self.capturedNanos() - other.capturedNanos() > STALE_SNAPSHOT_NS) {
                continue;
            }
            double dx = other.x() - self.x();
            double dy = other.y() - self.y();
            double dz = other.z() - self.z();
            double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (dist > radius) {
                continue;
            }
            double[] seen = seenPlayers.get(other.entityId());
            events.emit(playerRow(other, false, dist, seen), now);
            if (!other.alive() || other.gameMode() == 3) {
                continue;
            }
            enemies.add(new Enricher.Enemy(other.entityId(), other.x(), other.y(), other.z(),
                    other.width(), other.height(), seen != null, seen == null ? 0.0 : seen[0],
                    seen == null ? 0.0 : seen[1], seen == null ? 0.0 : seen[2]));
            if (dist < nearestDist) {
                nearestDist = dist;
                nearest = other;
            }
        }
        if (nearest != null) {
            events.setFocus(nearest.x(), nearest.y(), nearest.z());
        } else {
            events.clearFocus();
        }
        List<EnrichJob> jobs = events.takeReady(false);
        if (jobs.isEmpty()) {
            return;
        }
        Enricher.Env env = new Enricher.Env(blockCache, self.worldId(), self.eyeHeight(), facts.blockReach(),
                self.reach(), facts.heldSlot(), facts.mainItem(), facts.offItem(), enemies);
        boolean combat = false;
        for (EnrichJob job : jobs) {
            try {
                Enricher.Result result = Enricher.build(job, env);
                events.emit(result.row(), clock.getAsLong());
                combat |= result.nearPlayer();
            } catch (RuntimeException e) {
                logger.fine("[Crystal] context row failed: " + e);
            }
        }
        if (combat) {
            session.onCombatAction();
        }
    }

    private static EventRow playerRow(PlayerSnapshot p, boolean self, double dist, double[] seen) {
        EventRow row = EventTable.PLAYERS.row()
                .set("entity_id", p.entityId())
                .set("self", self)
                .set("x", p.x())
                .set("y", p.y())
                .set("z", p.z())
                .set("width", p.width())
                .set("height", p.height())
                .set("eye_height", p.eyeHeight())
                .set("sneaking", p.sneaking())
                .set("sprinting", p.sprinting())
                .set("riding", p.riding())
                .set("game_mode", p.gameMode())
                .set("alive", p.alive())
                .set("dist", dist)
                .set("seen_valid", seen != null);
        if (seen != null) {
            row.set("seen_x", seen[0]).set("seen_y", seen[1]).set("seen_z", seen[2]);
        }
        return row;
    }

    public List<CrystalSession> sessionsNear(UUID world, double x, double y, double z, double radius) {
        List<CrystalSession> out = new ArrayList<>();
        for (CrystalSession session : activeSessions.values()) {
            PlayerSnapshot snap = playerSnapshots.get(session.getUuid());
            if (snap == null || world == null || !world.equals(snap.worldId())) {
                continue;
            }
            double dx = snap.x() - x;
            double dy = snap.y() - y;
            double dz = snap.z() - z;
            if (dx * dx + dy * dy + dz * dz <= radius * radius) {
                out.add(session);
            }
        }
        return out;
    }

    public boolean mark(UUID playerId, String source, String text, String operator) {
        CrystalSession session = activeSessions.get(playerId);
        if (session == null || session.isClosed()) {
            return false;
        }
        session.events().marker(source, text, operator, clock.getAsLong());
        return true;
    }

    public void systemMarker(Player player, String text) {
        if (player != null) {
            mark(player.getUniqueId(), "system", text, "");
        }
    }

    public void onDiscontinuity(Player player) {
        playerSnapshots.remove(player.getUniqueId());
        CrystalSession session = activeSessions.get(player.getUniqueId());
        if (session != null) {
            session.onDiscontinuity();
        }
    }

    @FunctionalInterface
    public interface ChunkGrabber {

        BlockCache.Grab grab(World world, int cx, int cz);
    }
}
