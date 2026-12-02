// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.grid;

import static italy.mlsac.net.crystal.windows.Signals.integer;
import static italy.mlsac.net.crystal.windows.Signals.lng;
import static italy.mlsac.net.crystal.windows.Signals.num;
import static italy.mlsac.net.crystal.windows.Signals.str;

import italy.mlsac.net.crystal.events.EventRow;
import italy.mlsac.net.crystal.features.FeatureTape;
import java.util.Set;

public final class GridRows {
    private static final Set<String> SERVER_SKIP = Set.of("held_event", "interact_event", "inventory_open",
            "inventory_close");

    private GridRows() {
    }

    public static GridRow from(EventRow row) {
        if (row == null) {
            return null;
        }
        switch (row.table().name()) {
            case "actions":
                return action(row);
            case "stimuli":
                return stimulus(row);
            case "moves":
                return move(row);
            case "server":
                return server(row);
            case "context":
                return context(row);
            case "pings":
                return txn(row, GridRow.Role.PING);
            case "pongs":
                return txn(row, GridRow.Role.PONG);
            default:
                return null;
        }
    }

    private static GridRow event(EventRow row) {
        GridRow g = new GridRow(GridRow.Role.EVENT, lng(row.get("seq"), -1), lng(row.get("elapsed_ns"), 0));
        long clientTick = lng(row.get("client_tick"), -1);
        g.ct = clientTick >= 0 ? clientTick : lng(row.get("moves"), -1);
        double p = num(row.get("sent_txn")) - num(row.get("ack_txn"));
        p = Double.isNaN(p) ? 0.0 : Math.max(p, 0.0);
        g.pending = (float) (Math.min(Math.max(p, 0.0), 20.0) / 5.0);
        return g;
    }

    private static GridRow action(EventRow row) {
        GridRow g = event(row);
        String kind = str(row.get("kind"));
        String action = str(row.get("action"));
        boolean sub = kind.equals("dig") || kind.equals("interact") || kind.equals("entity_action");
        g.type = "a:" + kind + (sub ? ":" + action : "");
        g.item = integer(row.get("item_class"), -1);
        g.entityId = integer(row.get("entity_id"), -1);
        g.attackCrystal = kind.equals("interact") && action.equals("attack")
                && integer(row.get("entity_class"), -1) == 1;
        g.action = true;
        g.window = integer(row.get("window"), -1);
        g.mode = str(row.get("mode"));
        g.button = integer(row.get("button"), -1);
        g.totemToOffhand = kind.equals("window_click") && FeatureTape.changedPutsTotemInOffhand(str(row.get("changed")));
        g.mainClass = integer(row.get("main_class"), -1);
        g.offClass = integer(row.get("off_class"), -1);
        g.tickKnown = lng(row.get("client_tick"), -1) >= 0;
        g.place = kind.equals("place");
        g.heldSlot = kind.equals("held_slot");
        if (g.attackCrystal) {
            g.entityX = CsvFloat.value(row.get("entity_x"));
            g.entityY = CsvFloat.value(row.get("entity_y"));
            g.entityZ = CsvFloat.value(row.get("entity_z"));
            g.ageTicks = num(row.get("entity_age_ticks"));
        }
        return g;
    }

    private static GridRow stimulus(EventRow row) {
        GridRow g = event(row);
        String kind = str(row.get("kind"));
        g.stimulus = true;
        int entityClass = integer(row.get("entity_class"), -1);
        switch (kind) {
            case "spawn", "destroy", "status", "damage" -> g.type = "s:" + kind + ":" + entityClass
                    + (selfFlag(row.get("self")) ? "s" : "");
            case "block" -> g.type = "s:block:" + integer(row.get("block_new"), -1);
            default -> g.type = "s:" + kind;
        }
        g.item = integer(row.get("item_class"), -1);
        g.entityId = integer(row.get("entity_id"), -1);
        g.spawnCrystal = kind.equals("spawn") && entityClass == 1;
        g.selfPop = kind.equals("status") && integer(row.get("value"), -1) == 35 && selfFlag(row.get("self"));
        return g;
    }

    private static boolean selfFlag(Object v) {
        if (v == null) {
            return false;
        }
        double d = num(v);
        return d == 1.0;
    }

