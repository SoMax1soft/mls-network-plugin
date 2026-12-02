// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.windows;

import italy.mlsac.net.crystal.events.Codes;
import italy.mlsac.net.crystal.events.EventRow;

public final class Signals {
    private Signals() {
    }

    public static Signal from(EventRow row) {
        if (row == null) {
            return null;
        }
        String table = row.table().name();
        switch (table) {
            case "actions":
                return action(row);
            case "stimuli":
                return stimulus(row);
            case "server":
                return server(row);
            case "players":
                return player(row);
            case "markers":
                return marker(row);
            case "moves":
                return move(row);
            case "pings":
                return ping(row, Signal.Type.PING);
            case "pongs":
                return ping(row, Signal.Type.PONG);
            case "context":
                return context(row);
            default:
                return null;
        }
    }

    private static Signal base(Signal.Type type, EventRow row) {
        Signal s = new Signal(type, lng(row.get("seq"), -1), lng(row.get("segment_id"), -1),
                lng(row.get("elapsed_ns"), 0), lng(row.get("server_tick"), -1));
        s.clientTick = lng(row.get("client_tick"), -1);
        s.moves = lng(row.get("moves"), -1);
        s.phaseNs = lng(row.get("phase_ns"), -1);
        s.sentTxn = lng(row.get("sent_txn"), -1);
        s.ackTxn = lng(row.get("ack_txn"), -1);
        return s;
    }

    private static Signal move(EventRow row) {
        String kind = str(row.get("kind"));
        if (kind.equals("tick_end")) {
            Signal s = base(Signal.Type.TICK_END, row);
            s.kind = kind;
            return s;
        }
        Signal s = base(Signal.Type.MOVE, row);
        s.kind = kind;
        s.hasRot = bool(row.get("has_rot"));
        s.hasPos = bool(row.get("has_pos"));
        s.cancelled = bool(row.get("cancelled"));
        if (s.hasRot) {
            s.yaw = num(row.get("yaw"));
            s.pitch = num(row.get("pitch"));
            s.hasRot = Double.isFinite(s.yaw) && Double.isFinite(s.pitch);
        }
        if (s.hasPos) {
            s.x = num(row.get("x"));
            s.y = num(row.get("y"));
            s.z = num(row.get("z"));
        }
        return s;
    }

    private static Signal ping(EventRow row, Signal.Type type) {
        Signal s = base(type, row);
        s.txn = lng(row.get("txn"), -1);
        return s;
    }

    private static Signal context(EventRow row) {
        Signal s = base(Signal.Type.CONTEXT, row);
        s.refSeq = lng(row.get("ref_seq"), -1);
        s.kind = str(row.get("ref_kind"));
        s.worldValid = integer(row.get("world_valid"), -1);
        s.eyeX = num(row.get("eye_x"));
        s.eyeY = num(row.get("eye_y"));
        s.eyeZ = num(row.get("eye_z"));
        s.reachBlock = num(row.get("reach_block"));
        s.reachEntity = num(row.get("reach_entity"));
        s.yawPre = num(row.get("yaw_pre"));
        s.pitchPre = num(row.get("pitch_pre"));
        s.yawPost = num(row.get("yaw_post"));
        s.pitchPost = num(row.get("pitch_post"));
        s.postSource = integer(row.get("post_source"), -1);
        s.targetX = num(row.get("target_x"));
        s.targetY = num(row.get("target_y"));
        s.targetZ = num(row.get("target_z"));
        s.targetDist = num(row.get("target_dist"));
        s.faceVisible = integer(row.get("face_visible"), -1);
        s.throughWall = integer(row.get("through_wall"), -1);
        s.postHit = integer(row.get("post_hit"), -1);
        s.blockClass = integer(row.get("block_class"), -1);
        s.eyeHeight = num(row.get("eye_height"));
        return s;
    }

