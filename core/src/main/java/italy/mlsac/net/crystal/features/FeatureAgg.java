// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.features;

import italy.mlsac.net.crystal.events.Codes;
import italy.mlsac.net.crystal.windows.Signal;

final class FeatureAgg {

    static final int BAGS = 10;
    static final double SNAP_DEG = 5.0;
    static final int MODE_MIN = 3;
    static final int ANCHOR_ROLES = Signal.ROLE_ANCHOR_PLACE | Signal.ROLE_ANCHOR_CHARGE
            | Signal.ROLE_ANCHOR_DETONATE;

    private final Bag[] bags = new Bag[BAGS];

    FeatureAgg() {
        for (int i = 0; i < BAGS; i++) {
            bags[i] = new Bag(FeatureTape.ACT_CAP);
        }
    }

    private void clear() {
        for (Bag b : bags) {
            b.clear();
        }
    }

    private static double share(long num, long den) {
        return den > 0 ? (double) num / den : Double.NaN;
    }

    private static double maxOf(double a, double b) {
        if (Double.isNaN(a)) {
            return b;
        }
        if (Double.isNaN(b)) {
            return a;
        }
        return Math.max(a, b);
    }

    private static boolean isFinal(FeatureTape t, int a) {
        return t.ctChangeSeq > t.aSeq[a];
    }

    private static boolean crystalAttack(FeatureTape t, int a) {
        return t.aKind[a] == FeatureTape.K_ATTACK && (t.aRole[a] & Signal.ROLE_CRYSTAL_ATTACK) != 0;
    }

    private static boolean crystalPlace(FeatureTape t, int a) {
        return (t.aRole[a] & Signal.ROLE_CRYSTAL_PLACE) != 0;
    }

    private static boolean obsidianPlace(FeatureTape t, int a) {
        return t.aKind[a] == FeatureTape.K_PLACE && t.aItem[a] == Codes.ITEM_OBSIDIAN
                && (t.aRole[a] & ANCHOR_ROLES) == 0;
    }

