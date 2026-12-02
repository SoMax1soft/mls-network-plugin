// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.menu;

import italy.mlsac.net.text.TemplateValues;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public final class CrystalFaces {

    static final String HISTORY_MARK = "{HISTORY}";
    static final String RECENT_SEPARATOR = "§8, ";

    private CrystalFaces() {
    }

    public static TemplateValues values(CrystalState state) {
        return TemplateValues.of("{FLARE_PERCENT}", ValueShade.roundedPercent(state.latestScore()))
                .and("{FLARE_PROB}", ValueShade.twoDecimals(state.latestScore()))
                .and("{CRYSTAL_BUFFER}", Math.round(state.bufferPercent()))
                .and("{CRYSTAL_VL}", state.violations())
                .and("{CRYSTAL_KIND}", state.lastKind())
                .and("{CRYSTAL_RECENT}", recent(state));
    }

    static String recent(CrystalState state) {
        if (state.recent().isEmpty()) {
            return "-";
        }
        return state.recent().stream()
                .map(check -> "§f" + check.kind() + " " + ValueShade.roundedPercent(check.probability()))
                .collect(Collectors.joining(RECENT_SEPARATOR));
    }

    static List<String> withHeadLines(List<String> lore, CrystalSheetTexts texts, Optional<CrystalState> state) {
        if (state.isEmpty() || texts.head().isEmpty()) {
            return lore;
        }
        TemplateValues values = values(state.get());
        List<String> crystal = texts.head().stream().map(values::apply).toList();
        List<String> merged = new ArrayList<>(lore);
        int after = -1;
        for (int i = 0; i < merged.size(); i++) {
            if (merged.get(i).contains(HISTORY_MARK)) {
                after = i;
            }
        }
        merged.addAll(after < 0 ? merged.size() : after + 1, crystal);
        return merged;
    }

    static ItemFace player(FramePainter painter, CrystalSheetTexts texts, Optional<CrystalState> state,
                           TemplateValues extra) {
        List<String> lore = new ArrayList<>();
        if (state.isEmpty()) {
            lore.add(texts.none());
            return painter.item(texts.material(), texts.name(), lore, extra);
        }
        TemplateValues values = values(state.get());
        texts.lore().forEach(line -> lore.add(values.apply(line)));
        for (CrystalState.Check check : state.get().recent()) {
            lore.add(TemplateValues.of("{KIND}", check.kind())
                    .and("{PERCENT}", ValueShade.roundedPercent(check.probability()))
                    .and("{PROB}", ValueShade.twoDecimals(check.probability()))
                    .apply(texts.line()));
        }
        return painter.item(texts.material(), texts.name(), lore, extra);
    }

    static ItemFace module(FramePainter painter, CrystalSheetTexts texts, CrystalModule module) {
        TemplateValues values = TemplateValues.of("{TRACKED}", module.tracked())
                .and("{MODE}", module.onlyAlert() ? texts.modeAlert() : texts.modePunish());
        List<String> lore = new ArrayList<>();
        texts.moduleLore().forEach(line -> lore.add(values.apply(line)));
        for (CrystalModule.Kind kind : module.kinds()) {
            lore.add(TemplateValues.of("{KIND}", kind.name()).apply(kind.enabled() ? texts.kindOn() : texts.kindOff()));
        }
        return painter.item(texts.material(), texts.moduleName(), lore, values);
    }

    static boolean free(MenuBlueprint blueprint, int slot) {
        return slot < blueprint.size() && !blueprint.listSlots().contains(slot)
                && blueprint.firstButtonAt(slot).isEmpty();
    }
}
