// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.events;

import java.util.UUID;

public final class Sight {

    public static final int HIT = 1;
    public static final int MISS = 0;
    public static final int UNKNOWN = -1;
    private static final double EPS = 1e-4;
    private static final int MAX_STEPS = 256;

    public record Pick(int status, int x, int y, int z, int face, double dist) {

        static final Pick MISSED = new Pick(MISS, 0, 0, 0, Codes.UNKNOWN, Double.NaN);
        static final Pick UNKNOWN_WORLD = new Pick(UNKNOWN, 0, 0, 0, Codes.UNKNOWN, Double.NaN);

        public boolean hit() {
            return status == HIT;
        }
    }

    private Sight() {
    }

    public static double[] look(float yawDeg, float pitchDeg) {
        double yaw = Math.toRadians(yawDeg);
        double pitch = Math.toRadians(pitchDeg);
        double cp = Math.cos(pitch);
        return new double[] {-Math.sin(yaw) * cp, -Math.sin(pitch), Math.cos(yaw) * cp};
    }

    private interface Visitor {

        boolean visit(int x, int y, int z, double tEnter);
    }

    private static boolean traverse(double ox, double oy, double oz, double dx, double dy, double dz,
            double length, Visitor visitor) {
        int x = (int) Math.floor(ox);
        int y = (int) Math.floor(oy);
        int z = (int) Math.floor(oz);
        int sx = dx > 0 ? 1 : dx < 0 ? -1 : 0;
        int sy = dy > 0 ? 1 : dy < 0 ? -1 : 0;
        int sz = dz > 0 ? 1 : dz < 0 ? -1 : 0;
        double tdx = sx == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dx);
        double tdy = sy == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dy);
        double tdz = sz == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0 / dz);
        double tmx = sx == 0 ? Double.POSITIVE_INFINITY : ((sx > 0 ? x + 1 - ox : ox - x) * tdx);
        double tmy = sy == 0 ? Double.POSITIVE_INFINITY : ((sy > 0 ? y + 1 - oy : oy - y) * tdy);
        double tmz = sz == 0 ? Double.POSITIVE_INFINITY : ((sz > 0 ? z + 1 - oz : oz - z) * tdz);
        double t = 0;
        for (int step = 0; step < MAX_STEPS && t <= length; step++) {
            if (!visitor.visit(x, y, z, t)) {
                return false;
            }
            if (tmx <= tmy && tmx <= tmz) {
                t = tmx;
                tmx += tdx;
                x += sx;
            } else if (tmy <= tmz) {
                t = tmy;
                tmy += tdy;
                y += sy;
            } else {
                t = tmz;
                tmz += tdz;
                z += sz;
            }
        }
        return true;
    }

    public static Pick pick(WorldView view, UUID world, double ox, double oy, double oz, double dx, double dy,
            double dz, double range) {
        return pick(view, world, ox, oy, oz, dx, dy, dz, range, 0, 0, 0, false);
    }

    public static Pick pick(WorldView view, UUID world, double ox, double oy, double oz, double dx, double dy,
            double dz, double range, int exX, int exY, int exZ, boolean exclude) {
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (!(len > 1e-9) || !Double.isFinite(ox + oy + oz)) {
            return Pick.UNKNOWN_WORLD;
        }
        double ux = dx / len, uy = dy / len, uz = dz / len;
        Pick[] found = {Pick.MISSED};
        boolean finished = traverse(ox, oy, oz, ux, uy, uz, range, (x, y, z, tEnter) -> {
            if (exclude && x == exX && y == exY && z == exZ) {
                return true;
            }
            WorldView.BlockShape shape = view.shape(world, x, y, z);
            if (shape == null) {
                found[0] = Pick.UNKNOWN_WORLD;
                return false;
            }
            double best = Double.POSITIVE_INFINITY;
            int bestFace = Codes.UNKNOWN;
            for (int i = 0; i < shape.boxCount(); i++) {
                double[] b = shape.boxes();
                double[] hit = slab(ox, oy, oz, ux, uy, uz, x + b[i * 6], y + b[i * 6 + 1], z + b[i * 6 + 2],
                        x + b[i * 6 + 3], y + b[i * 6 + 4], z + b[i * 6 + 5]);
                if (hit != null && hit[0] <= range && hit[0] < best) {
                    best = hit[0];
                    bestFace = (int) hit[1];
                }
            }
            if (best < Double.POSITIVE_INFINITY) {
                found[0] = new Pick(HIT, x, y, z, bestFace, best);
                return false;
            }
            return true;
        });
        return finished ? Pick.MISSED : found[0];
    }

    public static double rayBox(double ox, double oy, double oz, double dx, double dy, double dz, HitBox box,
            double range) {
        if (box == null) {
            return Double.NaN;
        }
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (!(len > 1e-9)) {
            return Double.NaN;
        }
        double[] hit = slab(ox, oy, oz, dx / len, dy / len, dz / len, box.minX(), box.minY(), box.minZ(),
                box.maxX(), box.maxY(), box.maxZ());
        return hit == null || hit[0] > range ? Double.NaN : hit[0];
    }

    static double[] slab(double ox, double oy, double oz, double dx, double dy, double dz, double minX,
            double minY, double minZ, double maxX, double maxY, double maxZ) {
        if (maxX - minX <= 0 && maxY - minY <= 0 && maxZ - minZ <= 0) {
            return null;
        }
        double tmin = Double.NEGATIVE_INFINITY;
        double tmax = Double.POSITIVE_INFINITY;
        int face = Codes.UNKNOWN;
        double[][] axes = {{ox, dx, minX, maxX, 4, 5}, {oy, dy, minY, maxY, 0, 1}, {oz, dz, minZ, maxZ, 2, 3}};
        for (double[] a : axes) {
            double o = a[0], d = a[1], lo = a[2], hi = a[3];
            if (Math.abs(d) < 1e-12) {
                if (o < lo || o > hi) {
                    return null;
                }
                continue;
            }
            double t1 = (lo - o) / d;
            double t2 = (hi - o) / d;
            int enter = d > 0 ? (int) a[4] : (int) a[5];
            double near = Math.min(t1, t2);
            double far = Math.max(t1, t2);
            if (near > tmin) {
                tmin = near;
                face = enter;
            }
            tmax = Math.min(tmax, far);
            if (tmin > tmax) {
                return null;
            }
        }
        if (tmax < 0) {
            return null;
        }
        if (tmin < 0) {
            return new double[] {0, Codes.UNKNOWN};
        }
        return new double[] {tmin, face};
    }

    public static int walls(WorldView view, UUID world, double fx, double fy, double fz, double tx, double ty,
            double tz, int exX, int exY, int exZ, boolean exclude) {
        return walls(view, world, fx, fy, fz, tx, ty, tz, exX, exY, exZ, exclude, 0, 0, 0, false);
    }

    public static int walls(WorldView view, UUID world, double fx, double fy, double fz, double tx, double ty,
            double tz, int exX, int exY, int exZ, boolean exclude, int ex2X, int ex2Y, int ex2Z, boolean exclude2) {
        double dx = tx - fx, dy = ty - fy, dz = tz - fz;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (!Double.isFinite(len)) {
            return Codes.UNKNOWN;
        }
        if (len < 1e-9) {
            return 0;
        }
        double ux = dx / len, uy = dy / len, uz = dz / len;
        int[] count = {0};
        boolean finished = traverse(fx, fy, fz, ux, uy, uz, len, (x, y, z, tEnter) -> {
            if ((exclude && x == exX && y == exY && z == exZ)
                    || (exclude2 && x == ex2X && y == ex2Y && z == ex2Z)) {
                return true;
            }
            WorldView.BlockShape shape = view.shape(world, x, y, z);
            if (shape == null) {
                count[0] = Codes.UNKNOWN;
                return false;
            }
            if (!shape.solid()) {
                return true;
            }
            double[] b = shape.boxes();
            for (int i = 0; i < shape.boxCount(); i++) {
                double[] hit = slab(fx, fy, fz, ux, uy, uz, x + b[i * 6] + EPS, y + b[i * 6 + 1] + EPS,
                        z + b[i * 6 + 2] + EPS, x + b[i * 6 + 3] - EPS, y + b[i * 6 + 4] - EPS,
                        z + b[i * 6 + 5] - EPS);
                if (hit != null && hit[0] < len - EPS) {
                    count[0]++;
                    break;
                }
            }
            return true;
        });
        return finished ? count[0] : count[0] < 0 ? Codes.UNKNOWN : count[0];
    }

    public static double[] closestOnBox(HitBox box, double px, double py, double pz) {
        return new double[] {clamp(px, box.minX(), box.maxX()), clamp(py, box.minY(), box.maxY()),
                clamp(pz, box.minZ(), box.maxZ())};
    }

    public static double[] closestOnFace(int bx, int by, int bz, int face, double px, double py, double pz) {
        double minX = bx, minY = by, minZ = bz, maxX = bx + 1, maxY = by + 1, maxZ = bz + 1;
        switch (face) {
            case 0 -> maxY = minY;
            case 1 -> minY = maxY;
            case 2 -> maxZ = minZ;
            case 3 -> minZ = maxZ;
            case 4 -> maxX = minX;
            case 5 -> minX = maxX;
            default -> {
            }
        }
        return new double[] {clamp(px, minX, maxX), clamp(py, minY, maxY), clamp(pz, minZ, maxZ)};
    }

    public static int[] normal(int face) {
        return switch (face) {
            case 0 -> new int[] {0, -1, 0};
            case 1 -> new int[] {0, 1, 0};
            case 2 -> new int[] {0, 0, -1};
            case 3 -> new int[] {0, 0, 1};
            case 4 -> new int[] {-1, 0, 0};
            case 5 -> new int[] {1, 0, 0};
            default -> null;
        };
    }

    public static int faceVisible(int bx, int by, int bz, int face, double ex, double ey, double ez) {
        int[] n = normal(face);
        if (n == null) {
            return Codes.UNKNOWN;
        }
        double cx = bx + 0.5 + n[0] * 0.5, cy = by + 0.5 + n[1] * 0.5, cz = bz + 0.5 + n[2] * 0.5;
        return n[0] * (ex - cx) + n[1] * (ey - cy) + n[2] * (ez - cz) > 0 ? 1 : 0;
    }

    private static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : v > hi ? hi : v;
    }
}
