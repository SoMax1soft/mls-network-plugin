// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.live;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.PacketEventsAPI;
import com.github.retrooper.packetevents.event.PacketListenerCommon;
import italy.mlsac.net.crystal.events.EventPacketListener;
import italy.mlsac.net.crystal.events.ServerEventListener;
import italy.mlsac.net.crystal.listen.PlayerListener;
import italy.mlsac.net.crystal.listen.RotationListener;
import italy.mlsac.net.crystal.listen.TeleportListener;
import italy.mlsac.net.crystal.score.CrystalScorer;
import italy.mlsac.net.crystal.session.CombatGate;
import italy.mlsac.net.crystal.session.CrystalSession;
import italy.mlsac.net.crystal.session.CrystalSessions;
import italy.mlsac.net.crystal.session.FlareWorker;
import italy.mlsac.net.crystal.session.RegionGate;
import italy.mlsac.net.detection.ViewedBodies;
import italy.mlsac.net.packet.PacketLayer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

public final class CrystalEngine {

    public static final double GATE_RADIUS = 32.0;
    public static final long GATE_IDLE_NANOS = 75000000000L;
    public static final List<String> GATE_ITEMS = List.of("end_crystal", "respawn_anchor");
    public static final long SHUTDOWN_WAIT_MILLIS = 2000L;

    private final Plugin plugin;
    private final Logger logger;
    private final boolean folia;
    private final Hooks hooks;
    private final CrystalSightings crystals = new CrystalSightings();
    private final PingTap pings;
    private final CrystalSessions sessions;
    private final FlareWorker worker;
    private final CombatGate gate;
    private final RegionGate regionGate;
    private final List<Listener> bukkitListeners = new ArrayList<>();
    private final List<PacketListenerCommon> packetListeners = new ArrayList<>();
    private final RotationListener rotation;
    private final Supplier<List<PacketListenerCommon>> packetFactory;
    private final Predicate<String> worldAllowed;
    private volatile boolean running;
    private final long[] tickCosts = new long[4096];
    private long tickCount;
    private long tickNanos;

