// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.grid;

import java.util.ArrayDeque;
import java.util.Arrays;

final class GridSix {

    private static final int T = 256;
    private static final int C = GridSpec6.C;
    private static final long BIG = Long.MAX_VALUE;
    private static final long NONE = Long.MIN_VALUE;
    private static final double SPIKE_DEG = 15.0;
    private static final double RET_FRAC = 0.5;
    private static final int MAX_WALK = 4;
    private static final int MAX_PENDING = 4096;
    private final int rotCap;
    private final long[] rSeq;
    private final long[] rCt;
    private final double[] rYaw;
    private final double[] rPitch;
    private long rCount;
    private final int acCap;
    private final long[] aSeq;
    private final long[] aCt;
    private final long[] aNs;
    private final double[] aEnt;
    private final double[] aAge;
    private final Ack[] aSpawn;
    private final long[] aBoxSeq;
    private final float[] aBoxPost;
    private final float[] aBoxSnap;
    private final boolean[] aBoxOk;
    private final long[] aEyeSeq;
    private final double[] aEye;
    private long aCount;
    private final int plCap;
    private final long[] pSeq;
    private final long[] pCt;
    private final long[] pNs;
    private final int[] pItem;
    private final boolean[] pPrevSame;
    private final long[] pSwap;
    private long pCount;
    private long swapFrom;
    private boolean held;
    private long heldCt;
    private boolean tickSeen;
    private ArrayDeque<Ack> unbound = new ArrayDeque<>();
    private ArrayDeque<Ack> bound = new ArrayDeque<>();
    private long maxPongTxn = Long.MIN_VALUE;

    GridSix(int capacity) {
        this.rotCap = Math.max(64, capacity / 4);
        this.rSeq = new long[rotCap];
        this.rCt = new long[rotCap];
        this.rYaw = new double[rotCap];
        this.rPitch = new double[rotCap];
        this.acCap = Math.max(32, capacity / 16);
        this.aSeq = new long[acCap];
        this.aCt = new long[acCap];
        this.aNs = new long[acCap];
        this.aEnt = new double[acCap * 3];
        this.aAge = new double[acCap];
        this.aSpawn = new Ack[acCap];
        this.aBoxSeq = new long[acCap];
        this.aBoxPost = new float[acCap];
        this.aBoxSnap = new float[acCap];
        this.aBoxOk = new boolean[acCap];
        this.aEyeSeq = new long[acCap];
        this.aEye = new double[acCap * 3];
        this.plCap = Math.max(32, capacity / 16);
        this.pSeq = new long[plCap];
        this.pCt = new long[plCap];
        this.pNs = new long[plCap];
        this.pItem = new int[plCap];
        this.pPrevSame = new boolean[plCap];
        this.pSwap = new long[plCap];
    }

    static long retainedBytes(int capacity) {
        long rot = Math.max(64, capacity / 4);
        long ac = Math.max(32, capacity / 16);
        long pl = Math.max(32, capacity / 16);
        return rot * 32L + ac * 113L + pl * 37L;
    }

    Ack spawn(GridRow r) {
        Ack a = new Ack();
        a.seq = r.seq;
        a.ns = r.elapsedNs;
        unbound.addLast(a);
        if (unbound.size() > MAX_PENDING) {
            unbound.pollFirst();
        }
        return a;
    }

    void ping(GridRow r) {
        Ack a;
        while ((a = unbound.pollFirst()) != null) {
            a.txn = r.txn;
            a.walk = maxPongTxn >= r.txn;
            bound.addLast(a);
            if (bound.size() > MAX_PENDING) {
                bound.pollFirst();
            }
        }
    }

    void pong(GridRow r) {
        if (!bound.isEmpty()) {
            ArrayDeque<Ack> keep = new ArrayDeque<>();
            Ack a;
            while ((a = bound.pollFirst()) != null) {
                boolean take = a.walk ? r.txn >= a.txn || a.steps >= MAX_WALK : r.txn >= a.txn;
                if (take) {
                    a.ackSeq = r.seq;
                    a.ackNs = r.elapsedNs;
                } else {
                    a.steps++;
                    keep.addLast(a);
                }
            }
            bound = keep;
        }
        maxPongTxn = Math.max(maxPongTxn, r.txn);
    }

