// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.events;

public final class EnrichJob {

    public static final int POST_NONE = 0;
    public static final int POST_PACKET = 1;
    public static final int POST_CARRIED = 2;

    final long refSeq;
    final long refElapsedNs;
    final long createdTick;
    final Action action;
    final boolean posValid;
    final double x;
    final double y;
    final double z;
    final boolean preValid;
    final float yawPre;
    final float pitchPre;
    final boolean prevValid;
    final float yawPrev;
    final float pitchPrev;
    final HitBox entityBox;
    int postSource = POST_NONE;
    float yawPost;
    float pitchPost;
    boolean postPosValid;
    double postX;
    double postY;
    double postZ;

    public EnrichJob(long refSeq, long refElapsedNs, long createdTick, Action action, boolean posValid, double x,
                     double y, double z, boolean preValid, float yawPre, float pitchPre, boolean prevValid,
                     float yawPrev, float pitchPrev, HitBox entityBox) {
        this.refSeq = refSeq;
        this.refElapsedNs = refElapsedNs;
        this.createdTick = createdTick;
        this.action = action;
        this.posValid = posValid;
        this.x = x;
        this.y = y;
        this.z = z;
        this.preValid = preValid;
        this.yawPre = yawPre;
        this.pitchPre = pitchPre;
        this.prevValid = prevValid;
        this.yawPrev = yawPrev;
        this.pitchPrev = pitchPrev;
        this.entityBox = entityBox;
    }

    void post(int source, float yaw, float pitch, boolean hasPos, double px, double py, double pz) {
        postSource = source;
        yawPost = yaw;
        pitchPost = pitch;
        postPosValid = hasPos;
        postX = px;
        postY = py;
        postZ = pz;
    }

    void carry() {
        post(POST_CARRIED, yawPre, pitchPre, false, x, y, z);
    }

    public Action action() {
        return action;
    }

    public int postSource() {
        return postSource;
    }
}
