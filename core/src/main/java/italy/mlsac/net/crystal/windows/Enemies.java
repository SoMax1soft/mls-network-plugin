// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.windows;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

final class Enemies {

    static final int MAX = 128;
    static final long STALE_TICKS = 1;
    static final long FORGET_TICKS = 40;

    record Enemy(int id, double x, double y, double z, double width, double height, double dist, boolean valid,
            long tick) {

        double boxDistance(double px, double py, double pz) {
            double hw = (Double.isFinite(width) && width > 0 ? width : 0.6) / 2.0;
            double h = Double.isFinite(height) && height > 0 ? height : 1.8;
            double dx = Math.max(Math.max(x - hw - px, 0), px - (x + hw));
            double dy = Math.max(Math.max(y - py, 0), py - (y + h));
            double dz = Math.max(Math.max(z - hw - pz, 0), pz - (z + hw));
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
    }

    record Near(int id, double dist) {
    }

    private final Map<Integer, Enemy> byId = new HashMap<>();
    private long selfTick = Long.MIN_VALUE;
    private boolean hasSelf;
    private double sx;
    private double sy;
    private double sz;
    private double sw = 0.6;

    void self(Signal s) {
        selfTick = s.serverTick;
        if (Double.isFinite(s.x) && Double.isFinite(s.y) && Double.isFinite(s.z)) {
            hasSelf = true;
            sx = s.x;
            sy = s.y;
            sz = s.z;
            sw = Double.isFinite(s.width) && s.width > 0 ? s.width : 0.6;
        }
        if (byId.size() > 16) {
            Iterator<Enemy> it = byId.values().iterator();
            while (it.hasNext()) {
                if (it.next().tick() < selfTick - FORGET_TICKS) {
                    it.remove();
                }
            }
        }
    }

    void other(Signal s) {
        if (s.entityId < 0) {
            return;
        }
        if (byId.size() >= MAX && !byId.containsKey(s.entityId)) {
            return;
        }
        boolean valid = s.alive && s.gameMode != 3 && Double.isFinite(s.x) && Double.isFinite(s.y)
                && Double.isFinite(s.z);
        byId.put(s.entityId, new Enemy(s.entityId, s.x, s.y, s.z, s.width, s.height, s.dist, valid,
                s.serverTick));
    }

    void clear() {
        byId.clear();
    }

    boolean hasSelf() {
        return hasSelf;
    }

    double selfX() {
        return sx;
    }

    double selfY() {
        return sy;
    }

    double selfZ() {
        return sz;
    }

    double selfWidth() {
        return sw;
    }

    private boolean current(Enemy e) {
        return e.valid() && selfTick != Long.MIN_VALUE && e.tick() >= selfTick - STALE_TICKS;
    }

    List<Near> within(double radius) {
        List<Near> out = new ArrayList<>();
        for (Enemy e : byId.values()) {
            if (current(e) && Double.isFinite(e.dist()) && e.dist() <= radius) {
                out.add(new Near(e.id(), e.dist()));
            }
        }
        out.sort((a, b) -> a.dist() != b.dist() ? Double.compare(a.dist(), b.dist())
                : Integer.compare(a.id(), b.id()));
        return out;
    }

    Near nearest(double radius) {
        List<Near> all = within(radius);
        return all.isEmpty() ? null : all.get(0);
    }

    Near nearestToPoint(double px, double py, double pz, double radius) {
        Near best = null;
        for (Enemy e : byId.values()) {
            if (!current(e)) {
                continue;
            }
            double d = e.boxDistance(px, py, pz);
            if (d <= radius && (best == null || d < best.dist() || (d == best.dist() && e.id() < best.id()))) {
                best = new Near(e.id(), d);
            }
        }
        return best;
    }
}