    void event(GridRow r, Ack spawn) {
        if (r.action && r.tickKnown) {
            tickSeen = true;
        }
        if (r.rotation) {
            int i = (int) (rCount % rotCap);
            rSeq[i] = r.seq;
            rCt[i] = r.ct;
            rYaw[i] = r.yaw;
            rPitch[i] = r.pitch;
            rCount++;
        }
        if (r.attackCrystal) {
            int i = (int) (aCount % acCap);
            aSeq[i] = r.seq;
            aCt[i] = r.ct;
            aNs[i] = r.elapsedNs;
            aEnt[i * 3] = r.entityX;
            aEnt[i * 3 + 1] = r.entityY;
            aEnt[i * 3 + 2] = r.entityZ;
            aAge[i] = r.ageTicks;
            aSpawn[i] = spawn;
            aBoxSeq[i] = NONE;
            aBoxOk[i] = false;
            aEyeSeq[i] = NONE;
            aCount++;
        }
        if (r.place) {
            int i = (int) (pCount % plCap);
            pSeq[i] = r.seq;
            pCt[i] = r.ct;
            pNs[i] = r.elapsedNs;
            pItem[i] = r.item;
            pPrevSame[i] = held && heldCt == r.ct;
            pSwap[i] = BIG;
            pCount++;
        }
        if (r.heldSlot) {
            for (long k = Math.max(swapFrom, oldest(pCount, plCap)); k < pCount; k++) {
                int i = (int) (k % plCap);
                if (pPrevSame[i] && pCt[i] == r.ct) {
                    pSwap[i] = r.seq;
                }
            }
            swapFrom = pCount;
            held = true;
            heldCt = r.ct;
        }
    }

    void context(GridRow r) {
        long k = find(aSeq, aCount, acCap, r.refSeq);
        if (k < 0) {
            return;
        }
        int i = (int) (k % acCap);
        if (aBoxSeq[i] == NONE) {
            aBoxSeq[i] = r.seq;
            double ex = aEnt[i * 3];
            double ey = aEnt[i * 3 + 1];
            double ez = aEnt[i * 3 + 2];
            if (!Double.isNaN(ex) && !Double.isNaN(ey) && !Double.isNaN(ez) && !Double.isNaN(r.eyeX)
                    && !Double.isNaN(r.yawPre) && !Double.isNaN(r.pitchPre) && r.postKnown) {
                double[] eye = {r.eyeX, r.eyeY, r.eyeZ};
                double[] ent = {ex, ey, ez};
                double bpre = boxAng(look(r.yawPre, r.pitchPre), eye, ent);
                double bpost = boxAng(look(r.yawPost, r.pitchPost), eye, ent);
                aBoxPost[i] = (float) (clip(bpost, 0.0, 180.0) / 30.0);
                aBoxSnap[i] = (float) (clip(bpre - bpost, -90.0, 90.0) / 30.0);
                aBoxOk[i] = true;
            }
        }
        if (aEyeSeq[i] == NONE && !Double.isNaN(r.eyeX)) {
            aEyeSeq[i] = r.seq;
            aEye[i * 3] = r.eyeX;
            aEye[i * 3 + 1] = r.eyeY;
            aEye[i * 3 + 2] = r.eyeZ;
        }
    }

    boolean clipped(long start) {
        if (aCount > acCap && aSeq[(int) (aCount % acCap)] >= start) {
            return true;
        }
        if (pCount > plCap && pSeq[(int) (pCount % plCap)] >= start) {
            return true;
        }
        if (rCount > rotCap) {
            long i0 = lowerBound(rSeq, rCount, rotCap, start);
            return oldest(rCount, rotCap) > Math.max(i0 - 2, 0);
        }
        return false;
    }

