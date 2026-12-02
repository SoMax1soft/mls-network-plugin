// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.windows;

public record Bound(long seq, long ns, long tick, long index, long[] counts) {

    public Bound withNs(long newNs) {
        return new Bound(seq, newNs, tick, index, counts);
    }
}
