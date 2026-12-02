// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.menu;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public record SuspectRow(UUID player, String name, double average, List<Double> lastScores, Optional<CrystalState> crystal) {

    public SuspectRow {
        lastScores = List.copyOf(lastScores);
        crystal = crystal == null ? Optional.empty() : crystal;
    }

    public SuspectRow(UUID player, String name, double average, List<Double> lastScores) {
        this(player, name, average, lastScores, Optional.empty());
    }

    public List<Double> lastTen() {
        return lastScores.subList(Math.max(0, lastScores.size() - 10), lastScores.size());
    }

    public boolean watched() {
        return !lastScores.isEmpty() || crystal.isPresent();
    }

    public double rank() {
        return Math.max(average, crystal.map(CrystalState::latestScore).orElse(0.0));
    }
}