    void build(float[] raw, float[] x, long start, long end, long ctLast, int tl) {
        int p0 = Math.max(0, T - tl);
        long n = rCount;
        boolean rotOk = n > 0;
        boolean rotOk6 = n >= 3;
        long rOld = oldest(rCount, rotCap);
        long i0 = lowerBound(rSeq, rCount, rotCap, start);
        long i1 = upperBound(rSeq, rCount, rotCap, end);
        long lo = Math.max(rOld, i0 - 2);
        int span = (int) Math.max(0, i1 - lo);
        double[] lx = new double[span];
        double[] ly = new double[span];
        double[] lz = new double[span];
        for (int q = 0; q < span; q++) {
            int i = (int) ((lo + q) % rotCap);
            double y = Math.toRadians(rYaw[i]);
            double p = Math.toRadians(rPitch[i]);
            lx[q] = -Math.sin(y) * Math.cos(p);
            ly[q] = -Math.sin(p);
            lz[q] = Math.cos(y) * Math.cos(p);
        }
        Rot rot = new Rot(lo, i1, lx, ly, lz, n);

        long a0 = lowerBound(aSeq, aCount, acCap, start);
        long a1 = upperBound(aSeq, aCount, acCap, end);
        long q0 = lowerBound(pSeq, pCount, plCap, start);
        long q1 = upperBound(pSeq, pCount, plCap, end);

        if (rotOk) {
            for (int b = p0; b < T; b++) {
                raw[b * C + GridSpec6.ROT_VALID] = 1f;
            }
            if (rotOk6) {
                for (long k = Math.max(i0, 1); k + 1 < i1; k++) {
                    if (rot.spike(k)) {
                        long bin = bin(rSeqAt(k), ctOfRot(k), ctLast);
                        if (bin >= 0) {
                            int at = (int) bin * C + GridSpec6.ROT_SPIKE;
                            float v = (float) (Math.min(rot.step(k), 180.0) / 30.0);
                            raw[at] = Math.max(raw[at], v);
                        }
                    }
                }
            }
            for (long k = a0; k < a1; k++) {
                int i = (int) (k % acCap);
                if (actSpike(rot, aSeq[i], end)) {
                    long bin = bin(aSeq[i], aCt[i], ctLast);
                    if (bin >= 0) {
                        raw[(int) bin * C + GridSpec6.AC_SPIKE] += 1f;
                    }
                }
            }
            for (long k = q0; k < q1; k++) {
                int i = (int) (k % plCap);
                if (placeItem(pItem[i]) && actSpike(rot, pSeq[i], end)) {
                    long bin = bin(pSeq[i], pCt[i], ctLast);
                    if (bin >= 0) {
                        raw[(int) bin * C + GridSpec6.PL_SPIKE] += 1f;
                    }
                }
            }
        }
        for (int b = p0; b < T; b++) {
            raw[b * C + GridSpec6.BOX_VALID] = 1f;
        }
        for (long k = a0; k < a1; k++) {
            int i = (int) (k % acCap);
            if (aBoxOk[i] && aBoxSeq[i] <= end) {
                long bin = bin(aSeq[i], aCt[i], ctLast);
                if (bin >= 0) {
                    int at = (int) bin * C;
                    raw[at + GridSpec6.BOX_POST] = Math.max(raw[at + GridSpec6.BOX_POST], aBoxPost[i] * 30f);
                    raw[at + GridSpec6.BOX_SNAP] = Math.max(raw[at + GridSpec6.BOX_SNAP], aBoxSnap[i] * 30f);
                }
            }
        }
        if (tickSeen) {
            for (int b = p0; b < T; b++) {
                raw[b * C + GridSpec6.SWAP_VALID] = 1f;
            }
            for (long k = q0; k < q1; k++) {
                int i = (int) (k % plCap);
                if (pSwap[i] <= end) {
                    long bin = bin(pSeq[i], pCt[i], ctLast);
                    if (bin >= 0) {
                        raw[(int) bin * C + GridSpec6.SWAPBACK] += 1f;
                    }
                }
            }
        }
        for (int b = 0; b < T; b++) {
            int base = b * C;
            x[base + GridSpec6.ROT_SPIKE] = raw[base + GridSpec6.ROT_SPIKE];
            x[base + GridSpec6.AC_SPIKE] = (float) Math.log1p(raw[base + GridSpec6.AC_SPIKE]);
            x[base + GridSpec6.PL_SPIKE] = (float) Math.log1p(raw[base + GridSpec6.PL_SPIKE]);
            x[base + GridSpec6.ROT_VALID] = raw[base + GridSpec6.ROT_VALID];
            x[base + GridSpec6.BOX_POST] = raw[base + GridSpec6.BOX_POST] / 30f;
            x[base + GridSpec6.BOX_SNAP] = raw[base + GridSpec6.BOX_SNAP] / 30f;
            x[base + GridSpec6.BOX_VALID] = raw[base + GridSpec6.BOX_VALID];
            x[base + GridSpec6.SWAPBACK] = (float) Math.log1p(raw[base + GridSpec6.SWAPBACK]);
            x[base + GridSpec6.SWAP_VALID] = raw[base + GridSpec6.SWAP_VALID];
        }
        history(x, start, end, ctLast, p0, rot, rotOk6, a0, a1, q0, q1, i0, i1);
    }

