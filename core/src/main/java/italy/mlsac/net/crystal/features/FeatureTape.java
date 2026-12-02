// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.features;

import italy.mlsac.net.crystal.events.Codes;
import italy.mlsac.net.crystal.windows.Signal;

public final class FeatureTape {
    public static final int ACT_CAP = 4096;
    public static final int ROT_CAP = 4096;
    public static final int SPAWN_CAP = 256;
    public static final int POP_CAP = 64;
    public static final int INV_CAP = 128;
    public static final int OBS_CAP = 32;
    public static final int ANCHOR_CAP = 32;
    public static final int PLACE_CAP = 64;
    public static final int RT_CAP = 256;
    public static final int MARK_CAP = 64;
    public static final int CT_SCAN = 32;
    public static final int ROT_SCAN = 64;
    public static final long SPAWN_MATCH_NS = 1_000_000_000L;
    public static final long OBS_MATCH_NS = 5_000_000_000L;
    public static final long POP_MATCH_NS = 10_000_000_000L;
    public static final long INV_TIMEOUT_NS = 2_000_000_000L;
    public static final long RT_TIMEOUT_NS = 2_000_000_000L;
    public static final int RT_SPAN = 5;
    public static final double RT_MIN_IN = 1.0;
    public static final double CURSOR_EPS = 1e-4;
    public static final double CRYSTAL_NEAR = 12.0;
    public static final int SWAP_DET_MAX_CT = 40;
    public static final double PLAYER_HALF_WIDTH = 0.3;
    public static final double PLAYER_HEIGHT = 1.8;

    public static final byte K_OTHER = 0;
    public static final byte K_PLACE = 1;
    public static final byte K_ATTACK = 2;
    public static final byte K_DIG_START = 3;
    public static final byte K_HELD = 4;
    public static final byte K_WCLICK = 5;
    public static final byte K_CLOSE = 6;
    public static final byte K_SWING = 7;
    public static final byte K_INPUT = 8;
    public static final byte K_SWAPF = 9;

    private static final int A_MASK = ACT_CAP - 1;
    private static final int R_MASK = ROT_CAP - 1;

    long actCount;
    final long[] aSeq = new long[ACT_CAP];
    final long[] aNs = new long[ACT_CAP];
    final long[] aCt = new long[ACT_CAP];
    final byte[] aKind = new byte[ACT_CAP];
    final int[] aRole = new int[ACT_CAP];
    final int[] aItem = new int[ACT_CAP];
    final boolean[] aTickValid = new boolean[ACT_CAP];
    final byte[] aCenter = new byte[ACT_CAP];
    final byte[] aOffplane = new byte[ACT_CAP];
    final byte[] aInside = new byte[ACT_CAP];
    final byte[] aPostMove = new byte[ACT_CAP];
    final byte[] aSwapBefore = new byte[ACT_CAP];
    final byte[] aSwapBack = new byte[ACT_CAP];
    final byte[] aTool = new byte[ACT_CAP];
    final byte[] aRepeat = new byte[ACT_CAP];
    final byte[] aWindow0 = new byte[ACT_CAP];
    final int[] aSwings = new int[ACT_CAP];
    final int[] aEntity = new int[ACT_CAP];
    final int[] aState = new int[ACT_CAP];
    final int[] aNear = new int[ACT_CAP];
    final byte[] aFirst = new byte[ACT_CAP];
    final byte[] aBefore = new byte[ACT_CAP];
    final double[] aReactMs = new double[ACT_CAP];
    final double[] aReactCt = new double[ACT_CAP];
    final double[] aEx = new double[ACT_CAP];
    final double[] aEy = new double[ACT_CAP];
    final double[] aEz = new double[ACT_CAP];
    final int[] aBx = new int[ACT_CAP];
    final int[] aBy = new int[ACT_CAP];
    final int[] aBz = new int[ACT_CAP];
    final int[] aFace = new int[ACT_CAP];
    final boolean[] aHasBlock = new boolean[ACT_CAP];
    final boolean[] aCtx = new boolean[ACT_CAP];
    final double[] aAngPost = new double[ACT_CAP];
    final double[] aAngPre = new double[ACT_CAP];
    static final int ANCHOR_ROLES = Signal.ROLE_ANCHOR_PLACE | Signal.ROLE_ANCHOR_CHARGE | Signal.ROLE_ANCHOR_DETONATE;
    final double[] aDistRel = new double[ACT_CAP];
    final byte[] aHidden = new byte[ACT_CAP];
    final byte[] aWall = new byte[ACT_CAP];
    final byte[] aMismatch = new byte[ACT_CAP];
    final double[] aNeedX = new double[ACT_CAP];
    final double[] aNeedY = new double[ACT_CAP];
    final double[] aNeedZ = new double[ACT_CAP];
    final double[] aPostYaw = new double[ACT_CAP];
    final double[] aPostPitch = new double[ACT_CAP];
    final long[] aGen = new long[ACT_CAP];
    final double[] aObsCt = new double[ACT_CAP];
    final double[] aObsMs = new double[ACT_CAP];
    final double[] aObsCycle = new double[ACT_CAP];
    final double[] aRet = new double[ACT_CAP];
    final double[] aP2C = new double[ACT_CAP];
    final double[] aC2D = new double[ACT_CAP];
    final double[] aC2DMs = new double[ACT_CAP];
    final double[] aCycleMs = new double[ACT_CAP];
    final double[] aCycleCt = new double[ACT_CAP];
    final byte[] aWebStand = new byte[ACT_CAP];
    final int[] aCharges = new int[ACT_CAP];
    final double[] aSwapDet = new double[ACT_CAP];
    final int[] aMulti = new int[ACT_CAP];
    final long[] aCell = new long[ACT_CAP];

