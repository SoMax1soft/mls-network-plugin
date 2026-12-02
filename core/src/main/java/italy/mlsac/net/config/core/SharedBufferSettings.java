// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.config.core;

import java.util.Objects;

public record SharedBufferSettings(boolean enabled, int keepMinutes, String host, int port, String username,
                                   String password, int database, boolean ssl) {

    public static final int DEFAULT_KEEP_MINUTES = 15;
    public static final String DEFAULT_HOST = "127.0.0.1";
    public static final int DEFAULT_PORT = 6379;

    public SharedBufferSettings {
        Objects.requireNonNull(host, "host");
        Objects.requireNonNull(username, "username");
        Objects.requireNonNull(password, "password");
    }

    public static SharedBufferSettings disabled() {
        return new SharedBufferSettings(false, DEFAULT_KEEP_MINUTES, DEFAULT_HOST, DEFAULT_PORT, "", "", 0, false);
    }

    public long keepMillis() {
        return keepMinutes * 60_000L;
    }

    public String endpoint() {
        return (ssl ? "rediss://" : "redis://") + host + ":" + port + "/" + database;
    }

    @Override
    public String toString() {
        return "SharedBufferSettings[enabled=" + enabled + ", keepMinutes=" + keepMinutes + ", endpoint=" + endpoint()
                + ", username=" + (username.isEmpty() ? "none" : "set") + ", password="
                + (password.isEmpty() ? "none" : "set") + "]";
    }
}
