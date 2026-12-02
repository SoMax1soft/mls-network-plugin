// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.session;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

public class FlareWorker {

    public static final int DEFAULT_CAPACITY = 16384;

    public static final FlareWorker INLINE = new FlareWorker();

    private final LinkedBlockingQueue<Runnable> queue;
    private final Thread thread;
    private final Logger logger;
    private final int capacity;
    private final AtomicLong submitted = new AtomicLong();
    private final AtomicLong dropped = new AtomicLong();
    private final AtomicLong done = new AtomicLong();
    private final AtomicLong busyNs = new AtomicLong();
    private volatile int highWater;
    private volatile boolean running;

    private FlareWorker() {
        this.queue = null;
        this.thread = null;
        this.logger = null;
        this.capacity = 0;
    }

    public FlareWorker(Logger logger, int capacity) {
        this.logger = logger;
        this.capacity = Math.max(256, capacity);
        this.queue = new LinkedBlockingQueue<>();
        this.thread = new Thread(this::loop, "MLSAC-Flare-Worker");
        this.thread.setDaemon(true);
        this.thread.setPriority(Thread.MIN_PRIORITY);
    }

    public boolean inline() {
        return thread == null;
    }

    public synchronized void start() {
        if (thread != null && !running) {
            running = true;
            thread.start();
        }
    }

    public boolean submit(Runnable task) {
        if (thread == null || !running) {
            run(task);
            return true;
        }
        int size = queue.size();
        if (size >= capacity) {
            dropped.incrementAndGet();
            return false;
        }
        if (size + 1 > highWater) {
            highWater = size + 1;
        }
        submitted.incrementAndGet();
        queue.add(task);
        return true;
    }

    public <T> CompletableFuture<T> call(Supplier<T> task) {
        CompletableFuture<T> out = new CompletableFuture<>();
        Runnable r = () -> {
            try {
                out.complete(task.get());
            } catch (Throwable t) {
                out.completeExceptionally(t);
            }
        };
        if (thread == null || !running || Thread.currentThread() == thread) {
            r.run();
            return out;
        }
        submitted.incrementAndGet();
        queue.add(r);
        return out;
    }

    private void run(Runnable task) {
        long t0 = System.nanoTime();
        try {
            task.run();
        } catch (RuntimeException | Error t) {
            if (logger == null) {
                throw t;
            }
            logger.log(Level.WARNING, "[Flare] worker task failed", t);
        } finally {
            busyNs.addAndGet(System.nanoTime() - t0);
            done.incrementAndGet();
        }
    }

    private void loop() {
        while (running || !queue.isEmpty()) {
            try {
                Runnable task = queue.poll(50, TimeUnit.MILLISECONDS);
                if (task != null) {
                    run(task);
                }
            } catch (InterruptedException e) {
                if (!running) {
                    break;
                }
            }
        }
    }

    public boolean shutdown(long timeoutMillis) {
        if (thread == null) {
            return true;
        }
        running = false;
        try {
            thread.join(Math.max(1, timeoutMillis));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return !thread.isAlive();
    }

    public int pending() {
        return queue == null ? 0 : queue.size();
    }

    public Map<String, Object> stats() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("inline", thread == null);
        m.put("submitted", submitted.get());
        m.put("dropped", dropped.get());
        m.put("done", done.get());
        m.put("queue_high_water", highWater);
        m.put("busy_ms", busyNs.get() / 1e6);
        return m;
    }
}