    private void history(float[] x, long start, long end, long ctLast, int p0, Rot rot, boolean rotOk6,
            long a0, long a1, long q0, long q1, long i0, long i1) {
        if (rotOk6) {
            fill(x, p0, GridSpec6.EV_VALID, 1.0);
        }
        int plc = 0;
        for (long k = q0; k < q1; k++) {
            if (pItem[(int) (k % plCap)] == 1) {
                plc++;
            }
        }
        long[] plNs = new long[plc];
        long[] plCt = new long[plc];
        int w = 0;
        for (long k = q0; k < q1; k++) {
            int i = (int) (k % plCap);
            if (pItem[i] == 1) {
                plNs[w] = pNs[i];
                plCt[w] = pCt[i];
                w++;
            }
        }
        boolean plValid = false;
        if (plc >= 4) {
            double[] dd = new double[plc - 1];
            for (int i = 1; i < plc; i++) {
                dd[i - 1] = (plNs[i] - plNs[i - 1]) / 1e6;
            }
            double mu = mean(dd);
            double sd = std(dd, mu);
            fill(x, p0, GridSpec6.PL_CV, 1.0 / (1.0 + (mu > 0 ? sd / mu : 10.0)));
            fill(x, p0, GridSpec6.PL_MIN, 1.0 / (1.0 + Math.max(min(dd), 0.0) / 50.0));
            fill(x, p0, GridSpec6.PL_VALID, 1.0);
            plValid = true;
        }
        int na = (int) Math.max(0, a1 - a0);
        if (na == 0) {
            return;
        }
        double med = 0.0;
        if (i1 - (i0 + 1) > 0) {
            double[] st = new double[(int) (i1 - (i0 + 1))];
            for (long k = i0 + 1; k < i1; k++) {
                st[(int) (k - i0 - 1)] = rot.step(k);
            }
            med = median(st);
        }
        long[] cts = new long[na + plc];
        for (int a = 0; a < na; a++) {
            cts[a] = aCt[(int) ((a0 + a) % acCap)];
        }
        System.arraycopy(plCt, 0, cts, na, plc);
        Arrays.sort(cts);
        float[] cnt = new float[T * 6];
        int npost = 0;
        int nbig = 0;
        int nsnapb = 0;
        int ntgt = 0;
        int nleave = 0;
        int nfov = 0;
        int nsame = 0;
        double[] rr = new double[na];
        int nr = 0;
        double[] rs = new double[na];
        int ns = 0;
        double[] gaps = new double[na];
        int ng = 0;
        for (int a = 0; a < na; a++) {
            int i = (int) ((a0 + a) % acCap);
            long s = aSeq[i];
            long bin = bin(s, aCt[i], ctLast);
            boolean okb = bin >= 0;
            int base = (int) Math.max(bin, 0) * C;
            long j = rot.upper(s);
            long sm1 = j - 1 >= 0 ? rot.seqOr(j - 1, NONE) : NONE;
            long sm2 = j - 2 >= 0 ? rot.seqOr(j - 2, NONE) : NONE;
            long s0 = j < rot.n ? rot.seqOr(j, BIG) : BIG;
            long sp1 = j + 1 < rot.n ? rot.seqOr(j + 1, BIG) : BIG;
            boolean postk = sm1 >= start && s0 <= end && rotOk6;
            boolean prek = sm2 >= start && rotOk6;
            boolean retk = postk && sp1 <= end;
            double post = postk ? rot.step(j) : 0.0;
            double pre = prek ? rot.step(j - 1) : 0.0;
            double ret = retk ? rot.angleBetween(j - 1, j + 1) : Double.POSITIVE_INFINITY;
            boolean ctxk = aEyeSeq[i] != NONE && aEyeSeq[i] <= end && finite(aEye, i) && finite(aEnt, i);
            double bpre = Double.NaN;
            double bprev = Double.NaN;
            double bpost = Double.NaN;
            if (ctxk && rotOk6) {
                double[] eye = {aEye[i * 3], aEye[i * 3 + 1], aEye[i * 3 + 2]};
                double[] ent = {aEnt[i * 3], aEnt[i * 3 + 1], aEnt[i * 3 + 2]};
                if (sm1 >= start) {
                    bpre = boxAng(rot.look(j - 1), eye, ent);
                }
                if (sm2 >= start) {
                    bprev = boxAng(rot.look(j - 2), eye, ent);
                }
                if (postk) {
                    bpost = boxAng(rot.look(j), eye, ent);
                }
            }
            boolean snapb = retk && post > 10.0 && ret < 0.5 * post;
            boolean tgt = ctxk && sm2 >= start && bpre <= 3.0 && bprev >= 10.0;
            boolean leave = ctxk && postk && bpre <= 3.0 && bpost >= 10.0;
            boolean fov = ctxk && sm1 >= start && bpre > 20.0;
            Ack sp = aSpawn[i];
            boolean spk = sp != null && sp.seq >= start;
            double rack = sp != null && sp.ackSeq != BIG ? (aNs[i] - sp.ackNs) / 1e6 : Double.NaN;
            double rsp = sp != null ? (aNs[i] - sp.ns) / 1e6 : Double.NaN;
            boolean ackk = spk && sp.ackSeq <= end && !Double.isNaN(rack);
            double age = aAge[i];
            long np = BIG;
            double gap = Double.NaN;
            for (long k = upperBound(pSeq, pCount, plCap, s); k < pCount; k++) {
                int pi = (int) (k % plCap);
                if (pItem[pi] == 1) {
                    np = pSeq[pi];
                    gap = (pNs[pi] - aNs[i]) / 1e6;
                    break;
                }
            }
            boolean npk = np <= end;
            long ct = aCt[i];
            int same = upperIndex(cts, ct) - lowerIndex(cts, ct) - 1;
            boolean sm = same > 0;
            if (okb) {
                if (postk) {
                    max(x, base + GridSpec6.EV_POST, Math.min(post, 180.0) / 30.0);
                    max(x, base + GridSpec6.EV_REL, Math.min(post / (med + 1.0), 20.0) / 5.0);
                }
                if (prek) {
                    max(x, base + GridSpec6.EV_PRE, Math.min(pre, 180.0) / 30.0);
                }
                int cb = (int) bin * 6;
                if (snapb) {
                    cnt[cb] += 1f;
                }
                if (tgt) {
                    cnt[cb + 1] += 1f;
                }
                if (leave) {
                    cnt[cb + 2] += 1f;
                }
                if (fov) {
                    cnt[cb + 3] += 1f;
                }
                if (spk && !Double.isNaN(age)) {
                    max(x, base + GridSpec6.EV_AGE, 1.0 / (1.0 + Math.max(age, 0.0)));
                }
                if (ackk) {
                    max(x, base + GridSpec6.EV_RACK, 1.0 / (1.0 + Math.max(rack, 0.0) / 20.0));
                    if (rack < 0) {
                        max(x, base + GridSpec6.EV_LEAD, 1.0 / (1.0 + (-rack) / 10.0));
                        if (-rack < 1.0) {
                            cnt[cb + 4] += 1f;
                        }
                    }
                }
                if (npk && !Double.isNaN(gap)) {
                    max(x, base + GridSpec6.EV_GAPNP, 1.0 / (1.0 + Math.max(gap, 0.0) / 20.0));
                }
                if (sm) {
                    cnt[cb + 5] += 1f;
                }
            }
            if (postk) {
                npost++;
                if (post > 15.0) {
                    nbig++;
                }
            }
            if (snapb) {
                nsnapb++;
            }
            if (tgt) {
                ntgt++;
            }
            if (leave) {
                nleave++;
            }
            if (fov) {
                nfov++;
            }
            if (sm) {
                nsame++;
            }
            if (ackk) {
                rr[nr++] = Math.min(Math.max(rack, -100.0), 1000.0);
            }
            if (spk && !Double.isNaN(rsp)) {
                rs[ns++] = Math.min(Math.max(rsp, 0.0), 1000.0);
            }
            if (npk && !Double.isNaN(gap)) {
                gaps[ng++] = gap;
            }
        }
        for (int b = 0; b < T; b++) {
            int base = b * C;
            for (int c = 0; c < 6; c++) {
                x[base + GridSpec6.EV_COUNTS[c]] = (float) Math.log1p(cnt[b * 6 + c]);
            }
        }
        int den = Math.max(npost, 4);
        if (npost >= 3) {
            fill(x, p0, GridSpec6.WS_BIG, (double) nbig / den);
            fill(x, p0, GridSpec6.WS_SNAPB, (double) nsnapb / den);
            fill(x, p0, GridSpec6.WS_TGT, (double) ntgt / den);
            fill(x, p0, GridSpec6.WS_LEAVE, (double) nleave / den);
            fill(x, p0, GridSpec6.WS_FOV, (double) nfov / den);
            fill(x, p0, GridSpec6.WS_SAMECT, (double) nsame / Math.max(na, 4));
            fill(x, p0, GridSpec6.WS_N, Math.log1p(na));
            fill(x, p0, GridSpec6.WS_VALID, 1.0);
        }
        if (nr >= 4) {
            double[] r = Arrays.copyOf(rr, nr);
            int neg = 0;
            for (double v : r) {
                if (v < 0) {
                    neg++;
                }
            }
            double rmin = min(r);
            Arrays.sort(r);
            fill(x, p0, GridSpec6.RX_IQR, 1.0 / (1.0 + (percentile(r, 75) - percentile(r, 25)) / 5.0));
            fill(x, p0, GridSpec6.RX_MIN, 1.0 / (1.0 + Math.max(rmin, 0.0) / 10.0));
            fill(x, p0, GridSpec6.RX_MED, 1.0 / (1.0 + Math.max(percentile(r, 50), 0.0) / 50.0));
            fill(x, p0, GridSpec6.RX_PRE, (double) neg / nr);
            if (ns >= 4) {
                double[] q = Arrays.copyOf(rs, ns);
                Arrays.sort(q);
                fill(x, p0, GridSpec6.RX_SPIQR, 1.0 / (1.0 + (percentile(q, 75) - percentile(q, 25)) / 5.0));
            }
            fill(x, p0, GridSpec6.RX_N, Math.log1p(nr));
            fill(x, p0, GridSpec6.RX_VALID, 1.0);
        }
        if (ng >= 3 && plValid) {
            double[] g = Arrays.copyOf(gaps, ng);
            Arrays.sort(g);
            fill(x, p0, GridSpec6.PL_GAP, 1.0 / (1.0 + Math.max(percentile(g, 50), 0.0) / 20.0));
        }
    }

