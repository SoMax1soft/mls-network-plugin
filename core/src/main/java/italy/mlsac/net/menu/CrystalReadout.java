// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.menu;

import java.util.Optional;
import java.util.UUID;

public interface CrystalReadout {

    CrystalReadout OFF = new CrystalReadout() {
        @Override
        public Optional<CrystalModule> module() {
            return Optional.empty();
        }

        @Override
        public Optional<CrystalState> state(UUID player) {
            return Optional.empty();
        }

        @Override
        public Optional<CrystalState> state(String playerName) {
            return Optional.empty();
        }
    };

    Optional<CrystalModule> module();

    Optional<CrystalState> state(UUID player);

    Optional<CrystalState> state(String playerName);
}
