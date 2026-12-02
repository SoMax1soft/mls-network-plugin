// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.score;

import italy.mlsac.net.backend.FlareReply;
import italy.mlsac.net.crystal.grid.GridSpec6;
import italy.mlsac.net.crystal.grid.TickGrid;
import italy.mlsac.net.crystal.session.CrystalSession;
import italy.mlsac.net.crystal.windows.Window;
import italy.mlsac.net.crystal.windows.WindowTables;
import italy.mlsac.net.detection.CrystalVerdict;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

public final class CrystalScorer implements CrystalSession.GridHook {

    public static final int MAX_IN_FLIGHT = 16;
    public static final int ERRORS_BEFORE_PAUSE = 5;
    public static final long DISABLED_PAUSE_MILLIS = 600000L;
    public static final long ERROR_PAUSE_MILLIS = 60000L;

    private static final int VALID_INDEX = WindowTables.windowColumns().indexOf("fv_valid");
    private static final String FEATURE_PREFIX = "f_to_";
    private static final List<String> FEATURE_NAMES = new ArrayList<>();
    private static final int[] FEATURE_INDEX;

    static {
        List<String> columns = WindowTables.windowColumns();
        List<Integer> idx = new ArrayList<>();
        for (int i = 0; i < columns.size(); i++) {
            if (columns.get(i).startsWith(FEATURE_PREFIX)) {
                FEATURE_NAMES.add(columns.get(i));
                idx.add(i);
            }
        }
        FEATURE_INDEX = idx.stream().mapToInt(Integer::intValue).toArray();
    }

    private final Function<byte[], CompletableFuture<FlareReply>> backend;
    private final Predicate<String> kindScored;
    private final Outlet outlet;
    private final String pluginVersion;
    private final LongSupplier clock;
    private final AtomicInteger inFlight = new AtomicInteger();
    private final AtomicInteger consecutiveErrors = new AtomicInteger();
    private volatile long pausedUntil;
    private volatile Supplier<Optional<String>> preset = Optional::empty;
    private final AtomicLong windows = new AtomicLong();
    private final AtomicLong skippedKind = new AtomicLong();
    private final AtomicLong clipped = new AtomicLong();
    private final AtomicLong invalid = new AtomicLong();
    private final AtomicLong sent = new AtomicLong();
    private final AtomicLong sentSix = new AtomicLong();
    private final AtomicLong scored = new AtomicLong();
    private final AtomicLong dropped = new AtomicLong();
    private final AtomicLong limited = new AtomicLong();
    private final AtomicLong failed = new AtomicLong();
    private final AtomicLong buildNanos = new AtomicLong();

    public CrystalScorer(Function<byte[], CompletableFuture<FlareReply>> backend, Predicate<String> kindScored,
            Outlet outlet, String pluginVersion, LongSupplier clockMillis) {
        this.backend = backend;
        this.kindScored = kindScored;
        this.outlet = outlet;
        this.pluginVersion = pluginVersion == null ? "" : pluginVersion;
        this.clock = clockMillis;
    }

    public void presetName(Supplier<Optional<String>> source) {
        preset = source == null ? Optional::empty : source;
    }

    public static int valid(Object[] values) {
        if (values == null || VALID_INDEX < 0 || VALID_INDEX >= values.length) {
            return -1;
        }
        Object v = values[VALID_INDEX];
        if (v instanceof Boolean b) {
            return b ? 1 : 0;
        }
        if (v instanceof Number n) {
            return n.intValue() != 0 ? 1 : 0;
        }
        return -1;
    }

    public static Map<String, Double> features(Object[] values) {
        Map<String, Double> out = new LinkedHashMap<>();
        for (int i = 0; i < FEATURE_INDEX.length; i++) {
            int at = FEATURE_INDEX[i];
            Object v = values == null || at >= values.length ? null : values[at];
            out.put(FEATURE_NAMES.get(i), v instanceof Number n ? n.doubleValue() : null);
        }
        return out;
    }

