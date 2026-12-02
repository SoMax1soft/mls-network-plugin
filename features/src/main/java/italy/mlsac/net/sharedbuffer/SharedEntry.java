// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.sharedbuffer;

import java.util.Optional;

public record SharedEntry(double buffer, int offenceLevel) {

    public static final SharedEntry EMPTY = new SharedEntry(0.0, 0);
    private static final String LAYOUT = "1";
    private static final String SEPARATOR = ";";

    public SharedEntry {
        buffer = Double.isFinite(buffer) ? Math.max(0.0, buffer) : 0.0;
        offenceLevel = Math.max(0, offenceLevel);
    }

    public boolean empty() {
        return buffer == 0.0 && offenceLevel == 0;
    }

    public String encode() {
        return LAYOUT + SEPARATOR + buffer + SEPARATOR + offenceLevel;
    }

    public static Optional<SharedEntry> decode(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String[] parts = raw.split(SEPARATOR, -1);
        if (parts.length != 3 || !LAYOUT.equals(parts[0])) {
            return Optional.empty();
        }
        try {
            double buffer = Double.parseDouble(parts[1]);
            int level = Integer.parseInt(parts[2]);
            if (!Double.isFinite(buffer) || buffer < 0.0 || level < 0) {
                return Optional.empty();
            }
            return Optional.of(new SharedEntry(buffer, level));
        } catch (NumberFormatException invalid) {
            return Optional.empty();
        }
    }
}
