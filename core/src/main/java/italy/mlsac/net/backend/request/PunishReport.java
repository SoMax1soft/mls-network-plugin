// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.backend.request;

import java.util.UUID;

public record PunishReport(UUID player, String playerNick, double probability, double buffer, int offenceLevel,
                           String action, String command, String model) {

    public static final String UNKNOWN_MODEL = "unknown";

    public PunishReport(UUID player, String playerNick, double probability, double buffer, int offenceLevel,
                        String action, String command) {
        this(player, playerNick, probability, buffer, offenceLevel, action, command, UNKNOWN_MODEL);
    }
}
