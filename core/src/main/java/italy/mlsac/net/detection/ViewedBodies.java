// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.detection;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface ViewedBodies {

    ViewedBodies NONE = new ViewedBodies() {
        @Override
        public boolean ownsPing(int id) {
            return false;
        }

        @Override
        public Optional<double[]> acknowledged(UUID viewer, int entityNumber) {
            return Optional.empty();
        }

        @Override
        public Optional<Map<Integer, double[]>> acknowledgedPlayers(UUID viewer) {
            return Optional.empty();
        }
    };

    boolean ownsPing(int id);

    Optional<double[]> acknowledged(UUID viewer, int entityNumber);

    Optional<Map<Integer, double[]>> acknowledgedPlayers(UUID viewer);
}
