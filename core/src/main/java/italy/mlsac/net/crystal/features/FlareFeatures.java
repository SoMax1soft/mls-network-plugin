// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.features;

import italy.mlsac.net.crystal.windows.Bound;
import italy.mlsac.net.crystal.windows.Kind;
import italy.mlsac.net.crystal.windows.Window;
import italy.mlsac.net.crystal.windows.WindowConfig;
import italy.mlsac.net.crystal.windows.WindowFeatures;
import java.util.ArrayList;
import java.util.List;

public final class FlareFeatures implements WindowFeatures {
    public static final String VERSION = "flare-features-4";
    public static final int STATUS_OK = 0;
    public static final int STATUS_DISABLED = 1;
    public static final int STATUS_BACKLOG = 2;
    public static final int STATUS_COST = 3;
    public static final long WARMUP_NS = 30_000_000_000L;
    public static final List<String> SOFT_TELEPORTS = List.of("teleport ender_pearl");
    public static final List<String> AUTO_STARTS = List.of("session_start UNLABELED collect",
            "session_start UNLABELED shadow");

    public static final List<String> FLAGS = List.of("fv_status", "fv_warmup", "fv_marker_inside", "fv_teleport_sto",
            "fv_legacy", "fv_tape_clipped", "fv_valid");

    public static final List<String> CA = List.of("ca_react_ms_med", "ca_react_ms_sd", "ca_react_ct_med",
            "ca_before_pong_share", "ca_dup_per_crystal", "ca_multi_crystal_ct", "ca_attack_former_share",
            "ca_attack_dead_share", "ca_attack_unknown_share", "ca_swing_per_attack", "ca_place_swing_share",
            "ca_inside_block_share", "ca_attack_ang_post_med", "ca_snap_gain_max", "ca_attack_dist_rel_max",
            "ca_attack_through_wall_share", "ca_cursor_center_share", "ca_cursor_offplane_share",
            "ca_place_look_mismatch_share", "ca_place_cursor_ang_med", "ca_place_face_hidden_share",
            "ca_place_through_wall_share", "ca_place_dist_rel_max", "ca_obs_to_crystal_ct_min",
            "ca_obs_to_crystal_ms_med", "ca_obs_cycle_ms_med", "ca_place_run_1ct", "ca_place_interval_cv",
            "ca_post_move_share", "ca_return_ratio_med", "ca_attack_no_swing_share", "ca_attack_snap_share");
    public static final List<String> AN = List.of("an_place_to_charge_ct_med", "an_charge_to_detonate_ct_med",
            "an_charge_to_detonate_ms_med", "an_cycle_ms_med", "an_charges_one_share", "an_multi_use_ct",
            "an_swap_glow_back_share", "an_swap_to_detonate_ct_med", "an_detonate_ang_post_med",
            "an_cursor_center_share", "an_face_hidden_share", "an_through_wall_share", "an_dist_rel_max",
            "an_return_ratio_med", "an_step_turn_med", "an_step_turn_per_ct_max", "an_snap_med",
            "an_cycle_ct_mode_share");
    public static final List<String> TO = List.of("to_pop_react_ms_med", "to_pop_react_ct_med",
            "to_before_pong_share", "to_rot_during_inv_max", "to_input_during_inv_share", "to_action_during_inv",
            "to_inv_session_ms_min", "to_click_interval_min_ms", "to_click_no_close_share");
    public static final List<String> SU = List.of("su_blocks_per_ct_max", "su_ring_complete_ct",
            "su_turn_need_ratio", "su_place_ang_post_med", "su_face_hidden_share", "su_cursor_center_share",
            "su_swap_back_share", "su_no_swing_share", "su_through_wall_share");
    public static final List<String> WB = List.of("wb_place_ang_post_med", "wb_face_hidden_share",
            "wb_through_wall_share", "wb_swap_back_share", "wb_blocks_per_ct_max", "wb_cursor_center_share",
            "wb_dist_rel_max", "wb_look_mismatch_share");
    public static final List<String> GN = List.of("gn_hic_repeat_share", "gn_hic_per_ct_max", "gn_swap_back_share",
            "gn_swap_before_share", "gn_wclick_with_action_ct", "gn_action_kinds_per_ct", "mn_dig_autotool_share",
            "mn_dig_through_wall_share", "mn_dig_look_mismatch_share", "mn_dig_dist_rel_max",
            "rt_return_ratio_med", "rt_moves_per_ct_max", "rt_yaw_wrap_jumps", "rt_pitch90_flicks");

    static final List<List<String>> GROUPS = List.of(CA, AN, TO, SU, WB, GN);
    static final Kind[] GROUP_KIND = {Kind.CRYSTAL, Kind.ANCHOR, Kind.TOTEM, Kind.SURROUND, Kind.WEB, null};
    static final String[] RANGES = {"f_", "f2_", "m_"};

    private static final List<String> COLUMNS = build();
    private static final int[][] OFFSETS = offsets();
    private static final ThreadLocal<FeatureAgg> AGG = ThreadLocal.withInitial(FeatureAgg::new);
    private static final ThreadLocal<double[]> RESULT = ThreadLocal.withInitial(() -> new double[64]);

    private static boolean memoryGroup(int g) {
        return g == 0 || g == 1;
    }

