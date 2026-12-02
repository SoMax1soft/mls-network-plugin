// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.features;

import java.util.LinkedHashMap;
import java.util.Map;

public record FeatureConfig(boolean enabled, int maxBacklog, long maxAvgMicros) {

    public static final FeatureConfig DEFAULTS = new FeatureConfig(true, 16384, 2000);
    public static final FeatureConfig REPLAY = new FeatureConfig(true, Integer.MAX_VALUE, Long.MAX_VALUE);

    public FeatureConfig {
        maxBacklog = Math.max(64, maxBacklog);
        maxAvgMicros = Math.max(10, maxAvgMicros);
    }

    public Map<String, Object> describe() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("version", FlareFeatures.VERSION);
        m.put("enabled", enabled);
        m.put("max_backlog_signals", maxBacklog);
        m.put("max_avg_window_micros", maxAvgMicros);
        m.put("features", FlareFeatures.featureCount());
        m.put("warmup_seconds", FlareFeatures.WARMUP_NS / 1e9);
        return m;
    }
}
