// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.events;

import java.util.Locale;
import org.bukkit.Material;

public final class MaterialKeys {
    private MaterialKeys() {
    }

    public static String key(Material type) {
        try {
            return type.getKey().getKey();
        } catch (RuntimeException | LinkageError e) {
            return type.name().toLowerCase(Locale.ROOT);
        }
    }
}
