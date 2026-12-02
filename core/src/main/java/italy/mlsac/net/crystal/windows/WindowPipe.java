// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.windows;

import italy.mlsac.net.crystal.events.EventRow;
import italy.mlsac.net.crystal.features.FeatureConfig;
import italy.mlsac.net.crystal.grid.GridRow;
import italy.mlsac.net.crystal.grid.GridRows;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;

public final class WindowPipe {

    private final Object queueLock = new Object();
    private ArrayDeque<Signal> queue = new ArrayDeque<>();
    private ArrayDeque<Signal> spare = new ArrayDeque<>();
    private final int capacity;
    private final WindowRunner runner;
    private long queued;
    private long dropped;
    private long highWater;
    private long windowRows;
    private long episodeRows;
    private long pumps;
    private long pumpNs;
    private boolean finished;

    public WindowPipe(WindowConfig cfg, FeatureConfig features) {
        WindowConfig c = cfg == null ? WindowConfig.DEFAULTS : cfg;
        this.capacity = c.queueCapacity();
        this.runner = new WindowRunner(c, features, new WindowRunner.Out() {
            @Override
            public void window(Window window, Object[] values) {
                windowRows++;
            }

            @Override
            public void episode(Episode episode, Object[] values) {
                episodeRows++;
            }
        });
    }

    public void offer(EventRow row) {
        Signal s = Signals.from(row);
        GridRow g = runner.grid() == null ? null : GridRows.from(row);
        if (s == null) {
            if (g == null) {
                return;
            }
            s = Signal.gridOnly(g);
        } else {
            s.grid = g;
        }
        synchronized (queueLock) {
            if (queue.size() >= capacity) {
                dropped++;
                return;
            }
            queue.addLast(s);
            queued++;
            if (queue.size() > highWater) {
                highWater = queue.size();
            }
        }
    }

    private ArrayDeque<Signal> drain() {
        synchronized (queueLock) {
            ArrayDeque<Signal> out = queue;
            queue = spare;
            spare = out;
            return out;
        }
    }

    public int pending() {
        synchronized (queueLock) {
            return queue.size();
        }
    }

    private long droppedNow() {
        synchronized (queueLock) {
            return dropped;
        }
    }

    public synchronized void pump() {
        ArrayDeque<Signal> batch = drain();
        if (finished) {
            batch.clear();
            return;
        }
        long t0 = System.nanoTime();
        runner.engine().setDropped(droppedNow());
        long left = batch.size();
        Signal s;
        while ((s = batch.pollFirst()) != null) {
            runner.setBacklog(left--);
            runner.accept(s);
        }
        pumps++;
        pumpNs += System.nanoTime() - t0;
    }

    public synchronized void finish() {
        if (finished) {
            return;
        }
        pump();
        runner.finish();
        finished = true;
    }

    public synchronized boolean isFinished() {
        return finished;
    }

    public WindowEngine engine() {
        return runner.engine();
    }

    public WindowRunner runner() {
        return runner;
    }

    public synchronized Map<String, Object> stats() {
        Map<String, Object> m = new LinkedHashMap<>();
        synchronized (queueLock) {
            m.put("queued", queued);
            m.put("dropped", dropped);
            m.put("queue_high_water", highWater);
            m.put("queue_capacity", capacity);
        }
        m.put("window_rows", windowRows);
        m.put("episode_rows", episodeRows);
        m.put("pumps", pumps);
        m.put("pump_ms_total", pumpNs / 1e6);
        m.putAll(runner.engine().stats());
        m.putAll(runner.stats());
        return m;
    }
}
