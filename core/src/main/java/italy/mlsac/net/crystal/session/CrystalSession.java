// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.session;

import italy.mlsac.net.crystal.events.EventRecorder;
import italy.mlsac.net.crystal.features.FeatureConfig;
import italy.mlsac.net.crystal.grid.TickGrid;
import italy.mlsac.net.crystal.windows.Window;
import italy.mlsac.net.crystal.windows.WindowConfig;
import italy.mlsac.net.crystal.windows.WindowPipe;
import java.util.UUID;

public final class CrystalSession {

    public static final int UNLABELED = -1;

    private final UUID uuid;
    private final UUID sessionId;
    private final String playerName;
    private final long startNanos;
    private final Segments segments;
    private final EventRecorder events;
    private final WindowPipe windows;
    private boolean closed;
    private volatile long combatActions;

    public CrystalSession(UUID uuid, String playerName, long startNanos, EventRecorder.Settings eventSettings,
            WindowConfig windowConfig, FeatureConfig featureConfig, GridHook gridHook, int gridCapacity) {
        this.uuid = uuid;
        this.sessionId = UUID.randomUUID();
        this.playerName = playerName;
        this.startNanos = startNanos;
        this.segments = new Segments(startNanos);
        this.events = new EventRecorder(startNanos, eventSettings);
        WindowConfig windowsCfg = windowConfig == null ? WindowConfig.DEFAULTS : windowConfig;
        this.windows = new WindowPipe(windowsCfg, featureConfig == null ? FeatureConfig.DEFAULTS : featureConfig);
        if (gridHook != null) {
            windows.runner().enableGrid(gridCapacity <= 0 ? 8192 : gridCapacity, true,
                    (w, values, grid) -> gridHook.window(this, w, values, grid));
        }
        events.setTap(windows::offer);
    }

    public WindowPipe windows() {
        return windows;
    }

    public synchronized void pumpWindows() {
        if (!closed) {
            windows.pump();
        }
    }

    public EventRecorder events() {
        return events;
    }

    public synchronized void processMovement(Movement movement, PlayerSnapshot self) {
        if (!closed) {
            segments.onFlying(movement, self);
            events.setSegment(segments.segmentId());
            events.onMovement(movement, false);
        }
    }

    public synchronized void onServerTick() {
        if (!closed) {
            events.onServerTick();
            events.setSegment(segments.segmentId());
        }
    }

    public synchronized void onCombatAction() {
        combatActions++;
    }

    public long combatActions() {
        return combatActions;
    }

    public synchronized void onDiscontinuity() {
        if (!closed) {
            segments.discontinuity();
            events.setSegment(segments.segmentId());
        }
    }

    public synchronized void onTickEnd(long nanos) {
        if (!closed) {
            segments.onTickEnd(nanos);
            events.setSegment(segments.segmentId());
            events.onTickEnd(nanos);
        }
    }

    public synchronized void onTeleportConfirm() {
        if (!closed) {
            segments.onTeleportConfirm();
        }
    }

    public synchronized boolean isClosed() {
        return closed;
    }

    public synchronized void close(String reason) {
        if (closed) {
            return;
        }
        events.marker("system", "session_stop " + reason, "", System.nanoTime());
        events.close();
        windows.finish();
        closed = true;
    }

    public UUID getUuid() {
        return uuid;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public String getPlayerName() {
        return playerName;
    }

    public long getStartNanos() {
        return startNanos;
    }

    @FunctionalInterface
    public interface GridHook {

        void window(CrystalSession session, Window window, Object[] values, TickGrid.Result grid);
    }
}
