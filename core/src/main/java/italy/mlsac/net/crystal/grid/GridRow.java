// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.grid;

public final class GridRow {

    public enum Role {
        EVENT, CONTEXT, PING, PONG
    }

    public final Role role;
    public final long seq;
    public final long elapsedNs;
    public long ct;
    public float pending;
    public String type = "";
    public int item = -1;
    public boolean stimulus;
    public boolean attackCrystal;
    public boolean spawnCrystal;
    public int entityId = -1;
    public long refSeq = -1;
    public float angPost;
    public float snap;
    public float wall;
    public boolean faceHidden;
    public long txn = -1;
    public boolean action;
    public int window = -1;
    public String mode = "";
    public int button = -1;
    public boolean totemToOffhand;
    public int mainClass = -1;
    public int offClass = -1;
    public boolean selfPop;
    public boolean rotation;
    public double yaw = Double.NaN;
    public double pitch = Double.NaN;
    public boolean tickKnown;
    public boolean place;
    public boolean heldSlot;
    public double entityX = Double.NaN;
    public double entityY = Double.NaN;
    public double entityZ = Double.NaN;
    public double ageTicks = Double.NaN;
    public double eyeX = Double.NaN;
    public double eyeY = Double.NaN;
    public double eyeZ = Double.NaN;
    public double yawPre = Double.NaN;
    public double pitchPre = Double.NaN;
    public double yawPost = Double.NaN;
    public double pitchPost = Double.NaN;
    public boolean postKnown;

    public GridRow(Role role, long seq, long elapsedNs) {
        this.role = role;
        this.seq = seq;
        this.elapsedNs = elapsedNs;
    }
}
