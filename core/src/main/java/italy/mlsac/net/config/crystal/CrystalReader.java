// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.config.crystal;

import italy.mlsac.net.config.LayerSource;
import italy.mlsac.net.config.SettingsLayer;
import italy.mlsac.net.config.penalty.PenaltyReader;
import italy.mlsac.net.config.penalty.PenaltySettings;
import italy.mlsac.net.config.suppression.SuppressionReader;
import italy.mlsac.net.config.violation.ViolationReader;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.regex.Pattern;

public final class CrystalReader {

    private static final String ROOT = "crystal";
    private static final Pattern WORLD = Pattern.compile("^[A-Za-z0-9_.\\-]{1,64}$");
    private static final int MAX_WORLDS = 100;

    private final ViolationReader violation = new ViolationReader();
    private final SuppressionReader suppression = new SuppressionReader();
    private final PenaltyReader penalties = new PenaltyReader();

    public CrystalSettings read(CrystalSettings lower, SettingsLayer layer) {
        if (layer.source() != LayerSource.PRESET || !layer.has(ROOT)) {
            return lower;
        }
        Optional<SettingsLayer> section = layer.section(ROOT);
        if (section.isEmpty()) {
            return lower;
        }
        SettingsLayer s = section.get();
        boolean enabled = s.bool("enabled").orElse(lower.enabled());
        boolean onlyAlert = s.bool("only-alert").orElse(lower.onlyAlert());
        Map<String, CrystalSettings.KindRule> kinds = new LinkedHashMap<>();
        for (String kind : CrystalSettings.KINDS) {
            CrystalSettings.KindRule base = lower.kinds().get(kind);
            kinds.put(kind, new CrystalSettings.KindRule(
                    s.bool("kinds." + kind + ".enabled").orElse(base.enabled()),
                    s.clamped("kinds." + kind + ".alert", 0.0, 1.0).orElse(base.alert()),
                    s.clamped("kinds." + kind + ".weight", 0.0, 2.0).orElse(base.weight())));
        }
        double step = stepPercent(lower.stepPercent(), s);
        PenaltySettings penaltyBase = new PenaltySettings(lower.penalties().banShowOn(),
                lower.penalties().banShowStyle(), lower.penalties().ladder(), false);
        PenaltySettings read = penalties.read(penaltyBase, s);
        return new CrystalSettings(enabled, onlyAlert, kinds, step, violation.read(lower.violation(), s),
                suppression.read(lower.suppression(), s),
                new PenaltySettings(read.banShowOn(), read.banShowStyle(), read.ladder(), false),
                worlds(lower.worlds(), s));
    }

    private static double stepPercent(double lower, SettingsLayer s) {
        OptionalDouble step = s.number("buffer.buffer-step-percent");
        if (step.isEmpty()) {
            return lower;
        }
        double value = step.getAsDouble();
        if (value > 0.0 && value <= 1.0) {
            return value;
        }
        s.drop("buffer.buffer-step-percent", "outside (0, 1]");
        return lower;
    }

    private static WorldFilter worlds(WorldFilter lower, SettingsLayer s) {
        if (!s.has("worlds")) {
            return lower;
        }
        WorldFilter.Mode mode = lower.mode();
        Optional<String> rawMode = s.text("worlds.mode", 16);
        if (rawMode.isPresent()) {
            try {
                mode = WorldFilter.Mode.valueOf(rawMode.get().trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException unknown) {
                s.drop("worlds.mode", "not all, allow or deny");
            }
        }
        Set<String> names = new HashSet<>(lower.worlds());
        Optional<List<?>> list = s.list("worlds.list");
        if (list.isPresent()) {
            names.clear();
            for (Object raw : list.get()) {
                if (names.size() >= MAX_WORLDS) {
                    break;
                }
                if (raw instanceof String name && WORLD.matcher(name.trim()).matches()) {
                    names.add(name.trim());
                } else {
                    s.drop("worlds.list", "bad world name " + raw);
                }
            }
        }
        return new WorldFilter(mode, names);
    }
}
