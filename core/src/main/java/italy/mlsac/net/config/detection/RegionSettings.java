// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.config.detection;

import java.util.List;

public record RegionSettings(boolean enabled, List<RegionEntry> entries, List<RegionEntry> crystalEntries) {

    public RegionSettings {
        entries = List.copyOf(entries);
        crystalEntries = List.copyOf(crystalEntries);
    }

    public RegionSettings(boolean enabled, List<RegionEntry> entries) {
        this(enabled, entries, List.of());
    }

    public static RegionSettings pluginDefaults() {
        return new RegionSettings(true, List.of());
    }

    public boolean needsRegionLookup() {
        return enabled && entries.stream().anyMatch(RegionEntry::needsRegionLookup);
    }

    public boolean crystalNeedsRegionLookup() {
        return enabled && crystalEntries.stream().anyMatch(RegionEntry::needsRegionLookup);
    }

    public RegionSettings withEnabled(boolean value) {
        return new RegionSettings(value, entries, crystalEntries);
    }

    public RegionSettings withEntries(List<RegionEntry> value) {
        return new RegionSettings(enabled, value, crystalEntries);
    }

    public RegionSettings withEntries(List<RegionEntry> aim, List<RegionEntry> crystal) {
        return new RegionSettings(enabled, aim, crystal);
    }
}
