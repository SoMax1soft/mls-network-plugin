// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.windows;

public final class Signal {
    public enum Type {
        ACTION, SPAWN, DESTROY, BLOCK, SELF, OTHER, DAMAGE, RESURRECT, MARKER, MOVE, TICK_END, PING, PONG, POP,
        CONTEXT, GRID, PLACED;

        public boolean engine() {
            return ordinal() <= MARKER.ordinal();
        }
    }

    public static final int ROLE_CRYSTAL_PLACE = 1;
    public static final int ROLE_CRYSTAL_ATTACK = 2;
    public static final int ROLE_ANCHOR_PLACE = 4;
    public static final int ROLE_ANCHOR_CHARGE = 8;
    public static final int ROLE_ANCHOR_DETONATE = 16;
    public static final int ROLE_RING = 32;
    public static final int ROLE_WEB = 64;
    public static final int ROLE_TELEPORT = 128;

    public final Type type;
    public final long seq;
    public final long segment;
    public final long elapsedNs;
    public final long serverTick;

    public long clientTick = -1;
    public long moves = -1;
    public long phaseNs = -1;
    public long sentTxn = -1;
    public long ackTxn = -1;
    public boolean legacy;
    public int order;

    public String kind = "";
    public String action = "";
    public String mode = "";
    public String item = "";
    public String text = "";
    public String cause = "";
    public String otherType = "";
    public String changed = "";
    public boolean hasBlock;
    public int bx;
    public int by;
    public int bz;
    public int face = -1;
    public double x = Double.NaN;
    public double y = Double.NaN;
    public double z = Double.NaN;
    public int entityId = -1;
    public int entityClass = -1;
    public int entityState = -1;
    public double entityX = Double.NaN;
    public double entityY = Double.NaN;
    public double entityZ = Double.NaN;
    public int itemClass = -1;
    public int mainClass = -1;
    public int offClass = -1;
    public int hand = -1;
    public int slot = -1;
    public int prevSlot = -1;
    public int button = -1;
    public int window = -1;
    public int inputFlags = -1;
    public int insideBlock = -1;
    public double cursorX = Double.NaN;
    public double cursorY = Double.NaN;
    public double cursorZ = Double.NaN;
    public int blockNew = -1;
    public int blockOld = -1;
    public int charges = -1;
    public int gameMode = -1;
    public double dist = Double.NaN;
    public double width = Double.NaN;
    public double height = Double.NaN;
    public boolean alive;
    public boolean cancelled;
    public boolean otherSelf;
    public boolean self;
    public int value = -1;

    public boolean hasRot;
    public boolean hasPos;
    public double yaw = Double.NaN;
    public double pitch = Double.NaN;
    public long txn = -1;

    public long refSeq = -1;
    public int worldValid = -1;
    public double eyeX = Double.NaN;
    public double eyeY = Double.NaN;
    public double eyeZ = Double.NaN;
    public double reachBlock = Double.NaN;
    public double reachEntity = Double.NaN;
    public double yawPre = Double.NaN;
    public double pitchPre = Double.NaN;
    public double yawPost = Double.NaN;
    public double pitchPost = Double.NaN;
    public int postSource = -1;
    public double targetX = Double.NaN;
    public double targetY = Double.NaN;
    public double targetZ = Double.NaN;
    public double targetDist = Double.NaN;
    public int faceVisible = -1;
    public int throughWall = -1;
    public int postHit = -1;
    public int blockClass = -1;
    public double eyeHeight = Double.NaN;

    public int role;
    public italy.mlsac.net.crystal.grid.GridRow grid;
    public long anchorCell;
    public int anchorCharges = -1;

    public Signal(Type type, long seq, long segment, long elapsedNs, long serverTick) {
        this.type = type;
        this.seq = seq;
        this.segment = segment;
        this.elapsedNs = elapsedNs;
        this.serverTick = serverTick;
    }

    public static Signal gridOnly(italy.mlsac.net.crystal.grid.GridRow row) {
        Signal s = new Signal(Type.GRID, row.seq, -1, row.elapsedNs, -1);
        s.grid = row;
        return s;
    }

    public long ct() {
        return clientTick >= 0 ? clientTick : moves;
    }

    @Override
    public String toString() {
        return type + "#" + seq + "@" + elapsedNs + (kind.isEmpty() ? "" : ":" + kind)
                + (action.isEmpty() ? "" : ":" + action);
    }
}
