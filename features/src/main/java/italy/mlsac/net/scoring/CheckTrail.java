// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.scoring;

import java.util.List;

public record CheckTrail(List<ModelResult> recent, double latest, int highCount, Trend trend) {

    public static final int LIMIT = SuspectRecord.RECENT_CHECKS;
    public static final CheckTrail NONE = new CheckTrail(List.of(), 0.0, 0, Trend.FALLING);

    public CheckTrail {
        recent = List.copyOf(recent.size() > LIMIT ? recent.subList(recent.size() - LIMIT, recent.size()) : recent);
        highCount = Math.max(0, highCount);
        trend = trend == null ? Trend.FALLING : trend;
    }

    public boolean empty() {
        return recent.isEmpty();
    }
}
