// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.session;

public record Movement(long nanos, float yaw, float pitch, boolean hasRotation,
        double x, double y, double z, boolean hasPosition, boolean cancelled, boolean onGround) {

    public Movement(long nanos, float yaw, float pitch, boolean hasRotation,
            double x, double y, double z, boolean hasPosition, boolean cancelled) {
        this(nanos, yaw, pitch, hasRotation, x, y, z, hasPosition, cancelled, false);
    }
}