    @Override
    public void window(CrystalSession session, Window window, Object[] values, TickGrid.Result grid) {
        windows.incrementAndGet();
        String kind = window.kind().code();
        if (!kindScored.test(kind)) {
            skippedKind.incrementAndGet();
            return;
        }
        if (grid.clipped()) {
            clipped.incrementAndGet();
            return;
        }
        int valid = valid(values);
        if (valid == 0) {
            invalid.incrementAndGet();
            return;
        }
        if (clock.getAsLong() < pausedUntil) {
            dropped.incrementAndGet();
            return;
        }
        if (inFlight.incrementAndGet() > MAX_IN_FLIGHT) {
            inFlight.decrementAndGet();
            dropped.incrementAndGet();
            return;
        }
        long t0 = System.nanoTime();
        FlareWindow w = new FlareWindow(window.id(), window.episodeId(), kind, session.getUuid().toString(),
                session.getPlayerName(), clock.getAsLong(), window.trigger().seq(), grid.tl(), grid.length(), valid,
                grid.input(), pluginVersion, features(values), preset.get().orElse(null), grid.spec(), grid.channels());
        byte[] body;
        try {
            body = w.body();
        } catch (RuntimeException failure) {
            inFlight.decrementAndGet();
            failed.incrementAndGet();
            return;
        }
        buildNanos.addAndGet(System.nanoTime() - t0);
        sent.incrementAndGet();
        if (GridSpec6.VERSION.equals(grid.spec())) {
            sentSix.incrementAndGet();
        }
        CompletableFuture<FlareReply> reply;
        try {
            reply = backend.apply(body);
        } catch (RuntimeException failure) {
            inFlight.decrementAndGet();
            failed.incrementAndGet();
            return;
        }
        reply.whenComplete((answer, error) -> {
            inFlight.decrementAndGet();
            answered(session, w, error != null ? new FlareReply.Failed(String.valueOf(error)) : answer);
        });
    }

    void answered(CrystalSession session, FlareWindow w, FlareReply reply) {
        if (reply instanceof FlareReply.Scored s) {
            consecutiveErrors.set(0);
            scored.incrementAndGet();
            String kind = s.kind() == null || s.kind().isBlank() ? w.kind() : s.kind();
            outlet.verdict(new CrystalVerdict(session.getUuid(), session.getPlayerName(), kind, s.probability(),
                    s.threshold(), w.windowId(), s.modelVersion()));
        } else if (reply instanceof FlareReply.Disabled d) {
            pausedUntil = clock.getAsLong() + DISABLED_PAUSE_MILLIS;
            outlet.disabled(d.status(), d.code(), DISABLED_PAUSE_MILLIS);
        } else if (reply instanceof FlareReply.Limited) {
            limited.incrementAndGet();
        } else if (reply instanceof FlareReply.Failed) {
            failed.incrementAndGet();
            if (consecutiveErrors.incrementAndGet() >= ERRORS_BEFORE_PAUSE) {
                consecutiveErrors.set(0);
                pausedUntil = clock.getAsLong() + ERROR_PAUSE_MILLIS;
            }
        } else {
            dropped.incrementAndGet();
        }
    }

    public long pausedForMillis() {
        return Math.max(0L, pausedUntil - clock.getAsLong());
    }

    public Map<String, Object> stats() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("windows", windows.get());
        m.put("skipped_kind", skippedKind.get());
        m.put("clipped", clipped.get());
        m.put("invalid", invalid.get());
        m.put("sent", sent.get());
        m.put("sent_grid6", sentSix.get());
        m.put("scored", scored.get());
        m.put("dropped", dropped.get());
        m.put("limited", limited.get());
        m.put("failed", failed.get());
        m.put("in_flight", inFlight.get());
        m.put("payload_build_ms_total", buildNanos.get() / 1000000.0);
        m.put("paused_ms_left", pausedForMillis());
        return m;
    }

    public interface Outlet {

        void verdict(CrystalVerdict verdict);

        void disabled(int status, String code, long pauseMillis);
    }
}
