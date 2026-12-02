// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.windows;

import italy.mlsac.net.crystal.events.EventRow;
import italy.mlsac.net.crystal.features.FlareFeatures;
import italy.mlsac.net.crystal.tables.TableRegistry;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class WindowTables {

    public static final String WINDOWS = "windows";
    public static final String EPISODES = "episodes";
    public static final String LABEL_COLUMN = "is_cheating";

    public static final List<String> WINDOW_BASE = List.of("window_id", "episode_id", "kind", "mode",
            "window_index", "reason", "truncated", "clipped", "mem_clipped", "segment_id", "trigger_seq",
            "trigger_ns", "trigger_tick", "nom_start_seq", "nom_start_ns", "nom_start_tick", "nom_end_seq",
            "nom_end_ns", "nom_end_tick", "sto_start_seq", "sto_start_ns", "sto_start_tick", "sto_end_seq",
            "sto_end_ns", "sto_end_tick", "last_cycle", "nom_first_cycle", "sto_first_cycle", "nom_cycles",
            "sto_cycles", "nom_complete_cycles", "sto_complete_cycles", "mem_start_seq", "mem_start_ns",
            "mem_start_tick", "mem_cycles", "sto_mem_start_seq", "sto_mem_start_ns", "sto_mem_start_tick",
            "sto_mem_cycles", "enemy_id", "enemy_dist", "enemy_ids", "marker_seq", "marker_text",
            "dropped_signals", "teleport_inside");

    public static final List<String> EPISODE_COLUMNS = List.of("episode_id", "kind", "mode", "parent_episode_id",
            "open_seq", "open_ns", "open_tick", "open_reason", "close_seq", "close_ns", "close_tick", "close_reason",
            "segment_id", "enemy_id", "enemy_dist", "windows", "cycles", "complete_cycles", "places", "attacks",
            "charges", "detonations", "blocks", "last_action_seq", "last_action_ns", "marker_text");

    private static final List<WindowFeatures> FEATURES = List.of(new RangeCounts(),
            new FlareFeatures());

    private WindowTables() {
    }

    public static List<WindowFeatures> features() {
        return FEATURES;
    }

    public static List<String> windowColumns() {
        List<String> out = new ArrayList<>(WINDOW_BASE);
        for (WindowFeatures f : FEATURES) {
            out.addAll(f.columns());
        }
        return List.copyOf(out);
    }

    public static List<String> labelled(List<String> columns) {
        List<String> out = new ArrayList<>(columns.size() + 1);
        out.add(LABEL_COLUMN);
        out.addAll(columns);
        return out;
    }

    public static void register(TableRegistry registry) {
        registry.register(WINDOWS, labelled(windowColumns()));
        registry.register(EPISODES, labelled(EPISODE_COLUMNS));
    }

    public static Map<String, Object> describeColumns() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put(WINDOWS, labelled(windowColumns()));
        out.put(EPISODES, labelled(EPISODE_COLUMNS));
        return out;
    }

    private static final Map<String, Integer> WINDOW_INDEX = index(WINDOW_BASE);
    private static final Map<String, Integer> EPISODE_INDEX = index(EPISODE_COLUMNS);

    private static Map<String, Integer> index(List<String> columns) {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (int i = 0; i < columns.size(); i++) {
            m.put(columns.get(i), i);
        }
        return m;
    }

    private static void put(Object[] v, Map<String, Integer> idx, String column, Object value) {
        Integer i = idx.get(column);
        if (i == null) {
            throw new IllegalArgumentException("unknown column " + column);
        }
        v[i] = value;
    }

    private static void bound(Object[] v, Map<String, Integer> idx, String prefix, Bound b) {
        if (b != null) {
            put(v, idx, prefix + "_seq", b.seq());
            put(v, idx, prefix + "_ns", b.ns());
            put(v, idx, prefix + "_tick", b.tick());
        }
    }

    private static Object cyc(long value) {
        return value < 0 ? null : value;
    }

    public static Object[] windowValues(Window w) {
        int base = WINDOW_BASE.size();
        int total = base;
        for (WindowFeatures f : FEATURES) {
            total += f.columns().size();
        }
        Object[] v = new Object[total];
        Map<String, Integer> x = WINDOW_INDEX;
        put(v, x, "window_id", w.id);
        put(v, x, "episode_id", w.episodeId);
        put(v, x, "kind", w.kind.code());
        put(v, x, "mode", w.mode.code());
        put(v, x, "window_index", w.index);
        put(v, x, "reason", w.reason);
        put(v, x, "truncated", w.truncated);
        put(v, x, "clipped", w.clipped);
        put(v, x, "mem_clipped", w.memClipped);
        put(v, x, "segment_id", w.segment);
        bound(v, x, "trigger", w.trigger);
        bound(v, x, "nom_start", w.nomStart);
        bound(v, x, "nom_end", w.nomEnd);
        bound(v, x, "sto_start", w.stoStart);
        bound(v, x, "sto_end", w.stoEnd);
        put(v, x, "last_cycle", cyc(w.lastCycle));
        put(v, x, "nom_first_cycle", cyc(w.nomFirst));
        put(v, x, "sto_first_cycle", cyc(w.stoFirst));
        put(v, x, "nom_cycles", cyc(w.nomCycles));
        put(v, x, "sto_cycles", cyc(w.stoCycles));
        put(v, x, "nom_complete_cycles", cyc(w.nomComplete));
        put(v, x, "sto_complete_cycles", cyc(w.stoComplete));
        bound(v, x, "mem_start", w.memStart);
        put(v, x, "mem_cycles", cyc(w.memCycles));
        bound(v, x, "sto_mem_start", w.stoMemStart);
        put(v, x, "sto_mem_cycles", cyc(w.stoMemCycles));
        put(v, x, "enemy_id", w.enemyId);
        put(v, x, "enemy_dist", w.enemyDist);
        put(v, x, "enemy_ids", w.enemyIds);
        put(v, x, "marker_seq", w.markerSeq);
        put(v, x, "marker_text", w.markerText);
        put(v, x, "dropped_signals", w.dropped);
        put(v, x, "teleport_inside", w.count(Counts.TELEPORTS, Window.Range.NOMINAL) > 0);
        int at = base;
        for (WindowFeatures f : FEATURES) {
            f.compute(w, v, at);
            at += f.columns().size();
        }
        return v;
    }

    public static Object[] episodeValues(Episode e) {
        Object[] v = new Object[EPISODE_COLUMNS.size()];
        Map<String, Integer> x = EPISODE_INDEX;
        boolean cycles = e.kind == Kind.CRYSTAL || e.kind == Kind.ANCHOR;
        put(v, x, "episode_id", e.id);
        put(v, x, "kind", e.kind.code());
        put(v, x, "mode", e.mode.code());
        put(v, x, "parent_episode_id", e.parent);
        bound(v, x, "open", e.open);
        put(v, x, "open_reason", e.openReason);
        bound(v, x, "close", e.close);
        put(v, x, "close_reason", e.closeReason);
        put(v, x, "segment_id", e.segment);
        put(v, x, "enemy_id", e.enemyId);
        put(v, x, "enemy_dist", e.enemyDist);
        put(v, x, "windows", e.windows);
        put(v, x, "cycles", cycles ? e.cycles : null);
        put(v, x, "complete_cycles", cycles ? e.complete : null);
        put(v, x, "places", cycles ? e.places : null);
        put(v, x, "attacks", e.kind == Kind.CRYSTAL ? e.attacks : null);
        put(v, x, "charges", e.kind == Kind.ANCHOR ? e.charges : null);
        put(v, x, "detonations", e.kind == Kind.ANCHOR ? e.detonations : null);
        put(v, x, "blocks", e.kind == Kind.SURROUND || e.kind == Kind.WEB ? e.blocks : null);
        put(v, x, "last_action_seq", e.lastActionSeq);
        put(v, x, "last_action_ns", e.lastActionNs);
        put(v, x, "marker_text", e.marker);
        return v;
    }

    public static String csv(int isCheating, Object[] values) {
        StringBuilder out = new StringBuilder(values.length * 4 + 4);
        out.append(isCheating);
        for (Object value : values) {
            out.append(',');
            EventRow.append(out, value);
        }
        return out.toString();
    }
}
