// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.scoring;

import java.util.Set;

public record Handoff(double buffer, long revision, CheckTrail checks, Set<String> firedLatches) {

    public Handoff {
        firedLatches = Set.copyOf(firedLatches);
    }
}
