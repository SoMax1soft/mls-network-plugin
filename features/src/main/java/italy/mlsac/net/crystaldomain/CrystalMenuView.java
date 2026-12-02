// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystaldomain;

import italy.mlsac.net.config.crystal.CrystalSettings;
import italy.mlsac.net.menu.CrystalModule;
import italy.mlsac.net.menu.CrystalReadout;
import italy.mlsac.net.menu.CrystalState;
import italy.mlsac.net.player.PlayerDirectory;
import italy.mlsac.net.player.PlayerView;
import italy.mlsac.net.scoring.ModelResult;
import italy.mlsac.net.scoring.SuspectSnapshot;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class CrystalMenuView implements CrystalReadout {

    static final int RECENT_CHECKS = 5;

    private final CrystalDomain domain;
    private final PlayerDirectory players;

    public CrystalMenuView(CrystalDomain domain, PlayerDirectory players) {
        this.domain = domain;
        this.players = players;
    }

    @Override
    public Optional<CrystalModule> module() {
        CrystalRules rules = domain.rules();
        if (!on(rules)) {
            return Optional.empty();
        }
        List<CrystalModule.Kind> kinds = CrystalSettings.KINDS.stream()
                .map(kind -> new CrystalModule.Kind(domain.texts().kindName(kind), rules.settings().scores(kind)))
                .toList();
        int tracked = (int) players.online().stream()
                .filter(view -> domain.snapshot(view.id()).isPresent())
                .count();
        return Optional.of(new CrystalModule(rules.settings().onlyAlert(), kinds, tracked));
    }

    @Override
    public Optional<CrystalState> state(UUID player) {
        CrystalRules rules = domain.rules();
        if (!on(rules)) {
            return Optional.empty();
        }
        return domain.snapshot(player).map(snapshot -> state(rules, player, snapshot));
    }

    @Override
    public Optional<CrystalState> state(String playerName) {
        if (playerName == null || playerName.isBlank()) {
            return Optional.empty();
        }
        return players.byExactName(playerName).filter(PlayerView::online).flatMap(view -> state(view.id()));
    }

    static boolean on(CrystalRules rules) {
        return rules.detectionEnabled() && rules.settings().enabled();
    }

    private CrystalState state(CrystalRules rules, UUID player, SuspectSnapshot snapshot) {
        double capacity = rules.settings().violation().threshold();
        double percent = capacity <= 0.0 ? 0.0 : snapshot.buffer() / capacity * 100.0;
        List<CrystalState.Check> recent = new ArrayList<>();
        List<ModelResult> history = snapshot.modelHistory();
        for (int i = history.size() - 1; i >= 0 && recent.size() < RECENT_CHECKS; i--) {
            ModelResult result = history.get(i);
            CrystalRules.kindOf(result.model()).ifPresent(kind ->
                    recent.add(new CrystalState.Check(domain.texts().kindName(kind), result.probability())));
        }
        return new CrystalState(snapshot.latestScore(), percent, domain.offenceLevel(player),
                domain.texts().kindName(domain.lastKind(player)), recent);
    }
}
