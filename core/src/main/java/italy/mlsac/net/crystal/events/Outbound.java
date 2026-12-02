// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.events;

import java.util.ArrayList;
import java.util.List;

public final class Outbound {

    public enum Kind {
        SPAWN("spawn", true), DESTROY("destroy", true), BLOCK("block", true), EXPLOSION("explosion", true),
        STATUS("status", true), HEALTH("health", true), VELOCITY("velocity", true), DAMAGE("damage", true),
        SLOT("slot", true), WINDOW_ITEMS("window_items", true), CURSOR("cursor", true),
        HELD_SLOT("held_slot", true), OPEN_WINDOW("open_window", false), CLOSE_WINDOW("close_window", false),
        ACK("ack", false), BREAK_PROGRESS("break_progress", false);

        private final String code;
        private final boolean probe;

        Kind(String code, boolean probe) {
            this.code = code;
            this.probe = probe;
        }

        public String code() {
            return code;
        }

        public boolean wantsProbe() {
            return probe;
        }
    }

    public record BlockChange(int x, int y, int z, String key, boolean solid, int charges) {

        int blockClass() {
            return Codes.block(key, solid);
        }
    }

    public record Item(int slot, String key, int count) {
    }

    public final Kind kind;
    public int entityId = Codes.UNKNOWN;
    public String key;
    public double x = Double.NaN;
    public double y = Double.NaN;
    public double z = Double.NaN;
    public double vx = Double.NaN;
    public double vy = Double.NaN;
    public double vz = Double.NaN;
    public float power = Float.NaN;
    public int value = Codes.UNKNOWN;
    public int value2 = Codes.UNKNOWN;
    public int slot = Codes.UNKNOWN;
    public int window = Codes.UNKNOWN;
    public int stateId = Codes.UNKNOWN;
    public int count = Codes.UNKNOWN;
    public float health = Float.NaN;
    public int food = Codes.UNKNOWN;
    public float saturation = Float.NaN;
    public int[] ids = new int[0];
    public final List<BlockChange> blocks = new ArrayList<>();
    public final List<Item> items = new ArrayList<>();

    public Outbound(Kind kind) {
        this.kind = kind;
    }
}