    private static Signal action(EventRow row) {
        Signal s = base(Signal.Type.ACTION, row);
        s.kind = str(row.get("kind"));
        s.action = str(row.get("action"));
        s.mode = str(row.get("mode"));
        s.item = str(row.get("item"));
        s.itemClass = integer(row.get("item_class"), Codes.UNKNOWN);
        s.cancelled = bool(row.get("cancelled"));
        s.mainClass = integer(row.get("main_class"), Codes.UNKNOWN);
        s.offClass = integer(row.get("off_class"), Codes.UNKNOWN);
        s.hand = integer(row.get("hand"), -1);
        s.slot = integer(row.get("slot"), -1);
        s.prevSlot = integer(row.get("prev_slot"), -1);
        s.button = integer(row.get("button"), -1);
        s.window = integer(row.get("window"), -1);
        s.inputFlags = integer(row.get("input_flags"), -1);
        s.insideBlock = integer(row.get("inside_block"), -1);
        s.entityState = integer(row.get("entity_state"), -1);
        s.cursorX = num(row.get("cursor_x"));
        s.cursorY = num(row.get("cursor_y"));
        s.cursorZ = num(row.get("cursor_z"));
        s.entityX = num(row.get("entity_x"));
        s.entityY = num(row.get("entity_y"));
        s.entityZ = num(row.get("entity_z"));
        if (s.kind.equals("window_click")) {
            s.changed = str(row.get("changed"));
        }
        Object x = row.get("x");
        Object y = row.get("y");
        Object z = row.get("z");
        if (present(x) && present(y) && present(z)) {
            s.hasBlock = true;
            s.bx = (int) Math.floor(num(x));
            s.by = (int) Math.floor(num(y));
            s.bz = (int) Math.floor(num(z));
        }
        s.face = integer(row.get("face"), -1);
        s.entityId = integer(row.get("entity_id"), -1);
        s.entityClass = integer(row.get("entity_class"), Codes.UNKNOWN);
        return s;
    }

    private static Signal stimulus(EventRow row) {
        String kind = str(row.get("kind"));
        int entityClass = integer(row.get("entity_class"), Codes.UNKNOWN);
        Signal s;
        switch (kind) {
            case "status" -> {
                if (integer(row.get("value"), -1) != 35 || !bool(row.get("self"))) {
                    return null;
                }
                s = base(Signal.Type.POP, row);
                s.self = true;
                s.value = 35;
            }
            case "spawn" -> {
                if (entityClass != Codes.ENTITY_END_CRYSTAL) {
                    return null;
                }
                s = base(Signal.Type.SPAWN, row);
                s.x = num(row.get("x"));
                s.y = num(row.get("y"));
                s.z = num(row.get("z"));
            }
            case "destroy" -> {
                if (entityClass != Codes.ENTITY_END_CRYSTAL) {
                    return null;
                }
                s = base(Signal.Type.DESTROY, row);
            }
            case "block" -> {
                int bn = integer(row.get("block_new"), Codes.UNKNOWN);
                int bo = integer(row.get("block_old"), Codes.UNKNOWN);
                if (bn != Codes.BLOCK_RESPAWN_ANCHOR && bo != Codes.BLOCK_RESPAWN_ANCHOR) {
                    return null;
                }
                Object x = row.get("x");
                Object y = row.get("y");
                Object z = row.get("z");
                if (!present(x) || !present(y) || !present(z)) {
                    return null;
                }
                s = base(Signal.Type.BLOCK, row);
                s.hasBlock = true;
                s.bx = (int) Math.floor(num(x));
                s.by = (int) Math.floor(num(y));
                s.bz = (int) Math.floor(num(z));
                s.blockNew = bn;
                s.blockOld = bo;
                s.charges = integer(row.get("charges"), -1);
            }
            default -> {
                return null;
            }
        }
        s.kind = kind;
        s.entityId = integer(row.get("entity_id"), -1);
        s.entityClass = entityClass;
        return s;
    }

    private static Signal server(EventRow row) {
        String kind = str(row.get("kind"));
        if (kind.equals("place_result")) {
            return placed(row);
        }
        if (!bool(row.get("entity_self"))) {
            return null;
        }
        Signal s;
        if (kind.equals("damage")) {
            s = base(Signal.Type.DAMAGE, row);
        } else if (kind.equals("resurrect")) {
            s = base(Signal.Type.RESURRECT, row);
        } else {
            return null;
        }
        s.kind = kind;
        s.cancelled = bool(row.get("cancelled"));
        s.cause = str(row.get("cause"));
        s.otherType = str(row.get("other_type"));
        s.otherSelf = bool(row.get("other_self"));
        return s;
    }