    private boolean actSpike(Rot rot, long s, long end) {
        if (rot.n < 3) {
            return false;
        }
        long j = rot.upper(s);
        boolean pre = j - 1 >= 1 && j < rot.n && rot.seqOr(j, BIG) <= end && rot.spike(j - 1);
        boolean post = j + 1 < rot.n && rot.seqOr(j + 1, BIG) <= end && rot.spike(j);
        return pre || post;
    }

    private static boolean placeItem(int item) {
        return item == 1 || item == 2 || item == 3 || item == 4 || item == 6;
    }

    private long rSeqAt(long k) {
        return rSeq[(int) (k % rotCap)];
    }

    private long ctOfRot(long k) {
        return rCt[(int) (k % rotCap)];
    }

    private static long bin(long seq, long ct, long ctLast) {
        long b = ct - ctLast + T - 1;
        return b >= 0 && b < T ? b : -1;
    }

    private static boolean finite(double[] v, int i) {
        return Double.isFinite(v[i * 3]) && Double.isFinite(v[i * 3 + 1]) && Double.isFinite(v[i * 3 + 2]);
    }

    private static void max(float[] x, int at, double v) {
        x[at] = Math.max(x[at], (float) v);
    }

    private static void fill(float[] x, int p0, int ch, double v) {
        float f = (float) v;
        for (int b = p0; b < T; b++) {
            x[b * C + ch] = f;
        }
    }

