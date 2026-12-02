// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.config.crystal;

import java.util.Set;

public record WorldFilter(Mode mode, Set<String> worlds) {

    public static final WorldFilter ALL = new WorldFilter(Mode.ALL, Set.of());

    public enum Mode {
        ALL,
        ALLOW,
        DENY
    }

    public WorldFilter {
        worlds = Set.copyOf(worlds);
    }

    public boolean allows(String world) {
        return switch (mode) {
            case ALL -> true;
            case ALLOW -> world != null && worlds.contains(world);
            case DENY -> world == null || !worlds.contains(world);
        };
    }
}
