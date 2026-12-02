// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystaldomain;

import italy.mlsac.net.scoring.ModelSwitchboard;

public record CrystalSwitchboard(CrystalRules rules) implements ModelSwitchboard {

    @Override
    public boolean ultraMode() {
        return false;
    }

    @Override
    public boolean enabled(String model) {
        return CrystalRules.kindOf(model).map(rules::scores).orElse(false);
    }

    @Override
    public boolean onlyAlertConfigured(String model) {
        return false;
    }

    @Override
    public String displayName(String model) {
        return CrystalRules.DISPLAY_NAME;
    }
}
