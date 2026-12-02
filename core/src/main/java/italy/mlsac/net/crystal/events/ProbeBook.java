// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.events;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ProbeBook {

    public static final int REASON_TICK = 0;
    public static final int REASON_STIMULUS = 1;
    public static final int MAX_IN_FLIGHT = 512;
    public static final int MAX_UNBOUND = 4096;

    public interface Out {

        void ping(Ping ping);

        void stimulus(Stimulus stimulus);
    }

    public static final class Ping {

        final long txn;
        final int id;
        final int reason;
        final Stamp stamp;
        long writtenNs = -1;
        long pongNs = -1;
        long pongClientTick = -1;
        long pongMoves = -1;
        boolean answered;
        final List<Stimulus> bound;

        Ping(long txn, int id, int reason, Stamp stamp, List<Stimulus> bound) {
            this.txn = txn;
            this.id = id;
            this.reason = reason;
            this.stamp = stamp;
            this.bound = bound;
        }

        public long txn() {
            return txn;
        }

        public int id() {
            return id;
        }

        public int reason() {
            return reason;
        }

        public Stamp stamp() {
            return stamp;
        }

        public long writtenNs() {
            return writtenNs;
        }

        public long pongNs() {
            return pongNs;
        }

        public long pongClientTick() {
            return pongClientTick;
        }

        public long pongMoves() {
            return pongMoves;
        }

        public boolean answered() {
            return answered;
        }
    }

    private final Out out;
    private final int perTick;
    private final ArrayDeque<Ping> inFlight = new ArrayDeque<>();
    private List<Stimulus> unbound = new ArrayList<>();
    private final Set<Integer> requested = new HashSet<>();
    private long txnCounter;
    private long ackTxn;
    private int extraThisTick;
    private boolean probePending;
    private long unprobed;
    private long extraSent;
    private long lost;

    public ProbeBook(Out out, int perTick) {
        this.out = out;
        this.perTick = Math.max(0, perTick);
    }

    public long sentTxn() {
        return txnCounter;
    }

    public long ackTxn() {
        return ackTxn;
    }

    public void add(Stimulus stimulus) {
        unbound.add(stimulus);
        if (unbound.size() > MAX_UNBOUND) {
            Stimulus oldest = unbound.remove(0);
            unprobed++;
            out.stimulus(oldest);
        }
    }

    public boolean wantProbe(List<Stimulus> written) {
        if (probePending || extraThisTick >= perTick) {
            return false;
        }
        for (Stimulus s : written) {
            if (s.wantsProbe && s.probeTxn < 0) {
                extraThisTick++;
                probePending = true;
                return true;
            }
        }
        return false;
    }

    public void probeRequested(int id) {
        requested.add(id);
    }

    public void probeFailed() {
        probePending = false;
    }

    public Ping queued(int id, Stamp stamp) {
        long txn = ++txnCounter;
        boolean extra = requested.remove(id);
        if (extra) {
            probePending = false;
            extraSent++;
        }
        List<Stimulus> bind = unbound;
        unbound = new ArrayList<>();
        int reason = extra ? REASON_STIMULUS : REASON_TICK;
        for (Stimulus s : bind) {
            s.probeTxn = txn;
            s.probeId = id;
            s.probeExtra = extra ? 1 : 0;
        }
        Ping ping = new Ping(txn, id, reason, stamp, bind);
        inFlight.addLast(ping);
        while (inFlight.size() > MAX_IN_FLIGHT) {
            Ping old = inFlight.pollFirst();
            lost++;
            finish(old, false, -1, -1, -1);
        }
        return ping;
    }

    public void written(int id, long elapsedNs) {
        for (Ping ping : inFlight) {
            if (ping.id == id && ping.writtenNs < 0) {
                ping.writtenNs = elapsedNs;
                for (Stimulus s : ping.bound) {
                    s.probeWriteNs = elapsedNs;
                }
                return;
            }
        }
    }

    public boolean answered(int id, long elapsedNs, long clientTick, long moves) {
        boolean known = false;
        for (Ping ping : inFlight) {
            if (ping.id == id) {
                known = true;
                break;
            }
        }
        if (!known) {
            return false;
        }
        Ping head;
        do {
            head = inFlight.pollFirst();
            if (head == null) {
                break;
            }
            if (head.id == id) {
                ackTxn = head.txn;
                head.answered = true;
                finish(head, true, elapsedNs, clientTick, moves);
                break;
            }
            lost++;
            finish(head, false, elapsedNs, clientTick, moves);
        } while (true);
        return true;
    }

    private void finish(Ping ping, boolean exact, long pongNs, long clientTick, long moves) {
        if (exact) {
            ping.pongNs = pongNs;
            ping.pongClientTick = clientTick;
            ping.pongMoves = moves;
        }
        out.ping(ping);
        for (Stimulus s : ping.bound) {
            s.pongNs = pongNs;
            s.pongClientTick = pongNs < 0 ? -1 : clientTick;
            s.pongMoves = pongNs < 0 ? -1 : moves;
            s.pongExact = pongNs < 0 ? -1 : exact ? 1 : 0;
            out.stimulus(s);
        }
    }

    public void tick() {
        extraThisTick = 0;
        probePending = false;
    }

    public void reset() {
        while (!inFlight.isEmpty()) {
            lost++;
            finish(inFlight.pollFirst(), false, -1, -1, -1);
        }
        requested.clear();
        probePending = false;
    }

    public void close() {
        reset();
        for (Stimulus s : unbound) {
            unprobed++;
            out.stimulus(s);
        }
        unbound = new ArrayList<>();
    }

    public int inFlight() {
        return inFlight.size();
    }

    public int unboundCount() {
        return unbound.size();
    }

    public long unprobed() {
        return unprobed;
    }

    public long extraSent() {
        return extraSent;
    }

    public long lost() {
        return lost;
    }
}
