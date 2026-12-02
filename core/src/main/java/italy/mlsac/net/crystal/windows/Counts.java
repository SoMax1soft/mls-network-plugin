// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.windows;

import java.util.List;

public final class Counts {

    public static final int ACTIONS = 0;
    public static final int CRYSTAL_PLACES = 1;
    public static final int CRYSTAL_ATTACKS = 2;
    public static final int ANCHOR_PLACES = 3;
    public static final int ANCHOR_CHARGES = 4;
    public static final int ANCHOR_DETONATIONS = 5;
    public static final int SWAPS = 6;
    public static final int MARKERS = 7;
    public static final int SEGMENT_CHANGES = 8;
    public static final int TELEPORTS = 9;
    public static final int N = 10;

    public static final List<String> NAMES = List.of("actions", "crystal_places", "crystal_attacks",
            "anchor_places", "anchor_charges", "anchor_detonations", "swaps", "markers", "segment_changes",
            "teleports");

    private Counts() {
    }
}