    public CrystalEngine(Plugin plugin, boolean folia, CrystalScorer scorer, Hooks hooks, PacketLayer packets,
            ViewedBodies bodies) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.folia = folia;
        this.hooks = hooks;
        this.worldAllowed = hooks::worldAllowed;
        this.sessions = new CrystalSessions(logger, bodies, crystals);
        this.pings = new PingTap(packets, sessions, bodies, System::nanoTime);
        this.worker = new FlareWorker(logger, FlareWorker.DEFAULT_CAPACITY);
        sessions.setWorker(worker);
        sessions.setGridHook(scorer, 8192);
        this.gate = new CombatGate(GATE_RADIUS, GATE_IDLE_NANOS, GATE_ITEMS);
        this.regionGate = new RegionGate(GATE_RADIUS, GATE_IDLE_NANOS, GATE_ITEMS);
        this.rotation = new RotationListener(sessions);
        this.packetFactory = () -> List.of(crystals, new EventPacketListener(sessions, crystals, bodies, logger),
                rotation);
    }

    public PingTap pings() {
        return pings;
    }

    public CrystalSessions sessions() {
        return sessions;
    }

    public CrystalSightings crystals() {
        return crystals;
    }

    public synchronized void start() {
        if (running) {
            return;
        }
        worker.start();
        bukkitListeners.add(new PlayerListener(sessions, crystals, rotation));
        bukkitListeners.add(new TeleportListener(sessions));
        bukkitListeners.add(new ServerEventListener(sessions));
        bukkitListeners.add(new GateQuitListener(this));
        for (Listener listener : bukkitListeners) {
            try {
                Bukkit.getPluginManager().registerEvents(listener, plugin);
            } catch (RuntimeException | LinkageError failure) {
                logger.warning("[Flare] a server event listener is off on this server: " + failure);
            }
        }
        PacketEventsAPI<?> api = PacketEvents.getAPI();
        packetListeners.addAll(packetFactory.get());
        for (PacketListenerCommon listener : packetListeners) {
            api.getEventManager().registerListener(listener);
        }
        pings.start();
        running = true;
    }

    public synchronized void stop() {
        if (!running) {
            return;
        }
        running = false;
        for (Listener listener : bukkitListeners) {
            HandlerList.unregisterAll(listener);
        }
        bukkitListeners.clear();
        try {
            PacketEventsAPI<?> api = PacketEvents.getAPI();
            if (api != null && api.isInitialized()) {
                for (PacketListenerCommon listener : packetListeners) {
                    api.getEventManager().unregisterListener(listener);
                }
            }
        } catch (RuntimeException | LinkageError failure) {
            logger.warning("[Flare] packet listener shutdown: " + failure);
        }
        packetListeners.clear();
        pings.stop();
        sessions.stopAllSessions(CrystalSessions.REASON_OFF);
        if (!worker.shutdown(SHUTDOWN_WAIT_MILLIS)) {
            logger.warning("[Flare] worker did not stop in time");
        }
        crystals.forgetAll();
    }

    public boolean running() {
        return running;
    }

    public void serverTick() {
        if (!running || folia) {
            return;
        }
        tickOnline(Bukkit.getOnlinePlayers());
    }

    public void tickOnline(Collection<? extends Player> online) {
        long t0 = System.nanoTime();
        for (Player player : online) {
            sessions.onServerTick(player);
        }
        CombatGate.Decision decision = gate.decide(online, sessions, System.nanoTime(), worldAllowed,
                hooks::placeAllowed);
        for (UUID id : decision.stop()) {
            sessions.stopSession(id, CombatGate.REASON_IDLE);
        }
        for (Player player : decision.start()) {
            startSession(player);
        }
        record(System.nanoTime() - t0);
    }

    public void playerTick(UUID id) {
        if (!running || !folia) {
            return;
        }
        Player player = Bukkit.getPlayer(id);
        if (player == null) {
            return;
        }
        long t0 = System.nanoTime();
        sessions.onServerTick(player);
        switch (regionGate.decideOne(player, sessions.getSession(id), System.nanoTime(), worldAllowed,
                hooks::placeAllowed)) {
            case START -> startSession(player);
            case STOP -> sessions.stopSession(id, CombatGate.REASON_IDLE);
            default -> {
            }
        }
        record(System.nanoTime() - t0);
    }

    void quit(UUID id) {
        regionGate.forget(id);
    }

    private void startSession(Player player) {
        if (hooks.bypass(player.getUniqueId())) {
            return;
        }
        try {
            sessions.startSession(player);
        } catch (RuntimeException failure) {
            logger.warning("[Flare] could not start crystal capture for " + player.getName() + ": " + failure);
        }
    }

    private synchronized void record(long nanos) {
        tickCosts[(int) (tickCount & 4095L)] = nanos;
        tickCount++;
        tickNanos += nanos;
    }

    public synchronized Map<String, Object> stats() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("running", running);
        m.put("folia", folia);
        m.put("sessions", sessions.getActiveSessionCount());
        m.put("tick_calls", tickCount);
        m.put("tick_avg_us", tickCount == 0L ? 0.0 : tickNanos / 1000.0 / tickCount);
        m.put("gate", gate.stats());
        m.put("main_thread", sessions.mainThreadStats());
        return m;
    }

    static final class GateQuitListener implements Listener {

        private final CrystalEngine engine;

        GateQuitListener(CrystalEngine engine) {
            this.engine = engine;
        }

        @EventHandler(priority = EventPriority.MONITOR)
        public void onQuit(PlayerQuitEvent event) {
            engine.quit(event.getPlayer().getUniqueId());
        }
    }

    public interface Hooks {

        boolean worldAllowed(String world);

        default boolean placeAllowed(UUID player) {
            return true;
        }

        boolean bypass(UUID player);
    }
}
