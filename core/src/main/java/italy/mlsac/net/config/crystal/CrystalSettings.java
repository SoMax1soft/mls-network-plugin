// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.config.crystal;

import italy.mlsac.net.config.penalty.PenaltyLadder;
import italy.mlsac.net.config.penalty.PenaltySettings;
import italy.mlsac.net.config.suppression.SuppressionSettings;
import italy.mlsac.net.config.violation.ViolationSettings;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

public record CrystalSettings(boolean enabled, boolean onlyAlert, Map<String, KindRule> kinds, double stepPercent,
                              ViolationSettings violation, Optional<SuppressionSettings> suppression,
                              PenaltySettings penalties, WorldFilter worlds) {

    public static final List<String> KINDS = List.of("crystal", "anchor", "totem", "surround", "web");
    public static final double DEFAULT_STEP_PERCENT = 0.33;

    public record KindRule(boolean enabled, double alert, double weight) {

        public KindRule {
            alert = Math.max(0.0, Math.min(1.0, alert));
            weight = Math.max(0.0, Math.min(2.0, weight));
        }
    }

    public CrystalSettings {
        Map<String, KindRule> copy = new LinkedHashMap<>();
        for (String kind : KINDS) {
            KindRule rule = kinds.get(kind);
            copy.put(kind, rule == null ? defaultKinds().get(kind) : rule);
        }
        kinds = Map.copyOf(copy);
    }

    public static CrystalSettings off() {
        return new CrystalSettings(false, false, defaultKinds(), DEFAULT_STEP_PERCENT,
                new ViolationSettings(20.0, 10.0, 45.0, ViolationSettings.pluginDefaults().decay(),
                        ViolationSettings.pluginDefaults().vlDecay()), Optional.empty(),
                new PenaltySettings(true, PenaltySettings.DEFAULT_ANIMATION, new PenaltyLadder(new TreeMap<>()), false),
                WorldFilter.ALL);
    }

    public static Map<String, KindRule> defaultKinds() {
        Map<String, KindRule> kinds = new LinkedHashMap<>();
        kinds.put("crystal", new KindRule(true, 0.90, 1.0));
        kinds.put("anchor", new KindRule(true, 0.90, 1.0));
        kinds.put("totem", new KindRule(false, 0.95, 1.0));
        kinds.put("surround", new KindRule(true, 0.90, 1.0));
        kinds.put("web", new KindRule(true, 0.90, 1.0));
        return kinds;
    }

    public Optional<KindRule> kind(String code) {
        return Optional.ofNullable(code == null ? null : kinds.get(code));
    }

    public boolean scores(String kind) {
        return enabled && kind(kind).map(KindRule::enabled).orElse(false);
    }

    public boolean anyKindOn() {
        return enabled && kinds.values().stream().anyMatch(KindRule::enabled);
    }
}
