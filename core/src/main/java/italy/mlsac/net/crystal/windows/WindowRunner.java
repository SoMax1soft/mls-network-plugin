// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.windows;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import italy.mlsac.net.crystal.features.FeatureConfig;
import italy.mlsac.net.crystal.features.FeatureTape;
import italy.mlsac.net.crystal.features.FlareFeatures;
import italy.mlsac.net.crystal.grid.TickGrid;

public final class WindowRunner {
    public static final int COST_RING = 4096;

    public interface Out {
        void window(Window window, Object[] values);

        void episode(Episode episode, Object[] values);
    }

    @FunctionalInterface
    public interface GridOut {
        void window(Window window, Object[] values, TickGrid.Result grid);
    }

    private final WindowEngine engine;
    private final FeatureTape tape;
    private final FeatureConfig features;
    private final Out out;
    private final List<Window> windows = new ArrayList<>(4);
    private final List<Episode> episodes = new ArrayList<>(4);
    private long backlog;
    private double ewmaNs;
    private long computed;
    private long skippedBacklog;
    private long skippedCost;
    private long disabled;
    private long costTotalNs;
    private long costMaxNs;
    private final long[] costs = new long[COST_RING];
    private long costCount;
    private volatile TickGrid grid;
    private GridOut gridOut;
    private long gridSkippedMode;
    private long gridSkippedBounds;

    public WindowRunner(WindowConfig cfg, FeatureConfig features, Out out) {
        this.features = features == null ? FeatureConfig.DEFAULTS : features;
        this.out = out;
        this.tape = this.features.enabled() ? new FeatureTape() : null;
        this.engine = new WindowEngine(cfg, new WindowEngine.Out() {
            @Override
            public void window(Window window) {
                windows.add(window);
            }

            @Override
            public void episode(Episode episode) {
                episodes.add(episode);
            }
        });
    }

    public WindowEngine engine() {
        return engine;
    }

    public FeatureTape tape() {
        return tape;
    }

    public void setBacklog(long backlog) {
        this.backlog = backlog;
    }

    public void enableGrid(int capacity, GridOut out) {
        enableGrid(capacity, false, out);
    }

    public void enableGrid(int capacity, boolean six, GridOut out) {
        this.gridOut = out;
        this.grid = new TickGrid(capacity, six);
    }

    public TickGrid grid() {
        return grid;
    }

    public void accept(Signal s) {
        if (s == null) {
            return;
        }
        TickGrid g = grid;
        if (g != null && s.grid != null) {
            g.accept(s.grid);
        }
        if (s.type == Signal.Type.GRID) {
            return;
        }
        if (s.type == Signal.Type.PLACED) {
            engine.placed(s);
            if (!windows.isEmpty() || !episodes.isEmpty()) {
                flush();
            }
            return;
        }
        engine.accept(s);
        if (tape != null) {
            tape.accept(s);
        }
        if (!windows.isEmpty() || !episodes.isEmpty()) {
            flush();
        }
    }

    public void finish() {
        engine.finish();
        flush();
    }

    private int decide() {
        if (tape == null) {
            disabled++;
            return FlareFeatures.STATUS_DISABLED;
        }
        if (backlog > features.maxBacklog()) {
            skippedBacklog++;
            return FlareFeatures.STATUS_BACKLOG;
        }
        if (ewmaNs > features.maxAvgMicros() * 1000.0) {
            skippedCost++;
            ewmaNs *= 0.9;
            return FlareFeatures.STATUS_COST;
        }
        return FlareFeatures.STATUS_OK;
    }

    private void flush() {
        for (int i = 0; i < windows.size(); i++) {
            Window w = windows.get(i);
            int status = decide();
            w.attachFeatures(tape, status);
            long t0 = System.nanoTime();
            Object[] values = WindowTables.windowValues(w);
            long dt = System.nanoTime() - t0;
            if (status == FlareFeatures.STATUS_OK) {
                computed++;
                costTotalNs += dt;
                if (dt > costMaxNs) {
                    costMaxNs = dt;
                }
                ewmaNs = ewmaNs == 0 ? dt : 0.9 * ewmaNs + 0.1 * dt;
                costs[(int) (costCount++ % COST_RING)] = dt;
            }
            w.attachFeatures(null, status);
            if (out != null) {
                out.window(w, values);
            }
            gridWindow(w, values);
        }
        windows.clear();
        for (int i = 0; i < episodes.size(); i++) {
            Episode e = episodes.get(i);
            if (out != null) {
                out.episode(e, WindowTables.episodeValues(e));
            }
        }
        episodes.clear();
    }

    private void gridWindow(Window w, Object[] values) {
        TickGrid g = grid;
        if (g == null || gridOut == null) {
            return;
        }
        if (w.mode() != WindowConfig.Mode.RECORD) {
            gridSkippedMode++;
            return;
        }
        Bound s = w.start(true);
        Bound e = w.end(true);
        Bound ns = w.start(false);
        Bound ne = w.end(false);
        if (s == null || e == null || ns == null || ne == null) {
            gridSkippedBounds++;
            return;
        }
        gridOut.window(w, values, g.six() ? g.buildLive(s.seq(), e.seq(), ns.seq(), ne.seq())
                : g.build(s.seq(), e.seq(), ns.seq(), ne.seq()));
    }

    public long[] recentCosts() {
        int n = (int) Math.min(costCount, COST_RING);
        long[] out = new long[n];
        for (int i = 0; i < n; i++) {
            out[i] = costs[i];
        }
        return out;
    }

    public Map<String, Object> stats() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("feature_windows", computed);
        m.put("feature_skipped_backlog", skippedBacklog);
        m.put("feature_skipped_cost", skippedCost);
        m.put("feature_disabled", disabled);
        m.put("feature_cost_avg_us", computed == 0 ? 0.0 : costTotalNs / 1000.0 / computed);
        m.put("feature_cost_max_us", costMaxNs / 1000.0);
        m.put("tape_signals", tape == null ? 0 : tape.signals());
        TickGrid g = grid;
        if (g != null) {
            m.putAll(g.stats());
            m.put("grid_skipped_mode", gridSkippedMode);
            m.put("grid_skipped_bounds", gridSkippedBounds);
        }
        return m;
    }
}