    private static double clip(double v, double lo, double hi) {
        return Math.min(Math.max(v, lo), hi);
    }

    static double[] look(double yaw, double pitch) {
        double y = Math.toRadians(yaw);
        double p = Math.toRadians(pitch);
        return new double[] {-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p)};
    }

    static double angle(double ax, double ay, double az, double bx, double by, double bz) {
        double cx = ay * bz - az * by;
        double cy = az * bx - ax * bz;
        double cz = ax * by - ay * bx;
        double n = Math.sqrt(cx * cx + cy * cy + cz * cz);
        double d = ax * bx + ay * by + az * bz;
        return Math.toDegrees(Math.atan2(n, d));
    }

    static double boxAng(double[] l, double[] eye, double[] ent) {
        double[] lo = {ent[0] - 1 - eye[0], ent[1] - eye[1], ent[2] - 1 - eye[2]};
        double tmin = Double.NaN;
        double tmax = Double.NaN;
        boolean inside = true;
        for (int k = 0; k < 3; k++) {
            double hi = lo[k] + 2.0;
            double t1 = lo[k] / l[k];
            double t2 = hi / l[k];
            double mn = Double.isNaN(t1) || Double.isNaN(t2) ? Double.NaN : Math.min(t1, t2);
            double mx = Double.isNaN(t1) || Double.isNaN(t2) ? Double.NaN : Math.max(t1, t2);
            if (!Double.isNaN(mn)) {
                tmin = Double.isNaN(tmin) ? mn : Math.max(tmin, mn);
            }
            if (!Double.isNaN(mx)) {
                tmax = Double.isNaN(tmax) ? mx : Math.min(tmax, mx);
            }
            inside &= lo[k] <= 0 && hi >= 0;
        }
        boolean hit = inside || (tmin <= tmax && tmax >= 0);
        double cx = ent[0] - eye[0];
        double cy = ent[1] + 1.0 - eye[1];
        double cz = ent[2] - eye[2];
        double dist = Math.sqrt(cx * cx + cy * cy + cz * cz);
        double rad = Math.toDegrees(Math.asin(clip(1.0 / Math.max(dist, 1e-6), 0.0, 1.0)));
        if (hit) {
            return 0.0;
        }
        double a = angle(l[0], l[1], l[2], cx, cy, cz) - rad;
        return Double.isNaN(a) ? Double.NaN : Math.max(a, 0.0);
    }

    private static double mean(double[] v) {
        double s = 0;
        for (double d : v) {
            s += d;
        }
        return s / v.length;
    }

    private static double std(double[] v, double mu) {
        double s = 0;
        for (double d : v) {
            s += (d - mu) * (d - mu);
        }
        return Math.sqrt(s / v.length);
    }

    private static double min(double[] v) {
        double m = Double.POSITIVE_INFINITY;
        for (double d : v) {
            m = Math.min(m, d);
        }
        return m;
    }

    private static double median(double[] v) {
        double[] s = v.clone();
        Arrays.sort(s);
        return percentile(s, 50);
    }

    static double percentile(double[] sorted, double q) {
        int n = sorted.length;
        double h = (n - 1) * q / 100.0;
        int f = (int) Math.floor(h);
        double t = h - f;
        if (f + 1 >= n) {
            return sorted[n - 1];
        }
        double a = sorted[f];
        double b = sorted[f + 1];
        double d = b - a;
        return t >= 0.5 ? b - d * (1 - t) : a + d * t;
    }

    private static int lowerIndex(long[] v, long key) {
        int lo = 0;
        int hi = v.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (v[mid] < key) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    private static int upperIndex(long[] v, long key) {
        int lo = 0;
        int hi = v.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (v[mid] <= key) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    private static long oldest(long count, int cap) {
        return Math.max(0, count - cap);
    }

    private static long find(long[] seq, long count, int cap, long target) {
        long lo = oldest(count, cap);
        long hi = count - 1;
        while (lo <= hi) {
            long mid = (lo + hi) >>> 1;
            long v = seq[(int) (mid % cap)];
            if (v < target) {
                lo = mid + 1;
            } else if (v > target) {
                hi = mid - 1;
            } else {
                return mid;
            }
        }
        return -1;
    }

    private static long lowerBound(long[] seq, long count, int cap, long target) {
        long lo = oldest(count, cap);
        long hi = count;
        while (lo < hi) {
            long mid = (lo + hi) >>> 1;
            if (seq[(int) (mid % cap)] < target) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    private static long upperBound(long[] seq, long count, int cap, long target) {
        long lo = oldest(count, cap);
        long hi = count;
        while (lo < hi) {
            long mid = (lo + hi) >>> 1;
            if (seq[(int) (mid % cap)] <= target) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    static final class Ack {

        long seq;
        long ns;
        long txn;
        boolean walk;
        int steps;
        long ackSeq = Long.MAX_VALUE;
        long ackNs;
    }

    private final class Rot {

        final long lo;
        final long hi;
        final double[] x;
        final double[] y;
        final double[] z;
        final long n;

        Rot(long lo, long hi, double[] x, double[] y, double[] z, long n) {
            this.lo = lo;
            this.hi = hi;
            this.x = x;
            this.y = y;
            this.z = z;
            this.n = n;
        }

        long upper(long s) {
            return upperBound(rSeq, rCount, rotCap, s);
        }

        long seqOr(long k, long miss) {
            if (k < oldest(rCount, rotCap) || k >= rCount) {
                return miss;
            }
            return rSeq[(int) (k % rotCap)];
        }

        boolean has(long k) {
            return k >= lo && k < hi;
        }

        double[] look(long k) {
            if (!has(k)) {
                return new double[]{Double.NaN, Double.NaN, Double.NaN};
            }
            int q = (int) (k - lo);
            return new double[]{x[q], y[q], z[q]};
        }

        double angleBetween(long a, long b) {
            if (!has(a) || !has(b)) {
                return Double.NaN;
            }
            int qa = (int) (a - lo);
            int qb = (int) (b - lo);
            return GridSix.angle(x[qa], y[qa], z[qa], x[qb], y[qb], z[qb]);
        }

        double step(long k) {
            if (k < 1) {
                return 0.0;
            }
            return angleBetween(k - 1, k);
        }

        boolean spike(long k) {
            if (k < 1 || k + 1 >= n) {
                return false;
            }
            double st = step(k);
            double ret = angleBetween(k - 1, k + 1);
            return st > SPIKE_DEG && ret < RET_FRAC * st;
        }
    }
}
