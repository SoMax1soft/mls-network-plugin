// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.menu;

import java.util.List;

public record CrystalSheetTexts(String material, String name, List<String> lore, String line, String none,
                                List<String> head, String moduleName, List<String> moduleLore, String kindOn,
                                String kindOff, String modeAlert, String modePunish) {

    public CrystalSheetTexts {
        lore = List.copyOf(lore);
        head = List.copyOf(head);
        moduleLore = List.copyOf(moduleLore);
    }
}
