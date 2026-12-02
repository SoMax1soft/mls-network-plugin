// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.pipeline.live;

import italy.mlsac.net.pipeline.compensation.EntityMove;
import italy.mlsac.net.pipeline.engine.DataPipeline;
import italy.mlsac.net.pipeline.engine.PipelineInput;
import italy.mlsac.net.pipeline.engine.PlayerTurns;
import italy.mlsac.net.pipeline.geometry.Vec3;
import italy.mlsac.net.pipeline.input.AttackPacket;
import italy.mlsac.net.pipeline.input.MovementPacket;
import italy.mlsac.net.pipeline.input.SwingPacket;
import italy.mlsac.net.pipeline.input.TickEndPacket;
import italy.mlsac.net.pipeline.turn.PlayerTurn;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class PlayerOrderedInput implements PipelineInput {

    private final DataPipeline pipeline;
    private final PlayerTurns turns;

    public PlayerOrderedInput(DataPipeline pipeline) {
        this.pipeline = pipeline;
        this.turns = pipeline.turns();
    }

    @Override
    public void enabled() {
        pipeline.enabled();
    }

    @Override
    public void disabled() {
        pipeline.disabled();
    }

    @Override
    public void gameTick(long tick) {
        pipeline.gameTick(tick);
    }

    @Override
    public void playerTick(UUID player, long tick) {
        PlayerTurn turn = turns.of(player);
        turn.lock();
        try {
            pipeline.playerTick(player, tick);
        } finally {
            turn.unlock();
        }
    }

    @Override
    public void movement(MovementPacket packet) {
        PlayerTurn turn = turns.of(packet.player());
        turn.lock();
        try {
            pipeline.movement(packet);
        } finally {
            turn.unlock();
        }
    }

    @Override
    public void clientTickEnd(TickEndPacket packet) {
        PlayerTurn turn = turns.of(packet.player());
        turn.lock();
        try {
            pipeline.clientTickEnd(packet);
        } finally {
            turn.unlock();
        }
    }

    @Override
    public void teleportConfirmed(UUID player) {
        PlayerTurn turn = turns.of(player);
        turn.lock();
        try {
            pipeline.teleportConfirmed(player);
        } finally {
            turn.unlock();
        }
    }

    @Override
    public void swing(SwingPacket packet) {
        PlayerTurn turn = turns.of(packet.player());
        turn.lock();
        try {
            pipeline.swing(packet);
        } finally {
            turn.unlock();
        }
    }

    @Override
    public void slotChanged(UUID player) {
        PlayerTurn turn = turns.of(player);
        turn.lock();
        try {
            pipeline.slotChanged(player);
        } finally {
            turn.unlock();
        }
    }

    @Override
    public void attack(AttackPacket packet) {
        PlayerTurn turn = turns.of(packet.player());
        turn.lock();
        try {
            pipeline.attack(packet);
        } finally {
            turn.unlock();
        }
    }

    @Override
    public boolean pong(UUID player, int transactionId) {
        PlayerTurn turn = turns.of(player);
        turn.lock();
        try {
            return pipeline.pong(player, transactionId);
        } finally {
            turn.unlock();
        }
    }

    @Override
    public void pingWritten(UUID viewer, int transactionId) {
        PlayerTurn turn = turns.of(viewer);
        turn.lock();
        try {
            pipeline.pingWritten(viewer, transactionId);
        } finally {
            turn.unlock();
        }
    }

    @Override
    public void entitySpawned(UUID viewer, int entityNumber, Vec3 position) {
        PlayerTurn turn = turns.of(viewer);
        turn.lock();
        try {
            pipeline.entitySpawned(viewer, entityNumber, position);
        } finally {
            turn.unlock();
        }
    }

    @Override
    public void entityMoved(UUID viewer, EntityMove move) {
        PlayerTurn turn = turns.of(viewer);
        turn.lock();
        try {
            pipeline.entityMoved(viewer, move);
        } finally {
            turn.unlock();
        }
    }

    @Override
    public void entitiesDestroyed(UUID viewer, int[] entityNumbers) {
        PlayerTurn turn = turns.of(viewer);
        turn.lock();
        try {
            pipeline.entitiesDestroyed(viewer, entityNumbers);
        } finally {
            turn.unlock();
        }
    }

    @Override
    public void viewReset(UUID viewer) {
        PlayerTurn turn = turns.of(viewer);
        turn.lock();
        try {
            pipeline.viewReset(viewer);
        } finally {
            turn.unlock();
        }
    }

    @Override
    public void joined(UUID player) {
        PlayerTurn turn = turns.of(player);
        turn.lock();
        try {
            pipeline.joined(player);
        } finally {
            turn.unlock();
        }
    }

    @Override
    public void quit(UUID player) {
        PlayerTurn turn = turns.of(player);
        turn.lock();
        try {
            pipeline.quit(player);
        } finally {
            turn.unlock();
        }
        turns.retire(player);
    }

    @Override
    public void died(UUID player) {
        PlayerTurn turn = turns.of(player);
        turn.lock();
        try {
            pipeline.died(player);
        } finally {
            turn.unlock();
        }
    }

    @Override
    public void respawned(UUID player) {
        PlayerTurn turn = turns.of(player);
        turn.lock();
        try {
            pipeline.respawned(player);
        } finally {
            turn.unlock();
        }
    }

    @Override
    public void worldSwitched(UUID player) {
        PlayerTurn turn = turns.of(player);
        turn.lock();
        try {
            pipeline.worldSwitched(player);
        } finally {
            turn.unlock();
        }
    }

    @Override
    public void teleported(UUID player) {
        PlayerTurn turn = turns.of(player);
        turn.lock();
        try {
            pipeline.teleported(player);
        } finally {
            turn.unlock();
        }
    }

    public Optional<Vec3> acknowledgedPosition(UUID viewer, int entityNumber) {
        PlayerTurn turn = turns.of(viewer);
        turn.lock();
        try {
            return pipeline.acknowledgedPosition(viewer, entityNumber);
        } finally {
            turn.unlock();
        }
    }

    public Optional<Map<Integer, Vec3>> acknowledgedPositions(UUID viewer) {
        PlayerTurn turn = turns.of(viewer);
        turn.lock();
        try {
            return pipeline.acknowledgedPositions(viewer);
        } finally {
            turn.unlock();
        }
    }

    public boolean inLegacyCombat(UUID player) {
        return pipeline.inLegacyCombat(player);
    }
}
