// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.sharedbuffer;

import italy.mlsac.net.scoring.CheckTrail;
import italy.mlsac.net.scoring.ModelResult;
import italy.mlsac.net.scoring.Trend;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public record SharedEntry(double buffer, int offenceLevel, CheckTrail checks) {

    public static final SharedEntry EMPTY = new SharedEntry(0.0, 0);
    private static final String BUFFER_ONLY = "1";
    private static final String WITH_CHECKS = "2";
    private static final String SEPARATOR = ";";
    private static final String CHECK_SEPARATOR = ",";
    private static final String MODEL_SEPARATOR = ":";

    public SharedEntry {
        buffer = Double.isFinite(buffer) ? Math.max(0.0, buffer) : 0.0;
        offenceLevel = Math.max(0, offenceLevel);
        checks = checks == null ? CheckTrail.NONE : checks;
    }

    public SharedEntry(double buffer, int offenceLevel) {
        this(buffer, offenceLevel, CheckTrail.NONE);
    }

    public boolean empty() {
        return buffer == 0.0 && offenceLevel == 0 && checks.empty();
    }

    public String encode() {
        StringBuilder text = new StringBuilder(64 + checks.recent().size() * 28)
                .append(WITH_CHECKS).append(SEPARATOR).append(buffer).append(SEPARATOR).append(offenceLevel)
                .append(SEPARATOR).append(checks.latest()).append(SEPARATOR).append(checks.highCount())
                .append(SEPARATOR).append(checks.trend().name()).append(SEPARATOR);
        List<ModelResult> recent = checks.recent();
        for (int i = 0; i < recent.size(); i++) {
            if (i > 0) {
                text.append(CHECK_SEPARATOR);
            }
            text.append(URLEncoder.encode(recent.get(i).model(), StandardCharsets.UTF_8))
                    .append(MODEL_SEPARATOR).append(recent.get(i).probability());
        }
        return text.toString();
    }

    public static Optional<SharedEntry> decode(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String[] parts = raw.split(SEPARATOR, -1);
        try {
            if (parts.length == 3 && BUFFER_ONLY.equals(parts[0])) {
                return Optional.of(new SharedEntry(amount(parts[1]), level(parts[2])));
            }
            if (parts.length == 7 && WITH_CHECKS.equals(parts[0])) {
                CheckTrail checks = new CheckTrail(recent(parts[6]), amount(parts[3]), level(parts[4]),
                        Trend.valueOf(parts[5]));
                return Optional.of(new SharedEntry(amount(parts[1]), level(parts[2]), checks));
            }
            return Optional.empty();
        } catch (IllegalArgumentException invalid) {
            return Optional.empty();
        }
    }

    private static List<ModelResult> recent(String text) {
        if (text.isEmpty()) {
            return List.of();
        }
        String[] items = text.split(CHECK_SEPARATOR, -1);
        if (items.length > CheckTrail.LIMIT) {
            throw new IllegalArgumentException("too many checks");
        }
        List<ModelResult> recent = new ArrayList<>(items.length);
        for (String item : items) {
            int at = item.lastIndexOf(MODEL_SEPARATOR);
            if (at <= 0) {
                throw new IllegalArgumentException("check without a model");
            }
            String model = URLDecoder.decode(item.substring(0, at), StandardCharsets.UTF_8);
            recent.add(new ModelResult(ModelResult.normaliseModel(model), amount(item.substring(at + 1))));
        }
        return recent;
    }

    private static double amount(String text) {
        double value = Double.parseDouble(text);
        if (!Double.isFinite(value) || value < 0.0) {
            throw new IllegalArgumentException("not an amount: " + text);
        }
        return value;
    }

    private static int level(String text) {
        int value = Integer.parseInt(text);
        if (value < 0) {
            throw new IllegalArgumentException("not a level: " + text);
        }
        return value;
    }
}
