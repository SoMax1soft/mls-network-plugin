// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.sharedbuffer;

import italy.mlsac.net.clock.Clock;
import italy.mlsac.net.config.core.CoreSettings;
import italy.mlsac.net.config.core.SharedBufferSettings;
import italy.mlsac.net.console.LogTopic;
import italy.mlsac.net.console.PluginLog;
import italy.mlsac.net.scoring.SuspectRoster;
import italy.mlsac.net.scoring.ViolationLedger;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BiFunction;

public final class SharedBuffers {

    static final long ROUND_MILLIS = 500L;
    static final long RETRY_MILLIS = 5000L;
    private static final long FINISH_WAIT_MILLIS = 1500L;
    private static final String CLOCK = "sharedbuffer.round";
    private static final String THREAD = "MLSAC Shared Buffer";

    public record Scope(String name, SuspectRoster roster, ViolationLedger ledger) {
    }

    private final List<Scope> scopes;
    private final PluginLog log;
    private final Clock clock;
    private final BiFunction<SharedBufferSettings, String, BufferStore> stores;
    private volatile Optional<Running> running = Optional.empty();

    public SharedBuffers(List<Scope> scopes, PluginLog log, Clock clock) {
        this(scopes, log, clock, RedisBufferStore::new);
    }

    SharedBuffers(List<Scope> scopes, PluginLog log, Clock clock,
                  BiFunction<SharedBufferSettings, String, BufferStore> stores) {
        this.scopes = List.copyOf(scopes);
        this.log = log;
        this.clock = clock;
        this.stores = stores;
    }

    public synchronized void apply(CoreSettings core) {
        SharedBufferSettings settings = core.sharedBuffer();
        Optional<Setup> wanted = settings.enabled()
                ? Optional.of(new Setup(settings, core.identity().family())) : Optional.empty();
        if (wanted.equals(running.map(Running::setup))) {
            return;
        }
        Optional<ExecutorService> previous = running.map(Running::executor);
        halt(false);
        wanted.ifPresent(setup -> begin(setup, previous));
    }

    public void left(UUID player) {
        running.ifPresent(current -> {
            current.syncs().forEach(sync -> sync.left(player));
            wake(current);
        });
    }

    public synchronized void stop() {
        halt(true);
    }

    public boolean active() {
        return running.isPresent();
    }

    private void begin(Setup setup, Optional<ExecutorService> previous) {
        BufferStore store = stores.apply(setup.settings(), setup.family());
        List<SharedBufferSync> syncs = scopes.stream()
                .map(scope -> new SharedBufferSync(scope.name(), scope.roster(), scope.ledger(), store,
                        setup.settings().keepMillis()))
                .toList();
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, THREAD);
            thread.setDaemon(true);
            return thread;
        });
        Running current = new Running(setup, store, syncs, executor, new Health(), new AtomicBoolean());
        previous.ifPresent(earlier -> executor.execute(() -> awaitFinish(earlier)));
        executor.scheduleWithFixedDelay(() -> round(current), 0L, ROUND_MILLIS, TimeUnit.MILLISECONDS);
        running = Optional.of(current);
        log.info(LogTopic.DETECTION, "Shared buffer on: " + setup.settings().endpoint() + ", family '"
                + setup.family() + "', kept " + setup.settings().keepMinutes() + " min");
    }

    private void halt(boolean wait) {
        Optional<Running> stopping = running;
        running = Optional.empty();
        stopping.ifPresent(current -> {
            try {
                current.executor().execute(() -> finish(current));
            } catch (RejectedExecutionException ignored) {
                current.store().close();
            }
            current.executor().shutdown();
            if (wait) {
                awaitFinish(current.executor());
            }
            log.info(LogTopic.DETECTION, "Shared buffer off");
        });
    }

    private void wake(Running current) {
        if (!current.woken().compareAndSet(false, true)) {
            return;
        }
        try {
            current.executor().execute(() -> {
                current.woken().set(false);
                round(current);
            });
        } catch (RejectedExecutionException stopped) {
            current.woken().set(false);
        }
    }

    private void awaitFinish(ExecutorService executor) {
        try {
            if (!executor.awaitTermination(FINISH_WAIT_MILLIS, TimeUnit.MILLISECONDS)) {
                executor.shutdownNow();
                log.warn(LogTopic.DETECTION, "Shared buffer: Redis did not take the last buffers in time");
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private void round(Running current) {
        long now = clock.wallMillis(CLOCK);
        Health health = current.health();
        if (now < health.retryAt) {
            return;
        }
        try {
            for (SharedBufferSync sync : current.syncs()) {
                sync.round(now);
            }
            if (health.failing) {
                health.failing = false;
                int tracked = current.syncs().stream().mapToInt(SharedBufferSync::tracked).sum();
                log.info(LogTopic.DETECTION, "Shared buffer: Redis is back, " + tracked + " buffer(s) in sync");
            }
        } catch (IOException | RuntimeException failure) {
            health.retryAt = now + RETRY_MILLIS;
            if (!health.failing) {
                health.failing = true;
                log.warn(LogTopic.DETECTION, "Shared buffer: Redis at " + current.setup().settings().endpoint()
                        + " is unavailable (" + failure.getMessage() + "); buffers stay local until it is back");
            }
            log.debug(LogTopic.DETECTION, () -> "Shared buffer round failed: " + failure);
        }
    }

    private void finish(Running current) {
        try {
            for (SharedBufferSync sync : current.syncs()) {
                sync.finish();
            }
        } catch (IOException | RuntimeException failure) {
            log.warn(LogTopic.DETECTION, "Shared buffer: last buffers not saved: " + failure.getMessage());
        } finally {
            current.store().close();
        }
    }

    private record Setup(SharedBufferSettings settings, String family) {
    }

    private record Running(Setup setup, BufferStore store, List<SharedBufferSync> syncs,
                           ScheduledExecutorService executor, Health health, AtomicBoolean woken) {
    }

    private static final class Health {
        private long retryAt;
        private boolean failing;
    }
}
