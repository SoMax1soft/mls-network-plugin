// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.events;

public record HitBox(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {

    public static HitBox hitbox(double x, double y, double z, double width, double height) {
        double half = Math.max(0.05, width / 2.0);
        return new HitBox(x - half, y, z - half, x + half, y + Math.max(0.1, height), z + half);
    }

    public double cx() {
        return (minX + maxX) / 2;
    }

    public double cz() {
        return (minZ + maxZ) / 2;
    }

    public double distanceTo(double x, double y, double z) {
        double dx = Math.max(0, Math.max(minX - x, x - maxX));
        double dy = Math.max(0, Math.max(minY - y, y - maxY));
        double dz = Math.max(0, Math.max(minZ - z, z - maxZ));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
