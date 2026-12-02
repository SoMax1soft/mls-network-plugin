// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal;

import italy.mlsac.net.backend.FlareReply;
import italy.mlsac.net.bus.Subscription;
import italy.mlsac.net.config.ConfigApplied;
import italy.mlsac.net.config.EffectiveConfig;
import italy.mlsac.net.config.crystal.CrystalSettings;
import italy.mlsac.net.console.LogTopic;
import italy.mlsac.net.crystal.live.CrystalEngine;
import italy.mlsac.net.crystal.score.CrystalScorer;
import italy.mlsac.net.detection.CrystalVerdict;
import italy.mlsac.net.detection.ViewedBodies;
import italy.mlsac.net.lifecycle.PlayerTick;
import italy.mlsac.net.lifecycle.ServerTick;
import italy.mlsac.net.module.CoreServices;
import italy.mlsac.net.module.PluginModule;
import italy.mlsac.net.packet.PacketLayer;
import italy.mlsac.net.schedule.TaskLane;
import italy.mlsac.net.schedule.TaskTicket;
import italy.mlsac.net.schedule.TaskTiming;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import org.bukkit.plugin.Plugin;

public final class CrystalAssembly implements PluginModule {

    static final long CHECK_TICKS = 200L;
    private static final String PAUSE_CLOCK = "crystal.pause";

    public interface EngineFactory {
        CrystalEngine create(Plugin plugin, boolean folia, CrystalScorer scorer, CrystalEngine.Hooks hooks,
                             PacketLayer packets, ViewedBodies bodies);
    }

    private final CoreServices core;
    private final ViewedBodies bodies;
    private final EngineFactory factory;
    private final CrystalScorer scorer;
    private final List<Subscription> subscriptions = new ArrayList<>();
    private volatile CrystalSettings settings;
    private volatile boolean detectionEnabled;
    private volatile long pausedUntil;
    private volatile CrystalEngine engine;
    private Optional<TaskTicket> check = Optional.empty();

    public CrystalAssembly(CoreServices core, ViewedBodies bodies) {
        this(core, bodies, CrystalEngine::new);
    }

    public CrystalAssembly(CoreServices core, ViewedBodies bodies, EngineFactory factory) {
        this.core = Objects.requireNonNull(core, "core");
        this.bodies = Objects.requireNonNull(bodies, "bodies");
        this.factory = Objects.requireNonNull(factory, "factory");
        EffectiveConfig initial = core.config().get();
        this.settings = initial.crystal();
        this.detectionEnabled = initial.detection().enabled();
        Function<byte[], CompletableFuture<FlareReply>> backend = body -> core.backend().scoreFlare(body);
        this.scorer = new CrystalScorer(backend, kind -> settings.scores(kind), new CrystalScorer.Outlet() {
            @Override
            public void verdict(CrystalVerdict verdict) {
                core.bus().publish(verdict);
            }

            @Override
            public void disabled(int status, String code, long pauseMillis) {
                pause(status, code, pauseMillis);
            }
        }, core.buildVersion(), () -> core.clock().wallMillis(PAUSE_CLOCK));
        this.scorer.presetName(() -> core.config().get().core().preset().bodyValue());
    }

    @Override
    public String name() {
        return "crystal";
    }

    @Override
    public void start() {
        subscriptions.add(core.bus().subscribe(ConfigApplied.class, this::configApplied));
        subscriptions.add(core.bus().subscribe(ServerTick.class, tick -> {
            CrystalEngine current = engine;
            if (current != null) {
                current.serverTick();
            }
        }));
        subscriptions.add(core.bus().subscribe(PlayerTick.class, tick -> {
            CrystalEngine current = engine;
            if (current != null) {
                current.playerTick(tick.player());
            }
        }));
        check = Optional.of(core.scheduler().submit(TaskLane.MAIN, TaskTiming.repeating(CHECK_TICKS, CHECK_TICKS),
                this::reconcile));
        reconcile();
    }

    @Override
    public void stop() {
        check.ifPresent(TaskTicket::cancel);
        check = Optional.empty();
        subscriptions.forEach(Subscription::cancel);
        subscriptions.clear();
        stopEngine("plugin_disable");
    }

    private void configApplied(ConfigApplied applied) {
        settings = applied.current().crystal();
        detectionEnabled = applied.current().detection().enabled();
        core.scheduler().submit(TaskLane.MAIN, TaskTiming.immediately(), this::reconcile);
    }

    boolean wanted() {
        return detectionEnabled && settings.anyKindOn()
                && core.clock().wallMillis(PAUSE_CLOCK) >= pausedUntil && core.host().plugin().isPresent();
    }

    synchronized void reconcile() {
        boolean want = wanted();
        if (want && engine == null) {
            Plugin plugin = core.host().plugin().orElseThrow();
            CrystalEngine created = factory.create(plugin, core.platform().folia(), scorer, new CrystalEngine.Hooks() {
                @Override
                public boolean worldAllowed(String world) {
                    return settings.worlds().allows(world);
                }

                @Override
                public boolean placeAllowed(UUID player) {
                    return !core.regions().lastKnownCrystal(player);
                }

                @Override
                public boolean bypass(UUID player) {
                    return core.standings().standing(player).bypass();
                }
            }, core.packets(), bodies);
            try {
                created.start();
                engine = created;
                core.log().info(LogTopic.DETECTION, "[Flare] crystal detection is on (test mode)");
            } catch (RuntimeException | LinkageError failure) {
                core.log().warn(LogTopic.DETECTION, "[Flare] crystal detection could not start: " + failure);
                created.stop();
            }
        } else if (!want && engine != null) {
            stopEngine("module_off");
        }
    }

    private synchronized void stopEngine(String reason) {
        CrystalEngine current = engine;
        engine = null;
        if (current != null) {
            current.stop();
            core.log().info(LogTopic.DETECTION, "[Flare] crystal detection is off (" + reason + ")");
        }
    }

    void pause(int status, String code, long millis) {
        pausedUntil = core.clock().wallMillis(PAUSE_CLOCK) + millis;
        core.log().warn(LogTopic.DETECTION, "[Flare] the backend refused crystal scoring (HTTP " + status
                + (code == null || code.isEmpty() ? "" : " " + code) + "), paused for " + millis / 60_000L + " min");
        core.scheduler().submit(TaskLane.MAIN, TaskTiming.immediately(), this::reconcile);
    }

    public Optional<CrystalEngine> engine() {
        return Optional.ofNullable(engine);
    }

    public CrystalScorer scorer() {
        return scorer;
    }

    public Map<String, Object> stats() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("wanted", wanted());
        m.put("paused_ms_left", Math.max(0L, pausedUntil - core.clock().wallMillis(PAUSE_CLOCK)));
        m.put("scorer", scorer.stats());
        CrystalEngine current = engine;
        if (current != null) {
            m.put("engine", current.stats());
        }
        return m;
    }
}
