// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.pipeline.compensation;

import italy.mlsac.net.pipeline.geometry.Box;
import italy.mlsac.net.pipeline.geometry.Vec3;

public final class AcknowledgedBody {
    private static final double PROTOCOL_SCALE = 4096.0;
    private static final double MOTION_LIMIT = 8.0;
    private static final double JUMP_LIMIT = 64.0;
    private static final double DECAY = 2.0 / 3.0;

    private final ClientQuirks profile;
    private double ackX;
    private double ackY;
    private double ackZ;
    private Interpolation current;
    private Interpolation previous;
    private double motionX;
    private double motionY;
    private double motionZ;
    private boolean aimPointKnown;
    private double aimX;
    private double aimY;
    private double aimZ;
    private final Runnable settling = this::settle;
    private Vec3 pendingJump;
    private int pingMarker = Integer.MIN_VALUE;

    public AcknowledgedBody(ClientQuirks profile, Vec3 spawn) {
        this.profile = profile;
        this.ackX = spawn.x();
        this.ackY = spawn.y();
        this.ackZ = spawn.z();
    }

    int pingMarker() {
        return pingMarker;
    }

    void pingMarker(int marker) {
        pingMarker = marker;
    }

    void acknowledge(EntityMove move) {
        Box start = current != null ? current.possible() : Box.at(acknowledged());
        if (move.carriesPosition()) {
            applyPosition(move);
        }
        previous = current;
        if (!move.carriesPosition() && profile.freezesOnRotation()) {
            current = new FrozenInterpolation(start);
        } else {
            current = new MovingInterpolation(start, acknowledged(), new Vec3(motionX, motionY, motionZ), pendingJump,
                    profile);
            pendingJump = null;
        }
    }

    private void applyPosition(EntityMove move) {
        double oldX = ackX;
        double oldY = ackY;
        double oldZ = ackZ;
        if (move.relative()) {
            ackX = shifted(ackX, move.x());
            ackY = shifted(ackY, move.y());
            ackZ = shifted(ackZ, move.z());
        } else {
            ackX = move.x();
            ackY = move.y();
            ackZ = move.z();
        }
        if (aimPointKnown) {
            motionX = motion(motionX, Math.abs(ackX - aimX));
            motionY = motion(motionY, Math.abs(ackY - aimY));
            motionZ = motion(motionZ, Math.abs(ackZ - aimZ));
        }
        aimPointKnown = true;
        aimX = ackX;
        aimY = ackY;
        aimZ = ackZ;
        double jumpX = Math.abs(ackX - oldX);
        double jumpY = Math.abs(ackY - oldY);
        double jumpZ = Math.abs(ackZ - oldZ);
        boolean smallJump = jumpX < JUMP_LIMIT && jumpY < JUMP_LIMIT && jumpZ < JUMP_LIMIT;
        pendingJump = move.relative() || smallJump ? null : new Vec3(jumpX, jumpY, jumpZ);
    }

    private double shifted(double position, double delta) {
        if (delta == 0.0) {
            return position;
        }
        if (profile.modernDeltas()) {
            return (Math.round(position * PROTOCOL_SCALE) + Math.round(delta * PROTOCOL_SCALE)) / PROTOCOL_SCALE;
        }
        return (Math.floor(position * PROTOCOL_SCALE) + Math.floor(delta * PROTOCOL_SCALE)) / PROTOCOL_SCALE;
    }

    private static double motion(double estimate, double distance) {
        double decayed = estimate * DECAY;
        return distance < MOTION_LIMIT ? Math.max(decayed, distance) : decayed;
    }

    void settle() {
        previous = null;
    }

    Runnable settling() {
        return settling;
    }

    void clientTick() {
        if (current == null) {
            return;
        }
        if (previous == null) {
            current.advanceWithLow();
            return;
        }
        current.advance();
        previous.advanceWithLow();
        current.widenStart(previous.possible());
    }

    public Box tightBox(double width, double height) {
        return Box.player(ackX, ackY, ackZ, width, height);
    }

    public Box possibleBox(double width, double height) {
        Box union = null;
        if (current != null) {
            union = current.possible();
        }
        if (previous != null) {
            union = union == null ? previous.possible() : union.union(previous.possible());
        }
        if (union == null) {
            return tightBox(width, height);
        }
        return union.grownBySize(width, height);
    }

    public Vec3 acknowledgedPosition() {
        return acknowledged();
    }

    private Vec3 acknowledged() {
        return new Vec3(ackX, ackY, ackZ);
    }
}
