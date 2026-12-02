// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.windows;

public final class Episode {

    final long id;
    final Kind kind;
    final WindowConfig.Mode mode;
    final Bound open;
    final String openReason;
    final long segment;
    final String marker;
    long parent = -1;
    Bound close;
    String closeReason = "";
    int enemyId = -1;
    double enemyDist = Double.NaN;
    long windows;
    long cycles;
    long complete;
    long places;
    long attacks;
    long charges;
    long detonations;
    long blocks;
    long lastActionSeq = -1;
    long lastActionNs = -1;

    Episode(long id, Kind kind, WindowConfig.Mode mode, Bound open, String openReason, long segment, String marker) {
        this.id = id;
        this.kind = kind;
        this.mode = mode;
        this.open = open;
        this.openReason = openReason;
        this.segment = segment;
        this.marker = marker == null ? "" : marker;
    }

    public long id() {
        return id;
    }

    public Kind kind() {
        return kind;
    }

    public Bound open() {
        return open;
    }

    public Bound close() {
        return close;
    }

    public String openReason() {
        return openReason;
    }

    public String closeReason() {
        return closeReason;
    }

    public long parent() {
        return parent;
    }

    public long windows() {
        return windows;
    }

    public long cycles() {
        return cycles;
    }

    public long completeCycles() {
        return complete;
    }

    public int enemyId() {
        return enemyId;
    }
}
