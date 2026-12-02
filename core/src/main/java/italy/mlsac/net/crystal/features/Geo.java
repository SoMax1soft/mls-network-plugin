// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.features;

public final class Geo {

    public static final double RAD = Math.PI / 180.0;
    public static final double DEG = 180.0 / Math.PI;
    public static final int GRID = 5;

    private Geo() {
    }

    public static double lookX(double yaw, double pitch) {
        return -Math.sin(yaw * RAD) * Math.cos(pitch * RAD);
    }

    public static double lookY(double yaw, double pitch) {
        return -Math.sin(pitch * RAD);
    }

    public static double lookZ(double yaw, double pitch) {
        return Math.cos(yaw * RAD) * Math.cos(pitch * RAD);
    }

    public static double angle(double ax, double ay, double az, double bx, double by, double bz) {
        double cx = ay * bz - az * by;
        double cy = az * bx - ax * bz;
        double cz = ax * by - ay * bx;
        double cross = Math.sqrt(cx * cx + cy * cy + cz * cz);
        double dot = ax * bx + ay * by + az * bz;
        return Math.atan2(cross, dot) * DEG;
    }

    public static double lookAngle(double yaw, double pitch, double ex, double ey, double ez, double px, double py,
            double pz) {
        return angle(lookX(yaw, pitch), lookY(yaw, pitch), lookZ(yaw, pitch), px - ex, py - ey, pz - ez);
    }

    public static boolean rayHits(double ox, double oy, double oz, double dx, double dy, double dz, double minX,
            double minY, double minZ, double maxX, double maxY, double maxZ) {
        double tmin = 0.0;
        double tmax = Double.POSITIVE_INFINITY;
        for (int a = 0; a < 3; a++) {
            double o = a == 0 ? ox : a == 1 ? oy : oz;
            double d = a == 0 ? dx : a == 1 ? dy : dz;
            double lo = a == 0 ? minX : a == 1 ? minY : minZ;
            double hi = a == 0 ? maxX : a == 1 ? maxY : maxZ;
            if (d == 0.0) {
                if (o < lo || o > hi) {
                    return false;
                }
                continue;
            }
            double t1 = (lo - o) / d;
            double t2 = (hi - o) / d;
            if (t1 > t2) {
                double t = t1;
                t1 = t2;
                t2 = t;
            }
            if (t1 > tmin) {
                tmin = t1;
            }
            if (t2 < tmax) {
                tmax = t2;
            }
            if (tmin > tmax) {
                return false;
            }
        }
        return true;
    }

    public static double boxAngle(double yaw, double pitch, double ex, double ey, double ez, double minX,
            double minY, double minZ, double maxX, double maxY, double maxZ) {
        double lx = lookX(yaw, pitch);
        double ly = lookY(yaw, pitch);
        double lz = lookZ(yaw, pitch);
        if (rayHits(ex, ey, ez, lx, ly, lz, minX, minY, minZ, maxX, maxY, maxZ)) {
            return 0.0;
        }
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i < GRID; i++) {
            double px = minX + (maxX - minX) * i / (GRID - 1);
            for (int j = 0; j < GRID; j++) {
                double py = minY + (maxY - minY) * j / (GRID - 1);
                for (int k = 0; k < GRID; k++) {
                    double pz = minZ + (maxZ - minZ) * k / (GRID - 1);
                    double a = angle(lx, ly, lz, px - ex, py - ey, pz - ez);
                    if (a < best) {
                        best = a;
                    }
                }
            }
        }
        return best;
    }

    public static double boxDistance(double ex, double ey, double ez, double minX, double minY, double minZ,
            double maxX, double maxY, double maxZ) {
        double dx = Math.max(Math.max(minX - ex, 0.0), ex - maxX);
        double dy = Math.max(Math.max(minY - ey, 0.0), ey - maxY);
        double dz = Math.max(Math.max(minZ - ez, 0.0), ez - maxZ);
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
