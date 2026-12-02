// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystaldomain;

import italy.mlsac.net.alerting.MonitorShade;
import italy.mlsac.net.text.DisplayNumbers;
import italy.mlsac.net.text.MessageBook;
import italy.mlsac.net.text.TemplateValues;

public final class CrystalTexts {

    public static final String ALERT = "alert-format-crystal";
    public static final String ALERT_VL = "alert-format-vl-crystal";
    public static final String INTERSERVER = "interserver-alert-format-crystal";
    public static final String ACTION_BAR = "actionbar-format-crystal";
    public static final String MONITOR = "monitor-format-crystal";
    public static final String KIND_PREFIX = "crystal-kind-";

    private final MessageBook messages;

    public CrystalTexts(MessageBook messages) {
        this.messages = messages;
    }

    public String kindName(String kind) {
        if (kind == null || kind.isBlank()) {
            return CrystalRules.DISPLAY_NAME;
        }
        String name = messages.rawText(KIND_PREFIX + kind);
        return name == null || name.isBlank() || name.contains("'" + KIND_PREFIX) ? kind : name;
    }

    public String alert(String player, String kind, double probability, long bufferPercent, long stepPercent) {
        return messages.prefixed(ALERT, common(player, kind, probability, bufferPercent + "%", 0)
                .aliases(stepPercent, "{STEP_PERCENT}", "<step_percent>"));
    }

    public String flag(String player, String kind, double probability, long bufferPercent, int offenceLevel) {
        return messages.prefixed(ALERT_VL, common(player, kind, probability, bufferPercent + "%", offenceLevel));
    }

    public String monitor(String player, String kind, double probability, long bufferPercent, int offenceLevel) {
        return messages.text(MONITOR, TemplateValues.of("{MODEL}", CrystalRules.DISPLAY_NAME)
                .and("{KIND}", kindName(kind))
                .and("{PLAYER}", player)
                .and("{PROBABILITY_COLORED}", MonitorShade.colored(probability))
                .and("{BUFFER}", bufferPercent)
                .and("{VL}", offenceLevel));
    }

    public String crossServer(String player, double probability, double buffer, int offenceLevel, String action,
                              String server) {
        return messages.prefixed(INTERSERVER,
                common(player, null, probability, DisplayNumbers.bufferInServerLocale(buffer), offenceLevel)
                        .and("{ACTION}", action)
                        .aliases(server, "{SERVER}", "{SERVER_NAME}", "{SOURCE_SERVER}", "<server>"));
    }

    public String actionBar(String player, String kind, double probability, double buffer, int offenceLevel,
                            boolean rising) {
        String status = messages.rawText(rising ? "STATUS_UP" : "STATUS_DOWN");
        TemplateValues values = TemplateValues.of("{PLAYER}", player)
                .and("{MODEL}", CrystalRules.DISPLAY_NAME)
                .and("{KIND}", kindName(kind))
                .and("{PROBABILITY}", DisplayNumbers.percent(probability))
                .and("{BUFFER}", DisplayNumbers.bufferInServerLocale(buffer))
                .and("{VL}", offenceLevel)
                .and("{STATUS}", status);
        return messages.colorize(values.apply(messages.rawText(ACTION_BAR)));
    }

    public String strip(String colored) {
        return messages.strip(colored);
    }

    private TemplateValues common(String player, String kind, double probability, String buffer, int offenceLevel) {
        return TemplateValues.none()
                .aliases(player, "{PLAYER}", "<player>")
                .aliases(DisplayNumbers.percent(probability) + "%", "{PROBABILITY}", "<probability>")
                .aliases(buffer, "{BUFFER}", "<buffer>")
                .aliases(offenceLevel, "{VL}", "<vl>")
                .aliases(CrystalRules.DISPLAY_NAME, "{MODEL}", "<model>")
                .aliases(kind == null ? CrystalRules.DISPLAY_NAME : kindName(kind), "{KIND}", "<kind>");
    }
}