    long rotCount;
    final long[] rSeq = new long[ROT_CAP];
    final long[] rCt = new long[ROT_CAP];
    final double[] rYaw = new double[ROT_CAP];
    final double[] rPitch = new double[ROT_CAP];
    final long[] rGen = new long[ROT_CAP];
    final double[] rDyaw = new double[ROT_CAP];
    final double[] rDpitch = new double[ROT_CAP];
    final boolean[] rTickValid = new boolean[ROT_CAP];
    final boolean[] rLegacy = new boolean[ROT_CAP];

    private final int[] spId = new int[SPAWN_CAP];
    private final long[] spSeq = new long[SPAWN_CAP];
    private final long[] spTxn = new long[SPAWN_CAP];
    private final long[] spPongNs = new long[SPAWN_CAP];
    private final long[] spPongCt = new long[SPAWN_CAP];
    private final double[] spX = new double[SPAWN_CAP];
    private final double[] spY = new double[SPAWN_CAP];
    private final double[] spZ = new double[SPAWN_CAP];
    private final boolean[] spUsed = new boolean[SPAWN_CAP];
    private final boolean[] spAlive = new boolean[SPAWN_CAP];
    private final boolean[] spAttacked = new boolean[SPAWN_CAP];
    private final long[] spPlace = new long[SPAWN_CAP];

    long popCount;
    final long[] pSeq = new long[POP_CAP];
    final long[] pNs = new long[POP_CAP];
    final long[] pTxn = new long[POP_CAP];
    final long[] pPongNs = new long[POP_CAP];
    final long[] pPongCt = new long[POP_CAP];
    final boolean[] pDone = new boolean[POP_CAP];
    final double[] pReactMs = new double[POP_CAP];
    final double[] pReactCt = new double[POP_CAP];
    final byte[] pBefore = new byte[POP_CAP];

    long invCount;
    final long[] iStartSeq = new long[INV_CAP];
    final long[] iStartNs = new long[INV_CAP];
    final long[] iEndNs = new long[INV_CAP];
    final boolean[] iClosed = new boolean[INV_CAP];
    final double[] iRotMax = new double[INV_CAP];
    final long[] iInputs = new long[INV_CAP];
    final long[] iMoving = new long[INV_CAP];
    final long[] iActions = new long[INV_CAP];
    final double[] iClickMin = new double[INV_CAP];
    final long[] iLastClickNs = new long[INV_CAP];
    final boolean[] iExpired = new boolean[INV_CAP];
    private boolean invOpen;

    private long obsCount;
    private final long[] oCell = new long[OBS_CAP];
    private final long[] oNs = new long[OBS_CAP];
    private final long[] oCt = new long[OBS_CAP];

    private final long[] anKey = new long[ANCHOR_CAP];
    private final boolean[] anUsed = new boolean[ANCHOR_CAP];
    private final long[] anSeq = new long[ANCHOR_CAP];
    private final long[] anPlaceNs = new long[ANCHOR_CAP];
    private final long[] anPlaceCt = new long[ANCHOR_CAP];
    private final long[] anChargeNs = new long[ANCHOR_CAP];
    private final long[] anChargeCt = new long[ANCHOR_CAP];
    private final long[] anUseCt = new long[ANCHOR_CAP];
    private final int[] anUses = new int[ANCHOR_CAP];
    private final int[] anChargesDone = new int[ANCHOR_CAP];

    private long placeCount;
    private final long[] plCell = new long[PLACE_CAP];
    private final long[] plNs = new long[PLACE_CAP];
    private final long[] plIdx = new long[PLACE_CAP];
    private final boolean[] plOpen = new boolean[PLACE_CAP];

    private long rtHead;
    private long rtTail;
    private final long[] rtIdx = new long[RT_CAP];

    long markCount;
    final long[] mSeq = new long[MARK_CAP];
    final long[] mNs = new long[MARK_CAP];
    long teleCount;
    final long[] tSeq = new long[MARK_CAP];
    final boolean[] tHard = new boolean[MARK_CAP];
    boolean autoStart;

    private long gen;
    private long prevCt = Long.MIN_VALUE;
    long ctChangeSeq = Long.MIN_VALUE;
    private long lastMoveCt = Long.MIN_VALUE;
    private boolean lastMoveLegacy;
    private boolean hasMove;
    private long lastHeldCt = Long.MIN_VALUE;
    private int lastHeldItem = -1;
    private boolean hasRotPrev;
    private double prevYaw;
    private double prevPitch;
    private long prevRotGen = -1;
    private boolean hasSelf;
    private double sx;
    private double sy;
    private double sz;
    boolean legacySeen;
    long signals;
    long rtDropped;

    public long signals() {
        return signals;
    }

    public void accept(Signal s) {
        signals++;
        long ct = s.ct();
        if (prevCt != Long.MIN_VALUE && ct != prevCt) {
            ctChangeSeq = s.seq;
        }
        prevCt = ct;
        finishReturns(ct, s.elapsedNs);
        if (s.legacy) {
            legacySeen = true;
        }
        switch (s.type) {
            case ACTION -> action(s);
            case MOVE -> move(s);
            case PING -> ping(s);
            case PONG -> pong(s);
            case SPAWN -> spawn(s);
            case DESTROY -> destroy(s);
            case POP -> pop(s);
            case CONTEXT -> context(s);
            case SELF -> self(s);
            case MARKER -> marker(s);
            default -> {
            }
        }
    }

