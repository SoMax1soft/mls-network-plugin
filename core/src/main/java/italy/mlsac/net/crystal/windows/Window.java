// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.windows;

import java.util.List;

public final class Window {

    public enum Range {
        NOMINAL("nom"), STORED("sto"), MEMORY("mem"), STORED_MEMORY("sto_mem");

        private final String prefix;

        Range(String prefix) {
            this.prefix = prefix;
        }

        public String prefix() {
            return prefix;
        }
    }

    final long id;
    final long episodeId;
    final Kind kind;
    final WindowConfig.Mode mode;
    final long index;
    final String reason;
    final Bound trigger;
    final long segment;
    boolean truncated;
    boolean clipped;
    boolean memClipped;
    Bound nomStart;
    Bound nomEnd;
    Bound stoStart;
    Bound stoEnd;
    Bound memStart;
    Bound stoMemStart;
    long lastCycle = -1;
    long nomFirst = -1;
    long stoFirst = -1;
    long nomCycles = -1;
    long stoCycles = -1;
    long nomComplete = -1;
    long stoComplete = -1;
    long memCycles = -1;
    long stoMemCycles = -1;
    int enemyId = -1;
    double enemyDist = Double.NaN;
    String enemyIds = "";
    long markerSeq = -1;
    String markerText = "";
    long dropped;
    History history;
    Object featureTape;
    int featureStatus = 1;

    public void attachFeatures(Object tape, int status) {
        this.featureTape = tape;
        this.featureStatus = status;
    }

    public Object featureTape() {
        return featureTape;
    }

    public int featureStatus() {
        return featureStatus;
    }

    public long dropped() {
        return dropped;
    }

    public long segment() {
        return segment;
    }

    Window(long id, long episodeId, Kind kind, WindowConfig.Mode mode, long index, String reason, Bound trigger,
            long segment) {
        this.id = id;
        this.episodeId = episodeId;
        this.kind = kind;
        this.mode = mode;
        this.index = index;
        this.reason = reason;
        this.trigger = trigger;
        this.segment = segment;
    }

    public long id() {
        return id;
    }

    public long episodeId() {
        return episodeId;
    }

    public Kind kind() {
        return kind;
    }

    public WindowConfig.Mode mode() {
        return mode;
    }

    public String reason() {
        return reason;
    }

    public Bound trigger() {
        return trigger;
    }

    public Bound start(boolean stored) {
        return stored ? stoStart : nomStart;
    }

    public Bound end(boolean stored) {
        return stored ? stoEnd : nomEnd;
    }

    public Bound memoryStart(boolean stored) {
        return stored ? stoMemStart : memStart;
    }

    public long cycles(boolean stored) {
        return stored ? stoCycles : nomCycles;
    }

    public boolean truncated() {
        return truncated;
    }

    public boolean clipped() {
        return clipped;
    }

    public long count(int counter, Range range) {
        Bound from;
        Bound to;
        switch (range) {
            case NOMINAL -> {
                from = nomStart;
                to = nomEnd;
            }
            case STORED -> {
                from = stoStart;
                to = stoEnd;
            }
            case MEMORY -> {
                from = memStart;
                to = nomEnd;
            }
            default -> {
                from = stoMemStart;
                to = stoEnd;
            }
        }
        if (from == null || to == null || from.counts() == null || to.counts() == null) {
            return -1;
        }
        return to.counts()[counter] - from.counts()[counter];
    }

    public List<Signal> signals(boolean stored) {
        Bound from = start(stored);
        Bound to = end(stored);
        if (history == null || from == null || to == null) {
            return List.of();
        }
        return history.range(from.index(), to.index());
    }
}
