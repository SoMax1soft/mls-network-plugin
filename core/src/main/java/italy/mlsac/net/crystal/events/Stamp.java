// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.events;

public record Stamp(long seq, long segment, long elapsedNs, long serverTick, long clientTick, long moves,
        long phaseNs, long sentTxn, long ackTxn) {
}
