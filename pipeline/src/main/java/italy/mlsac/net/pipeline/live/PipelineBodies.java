// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.pipeline.live;

import italy.mlsac.net.detection.ViewedBodies;
import italy.mlsac.net.pipeline.compensation.PingAcknowledgements;
import italy.mlsac.net.pipeline.geometry.Vec3;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class PipelineBodies implements ViewedBodies {

    private final PlayerOrderedInput input;

    public PipelineBodies(PlayerOrderedInput input) {
        this.input = input;
    }

    @Override
    public boolean ownsPing(int id) {
        return PingAcknowledgements.ownsProbe(id);
    }

    @Override
    public Optional<double[]> acknowledged(UUID viewer, int entityNumber) {
        return input.acknowledgedPosition(viewer, entityNumber).map(PipelineBodies::coordinates);
    }

    @Override
    public Optional<Map<Integer, double[]>> acknowledgedPlayers(UUID viewer) {
        return input.acknowledgedPositions(viewer).map(positions -> {
            Map<Integer, double[]> out = new HashMap<>(positions.size() * 2);
            positions.forEach((entityNumber, position) -> out.put(entityNumber, coordinates(position)));
            return out;
        });
    }

    private static double[] coordinates(Vec3 position) {
        return new double[] {position.x(), position.y(), position.z()};
    }
}
