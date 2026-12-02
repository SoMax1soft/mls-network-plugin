// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.grid;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class GridSpec6 {
    public static final String VERSION = "flare-grid-6";
    public static final int T = GridSpec.T;
    public static final List<String> LEAD = List.of("react_lead", "react_instant", "lead_valid");
    public static final List<String> SPIKE = List.of("rot_spike", "ac_spike", "pl_spike", "rot_valid");
    public static final List<String> BOX = List.of("cr_box_post", "cr_box_snap", "box_valid");
    public static final List<String> SWAP = List.of("swapback", "swap_valid");
    public static final List<String> EV = List.of("ev_post", "ev_pre", "ev_snapb", "ev_tgt", "ev_leave", "ev_fov",
            "ev_rel", "ev_age", "ev_rack", "ev_lead", "ev_inst", "ev_gapnp", "ev_samect", "ev_valid");
    public static final List<String> WS = List.of("ws_big", "ws_snapb", "ws_tgt", "ws_leave", "ws_fov", "ws_samect",
            "ws_n", "ws_valid");
    public static final List<String> RX = List.of("rx_iqr", "rx_min", "rx_med", "rx_pre", "rx_spiqr", "rx_n",
            "rx_valid");
    public static final List<String> PL = List.of("pl_cv", "pl_min", "pl_gap", "pl_valid");
    public static final List<String> ZERO = LEAD;
    public static final List<String> CHANNELS;
    public static final int C;
    public static final int C2 = GridSpec.C;
    public static final int LEAD0 = C2;
    public static final int ROT_SPIKE = C2 + 3;
    public static final int AC_SPIKE = ROT_SPIKE + 1;
    public static final int PL_SPIKE = ROT_SPIKE + 2;
    public static final int ROT_VALID = ROT_SPIKE + 3;
    public static final int BOX_POST = ROT_SPIKE + 4;
    public static final int BOX_SNAP = ROT_SPIKE + 5;
    public static final int BOX_VALID = ROT_SPIKE + 6;
    public static final int SWAPBACK = ROT_SPIKE + 7;
    public static final int SWAP_VALID = ROT_SPIKE + 8;
    public static final int C4 = SWAP_VALID + 1;
    public static final int EV_POST = C4;
    public static final int EV_PRE = C4 + 1;
    public static final int EV_SNAPB = C4 + 2;
    public static final int EV_TGT = C4 + 3;
    public static final int EV_LEAVE = C4 + 4;
    public static final int EV_FOV = C4 + 5;
    public static final int EV_REL = C4 + 6;
    public static final int EV_AGE = C4 + 7;
    public static final int EV_RACK = C4 + 8;
    public static final int EV_LEAD = C4 + 9;
    public static final int EV_INST = C4 + 10;
    public static final int EV_GAPNP = C4 + 11;
    public static final int EV_SAMECT = C4 + 12;
    public static final int EV_VALID = C4 + 13;
    public static final int WS0 = C4 + 14;
    public static final int WS_BIG = WS0;
    public static final int WS_SNAPB = WS0 + 1;
    public static final int WS_TGT = WS0 + 2;
    public static final int WS_LEAVE = WS0 + 3;
    public static final int WS_FOV = WS0 + 4;
    public static final int WS_SAMECT = WS0 + 5;
    public static final int WS_N = WS0 + 6;
    public static final int WS_VALID = WS0 + 7;
    public static final int RX0 = WS0 + 8;
    public static final int RX_IQR = RX0;
    public static final int RX_MIN = RX0 + 1;
    public static final int RX_MED = RX0 + 2;
    public static final int RX_PRE = RX0 + 3;
    public static final int RX_SPIQR = RX0 + 4;
    public static final int RX_N = RX0 + 5;
    public static final int RX_VALID = RX0 + 6;
    public static final int PL0 = RX0 + 7;
    public static final int PL_CV = PL0;
    public static final int PL_MIN = PL0 + 1;
    public static final int PL_GAP = PL0 + 2;
    public static final int PL_VALID = PL0 + 3;
    public static final int[] EV_COUNTS = {EV_SNAPB, EV_TGT, EV_LEAVE, EV_FOV, EV_INST, EV_SAMECT};

    static {
        List<String> all = new ArrayList<>(GridSpec.CHANNELS);
        all.addAll(LEAD);
        all.addAll(SPIKE);
        all.addAll(BOX);
        all.addAll(SWAP);
        all.addAll(EV);
        all.addAll(WS);
        all.addAll(RX);
        all.addAll(PL);
        CHANNELS = Collections.unmodifiableList(all);
        C = CHANNELS.size();
    }

    private GridSpec6() {
    }
}
