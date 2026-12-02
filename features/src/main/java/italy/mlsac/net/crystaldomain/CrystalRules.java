// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystaldomain;

import italy.mlsac.net.config.EffectiveConfig;
import italy.mlsac.net.config.crystal.CrystalSettings;
import italy.mlsac.net.config.violation.ViolationSettings;
import italy.mlsac.net.punishment.LadderRungs;
import italy.mlsac.net.punishment.PenaltyRules;
import italy.mlsac.net.scoring.ReportingPolicy;
import italy.mlsac.net.scoring.ScoringRules;
import italy.mlsac.net.scoring.ViolationDecayRules;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public record CrystalRules(CrystalSettings settings, Map<String, ScoringRules> scoring, ReportingPolicy reporting,
                           ViolationDecayRules vlDecay, PenaltyRules penalties, boolean engineOwnsPenalties,
                           boolean detectionEnabled) {

    public static final String MODEL = "flare";
    public static final String DISPLAY_NAME = "Flare";
    private static final String MODEL_PREFIX = MODEL + ":";

    public CrystalRules {
        scoring = Map.copyOf(scoring);
    }

    public static CrystalRules of(EffectiveConfig config) {
        CrystalSettings crystal = config.crystal();
        ViolationSettings violation = crystal.violation();
        Map<String, ScoringRules> scoring = new LinkedHashMap<>();
        crystal.kinds().forEach((kind, rule) -> scoring.put(kind, new ScoringRules(rule.alert(),
                violation.multiplier() * rule.weight(), violation.decay().amount(), violation.decay().threshold(),
                violation.threshold(), violation.resetValue(), crystal.stepPercent())));
        ReportingPolicy reporting = new ReportingPolicy(config.core().identity().eventsEnabled(),
                config.core().identity().alertEventThreshold());
        ViolationDecayRules decay = new ViolationDecayRules(violation.vlDecay().enabled(),
                violation.vlDecay().everySeconds(), violation.vlDecay().amount());
        LadderRungs ladder = crystal.onlyAlert() ? LadderRungs.of(Map.of())
                : LadderRungs.of(crystal.penalties().ladder().rungs());
        PenaltyRules penalties = new PenaltyRules(ladder,
                crystal.penalties().banShowOn(), crystal.penalties().banShowStyle(), config.penalties().nickGuard(),
                config.alerts().console());
        return new CrystalRules(crystal, scoring, reporting, decay, penalties,
                !crystal.onlyAlert() && crystal.suppression().isPresent(), config.detection().enabled());
    }

    public static String modelOf(String kind) {
        return MODEL_PREFIX + kind;
    }

    public static Optional<String> kindOf(String model) {
        if (model == null) {
            return Optional.empty();
        }
        String id = model.trim().toLowerCase(Locale.ROOT);
        return id.startsWith(MODEL_PREFIX) ? Optional.of(id.substring(MODEL_PREFIX.length())) : Optional.empty();
    }

    public static boolean concerns(String model) {
        return model != null && (model.trim().equalsIgnoreCase(MODEL) || kindOf(model).isPresent());
    }

    public Optional<ScoringRules> scoringFor(String kind) {
        return Optional.ofNullable(scoring.get(kind));
    }

    public boolean scores(String kind) {
        return detectionEnabled && settings.scores(kind);
    }
}
