// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystaldomain;

import italy.mlsac.net.features.live.PenaltyDesk;
import italy.mlsac.net.punishment.PenaltyServer;
import italy.mlsac.net.punishment.PunishEvent;
import java.util.UUID;

public final class CrystalPenaltyServer implements PenaltyServer {

    private final PenaltyDesk desk;

    public CrystalPenaltyServer(PenaltyDesk desk) {
        this.desk = desk;
    }

    @Override
    public void dispatchConsoleNextTick(String command) {
        desk.dispatchConsoleNextTick(command);
    }

    @Override
    public boolean online(UUID player) {
        return desk.online(player);
    }

    @Override
    public void kickNextTick(UUID player, String reason) {
        desk.kickNextTick(player, reason);
    }

    @Override
    public void punishReport(PunishEvent event) {
        desk.punishReport(event, CrystalRules.MODEL);
    }

    @Override
    public void handedOver(String configuredCommand) {
        desk.handedOver(configuredCommand);
    }
}
