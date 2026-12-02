// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.session;

public final class Segments {

    static final long GAP_NANOS = 1000000000L;
    static final double TELEPORT_JUMP_BLOCKS = 8.0;

    private final long startNanos;
    private long segmentId;
    private long lastRowNanos;
    private boolean hasRow;
    private boolean pendingBreak;
    private boolean hasPosition;
    private double x;
    private double y;
    private double z;
    private boolean hasLook;
    private boolean echoNext;
    private boolean flyingSinceTickEnd = true;

    public Segments(long startNanos) {
        this.startNanos = startNanos;
    }

    public long segmentId() {
        return segmentId;
    }

    public void onTeleportConfirm() {
        echoNext = true;
    }

    public void discontinuity() {
        breakSegment();
        hasLook = false;
        hasPosition = false;
    }

    public void onTickEnd(long nanos) {
        if (!flyingSinceTickEnd && hasRow && hasLook) {
            row(nanos, false, false, 0, 0, 0, null, true);
        }
        flyingSinceTickEnd = false;
    }

    public void onFlying(Movement m, PlayerSnapshot self) {
        flyingSinceTickEnd = true;
        if ((m.hasRotation() && (!Float.isFinite(m.yaw()) || !Float.isFinite(m.pitch())))
                || (m.hasPosition() && (!Double.isFinite(m.x()) || !Double.isFinite(m.y())
                || !Double.isFinite(m.z())))) {
            if (m.nanos() >= startNanos) {
                discontinuity();
            }
            return;
        }
        row(m.nanos(), m.hasRotation(), m.hasPosition(), m.x(), m.y(), m.z(), self, false);
    }

    private void row(long now, boolean rotation, boolean position, double mx, double my, double mz,
            PlayerSnapshot self, boolean noPacket) {
        if (now < startNanos) {
            return;
        }
        boolean echo = echoNext && rotation && !noPacket;
        boolean jumped = hasPosition && position && Math.abs(mx - x) + Math.abs(my - y) + Math.abs(mz - z)
                > TELEPORT_JUMP_BLOCKS;
        if (echo || jumped) {
            breakSegment();
            hasPosition = false;
        }
        if (hasRow && (now < lastRowNanos || now - lastRowNanos > GAP_NANOS)) {
            breakSegment();
        }
        if (pendingBreak) {
            if (hasRow) {
                segmentId++;
            }
            pendingBreak = false;
        }
        if (rotation) {
            hasLook = true;
        } else if (!hasLook && self != null && self.isFresh(now) && Float.isFinite(self.yaw())
                && Float.isFinite(self.pitch())) {
            hasLook = true;
        }
        if (!noPacket) {
            echoNext = false;
        }
        if (position) {
            x = mx;
            y = my;
            z = mz;
            hasPosition = true;
        }
        lastRowNanos = now;
        hasRow = true;
    }

    private void breakSegment() {
        pendingBreak = true;
        echoNext = false;
    }
}
