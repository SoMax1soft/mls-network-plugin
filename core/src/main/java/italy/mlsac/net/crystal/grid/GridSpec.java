// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.grid;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

public final class GridSpec {

    public static final String VERSION = "flare-grid-2";
    public static final int T = 256;
    public static final List<String> GROUPS = List.of("place_crystal", "place_obsidian", "place_anchor", "place_glow",
            "place_web", "place_other", "attack", "interact_other", "swing", "held_slot", "dig_start", "dig_other",
            "use_item", "window_click", "input", "entity_action", "spawn_crystal", "destroy", "explosion",
            "block_stim", "damage_stim", "slot_stim", "status", "stim_other", "move", "server");
    public static final List<String> EXTRA = List.of("ctx_ang_post", "ctx_snap", "ctx_wall", "ctx_face_hidden",
            "react_min", "react_neg", "pending_max", "in_nominal", "present");
    public static final List<String> TOTEM = List.of("inv_click", "inv_close", "inv_swap40", "inv_swap_hot",
            "inv_quick_move", "inv_pickup", "inv_other_click", "f_swap", "to_offhand", "close_gap", "session_new",
            "session_age", "click_gap", "pop_ack", "before_ack", "off_totem", "main_totem");
    public static final List<String> CHANNELS;
    public static final int NG = GROUPS.size();
    public static final int C;
    public static final int ANG = NG;
    public static final int SNAP = NG + 1;
    public static final int WALL = NG + 2;
    public static final int HIDDEN = NG + 3;
    public static final int REACT_MIN = NG + 4;
    public static final int REACT_NEG = NG + 5;
    public static final int PENDING = NG + 6;
    public static final int NOMINAL = NG + 7;
    public static final int PRESENT = NG + 8;
    public static final int NT0 = NG + 9;
    public static final int INV_CLICK = NT0;
    public static final int INV_CLOSE = NT0 + 1;
    public static final int INV_SWAP40 = NT0 + 2;
    public static final int INV_SWAP_HOT = NT0 + 3;
    public static final int INV_QUICK_MOVE = NT0 + 4;
    public static final int INV_PICKUP = NT0 + 5;
    public static final int INV_OTHER_CLICK = NT0 + 6;
    public static final int F_SWAP = NT0 + 7;
    public static final int TO_OFFHAND = NT0 + 8;
    public static final int CLOSE_GAP = NT0 + 9;
    public static final int SESSION_NEW = NT0 + 10;
    public static final int SESSION_AGE = NT0 + 11;
    public static final int CLICK_GAP = NT0 + 12;
    public static final int POP_ACK = NT0 + 13;
    public static final int BEFORE_ACK = NT0 + 14;
    public static final int OFF_TOTEM = NT0 + 15;
    public static final int MAIN_TOTEM = NT0 + 16;
    public static final int[] TOTEM_COUNTS = {INV_CLICK, INV_CLOSE, INV_SWAP40, INV_SWAP_HOT, INV_QUICK_MOVE,
        INV_PICKUP, INV_OTHER_CLICK, F_SWAP, TO_OFFHAND, BEFORE_ACK};
    public static final double CLOSE_GAP_MS = 5.0;
    public static final double CLICK_GAP_MS = 5.0;
    public static final double SESSION_AGE_MS = 50.0;
    public static final float REACT_NEG_TOKEN = -1.0f;
    public static final List<String> KINDS = List.of("crystal", "anchor", "totem", "surround", "web");

    private static final Set<String> SLOT_TYPES = Set.of("s:slot", "s:window_items", "s:cursor", "s:held_slot");
    private static final Set<String> STIM_OTHER = Set.of("velocity", "ack", "break_progress", "open_window",
            "close_window", "spawn");

    static {
        List<String> all = new ArrayList<>(GROUPS);
        all.addAll(EXTRA);
        all.addAll(TOTEM);
        CHANNELS = Collections.unmodifiableList(all);
        C = CHANNELS.size();
    }

    private GridSpec() {
    }

    public static int kindId(String code) {
        int i = KINDS.indexOf(code);
        return Math.max(i, 0);
    }

    public static int mask(String t, int item) {
        boolean place = t.equals("a:place");
        boolean[] p = {
            place && item == 1,
            place && item == 2,
            place && item == 3,
            place && item == 4,
            place && item == 6,
            place && item != 1 && item != 2 && item != 3 && item != 4 && item != 6,
            t.startsWith("a:interact:attack"),
            t.startsWith("a:interact") && !t.contains("attack"),
            t.equals("a:swing"),
            t.equals("a:held_slot"),
            t.equals("a:dig:start_digging"),
            t.startsWith("a:dig") && !t.equals("a:dig:start_digging"),
            t.equals("a:use_item"),
            t.equals("a:window_click") || t.equals("a:close_window"),
            t.equals("a:input"),
            t.startsWith("a:entity_action"),
            t.startsWith("s:spawn:1"),
            t.startsWith("s:destroy"),
            t.equals("s:explosion"),
            t.startsWith("s:block"),
            t.startsWith("s:damage"),
            SLOT_TYPES.contains(t),
            t.startsWith("s:status") || t.equals("s:health"),
            t.startsWith("s:") && STIM_OTHER.contains(second(t)),
            t.startsWith("m:"),
            t.startsWith("v:"),
        };
        int m = 0;
        for (int i = 0; i < p.length; i++) {
            if (p[i]) {
                m |= 1 << i;
            }
        }
        return m;
    }

    private static String second(String t) {
        int a = t.indexOf(':');
        if (a < 0) {
            return "";
        }
        int b = t.indexOf(':', a + 1);
        return b < 0 ? t.substring(a + 1) : t.substring(a + 1, b);
    }
}
