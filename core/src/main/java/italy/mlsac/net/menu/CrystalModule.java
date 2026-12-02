// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.menu;

import java.util.List;

public record CrystalModule(boolean onlyAlert, List<Kind> kinds, int tracked) {

    public CrystalModule {
        kinds = List.copyOf(kinds);
    }

    public record Kind(String name, boolean enabled) {
    }
}
