// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.events;

public final class Stimulus {

    final EventRow row;
    final boolean wantsProbe;
    final long encodeNs;
    long writeNs = -1;
    long probeTxn = -1;
    int probeId = -1;
    int probeExtra = -1;
    long probeWriteNs = -1;
    long pongNs = -1;
    long pongClientTick = -1;
    long pongMoves = -1;
    int pongExact = -1;

    Stimulus(EventRow row, boolean wantsProbe, long encodeNs) {
        this.row = row;
        this.wantsProbe = wantsProbe;
        this.encodeNs = encodeNs;
    }

    public EventRow row() {
        return row;
    }

    public long probeTxn() {
        return probeTxn;
    }

    public long pongNs() {
        return pongNs;
    }

    public long pongClientTick() {
        return pongClientTick;
    }

    public long writeNs() {
        return writeNs;
    }

    EventRow finish() {
        row.set("write_ns", writeNs);
        row.set("probe_txn", probeTxn);
        row.set("probe_id", probeId);
        row.set("probe_extra", probeExtra);
        row.set("probe_write_ns", probeWriteNs);
        row.set("pong_ns", pongNs);
        row.set("pong_client_tick", pongClientTick);
        row.set("pong_moves", pongMoves);
        row.set("pong_exact", pongExact);
        return row;
    }
}