    private static Signal placed(EventRow row) {
        Object x = row.get("x");
        Object y = row.get("y");
        Object z = row.get("z");
        if (!present(x) || !present(y) || !present(z)) {
            return null;
        }
        Signal s = base(Signal.Type.PLACED, row);
        s.kind = "place_result";
        s.cancelled = bool(row.get("cancelled"));
        s.item = Codes.normalize(str(row.get("key")));
        s.otherType = str(row.get("other_type"));
        s.hand = integer(row.get("hand"), -1);
        s.hasBlock = true;
        s.bx = (int) Math.floor(num(x));
        s.by = (int) Math.floor(num(y));
        s.bz = (int) Math.floor(num(z));
        return s;
    }

    private static Signal player(EventRow row) {
        boolean self = bool(row.get("self"));
        Signal s = base(self ? Signal.Type.SELF : Signal.Type.OTHER, row);
        s.entityId = integer(row.get("entity_id"), -1);
        s.x = num(row.get("x"));
        s.y = num(row.get("y"));
        s.z = num(row.get("z"));
        s.width = num(row.get("width"));
        s.height = num(row.get("height"));
        s.alive = bool(row.get("alive"));
        s.gameMode = integer(row.get("game_mode"), -1);
        s.dist = num(row.get("dist"));
        return s;
    }

    private static Signal marker(EventRow row) {
        Signal s = base(Signal.Type.MARKER, row);
        s.kind = str(row.get("source"));
        s.text = str(row.get("text"));
        return s;
    }

    public static boolean present(Object v) {
        if (v == null) {
            return false;
        }
        if (v instanceof CharSequence cs) {
            return cs.length() > 0;
        }
        return !(v instanceof Number n) || Double.isFinite(n.doubleValue());
    }

    public static double num(Object v) {
        if (v == null) {
            return Double.NaN;
        }
        if (v instanceof Double d) {
            return Double.isFinite(d) ? d : Double.NaN;
        }
        if (v instanceof Float f) {
            return Float.isFinite(f) ? Double.parseDouble(Float.toString(f)) : Double.NaN;
        }
        if (v instanceof Number n) {
            return n.doubleValue();
        }
        if (v instanceof Boolean b) {
            return b ? 1 : 0;
        }
        String text = v.toString().trim();
        if (text.isEmpty()) {
            return Double.NaN;
        }
        try {
            double d = Double.parseDouble(text);
            return Double.isFinite(d) ? d : Double.NaN;
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    public static long lng(Object v, long fallback) {
        if (v == null) {
            return fallback;
        }
        if (v instanceof Long || v instanceof Integer || v instanceof Short || v instanceof Byte) {
            return ((Number) v).longValue();
        }
        if (v instanceof Boolean b) {
            return b ? 1 : 0;
        }
        if (v instanceof Number n) {
            double d = n.doubleValue();
            return Double.isFinite(d) ? (long) d : fallback;
        }
        String text = v.toString().trim();
        if (text.isEmpty()) {
            return fallback;
        }
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException e) {
            double d = num(text);
            return Double.isFinite(d) ? (long) d : fallback;
        }
    }

    public static int integer(Object v, int fallback) {
        long l = lng(v, fallback);
        return l > Integer.MAX_VALUE || l < Integer.MIN_VALUE ? fallback : (int) l;
    }

    public static boolean bool(Object v) {
        if (v instanceof Boolean b) {
            return b;
        }
        if (v instanceof CharSequence cs) {
            String t = cs.toString().trim();
            return t.equals("1") || t.equalsIgnoreCase("true");
        }
        return v instanceof Number n && n.doubleValue() != 0;
    }

    public static String str(Object v) {
        if (v == null) {
            return "";
        }
        return EventRow.clean(v.toString());
    }
}
