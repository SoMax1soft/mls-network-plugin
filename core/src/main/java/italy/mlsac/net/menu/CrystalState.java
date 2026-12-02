// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.menu;

import java.util.List;

public record CrystalState(double latestScore, double bufferPercent, int violations, String lastKind,
                           List<Check> recent) {

    public CrystalState {
        bufferPercent = Double.isNaN(bufferPercent) ? 0.0 : Math.max(0.0, Math.min(100.0, bufferPercent));
        recent = List.copyOf(recent);
    }

    public record Check(String kind, double probability) {
    }
}
