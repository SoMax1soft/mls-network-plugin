// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.events;

import java.util.ArrayList;
import java.util.List;

public final class Action {

    public final Kind kind;
    public Integer hand;
    public Integer x;
    public Integer y;
    public Integer z;
    public Integer face;
    public Float cursorX;
    public Float cursorY;
    public Float cursorZ;
    public Integer insideBlock;
    public Integer borderHit;
    public Integer sequence;
    public String action;
    public Integer entityId;
    public Double hitX;
    public Double hitY;
    public Double hitZ;
    public Integer sneaking;
    public Integer slot;
    public Integer button;
    public String mode;
    public Integer window;
    public Integer stateId;
    public Integer changedCount;
    public final List<SlotItem> changed = new ArrayList<>();
    public String carried;
    public Integer carriedCount;
    public Integer inputFlags;
    public Integer value;
    public Float useYaw;
    public Float usePitch;

    public Action(Kind kind) {
        this.kind = kind;
    }

    public boolean isAttack() {
        return kind == Kind.INTERACT && "attack".equals(action);
    }

    public boolean isDig(String name) {
        return kind == Kind.DIG && name.equals(action);
    }

    public boolean blockTarget() {
        if (kind == Kind.PLACE) {
            return x != null;
        }
        return kind == Kind.DIG && x != null && ("start_digging".equals(action)
                || "cancelled_digging".equals(action) || "finished_digging".equals(action));
    }

    public boolean entityTarget() {
        return kind == Kind.INTERACT && entityId != null;
    }

    String changedText() {
        if (changed.isEmpty()) {
            return changedCount == null ? null : "";
        }
        StringBuilder out = new StringBuilder();
        for (SlotItem item : changed) {
            if (out.length() > 0) {
                out.append(';');
            }
            out.append(item.encoded());
        }
        return out.toString();
    }

    public enum Kind {
        PLACE("place"),
        USE_ITEM("use_item"),
        DIG("dig"),
        INTERACT("interact"),
        SWING("swing"),
        HELD_SLOT("held_slot"),
        WINDOW_CLICK("window_click"),
        CLOSE_WINDOW("close_window"),
        PICK_ITEM("pick_item"),
        ENTITY_ACTION("entity_action"),
        INPUT("input"),
        TELEPORT_CONFIRM("teleport_confirm");

        private final String code;

        Kind(String code) {
            this.code = code;
        }

        public String code() {
            return code;
        }
    }

    public record SlotItem(int slot, String key, int count) {

        String encoded() {
            return slot + ":" + Codes.normalize(key) + ":" + count;
        }
    }
}
