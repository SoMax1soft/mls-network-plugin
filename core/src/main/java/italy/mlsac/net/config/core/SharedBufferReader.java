// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.config.core;

import italy.mlsac.net.config.ConfigTree;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class SharedBufferReader {

    private static final String ROOT = "server-identity.shared-buffer.";
    private static final int MAX_KEEP_MINUTES = 24 * 60;
    private static final int MAX_DATABASE = 15;

    SharedBufferSettings read(ConfigTree file, List<String> warnings) {
        SharedBufferSettings defaults = SharedBufferSettings.disabled();
        boolean enabled = file.value(ROOT + "enabled").filter(Boolean.class::isInstance).map(Boolean.class::cast)
                .orElse(false);
        int keep = number(file, "keep-minutes", defaults.keepMinutes(), 1, MAX_KEEP_MINUTES, warnings);
        String host = string(file, "redis.host").map(String::trim).filter(value -> !value.isEmpty())
                .orElse(defaults.host());
        int port = number(file, "redis.port", defaults.port(), 1, 65535, warnings);
        String username = string(file, "redis.username").orElse("");
        String password = string(file, "redis.password").orElse("");
        int database = number(file, "redis.database", 0, 0, MAX_DATABASE, warnings);
        boolean ssl = file.value(ROOT + "redis.ssl").filter(Boolean.class::isInstance).map(Boolean.class::cast)
                .orElse(false);
        return new SharedBufferSettings(enabled, keep, host, port, username, password, database, ssl);
    }

    private static int number(ConfigTree file, String leaf, int fallback, int min, int max, List<String> warnings) {
        Optional<Object> raw = file.value(ROOT + leaf);
        if (raw.isEmpty()) {
            return fallback;
        }
        if (!(raw.get() instanceof Number number) || number.doubleValue() != Math.rint(number.doubleValue())
                || number.longValue() < min || number.longValue() > max) {
            warnings.add(ROOT + leaf + " must be a whole number from " + min + " to " + max + "; using " + fallback);
            return fallback;
        }
        return number.intValue();
    }

    private static Optional<String> string(ConfigTree file, String leaf) {
        return file.value(ROOT + leaf).filter(v -> !(v instanceof Map) && !(v instanceof List)).map(String::valueOf);
    }
}