    private static GridRow move(EventRow row) {
        if (!str(row.get("kind")).equals("move")) {
            return null;
        }
        GridRow g = event(row);
        String t = "m:" + (num(row.get("has_rot")) == 1.0 ? "r" : "") + (num(row.get("has_pos")) == 1.0 ? "p" : "");
        g.type = t.equals("m:") ? "m:none" : t;
        if (num(row.get("has_rot")) == 1.0) {
            g.rotation = true;
            g.yaw = CsvFloat.value(row.get("yaw"));
            g.pitch = CsvFloat.value(row.get("pitch"));
        }
        return g;
    }

    private static GridRow server(EventRow row) {
        String kind = str(row.get("kind"));
        if (SERVER_SKIP.contains(kind)) {
            return null;
        }
        GridRow g = event(row);
        g.type = "v:" + kind;
        g.item = integer(row.get("item_class"), -1);
        return g;
    }

    private static GridRow txn(EventRow row, GridRow.Role role) {
        GridRow g = new GridRow(role, lng(row.get("seq"), -1), lng(row.get("elapsed_ns"), 0));
        g.txn = lng(row.get("txn"), -1);
        long clientTick = lng(row.get("client_tick"), -1);
        g.ct = clientTick >= 0 ? clientTick : lng(row.get("moves"), -1);
        return g;
    }

    private static GridRow context(EventRow row) {
        GridRow g = new GridRow(GridRow.Role.CONTEXT, lng(row.get("seq"), -1), lng(row.get("elapsed_ns"), 0));
        g.refSeq = lng(row.get("ref_seq"), -1);
        double ex = CsvFloat.value(row.get("eye_x"));
        double ey = CsvFloat.value(row.get("eye_y"));
        double ez = CsvFloat.value(row.get("eye_z"));
        double tx = CsvFloat.value(row.get("target_x")) - ex;
        double ty = CsvFloat.value(row.get("target_y")) - ey;
        double tz = CsvFloat.value(row.get("target_z")) - ez;
        double postSource = num(row.get("post_source"));
        boolean postOk = !Double.isNaN(postSource) && postSource > 0;
        double yawPost = CsvFloat.value(row.get("yaw_post"));
        double pitchPost = CsvFloat.value(row.get("pitch_post"));
        double yawPre = CsvFloat.value(row.get("yaw_pre"));
        double pitchPre = CsvFloat.value(row.get("pitch_pre"));
        double angPost = postOk ? angle(yawPost, pitchPost, tx, ty, tz) : Double.NaN;
        double angPre = angle(yawPre, pitchPre, tx, ty, tz);
        g.eyeX = ex;
        g.eyeY = ey;
        g.eyeZ = ez;
        g.yawPre = yawPre;
        g.pitchPre = pitchPre;
        g.yawPost = yawPost;
        g.pitchPost = pitchPost;
        g.postKnown = postOk;
        double a = Double.isNaN(angPost) ? Double.NaN : Math.min(Math.max(angPost, 0.0), 180.0) / 30.0;
        double s = angPre - angPost;
        s = Double.isNaN(s) ? Double.NaN : Math.min(Math.max(s, -90.0), 90.0) / 30.0;
        double tw = CsvFloat.value(row.get("through_wall"));
        tw = Double.isNaN(tw) ? 0.0 : Math.max(tw, 0.0);
        double fv = num(row.get("face_visible"));
        g.angPost = (float) (Double.isNaN(a) ? 0.0 : a);
        g.snap = (float) (Double.isNaN(s) ? 0.0 : s);
        g.wall = (float) tw;
        g.faceHidden = !Double.isNaN(fv) && fv == 0.0;
        return g;
    }

    static double angle(double yaw, double pitch, double bx, double by, double bz) {
        double y = Math.toRadians(yaw);
        double p = Math.toRadians(pitch);
        double ax = -Math.sin(y) * Math.cos(p);
        double ay = -Math.sin(p);
        double az = Math.cos(y) * Math.cos(p);
        double cx = ay * bz - az * by;
        double cy = az * bx - ax * bz;
        double cz = ax * by - ay * bx;
        double n = Math.sqrt(cx * cx + cy * cy + cz * cz);
        double d = ax * bx + ay * by + az * bz;
        return Math.toDegrees(Math.atan2(n, d));
    }
}
