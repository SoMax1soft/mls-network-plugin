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
import java.util.Set;
import java.util.TreeSet;

public record SharedEntry(double buffer, int offenceLevel, CheckTrail checks, Set<String> firedLatches) {

    public static final SharedEntry EMPTY = new SharedEntry(0.0, 0);
    static final int NAME_LIMIT = 64;
    static final int LATCH_LIMIT = 64;
    private static final String BUFFER_ONLY = "1";
    private static final String WITH_CHECKS = "2";
    private static final String WITH_LATCHES = "3";
    private static final String SEPARATOR = ";";
    private static final String LIST_SEPARATOR = ",";
    private static final String MODEL_SEPARATOR = ":";

    public SharedEntry {
        buffer = Double.isFinite(buffer) ? Math.max(0.0, buffer) : 0.0;
        offenceLevel = Math.max(0, offenceLevel);
        checks = checks == null ? CheckTrail.NONE : checks;
        firedLatches = firedLatches == null ? Set.of() : Set.copyOf(firedLatches);
    }

    public SharedEntry(double buffer, int offenceLevel) {
        this(buffer, offenceLevel, CheckTrail.NONE, Set.of());
    }

    public SharedEntry(double buffer, int offenceLevel, CheckTrail checks) {
        this(buffer, offenceLevel, checks, Set.of());
    }

    public boolean empty() {
        return buffer == 0.0 && offenceLevel == 0 && checks.empty() && firedLatches.isEmpty();
    }

    public String encode() {
        StringBuilder text = new StringBuilder(64 + checks.recent().size() * 28 + firedLatches.size() * 24)
                .append(WITH_LATCHES).append(SEPARATOR).append(buffer).append(SEPARATOR).append(offenceLevel)
                .append(SEPARATOR).append(checks.latest()).append(SEPARATOR).append(checks.highCount())
                .append(SEPARATOR).append(checks.trend().name()).append(SEPARATOR);
        List<ModelResult> recent = checks.recent();
        for (int i = 0; i < recent.size(); i++) {
            if (i > 0) {
                text.append(LIST_SEPARATOR);
            }
            text.append(escape(recent.get(i).model())).append(MODEL_SEPARATOR).append(recent.get(i).probability());
        }
        text.append(SEPARATOR);
        boolean first = true;
        for (String latch : new TreeSet<>(firedLatches)) {
            if (!first) {
                text.append(LIST_SEPARATOR);
            }
            text.append(escape(latch));
            first = false;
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
            boolean latches = parts.length == 8 && WITH_LATCHES.equals(parts[0]);
            if (latches || parts.length == 7 && WITH_CHECKS.equals(parts[0])) {
                CheckTrail checks = new CheckTrail(recent(parts[6]), amount(parts[3]), level(parts[4]),
                        Trend.valueOf(parts[5]));
                return Optional.of(new SharedEntry(amount(parts[1]), level(parts[2]), checks,
                        latches ? latches(parts[7]) : Set.of()));
            }
            return Optional.empty();
        } catch (IllegalArgumentException invalid) {
            return Optional.empty();
        }
    }

    // Plain ids such as "ultra" or "alert-step-50" are written as they are; anything else is URL-encoded.
    private static String escape(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            boolean plain = c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9'
                    || c == '-' || c == '_' || c == '.';
            if (!plain) {
                return URLEncoder.encode(text, StandardCharsets.UTF_8);
            }
        }
        return text;
    }

    private static String name(String text) {
        String name = URLDecoder.decode(text, StandardCharsets.UTF_8);
        if (name.isEmpty() || name.length() > NAME_LIMIT) {
            throw new IllegalArgumentException("bad name length");
        }
        return name;
    }

    private static List<ModelResult> recent(String text) {
        if (text.isEmpty()) {
            return List.of();
        }
        String[] items = text.split(LIST_SEPARATOR, -1);
        if (items.length > CheckTrail.LIMIT) {
            throw new IllegalArgumentException("too many checks");
        }
        List<ModelResult> recent = new ArrayList<>(items.length);
        for (String item : items) {
            int at = item.lastIndexOf(MODEL_SEPARATOR);
            if (at <= 0) {
                throw new IllegalArgumentException("check without a model");
            }
            recent.add(new ModelResult(ModelResult.normaliseModel(name(item.substring(0, at))),
                    amount(item.substring(at + 1))));
        }
        return recent;
    }

    private static Set<String> latches(String text) {
        if (text.isEmpty()) {
            return Set.of();
        }
        String[] items = text.split(LIST_SEPARATOR, -1);
        if (items.length > LATCH_LIMIT) {
            throw new IllegalArgumentException("too many latches");
        }
        Set<String> names = new TreeSet<>();
        for (String item : items) {
            names.add(name(item));
        }
        return names;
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
