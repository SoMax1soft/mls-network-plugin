// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystaldomain;

import italy.mlsac.net.bus.EventBus;
import italy.mlsac.net.detection.DetectionDomain;
import italy.mlsac.net.detection.PlayerFlagged;
import italy.mlsac.net.handoff.SuppressionEngine;
import italy.mlsac.net.scoring.AnswerMoment;
import italy.mlsac.net.scoring.FlagContext;
import italy.mlsac.net.scoring.SuspectRoster;
import italy.mlsac.net.scoring.ViolationLedger;
import java.util.UUID;

public final class CrystalHandoff implements SuppressionEngine {

    private final EventBus bus;
    private final SuspectRoster roster;
    private final ViolationLedger ledger;

    public CrystalHandoff(EventBus bus, SuspectRoster roster, ViolationLedger ledger) {
        this.bus = bus;
        this.roster = roster;
        this.ledger = ledger;
    }

    @Override
    public void flagged(FlagContext flag) {
        bus.publish(new PlayerFlagged(flag.player(), flag.playerNick(), flag.offenceLevel(), flag.probability(),
                flag.buffer(), false, DetectionDomain.CRYSTAL));
    }

    @Override
    public void bufferRaised(AnswerMoment moment) {
    }

    @Override
    public void bufferLowered(UUID player, double buffer) {
    }
}
