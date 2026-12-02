// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.events;

public final class EventRow {

    private final EventTable table;
    private final Object[] values;

    EventRow(EventTable table) {
        this.table = table;
        this.values = new Object[table.columns().size()];
    }

    public EventTable table() {
        return table;
    }

    public EventRow set(String column, Object value) {
        values[table.index(column)] = value;
        return this;
    }

    public Object get(String column) {
        return values[table.index(column)];
    }

    public EventRow stamp(Stamp stamp) {
        set("seq", stamp.seq());
        set("segment_id", stamp.segment());
        set("elapsed_ns", stamp.elapsedNs());
        set("server_tick", stamp.serverTick());
        set("client_tick", stamp.clientTick());
        set("moves", stamp.moves());
        set("phase_ns", stamp.phaseNs());
        set("sent_txn", stamp.sentTxn());
        set("ack_txn", stamp.ackTxn());
        return this;
    }

    public String csv(int isCheating) {
        StringBuilder out = new StringBuilder(values.length * 8 + 8);
        out.append(isCheating);
        for (Object value : values) {
            out.append(',');
            append(out, value);
        }
        return out.toString();
    }

    public static void append(StringBuilder out, Object v) {
        if (v == null) {
            return;
        }
        if (v instanceof Boolean b) {
            out.append(b ? '1' : '0');
        } else if (v instanceof Long l) {
            out.append(l.longValue());
        } else if (v instanceof Integer i) {
            out.append(i.intValue());
        } else if (v instanceof Double d) {
            double x = d;
            if (Double.isFinite(x)) {
                if (x == Math.rint(x) && Math.abs(x) < 1e15) {
                    out.append((long) x);
                } else {
                    out.append(x);
                }
            }
        } else if (v instanceof Float f) {
            float x = f;
            if (Float.isFinite(x)) {
                if (x == Math.rint(x) && Math.abs(x) < 1e7) {
                    out.append((long) x);
                } else {
                    out.append(x);
                }
            }
        } else if (v instanceof CharSequence s) {
            if (plain(s)) {
                out.append(s);
            } else {
                out.append(clean(s));
            }
        } else {
            out.append(v);
        }
    }

    private static boolean plain(CharSequence s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == ',' || Character.isISOControl(c)) {
                return false;
            }
        }
        return true;
    }

    public static String clean(CharSequence s) {
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == ',') {
                out.append(';');
            } else if (c == '\n' || c == '\r' || c == '\t' || Character.isISOControl(c)) {
                out.append(' ');
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }
}