    private static List<String> build() {
        List<String> out = new ArrayList<>(FLAGS);
        for (int r = 0; r < RANGES.length; r++) {
            for (int g = 0; g < GROUPS.size(); g++) {
                if (r == 2 && !memoryGroup(g)) {
                    continue;
                }
                for (String name : GROUPS.get(g)) {
                    out.add(RANGES[r] + name);
                }
            }
        }
        return List.copyOf(out);
    }

    private static int[][] offsets() {
        int[][] off = new int[RANGES.length][GROUPS.size()];
        int at = FLAGS.size();
        for (int r = 0; r < RANGES.length; r++) {
            for (int g = 0; g < GROUPS.size(); g++) {
                if (r == 2 && !memoryGroup(g)) {
                    off[r][g] = -1;
                    continue;
                }
                off[r][g] = at;
                at += GROUPS.get(g).size();
            }
        }
        return off;
    }

    public static int featureCount() {
        int n = 0;
        for (List<String> g : GROUPS) {
            n += g.size();
        }
        return n;
    }

    @Override
    public List<String> columns() {
        return COLUMNS;
    }

    @Override
    public void compute(Window w, Object[] out, int offset) {
        Object attached = w.featureTape();
        int status = w.featureStatus();
        out[offset] = (long) status;
        if (!(attached instanceof FeatureTape t) || status != STATUS_OK) {
            return;
        }
        Bound nomStart = w.start(false);
        Bound nomEnd = w.end(false);
        Bound stoStart = w.start(true);
        Bound stoEnd = w.end(true);
        long nomFrom = nomStart.seq();
        long nomTo = nomEnd.seq();
        long segIdx = t.markerAtOrBefore(nomFrom);
        long segNs = segIdx < 0 ? 0 : t.mNs[(int) (segIdx % FeatureTape.MARK_CAP)];
        boolean warmup = (segIdx >= 0 || !t.autoStart) && nomStart.ns() - segNs < WARMUP_NS;
        long endIdx = t.markerAtOrBefore(nomTo);
        boolean markerInside = endIdx != segIdx;
        boolean teleportSto = t.teleportIn(stoStart.seq(), stoEnd.seq(), false);
        boolean teleportNom = t.teleportIn(nomFrom, nomTo, true);
        boolean record = w.mode() == WindowConfig.Mode.RECORD;
        int kindGroup = -1;
        for (int g = 0; g < GROUP_KIND.length; g++) {
            if (GROUP_KIND[g] == w.kind()) {
                kindGroup = g;
            }
        }
        long memFrom = Long.MIN_VALUE;
        Bound mem = w.memoryStart(false);
        if (kindGroup >= 0 && memoryGroup(kindGroup) && mem != null) {
            memFrom = mem.seq();
            if (endIdx >= 0) {
                long markSeq = t.mSeq[(int) (endIdx % FeatureTape.MARK_CAP)];
                if (markSeq + 1 > memFrom) {
                    memFrom = markSeq + 1;
                }
            }
        }
        long clipFrom = record ? stoStart.seq() : nomFrom;
        if (memFrom != Long.MIN_VALUE && memFrom < clipFrom) {
            clipFrom = memFrom;
        }
        boolean clipped = t.actClipped(clipFrom);
        boolean valid = !warmup && !markerInside && !teleportNom && !w.clipped() && !w.truncated()
                && w.dropped() == 0 && !clipped;
        out[offset + 1] = warmup;
        out[offset + 2] = markerInside;
        out[offset + 3] = teleportSto;
        out[offset + 4] = t.legacySeen;
        out[offset + 5] = clipped;
        out[offset + 6] = valid;
        FeatureAgg agg = AGG.get();
        double[] res = RESULT.get();
        if (kindGroup >= 0) {
            group(agg, t, kindGroup, nomFrom, nomTo, res, out, offset + OFFSETS[0][kindGroup]);
            if (record) {
                group(agg, t, kindGroup, stoStart.seq(), stoEnd.seq(), res, out, offset + OFFSETS[1][kindGroup]);
            }
            if (memFrom != Long.MIN_VALUE) {
                group(agg, t, kindGroup, memFrom, nomTo, res, out, offset + OFFSETS[2][kindGroup]);
            }
        }
        int gn = GROUPS.size() - 1;
        group(agg, t, gn, nomFrom, nomTo, res, out, offset + OFFSETS[0][gn]);
        if (record) {
            group(agg, t, gn, stoStart.seq(), stoEnd.seq(), res, out, offset + OFFSETS[1][gn]);
        }
    }

    private static void group(FeatureAgg agg, FeatureTape t, int g, long from, long to, double[] res, Object[] out,
            int at) {
        switch (g) {
            case 0 -> agg.crystal(t, from, to, res);
            case 1 -> agg.anchor(t, from, to, res);
            case 2 -> agg.totem(t, from, to, res);
            case 3 -> agg.surround(t, from, to, res);
            case 4 -> agg.web(t, from, to, res);
            default -> agg.general(t, from, to, res);
        }
        int n = GROUPS.get(g).size();
        for (int i = 0; i < n; i++) {
            double v = res[i];
            out[at + i] = Double.isFinite(v) ? v : null;
        }
    }
}