    private static int slot(long i) {
        return (int) (i & A_MASK);
    }

    private static long key(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFFL);
    }

    private static int[] faceNormal(int face) {
        return switch (face) {
            case 0 -> N_DOWN;
            case 1 -> N_UP;
            case 2 -> N_NORTH;
            case 3 -> N_SOUTH;
            case 4 -> N_WEST;
            case 5 -> N_EAST;
            default -> null;
        };
    }

    private static final int[] N_DOWN = {0, -1, 0};
    private static final int[] N_UP = {0, 1, 0};
    private static final int[] N_NORTH = {0, 0, -1};
    private static final int[] N_SOUTH = {0, 0, 1};
    private static final int[] N_WEST = {-1, 0, 0};
    private static final int[] N_EAST = {1, 0, 0};

    static byte kindOf(Signal s) {
        switch (s.kind) {
            case "place":
                return K_PLACE;
            case "interact":
                return s.action.equals("attack") ? K_ATTACK : K_OTHER;
            case "dig":
                if (s.action.equals("start_digging")) {
                    return K_DIG_START;
                }
                return s.action.equals("swap_item_with_offhand") ? K_SWAPF : K_OTHER;
            case "held_slot":
                return K_HELD;
            case "window_click":
                return K_WCLICK;
            case "close_window":
                return K_CLOSE;
            case "swing":
                return K_SWING;
            case "input":
                return K_INPUT;
            default:
                return K_OTHER;
        }
    }

    static boolean keyAction(byte kind) {
        return kind == K_PLACE || kind == K_ATTACK || kind == K_DIG_START;
    }

    private static byte cursorCenter(Signal s) {
        if (!Double.isFinite(s.cursorX) || !Double.isFinite(s.cursorY) || !Double.isFinite(s.cursorZ)) {
            return -1;
        }
        double a;
        double b;
        switch (s.face) {
            case 0, 1 -> {
                a = s.cursorX;
                b = s.cursorZ;
            }
            case 2, 3 -> {
                a = s.cursorX;
                b = s.cursorY;
            }
            case 4, 5 -> {
                a = s.cursorY;
                b = s.cursorZ;
            }
            default -> {
                return -1;
            }
        }
        return (byte) (Math.abs(a - 0.5) <= CURSOR_EPS && Math.abs(b - 0.5) <= CURSOR_EPS ? 1 : 0);
    }

    private static byte cursorOffplane(Signal s) {
        if (!Double.isFinite(s.cursorX) || !Double.isFinite(s.cursorY) || !Double.isFinite(s.cursorZ)) {
            return -1;
        }
        double c;
        double expect;
        switch (s.face) {
            case 0 -> {
                c = s.cursorY;
                expect = 0.0;
            }
            case 1 -> {
                c = s.cursorY;
                expect = 1.0;
            }
            case 2 -> {
                c = s.cursorZ;
                expect = 0.0;
            }
            case 3 -> {
                c = s.cursorZ;
                expect = 1.0;
            }
            case 4 -> {
                c = s.cursorX;
                expect = 0.0;
            }
            case 5 -> {
                c = s.cursorX;
                expect = 1.0;
            }
            default -> {
                return -1;
            }
        }
        return (byte) (Math.abs(c - expect) > CURSOR_EPS ? 1 : 0);
    }

    public static boolean changedPutsTotemInOffhand(String changed) {
        int i = 0;
        int n = changed.length();
        while (i < n) {
            int end = changed.indexOf(';', i);
            if (end < 0) {
                end = n;
            }
            int c1 = changed.indexOf(':', i);
            if (c1 >= 0 && c1 < end) {
                int c2 = changed.indexOf(':', c1 + 1);
                if (c2 < 0 || c2 > end) {
                    c2 = end;
                }
                if (c1 - i == 2 && changed.startsWith("45", i) && c2 - c1 - 1 == 16
                        && changed.regionMatches(c1 + 1, "totem_of_undying", 0, 16)) {
                    return true;
                }
            }
            i = end + 1;
        }
        return false;
    }

    private void action(Signal s) {
        byte kind = kindOf(s);
        if (kind == K_INPUT || kind == K_OTHER) {
            inventory(s, kind);
            return;
        }
        long idx = actCount++;
        int a = slot(idx);
        long ct = s.ct();
        aSeq[a] = s.seq;
        aNs[a] = s.elapsedNs;
        aCt[a] = ct;
        aKind[a] = kind;
        aRole[a] = s.role;
        aItem[a] = s.itemClass;
        aTickValid[a] = s.clientTick >= 0;
        aCenter[a] = kind == K_PLACE ? cursorCenter(s) : -1;
        aOffplane[a] = kind == K_PLACE ? cursorOffplane(s) : -1;
        aInside[a] = (byte) (kind == K_PLACE && s.insideBlock >= 0 ? s.insideBlock : -1);
        aPostMove[a] = (byte) (s.clientTick >= 0 && hasMove && !lastMoveLegacy ? (lastMoveCt == ct ? 1 : 0) : -1);
        aSwapBefore[a] = (byte) (lastHeldCt == ct ? 1 : 0);
        aSwapBack[a] = 0;
        aTool[a] = (byte) (kind == K_DIG_START ? (lastHeldCt == ct && (lastHeldItem == Codes.ITEM_PICKAXE
                || lastHeldItem == Codes.ITEM_SHOVEL || lastHeldItem == Codes.ITEM_AXE) ? 1 : 0) : -1);
        aRepeat[a] = (byte) (kind == K_HELD ? (s.prevSlot >= 0 && s.slot >= 0 ? (s.slot == s.prevSlot ? 1 : 0) : -1)
                : -1);
        aWindow0[a] = (byte) (s.window == 0 ? 1 : 0);
        aSwings[a] = 0;
        aEntity[a] = s.entityId;
        aState[a] = s.entityState;
        aNear[a] = 0;
        aFirst[a] = 0;
        aBefore[a] = -1;
        aReactMs[a] = Double.NaN;
        aReactCt[a] = Double.NaN;
        aEx[a] = s.entityX;
        aEy[a] = s.entityY;
        aEz[a] = s.entityZ;
        aHasBlock[a] = s.hasBlock;
        aBx[a] = s.bx;
        aBy[a] = s.by;
        aBz[a] = s.bz;
        aFace[a] = s.face;
        aCtx[a] = false;
        aAngPost[a] = Double.NaN;
        aAngPre[a] = Double.NaN;
        aDistRel[a] = Double.NaN;
        aHidden[a] = -1;
        aWall[a] = -1;
        aMismatch[a] = -1;
        aNeedX[a] = Double.NaN;
        aNeedY[a] = Double.NaN;
        aNeedZ[a] = Double.NaN;
        aPostYaw[a] = Double.NaN;
        aPostPitch[a] = Double.NaN;
        aGen[a] = gen;
        aObsCt[a] = Double.NaN;
        aObsMs[a] = Double.NaN;
        aObsCycle[a] = Double.NaN;
        aRet[a] = Double.NaN;
        aP2C[a] = Double.NaN;
        aC2D[a] = Double.NaN;
        aC2DMs[a] = Double.NaN;
        aCycleMs[a] = Double.NaN;
        aCycleCt[a] = Double.NaN;
        aWebStand[a] = 0;
        aCharges[a] = s.anchorCharges;
        aSwapDet[a] = Double.NaN;
        aMulti[a] = 0;
        aCell[a] = s.anchorCell;

        if (kind == K_HELD) {
            long stop = Math.max(Math.max(0, actCount - ACT_CAP), idx - CT_SCAN);
            for (long j = idx - 1; j >= stop; j--) {
                int b = slot(j);
                if (aCt[b] != ct) {
                    break;
                }
                if (keyAction(aKind[b])) {
                    aSwapBack[b] = 1;
                }
            }
            lastHeldCt = ct;
            lastHeldItem = s.itemClass;
        } else if (kind == K_SWING) {
            long stop = Math.max(Math.max(0, actCount - ACT_CAP), idx - CT_SCAN);
            for (long j = idx - 1; j >= stop; j--) {
                int b = slot(j);
                if (aCt[b] != ct) {
                    break;
                }
                if (aKind[b] == K_PLACE || aKind[b] == K_ATTACK) {
                    aSwings[b]++;
                    break;
                }
            }
        }

        if ((s.role & Signal.ROLE_CRYSTAL_ATTACK) != 0) {
            crystalAttack(s, a);
        }
        if ((s.role & Signal.ROLE_CRYSTAL_PLACE) != 0) {
            crystalPlace(s, a, idx);
        }
        if (kind == K_PLACE && s.itemClass == Codes.ITEM_OBSIDIAN && s.hasBlock
                && (s.role & (Signal.ROLE_ANCHOR_CHARGE | Signal.ROLE_ANCHOR_DETONATE)) == 0) {
            int[] n = faceNormal(s.face);
            if (n != null) {
                int o = (int) (obsCount++ % OBS_CAP);
                oCell[o] = key(s.bx + n[0], s.by + n[1], s.bz + n[2]);
                oNs[o] = s.elapsedNs;
                oCt[o] = ct;
            }
        }
        if ((s.role & (Signal.ROLE_ANCHOR_PLACE | Signal.ROLE_ANCHOR_CHARGE | Signal.ROLE_ANCHOR_DETONATE)) != 0) {
            anchor(s, a);
        }
        inventory(s, kind);
        reequip(s, kind);
        if (keyAction(kind)) {
            if (rtTail - rtHead >= RT_CAP) {
                rtHead++;
                rtDropped++;
            }
            rtIdx[(int) (rtTail++ % RT_CAP)] = idx;
        }
    }

    private int findSpawn(int id) {
        for (int i = 0; i < SPAWN_CAP; i++) {
            if (spUsed[i] && spId[i] == id) {
                return i;
            }
        }
        return -1;
    }

    private void crystalAttack(Signal s, int a) {
        int sp = findSpawn(s.entityId);
        int near = 0;
        if (hasSelf) {
            for (int i = 0; i < SPAWN_CAP; i++) {
                if (spUsed[i] && spAlive[i]) {
                    double dx = spX[i] - sx;
                    double dy = spY[i] - sy;
                    double dz = spZ[i] - sz;
                    if (Math.sqrt(dx * dx + dy * dy + dz * dz) <= CRYSTAL_NEAR) {
                        near++;
                    }
                }
            }
        }
        aNear[a] = Math.max(1, near);
        if (sp < 0) {
            return;
        }
        if (spAttacked[sp]) {
            return;
        }
        spAttacked[sp] = true;
        aFirst[a] = 1;
        boolean before = spTxn[sp] < 0 || s.ackTxn < spTxn[sp];
        aBefore[a] = (byte) (before ? 1 : 0);
        if (!before && spPongNs[sp] >= 0) {
            aReactMs[a] = (s.elapsedNs - spPongNs[sp]) / 1e6;
            if (s.clientTick >= 0 && spPongCt[sp] >= 0) {
                aReactCt[a] = s.clientTick - spPongCt[sp];
            }
        }
        long place = spPlace[sp];
        if (place >= 0 && place >= actCount - ACT_CAP) {
            int p = slot(place);
            if (Double.isFinite(aObsMs[p]) && Double.isFinite(aReactMs[a])) {
                aObsCycle[p] = aObsMs[p] + aReactMs[a];
            }
        }
    }

    private void crystalPlace(Signal s, int a, long idx) {
        if (!s.hasBlock) {
            return;
        }
        long clicked = key(s.bx, s.by, s.bz);
        long bestNs = Long.MIN_VALUE;
        long bestCt = 0;
        long lo = Math.max(0, obsCount - OBS_CAP);
        for (long j = obsCount - 1; j >= lo; j--) {
            int o = (int) (j % OBS_CAP);
            if (oCell[o] == clicked && s.elapsedNs - oNs[o] <= OBS_MATCH_NS) {
                bestNs = oNs[o];
                bestCt = oCt[o];
                break;
            }
        }
        if (bestNs != Long.MIN_VALUE) {
            aObsMs[a] = (s.elapsedNs - bestNs) / 1e6;
            if (s.clientTick >= 0) {
                aObsCt[a] = s.ct() - bestCt;
            }
        }
        int p = (int) (placeCount++ % PLACE_CAP);
        plCell[p] = key(s.bx, s.by + 1, s.bz);
        plNs[p] = s.elapsedNs;
        plIdx[p] = idx;
        plOpen[p] = true;
    }

    private void spawn(Signal s) {
        int free = -1;
        long oldest = Long.MAX_VALUE;
        int oldestSlot = 0;
        for (int i = 0; i < SPAWN_CAP; i++) {
            if (spUsed[i] && spId[i] == s.entityId) {
                free = i;
                break;
            }
            if (!spUsed[i]) {
                if (free < 0) {
                    free = i;
                }
            } else if (spSeq[i] < oldest) {
                oldest = spSeq[i];
                oldestSlot = i;
            }
        }
        int i = free >= 0 ? free : oldestSlot;
        spUsed[i] = true;
        spId[i] = s.entityId;
        spSeq[i] = s.seq;
        spTxn[i] = -1;
        spPongNs[i] = -1;
        spPongCt[i] = -1;
        spX[i] = s.x;
        spY[i] = s.y;
        spZ[i] = s.z;
        spAlive[i] = true;
        spAttacked[i] = false;
        spPlace[i] = -1;
        if (Double.isFinite(s.x) && Double.isFinite(s.y) && Double.isFinite(s.z)) {
            long cell = key((int) Math.floor(s.x), (int) Math.floor(s.y), (int) Math.floor(s.z));
            long lo = Math.max(0, placeCount - PLACE_CAP);
            for (long j = lo; j < placeCount; j++) {
                int p = (int) (j % PLACE_CAP);
                if (plOpen[p] && plCell[p] == cell && s.elapsedNs - plNs[p] <= SPAWN_MATCH_NS) {
                    plOpen[p] = false;
                    spPlace[i] = plIdx[p];
                    break;
                }
            }
        }
    }

    private void destroy(Signal s) {
        int i = findSpawn(s.entityId);
        if (i >= 0) {
            spAlive[i] = false;
        }
    }

    private void ping(Signal s) {
        for (int i = 0; i < SPAWN_CAP; i++) {
            if (spUsed[i] && spTxn[i] < 0) {
                spTxn[i] = s.txn;
            }
        }
        long lo = Math.max(0, popCount - POP_CAP);
        for (long j = lo; j < popCount; j++) {
            int p = (int) (j % POP_CAP);
            if (pTxn[p] < 0) {
                pTxn[p] = s.txn;
            }
        }
    }

    private void pong(Signal s) {
        for (int i = 0; i < SPAWN_CAP; i++) {
            if (spUsed[i] && spTxn[i] >= 0 && spTxn[i] <= s.txn && spPongNs[i] < 0) {
                spPongNs[i] = s.elapsedNs;
                spPongCt[i] = s.clientTick;
            }
        }
        long lo = Math.max(0, popCount - POP_CAP);
        for (long j = lo; j < popCount; j++) {
            int p = (int) (j % POP_CAP);
            if (pTxn[p] >= 0 && pTxn[p] <= s.txn && pPongNs[p] < 0) {
                pPongNs[p] = s.elapsedNs;
                pPongCt[p] = s.clientTick;
            }
        }
    }

    private void pop(Signal s) {
        int p = (int) (popCount++ % POP_CAP);
        pSeq[p] = s.seq;
        pNs[p] = s.elapsedNs;
        pTxn[p] = -1;
        pPongNs[p] = -1;
        pPongCt[p] = -1;
        pDone[p] = false;
        pReactMs[p] = Double.NaN;
        pReactCt[p] = Double.NaN;
        pBefore[p] = -1;
    }

    private void reequip(Signal s, byte kind) {
        boolean re = (kind == K_SWAPF && s.mainClass == Codes.ITEM_TOTEM)
                || (kind == K_WCLICK && s.window == 0 && ((s.mode.equals("swap") && s.button == 40
                        && s.itemClass == Codes.ITEM_TOTEM) || changedPutsTotemInOffhand(s.changed)));
        if (!re || popCount == 0) {
            return;
        }
        int p = (int) ((popCount - 1) % POP_CAP);
        if (pDone[p] || s.elapsedNs - pNs[p] > POP_MATCH_NS) {
            return;
        }
        pDone[p] = true;
        boolean before = pTxn[p] < 0 || s.ackTxn < pTxn[p];
        pBefore[p] = (byte) (before ? 1 : 0);
        if (!before && pPongNs[p] >= 0) {
            pReactMs[p] = (s.elapsedNs - pPongNs[p]) / 1e6;
            if (s.clientTick >= 0 && pPongCt[p] >= 0) {
                pReactCt[p] = s.clientTick - pPongCt[p];
            }
        }
    }

    private void expireInventory(long ns) {
        if (invOpen) {
            int i = (int) ((invCount - 1) % INV_CAP);
            if (ns - iLastClickNs[i] > INV_TIMEOUT_NS) {
                invOpen = false;
                iExpired[i] = true;
            }
        }
    }

    private void inventory(Signal s, byte kind) {
        expireInventory(s.elapsedNs);
        if (kind == K_WCLICK && s.window == 0) {
            if (!invOpen) {
                int i = (int) (invCount++ % INV_CAP);
                iStartSeq[i] = s.seq;
                iStartNs[i] = s.elapsedNs;
                iEndNs[i] = -1;
                iClosed[i] = false;
                iRotMax[i] = 0.0;
                iInputs[i] = 0;
                iMoving[i] = 0;
                iActions[i] = 0;
                iClickMin[i] = Double.NaN;
                iLastClickNs[i] = s.elapsedNs;
                iExpired[i] = false;
                invOpen = true;
                return;
            }
            int i = (int) ((invCount - 1) % INV_CAP);
            double gap = (s.elapsedNs - iLastClickNs[i]) / 1e6;
            if (!(gap >= iClickMin[i])) {
                iClickMin[i] = gap;
            }
            iLastClickNs[i] = s.elapsedNs;
            return;
        }
        if (!invOpen) {
            return;
        }
        int i = (int) ((invCount - 1) % INV_CAP);
        if (kind == K_CLOSE && s.window == 0) {
            iEndNs[i] = s.elapsedNs;
            iClosed[i] = true;
            invOpen = false;
        } else if (kind == K_INPUT) {
            iInputs[i]++;
            if (s.inputFlags > 0 && (s.inputFlags & 15) != 0) {
                iMoving[i]++;
            }
        } else if (kind == K_ATTACK || kind == K_PLACE || kind == K_DIG_START || kind == K_SWING) {
            iActions[i]++;
        }
    }

    private int anchorSlot(long cell, boolean create, long seq) {
        int free = -1;
        long oldest = Long.MAX_VALUE;
        int oldestSlot = 0;
        for (int i = 0; i < ANCHOR_CAP; i++) {
            if (anUsed[i] && anKey[i] == cell) {
                return i;
            }
            if (!anUsed[i]) {
                if (free < 0) {
                    free = i;
                }
            } else if (anSeq[i] < oldest) {
                oldest = anSeq[i];
                oldestSlot = i;
            }
        }
        if (!create) {
            return -1;
        }
        int i = free >= 0 ? free : oldestSlot;
        anUsed[i] = true;
        anKey[i] = cell;
        anSeq[i] = seq;
        anPlaceNs[i] = -1;
        anPlaceCt[i] = Long.MIN_VALUE;
        anChargeNs[i] = -1;
        anChargeCt[i] = Long.MIN_VALUE;
        anUseCt[i] = Long.MIN_VALUE;
        anUses[i] = 0;
        anChargesDone[i] = 0;
        return i;
    }

    private void anchor(Signal s, int a) {
        long ct = s.ct();
        boolean place = (s.role & Signal.ROLE_ANCHOR_PLACE) != 0;
        boolean charge = (s.role & Signal.ROLE_ANCHOR_CHARGE) != 0;
        int c = anchorSlot(s.anchorCell, true, s.seq);
        if (place) {
            anSeq[c] = s.seq;
            anPlaceNs[c] = s.elapsedNs;
            anPlaceCt[c] = s.clientTick >= 0 ? ct : Long.MIN_VALUE;
            anChargeNs[c] = -1;
            anChargeCt[c] = Long.MIN_VALUE;
            anChargesDone[c] = 0;
        }
        if (anUseCt[c] == ct) {
            anUses[c]++;
        } else {
            anUseCt[c] = ct;
            anUses[c] = 1;
        }
        aMulti[a] = anUses[c];
        if (charge) {
            if (anChargesDone[c] == 0 && anPlaceCt[c] != Long.MIN_VALUE && s.clientTick >= 0) {
                aP2C[a] = ct - anPlaceCt[c];
            }
            anChargesDone[c]++;
            anChargeNs[c] = s.elapsedNs;
            anChargeCt[c] = s.clientTick >= 0 ? ct : Long.MIN_VALUE;
        } else if (!place) {
            if (anChargeCt[c] != Long.MIN_VALUE && s.clientTick >= 0) {
                aC2D[a] = ct - anChargeCt[c];
            }
            if (anChargeNs[c] >= 0) {
                aC2DMs[a] = (s.elapsedNs - anChargeNs[c]) / 1e6;
            }
            if (anPlaceNs[c] >= 0) {
                aCycleMs[a] = (s.elapsedNs - anPlaceNs[c]) / 1e6;
            }
            if (anPlaceCt[c] != Long.MIN_VALUE && s.clientTick >= 0) {
                aCycleCt[a] = ct - anPlaceCt[c];
            }
            if (lastHeldCt != Long.MIN_VALUE && lastHeldItem != Codes.ITEM_GLOWSTONE && s.clientTick >= 0
                    && ct - lastHeldCt >= 0 && ct - lastHeldCt <= SWAP_DET_MAX_CT) {
                aSwapDet[a] = ct - lastHeldCt;
            }
            anUsed[c] = false;
        }
    }

    private void move(Signal s) {
        hasMove = true;
        lastMoveCt = s.ct();
        lastMoveLegacy = s.legacy;
        if (!s.hasRot) {
            return;
        }
        double dyaw = Double.NaN;
        double dpitch = Double.NaN;
        if (hasRotPrev && prevRotGen == gen) {
            dyaw = s.yaw - prevYaw;
            dpitch = s.pitch - prevPitch;
        }
        long idx = rotCount++;
        int r = (int) (idx & R_MASK);
        rSeq[r] = s.seq;
        rCt[r] = s.ct();
        rYaw[r] = s.yaw;
        rPitch[r] = s.pitch;
        rGen[r] = gen;
        rDyaw[r] = dyaw;
        rDpitch[r] = dpitch;
        rTickValid[r] = s.clientTick >= 0;
        rLegacy[r] = s.legacy;
        expireInventory(s.elapsedNs);
        if (invOpen && Double.isFinite(dyaw)) {
            int i = (int) ((invCount - 1) % INV_CAP);
            double d = Math.abs(dyaw) + Math.abs(dpitch);
            if (d > iRotMax[i]) {
                iRotMax[i] = d;
            }
        }
        hasRotPrev = true;
        prevYaw = s.yaw;
        prevPitch = s.pitch;
        prevRotGen = gen;
    }

    private long rotAt(long ct, long g) {
        long lo = Math.max(0, rotCount - ROT_CAP);
        long stop = Math.max(lo, rotCount - ROT_SCAN);
        for (long j = rotCount - 1; j >= stop; j--) {
            int r = (int) (j & R_MASK);
            if (rGen[r] != g) {
                return -1;
            }
            if (rCt[r] <= ct) {
                return j;
            }
        }
        return -1;
    }

    private void finishReturns(long ct, long ns) {
        while (rtHead < rtTail) {
            long idx = rtIdx[(int) (rtHead % RT_CAP)];
            if (idx < actCount - ACT_CAP) {
                rtHead++;
                continue;
            }
            int a = slot(idx);
            long c = aCt[a];
            boolean timeout = ns - aNs[a] > RT_TIMEOUT_NS;
            if (ct < c + RT_SPAN + 1 && !timeout) {
                return;
            }
            rtHead++;
            if (timeout && ct < c + RT_SPAN + 1) {
                continue;
            }
            long g = aGen[a];
            if (g != gen) {
                continue;
            }
            long r2 = rotAt(c + RT_SPAN, g);
            long r1 = rotAt(c, g);
            long r0 = rotAt(c - RT_SPAN, g);
            if (r0 < 0 || r1 < 0 || r2 < 0) {
                continue;
            }
            int i0 = (int) (r0 & R_MASK);
            int i1 = (int) (r1 & R_MASK);
            int i2 = (int) (r2 & R_MASK);
            double inY = rYaw[i1] - rYaw[i0];
            double inP = rPitch[i1] - rPitch[i0];
            double outY = rYaw[i2] - rYaw[i1];
            double outP = rPitch[i2] - rPitch[i1];
            double norm = inY * inY + inP * inP;
            if (Math.sqrt(norm) < RT_MIN_IN) {
                continue;
            }
            double v = -(inY * outY + inP * outP) / norm;
            aRet[a] = Math.max(-1.0, Math.min(2.0, v));
        }
    }

    private long findAct(long seq) {
        long lo = Math.max(0, actCount - ACT_CAP);
        long hi = actCount - 1;
        while (lo <= hi) {
            long mid = (lo + hi) >>> 1;
            long v = aSeq[slot(mid)];
            if (v == seq) {
                return mid;
            }
            if (v < seq) {
                lo = mid + 1;
            } else {
                hi = mid - 1;
            }
        }
        return -1;
    }

    private void context(Signal s) {
        long idx = findAct(s.refSeq);
        if (idx < 0) {
            return;
        }
        int a = slot(idx);
        aCtx[a] = true;
        boolean eye = Double.isFinite(s.eyeX) && Double.isFinite(s.eyeY) && Double.isFinite(s.eyeZ);
        boolean post = s.postSource > 0 && Double.isFinite(s.yawPost) && Double.isFinite(s.pitchPost);
        boolean pre = Double.isFinite(s.yawPre) && Double.isFinite(s.pitchPre);
        aWall[a] = (byte) (s.throughWall == 0 || s.throughWall == 1 ? s.throughWall : -1);
        aHidden[a] = (byte) (s.faceVisible == 0 ? 1 : s.faceVisible == 1 ? 0 : -1);
        aMismatch[a] = (byte) (post && (s.postHit == 0 || s.postHit == 1) ? 1 - s.postHit : -1);
        aWebStand[a] = (byte) (webStand(a, s) ? 1 : 0);
        if (post) {
            aPostYaw[a] = s.yawPost;
            aPostPitch[a] = s.pitchPost;
        }
        byte kind = aKind[a];
        boolean target = Double.isFinite(s.targetX) && Double.isFinite(s.targetY) && Double.isFinite(s.targetZ);
        if (kind == K_ATTACK && (aRole[a] & Signal.ROLE_CRYSTAL_ATTACK) != 0) {
            double x = aEx[a];
            double y = aEy[a];
            double z = aEz[a];
            if (eye && Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)) {
                if (post) {
                    aAngPost[a] = Geo.boxAngle(s.yawPost, s.pitchPost, s.eyeX, s.eyeY, s.eyeZ, x - 1, y, z - 1,
                            x + 1, y + 2, z + 1);
                }
                if (pre) {
                    aAngPre[a] = Geo.boxAngle(s.yawPre, s.pitchPre, s.eyeX, s.eyeY, s.eyeZ, x - 1, y, z - 1,
                            x + 1, y + 2, z + 1);
                }
                if (Double.isFinite(s.reachEntity) && s.reachEntity > 0) {
                    aDistRel[a] = Geo.boxDistance(s.eyeX, s.eyeY, s.eyeZ, x - 1, y, z - 1, x + 1, y + 2, z + 1)
                            / s.reachEntity;
                }
            }
            return;
        }
        if (kind == K_PLACE || kind == K_DIG_START) {
            if (Double.isFinite(s.targetDist) && Double.isFinite(s.reachBlock) && s.reachBlock > 0) {
                aDistRel[a] = s.targetDist / s.reachBlock;
            }
            if (eye && target) {
                double dx = s.targetX - s.eyeX;
                double dy = s.targetY - s.eyeY;
                double dz = s.targetZ - s.eyeZ;
                double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (len > 0) {
                    aNeedX[a] = dx / len;
                    aNeedY[a] = dy / len;
                    aNeedZ[a] = dz / len;
                }
                if (post) {
                    aAngPost[a] = anchorAngle(a, s.yawPost, s.pitchPost, s);
                }
                if (pre && (aRole[a] & ANCHOR_ROLES) != 0) {
                    aAngPre[a] = anchorAngle(a, s.yawPre, s.pitchPre, s);
                }
            }
        }
    }

    private boolean webStand(int a, Signal s) {
        if (aKind[a] != K_PLACE || !aHasBlock[a] || s.blockClass != Codes.BLOCK_COBWEB) {
            return false;
        }
        double eh = Double.isFinite(s.eyeHeight) && s.eyeHeight > 0 ? s.eyeHeight : 1.62;
        double fx = s.eyeX;
        double fy = s.eyeY - eh;
        double fz = s.eyeZ;
        if (!Double.isFinite(fx) || !Double.isFinite(fy) || !Double.isFinite(fz)) {
            return false;
        }
        int x = aBx[a];
        int y = aBy[a];
        int z = aBz[a];
        return fx + PLAYER_HALF_WIDTH > x && fx - PLAYER_HALF_WIDTH < x + 1 && fz + PLAYER_HALF_WIDTH > z
                && fz - PLAYER_HALF_WIDTH < z + 1 && fy + PLAYER_HEIGHT > y && fy < y + 1;
    }

    private void self(Signal s) {
        if (Double.isFinite(s.x) && Double.isFinite(s.y) && Double.isFinite(s.z)) {
            hasSelf = true;
            sx = s.x;
            sy = s.y;
            sz = s.z;
        }
    }

    private void marker(Signal s) {
        if (s.kind.equals("system") && s.text.startsWith("session_start ")) {
            autoStart = FlareFeatures.AUTO_STARTS.contains(s.text);
        }
        if (s.kind.equals("operator")) {
            int m = (int) (markCount++ % MARK_CAP);
            mSeq[m] = s.seq;
            mNs[m] = s.elapsedNs;
        }
        if ((s.role & Signal.ROLE_TELEPORT) != 0) {
            gen++;
            int t = (int) (teleCount++ % MARK_CAP);
            tSeq[t] = s.seq;
            tHard[t] = !FlareFeatures.SOFT_TELEPORTS.contains(s.text);
            if (invOpen) {
                invOpen = false;
            }
        }
    }

    long firstAct(long seq) {
        long lo = Math.max(0, actCount - ACT_CAP);
        long hi = actCount;
        while (lo < hi) {
            long mid = (lo + hi) >>> 1;
            if (aSeq[slot(mid)] < seq) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    long firstRot(long seq) {
        long lo = Math.max(0, rotCount - ROT_CAP);
        long hi = rotCount;
        while (lo < hi) {
            long mid = (lo + hi) >>> 1;
            if (rSeq[(int) (mid & R_MASK)] < seq) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    boolean actClipped(long seq) {
        return actCount > ACT_CAP && aSeq[slot(actCount - ACT_CAP)] > seq;
    }

    static int actSlot(long i) {
        return slot(i);
    }

    static int rotSlot(long i) {
        return (int) (i & R_MASK);
    }

    long markerAtOrBefore(long seq) {
        long lo = Math.max(0, markCount - MARK_CAP);
        for (long j = markCount - 1; j >= lo; j--) {
            int m = (int) (j % MARK_CAP);
            if (mSeq[m] <= seq) {
                return j;
            }
        }
        return -1;
    }

    boolean teleportIn(long from, long to, boolean hardOnly) {
        long lo = Math.max(0, teleCount - MARK_CAP);
        for (long j = teleCount - 1; j >= lo; j--) {
            int m = (int) (j % MARK_CAP);
            long t = tSeq[m];
            if (t >= from && t <= to && (!hardOnly || tHard[m])) {
                return true;
            }
            if (t < from) {
                return false;
            }
        }
        return false;
    }

    public long actions() {
        return actCount;
    }

    public long rotations() {
        return rotCount;
    }

    private double anchorAngle(int a, double yaw, double pitch, Signal s) {
        if ((aRole[a] & Signal.ROLE_ANCHOR_DETONATE) != 0 && aHasBlock[a]) {
            return Geo.boxAngle(yaw, pitch, s.eyeX, s.eyeY, s.eyeZ, aBx[a], aBy[a], aBz[a], aBx[a] + 1, aBy[a] + 1,
                    aBz[a] + 1);
        }
        return Geo.lookAngle(yaw, pitch, s.eyeX, s.eyeY, s.eyeZ, s.targetX, s.targetY, s.targetZ);
    }
}