    private static long cellOf(FeatureTape t, int a) {
        int dx = 0;
        int dy = 0;
        int dz = 0;
        switch (t.aFace[a]) {
            case 0 -> dy = -1;
            case 1 -> dy = 1;
            case 2 -> dz = -1;
            case 3 -> dz = 1;
            case 4 -> dx = -1;
            case 5 -> dx = 1;
            default -> {
            }
        }
        int x = t.aBx[a] + dx;
        int y = t.aBy[a] + dy;
        int z = t.aBz[a] + dz;
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFFL);
    }

    void crystal(FeatureTape t, long from, long to, double[] r) {
        clear();
        Bag react = bags[0];
        Bag reactCt = bags[1];
        Bag angPost = bags[2];
        Bag cursorAng = bags[3];
        Bag obsMs = bags[4];
        Bag obsCycle = bags[5];
        Bag intervals = bags[6];
        Bag ret = bags[7];
        long attacks = 0;
        long before = 0;
        long beforeN = 0;
        long former = 0;
        long dead = 0;
        long unknown = 0;
        long swings = 0;
        long swingsN = 0;
        long noSwing = 0;
        long attackSnap = 0;
        long attackSnapN = 0;
        long placeSwing = 0;
        long placeSwingN = 0;
        long inside = 0;
        long insideN = 0;
        double snap = Double.NaN;
        double attackDist = Double.NaN;
        long attackWall = 0;
        long attackWallN = 0;
        long center = 0;
        long centerN = 0;
        long offplane = 0;
        long offplaneN = 0;
        long mismatch = 0;
        long mismatchN = 0;
        long hidden = 0;
        long hiddenN = 0;
        long placeWall = 0;
        long placeWallN = 0;
        double placeDist = Double.NaN;
        double obsCt = Double.NaN;
        long postMove = 0;
        long postMoveN = 0;
        long places = 0;
        long run = 0;
        long bestRun = 0;
        long prevCt = Long.MIN_VALUE;
        long prevNs = Long.MIN_VALUE;
        double dup = Double.NaN;
        double multi = Double.NaN;
        long groupStart = -1;
        long groupCt = Long.MIN_VALUE;
        long end = t.actCount;
        for (long i = t.firstAct(from); i <= end; i++) {
            int a = i < end ? FeatureTape.actSlot(i) : -1;
            boolean in = i < end && t.aSeq[a] <= to;
            if (groupStart >= 0 && (!in || t.aCt[a] != groupCt)) {
                double[] dm = ctGroup(t, groupStart, i);
                if (!Double.isNaN(dm[0])) {
                    dup = maxOf(dup, dm[0]);
                    multi = maxOf(multi, dm[1]);
                }
                groupStart = -1;
            }
            if (!in) {
                break;
            }
            if (groupStart < 0) {
                groupStart = i;
                groupCt = t.aCt[a];
            }
            boolean fin = isFinal(t, a);
            if (crystalAttack(t, a)) {
                attacks++;
                if (t.aFirst[a] == 1) {
                    react.add(t.aReactMs[a]);
                    reactCt.add(t.aReactCt[a]);
                    if (t.aBefore[a] >= 0) {
                        beforeN++;
                        before += t.aBefore[a];
                    }
                }
                if (t.aState[a] == Codes.STATE_FORMER) {
                    former++;
                }
                if (t.aState[a] == Codes.STATE_DESTROY_SENT) {
                    dead++;
                }
                if (fin) {
                    swings += t.aSwings[a];
                    swingsN++;
                    if (t.aSwings[a] == 0) {
                        noSwing++;
                    }
                }
                angPost.add(t.aAngPost[a]);
                if (Double.isFinite(t.aAngPre[a]) && Double.isFinite(t.aAngPost[a])) {
                    snap = maxOf(snap, t.aAngPre[a] - t.aAngPost[a]);
                    attackSnapN++;
                    if (t.aAngPre[a] - t.aAngPost[a] >= SNAP_DEG) {
                        attackSnap++;
                    }
                }
                if (Double.isFinite(t.aDistRel[a])) {
                    attackDist = maxOf(attackDist, t.aDistRel[a]);
                }
                if (t.aWall[a] >= 0) {
                    attackWallN++;
                    attackWall += t.aWall[a];
                }
                if (t.aPostMove[a] >= 0) {
                    postMoveN++;
                    postMove += t.aPostMove[a];
                }
                ret.add(t.aRet[a]);
            } else if (t.aKind[a] == FeatureTape.K_ATTACK && t.aState[a] == Codes.STATE_NEVER_SEEN) {
                unknown++;
            }
            boolean cp = crystalPlace(t, a);
            if (cp) {
                places++;
                if (fin) {
                    placeSwingN++;
                    if (t.aSwings[a] > 0) {
                        placeSwing++;
                    }
                }
                if (t.aInside[a] >= 0 && t.aWebStand[a] == 0) {
                    insideN++;
                    inside += t.aInside[a];
                }
                if (Double.isFinite(t.aObsCt[a])) {
                    obsCt = Double.isNaN(obsCt) ? t.aObsCt[a] : Math.min(obsCt, t.aObsCt[a]);
                }
                obsMs.add(t.aObsMs[a]);
                obsCycle.add(t.aObsCycle[a]);
                if (t.aPostMove[a] >= 0) {
                    postMoveN++;
                    postMove += t.aPostMove[a];
                }
                if (t.aTickValid[a]) {
                    if (prevCt != Long.MIN_VALUE) {
                        if (t.aCt[a] - prevCt == 1) {
                            run++;
                            if (run > bestRun) {
                                bestRun = run;
                            }
                        } else {
                            run = 0;
                        }
                    }
                    prevCt = t.aCt[a];
                }
                if (prevNs != Long.MIN_VALUE) {
                    double gap = (t.aNs[a] - prevNs) / 1e6;
                    if (gap < 1000.0) {
                        intervals.add(gap);
                    }
                }
                prevNs = t.aNs[a];
            }
            if (cp || obsidianPlace(t, a)) {
                if (t.aCenter[a] >= 0) {
                    centerN++;
                    center += t.aCenter[a];
                }
                if (t.aOffplane[a] >= 0 && t.aWebStand[a] == 0) {
                    offplaneN++;
                    offplane += t.aOffplane[a];
                }
                if (t.aMismatch[a] >= 0) {
                    mismatchN++;
                    mismatch += t.aMismatch[a];
                }
                cursorAng.add(t.aAngPost[a]);
                if (t.aHidden[a] >= 0) {
                    hiddenN++;
                    hidden += t.aHidden[a];
                }
                if (t.aWall[a] >= 0) {
                    placeWallN++;
                    placeWall += t.aWall[a];
                }
                if (Double.isFinite(t.aDistRel[a])) {
                    placeDist = maxOf(placeDist, t.aDistRel[a]);
                }
            }
        }
        int k = 0;
        r[k++] = react.median();
        r[k++] = react.size() >= 4 ? react.sd() : Double.NaN;
        r[k++] = reactCt.median();
        r[k++] = share(before, beforeN);
        r[k++] = dup;
        r[k++] = multi;
        r[k++] = share(former, attacks);
        r[k++] = share(dead, attacks);
        r[k++] = share(unknown, attacks + unknown);
        r[k++] = swingsN > 0 ? (double) swings / swingsN : Double.NaN;
        r[k++] = share(placeSwing, placeSwingN);
        r[k++] = share(inside, insideN);
        r[k++] = angPost.median();
        r[k++] = snap;
        r[k++] = attackDist;
        r[k++] = share(attackWall, attackWallN);
        r[k++] = share(center, centerN);
        r[k++] = share(offplane, offplaneN);
        r[k++] = share(mismatch, mismatchN);
        r[k++] = cursorAng.median();
        r[k++] = share(hidden, hiddenN);
        r[k++] = share(placeWall, placeWallN);
        r[k++] = placeDist;
        r[k++] = obsCt;
        r[k++] = obsMs.median();
        r[k++] = obsCycle.median();
        r[k++] = prevCt == Long.MIN_VALUE || places < 2 ? Double.NaN : bestRun;
        double mean = intervals.mean();
        r[k++] = intervals.size() >= 5 && mean > 0 ? intervals.sd() / mean : Double.NaN;
        r[k++] = share(postMove, postMoveN);
        r[k++] = ret.median();
        r[k++] = share(noSwing, swingsN);
        r[k++] = share(attackSnap, attackSnapN);
    }

    private final double[] dm = new double[2];

    private double[] ctGroup(FeatureTape t, long from, long to) {
        dm[0] = Double.NaN;
        dm[1] = Double.NaN;
        for (long i = from; i < to; i++) {
            int a = FeatureTape.actSlot(i);
            if (!crystalAttack(t, a)) {
                continue;
            }
            boolean seen = false;
            for (long j = from; j < i; j++) {
                int b = FeatureTape.actSlot(j);
                if (crystalAttack(t, b) && t.aEntity[b] == t.aEntity[a]) {
                    seen = true;
                    break;
                }
            }
            if (seen) {
                continue;
            }
            long same = 0;
            for (long j = i; j < to; j++) {
                int b = FeatureTape.actSlot(j);
                if (crystalAttack(t, b) && t.aEntity[b] == t.aEntity[a]) {
                    same++;
                }
            }
            double v = (same - 1) / (double) Math.max(1, t.aNear[a]);
            dm[0] = maxOf(dm[0], v);
            dm[1] = Double.isNaN(dm[1]) ? 1 : dm[1] + 1;
        }
        return dm;
    }

    void anchor(FeatureTape t, long from, long to, double[] r) {
        clear();
        Bag p2c = bags[0];
        Bag c2d = bags[1];
        Bag c2dMs = bags[2];
        Bag cycle = bags[3];
        Bag swapDet = bags[4];
        Bag ang = bags[5];
        Bag ret = bags[6];
        Bag turn = bags[7];
        Bag snap = bags[8];
        Bag cycleCt = bags[9];
        double turnRate = Double.NaN;
        double prevYaw = Double.NaN;
        double prevPitch = Double.NaN;
        long prevCt = 0;
        long one = 0;
        long oneN = 0;
        double multi = Double.NaN;
        long glowBack = 0;
        long glowBackN = 0;
        long center = 0;
        long centerN = 0;
        long hidden = 0;
        long hiddenN = 0;
        long wall = 0;
        long wallN = 0;
        double dist = Double.NaN;
        for (long i = t.firstAct(from); i < t.actCount; i++) {
            int a = FeatureTape.actSlot(i);
            if (t.aSeq[a] > to) {
                break;
            }
            int role = t.aRole[a];
            if ((role & ANCHOR_ROLES) == 0) {
                continue;
            }
            multi = maxOf(multi, t.aMulti[a]);
            if (t.aCenter[a] >= 0) {
                centerN++;
                center += t.aCenter[a];
            }
            if (t.aHidden[a] >= 0) {
                hiddenN++;
                hidden += t.aHidden[a];
            }
            if (t.aWall[a] >= 0) {
                wallN++;
                wall += t.aWall[a];
            }
            if (Double.isFinite(t.aDistRel[a])) {
                dist = maxOf(dist, t.aDistRel[a]);
            }
            double yaw = t.aPostYaw[a];
            double pitch = t.aPostPitch[a];
            if (Double.isFinite(yaw) && Double.isFinite(pitch)) {
                if (Double.isFinite(prevYaw)) {
                    double deg = Geo.angle(Geo.lookX(prevYaw, prevPitch), Geo.lookY(prevYaw, prevPitch),
                            Geo.lookZ(prevYaw, prevPitch), Geo.lookX(yaw, pitch), Geo.lookY(yaw, pitch),
                            Geo.lookZ(yaw, pitch));
                    turn.add(deg);
                    turnRate = maxOf(turnRate, deg / Math.max(1, t.aCt[a] - prevCt));
                }
                prevYaw = yaw;
                prevPitch = pitch;
                prevCt = t.aCt[a];
            }
            if (Double.isFinite(t.aAngPre[a]) && Double.isFinite(t.aAngPost[a])) {
                snap.add(t.aAngPre[a] - t.aAngPost[a]);
            }
            if ((role & Signal.ROLE_ANCHOR_CHARGE) != 0) {
                p2c.add(t.aP2C[a]);
                if (isFinal(t, a)) {
                    glowBackN++;
                    glowBack += t.aSwapBack[a];
                }
            }
            if ((role & Signal.ROLE_ANCHOR_DETONATE) != 0) {
                c2d.add(t.aC2D[a]);
                c2dMs.add(t.aC2DMs[a]);
                cycle.add(t.aCycleMs[a]);
                cycleCt.add(t.aCycleCt[a]);
                swapDet.add(t.aSwapDet[a]);
                ang.add(t.aAngPost[a]);
                ret.add(t.aRet[a]);
                if (t.aCharges[a] >= 0) {
                    oneN++;
                    if (t.aCharges[a] == 1) {
                        one++;
                    }
                }
            }
        }
        int k = 0;
        r[k++] = p2c.median();
        r[k++] = c2d.median();
        r[k++] = c2dMs.median();
        r[k++] = cycle.median();
        r[k++] = share(one, oneN);
        r[k++] = multi;
        r[k++] = share(glowBack, glowBackN);
        r[k++] = swapDet.median();
        r[k++] = ang.median();
        r[k++] = share(center, centerN);
        r[k++] = share(hidden, hiddenN);
        r[k++] = share(wall, wallN);
        r[k++] = dist;
        r[k++] = ret.median();
        r[k++] = turn.median();
        r[k++] = turnRate;
        r[k++] = snap.median();
        r[k++] = cycleCt.size() >= MODE_MIN ? cycleCt.modeShare() : Double.NaN;
    }

    void totem(FeatureTape t, long from, long to, double[] r) {
        clear();
        Bag react = bags[0];
        Bag reactCt = bags[1];
        long before = 0;
        long beforeN = 0;
        long lo = Math.max(0, t.popCount - FeatureTape.POP_CAP);
        for (long j = lo; j < t.popCount; j++) {
            int p = (int) (j % FeatureTape.POP_CAP);
            if (t.pSeq[p] < from || t.pSeq[p] > to) {
                continue;
            }
            react.add(t.pReactMs[p]);
            reactCt.add(t.pReactCt[p]);
            if (t.pBefore[p] >= 0) {
                beforeN++;
                before += t.pBefore[p];
            }
        }
        double rot = Double.NaN;
        long inputs = 0;
        long moving = 0;
        long actions = 0;
        long sessions = 0;
        double sessionMs = Double.NaN;
        double clickMin = Double.NaN;
        long finished = 0;
        long expired = 0;
        long ilo = Math.max(0, t.invCount - FeatureTape.INV_CAP);
        for (long j = ilo; j < t.invCount; j++) {
            int i = (int) (j % FeatureTape.INV_CAP);
            if (t.iStartSeq[i] < from || t.iStartSeq[i] > to) {
                continue;
            }
            sessions++;
            rot = maxOf(rot, t.iRotMax[i]);
            inputs += t.iInputs[i];
            moving += t.iMoving[i];
            actions += t.iActions[i];
            if (t.iClosed[i]) {
                double ms = (t.iEndNs[i] - t.iStartNs[i]) / 1e6;
                sessionMs = Double.isNaN(sessionMs) ? ms : Math.min(sessionMs, ms);
            }
            if (Double.isFinite(t.iClickMin[i])) {
                clickMin = Double.isNaN(clickMin) ? t.iClickMin[i] : Math.min(clickMin, t.iClickMin[i]);
            }
            if (t.iClosed[i] || t.iExpired[i]) {
                finished++;
                if (t.iExpired[i]) {
                    expired++;
                }
            }
        }
        int k = 0;
        r[k++] = react.median();
        r[k++] = reactCt.median();
        r[k++] = share(before, beforeN);
        r[k++] = rot;
        r[k++] = share(moving, inputs);
        r[k++] = sessions > 0 ? actions : Double.NaN;
        r[k++] = sessionMs;
        r[k++] = clickMin;
        r[k++] = share(expired, finished);
    }

    private double perCtDistinctCells(FeatureTape t, long from, long to, int role) {
        double best = Double.NaN;
        long groupStart = -1;
        long groupCt = Long.MIN_VALUE;
        long end = t.actCount;
        for (long i = t.firstAct(from); i <= end; i++) {
            int a = i < end ? FeatureTape.actSlot(i) : -1;
            boolean in = i < end && t.aSeq[a] <= to;
            if (in && (t.aRole[a] & role) == 0) {
                continue;
            }
            if (groupStart >= 0 && (!in || t.aCt[a] != groupCt)) {
                long distinct = 0;
                for (long x = groupStart; x < i; x++) {
                    int b = FeatureTape.actSlot(x);
                    if ((t.aRole[b] & role) == 0) {
                        continue;
                    }
                    boolean dupCell = false;
                    for (long y = groupStart; y < x; y++) {
                        int c = FeatureTape.actSlot(y);
                        if ((t.aRole[c] & role) != 0 && cellOf(t, c) == cellOf(t, b)) {
                            dupCell = true;
                            break;
                        }
                    }
                    if (!dupCell) {
                        distinct++;
                    }
                }
                best = maxOf(best, distinct);
                groupStart = -1;
            }
            if (!in) {
                break;
            }
            if (groupStart < 0) {
                groupStart = i;
                groupCt = t.aCt[a];
            }
        }
        return best;
    }

    void surround(FeatureTape t, long from, long to, double[] r) {
        clear();
        Bag ang = bags[0];
        long hidden = 0;
        long hiddenN = 0;
        long center = 0;
        long centerN = 0;
        long back = 0;
        long backN = 0;
        long noSwing = 0;
        long noSwingN = 0;
        long wall = 0;
        long wallN = 0;
        long firstCt = Long.MIN_VALUE;
        long lastCt = Long.MIN_VALUE;
        long rings = 0;
        boolean tickValid = true;
        boolean turnValid = true;
        double need = 0.0;
        double actual = 0.0;
        int prev = -1;
        for (long i = t.firstAct(from); i < t.actCount; i++) {
            int a = FeatureTape.actSlot(i);
            if (t.aSeq[a] > to) {
                break;
            }
            if ((t.aRole[a] & Signal.ROLE_RING) == 0) {
                continue;
            }
            rings++;
            if (!t.aTickValid[a]) {
                tickValid = false;
            }
            if (firstCt == Long.MIN_VALUE) {
                firstCt = t.aCt[a];
            }
            lastCt = t.aCt[a];
            ang.add(t.aAngPost[a]);
            if (t.aHidden[a] >= 0) {
                hiddenN++;
                hidden += t.aHidden[a];
            }
            if (t.aCenter[a] >= 0) {
                centerN++;
                center += t.aCenter[a];
            }
            if (t.aWall[a] >= 0) {
                wallN++;
                wall += t.aWall[a];
            }
            if (isFinal(t, a)) {
                backN++;
                back += t.aSwapBack[a];
                noSwingN++;
                if (t.aSwings[a] == 0) {
                    noSwing++;
                }
            }
            boolean ok = Double.isFinite(t.aNeedX[a]) && Double.isFinite(t.aPostYaw[a]);
            if (!ok) {
                turnValid = false;
            }
            if (prev >= 0 && turnValid) {
                if (t.aGen[prev] != t.aGen[a]) {
                    turnValid = false;
                } else {
                    need += Geo.angle(t.aNeedX[prev], t.aNeedY[prev], t.aNeedZ[prev], t.aNeedX[a], t.aNeedY[a],
                            t.aNeedZ[a]);
                    actual += path(t, prev, a);
                }
            }
            prev = a;
        }
        int k = 0;
        r[k++] = perCtDistinctCells(t, from, to, Signal.ROLE_RING);
        r[k++] = rings >= 2 && tickValid ? lastCt - firstCt : Double.NaN;
        r[k++] = rings >= 2 && turnValid ? need / (actual + 1.0) : Double.NaN;
        r[k++] = ang.median();
        r[k++] = share(hidden, hiddenN);
        r[k++] = share(center, centerN);
        r[k++] = share(back, backN);
        r[k++] = share(noSwing, noSwingN);
        r[k++] = share(wall, wallN);
    }

    private static double path(FeatureTape t, int from, int to) {
        double py = t.aPostYaw[from];
        double pp = t.aPostPitch[from];
        double total = 0.0;
        long fromSeq = t.aSeq[from];
        long toSeq = t.aSeq[to];
        for (long j = t.firstRot(fromSeq + 1); j < t.rotCount; j++) {
            int r = FeatureTape.rotSlot(j);
            if (t.rSeq[r] >= toSeq) {
                break;
            }
            total += Geo.angle(Geo.lookX(py, pp), Geo.lookY(py, pp), Geo.lookZ(py, pp),
                    Geo.lookX(t.rYaw[r], t.rPitch[r]), Geo.lookY(t.rYaw[r], t.rPitch[r]),
                    Geo.lookZ(t.rYaw[r], t.rPitch[r]));
            py = t.rYaw[r];
            pp = t.rPitch[r];
        }
        double ty = t.aPostYaw[to];
        double tp = t.aPostPitch[to];
        total += Geo.angle(Geo.lookX(py, pp), Geo.lookY(py, pp), Geo.lookZ(py, pp), Geo.lookX(ty, tp),
                Geo.lookY(ty, tp), Geo.lookZ(ty, tp));
        return total;
    }

    void web(FeatureTape t, long from, long to, double[] r) {
        clear();
        Bag ang = bags[0];
        long hidden = 0;
        long hiddenN = 0;
        long wall = 0;
        long wallN = 0;
        long back = 0;
        long backN = 0;
        long center = 0;
        long centerN = 0;
        long mismatch = 0;
        long mismatchN = 0;
        double dist = Double.NaN;
        for (long i = t.firstAct(from); i < t.actCount; i++) {
            int a = FeatureTape.actSlot(i);
            if (t.aSeq[a] > to) {
                break;
            }
            if ((t.aRole[a] & Signal.ROLE_WEB) == 0) {
                continue;
            }
            ang.add(t.aAngPost[a]);
            if (Double.isFinite(t.aDistRel[a])) {
                dist = maxOf(dist, t.aDistRel[a]);
            }
            if (t.aWebStand[a] == 1) {
                continue;
            }
            if (t.aHidden[a] >= 0) {
                hiddenN++;
                hidden += t.aHidden[a];
            }
            if (t.aWall[a] >= 0) {
                wallN++;
                wall += t.aWall[a];
            }
            if (isFinal(t, a)) {
                backN++;
                back += t.aSwapBack[a];
            }
            if (t.aCenter[a] >= 0) {
                centerN++;
                center += t.aCenter[a];
            }
            if (t.aMismatch[a] >= 0) {
                mismatchN++;
                mismatch += t.aMismatch[a];
            }
        }
        int k = 0;
        r[k++] = ang.median();
        r[k++] = share(hidden, hiddenN);
        r[k++] = share(wall, wallN);
        r[k++] = share(back, backN);
        r[k++] = perCtDistinctCells(t, from, to, Signal.ROLE_WEB);
        r[k++] = share(center, centerN);
        r[k++] = dist;
        r[k++] = share(mismatch, mismatchN);
    }

    private static int kindBit(FeatureTape t, int a) {
        byte k = t.aKind[a];
        int bits = 0;
        if (k == FeatureTape.K_HELD) {
            bits |= 1;
        }
        if (crystalPlace(t, a)) {
            bits |= 2;
        }
        if (crystalAttack(t, a)) {
            bits |= 4;
        }
        if (obsidianPlace(t, a)) {
            bits |= 8;
        }
        if (k == FeatureTape.K_DIG_START) {
            bits |= 16;
        }
        if (k == FeatureTape.K_SWAPF) {
            bits |= 32;
        }
        if (k == FeatureTape.K_WCLICK) {
            bits |= 64;
        }
        return bits;
    }

    void general(FeatureTape t, long from, long to, double[] r) {
        clear();
        Bag ret = bags[0];
        long repeat = 0;
        long repeatN = 0;
        long back = 0;
        long backN = 0;
        long swapBefore = 0;
        long swapBeforeN = 0;
        long tool = 0;
        long toolN = 0;
        long digWall = 0;
        long digWallN = 0;
        long digMismatch = 0;
        long digMismatchN = 0;
        double digDist = Double.NaN;
        long facts = 0;
        double hicMax = Double.NaN;
        double kindsMax = Double.NaN;
        long wclickCts = 0;
        long groupStart = -1;
        long groupCt = Long.MIN_VALUE;
        long held = 0;
        int kinds = 0;
        boolean wclick = false;
        boolean key = false;
        long end = t.actCount;
        for (long i = t.firstAct(from); i <= end; i++) {
            int a = i < end ? FeatureTape.actSlot(i) : -1;
            boolean in = i < end && t.aSeq[a] <= to;
            if (groupStart >= 0 && (!in || t.aCt[a] != groupCt)) {
                hicMax = maxOf(hicMax, held);
                kindsMax = maxOf(kindsMax, Integer.bitCount(kinds));
                if (wclick && key) {
                    wclickCts++;
                }
                groupStart = -1;
            }
            if (!in) {
                break;
            }
            if (groupStart < 0) {
                groupStart = i;
                groupCt = t.aCt[a];
                held = 0;
                kinds = 0;
                wclick = false;
                key = false;
            }
            facts++;
            byte k = t.aKind[a];
            kinds |= kindBit(t, a);
            if (k == FeatureTape.K_HELD) {
                held++;
                if (t.aRepeat[a] >= 0) {
                    repeatN++;
                    repeat += t.aRepeat[a];
                }
            }
            if (k == FeatureTape.K_WCLICK && t.aWindow0[a] == 1) {
                wclick = true;
            }
            if (FeatureTape.keyAction(k)) {
                key = true;
                if (isFinal(t, a)) {
                    backN++;
                    back += t.aSwapBack[a];
                }
                swapBeforeN++;
                swapBefore += t.aSwapBefore[a];
                ret.add(t.aRet[a]);
            }
            if (k == FeatureTape.K_DIG_START) {
                if (t.aTool[a] >= 0) {
                    toolN++;
                    tool += t.aTool[a];
                }
                if (t.aWall[a] >= 0) {
                    digWallN++;
                    digWall += t.aWall[a];
                }
                if (t.aMismatch[a] >= 0) {
                    digMismatchN++;
                    digMismatch += t.aMismatch[a];
                }
                if (Double.isFinite(t.aDistRel[a])) {
                    digDist = maxOf(digDist, t.aDistRel[a]);
                }
            }
        }
        double movesMax = Double.NaN;
        long rots = 0;
        long wraps = 0;
        long flicks = 0;
        long rgStart = -1;
        long rgCt = Long.MIN_VALUE;
        long rgCount = 0;
        for (long j = t.firstRot(from); j < t.rotCount; j++) {
            int q = FeatureTape.rotSlot(j);
            if (t.rSeq[q] > to) {
                break;
            }
            rots++;
            if (Double.isFinite(t.rDyaw[q]) && Math.abs(t.rDyaw[q]) >= 300.0) {
                wraps++;
            }
            if (Math.abs(t.rPitch[q]) == 90.0 && j + 1 < t.rotCount) {
                int nx = FeatureTape.rotSlot(j + 1);
                if (t.rGen[nx] == t.rGen[q] && Double.isFinite(t.rDpitch[nx]) && Math.abs(t.rDpitch[nx]) >= 30.0) {
                    flicks++;
                }
            }
            if (t.rTickValid[q] && !t.rLegacy[q]) {
                if (rgStart >= 0 && t.rCt[q] == rgCt) {
                    rgCount++;
                } else {
                    rgStart = j;
                    rgCt = t.rCt[q];
                    rgCount = 1;
                }
                movesMax = maxOf(movesMax, rgCount);
            }
        }
        int k = 0;
        r[k++] = share(repeat, repeatN);
        r[k++] = facts > 0 ? hicMax : Double.NaN;
        r[k++] = share(back, backN);
        r[k++] = share(swapBefore, swapBeforeN);
        r[k++] = facts > 0 ? wclickCts : Double.NaN;
        r[k++] = facts > 0 ? kindsMax : Double.NaN;
        r[k++] = share(tool, toolN);
        r[k++] = share(digWall, digWallN);
        r[k++] = share(digMismatch, digMismatchN);
        r[k++] = digDist;
        r[k++] = ret.median();
        r[k++] = movesMax;
        r[k++] = rots > 0 ? wraps : Double.NaN;
        r[k++] = rots > 0 ? flicks : Double.NaN;
    }
}
