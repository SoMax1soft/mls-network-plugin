// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.events;

import java.util.Arrays;

public final class InventoryMirror {

    public static final int SLOTS = 46;
    public static final int HOTBAR_FIRST = 36;
    public static final int OFFHAND = 45;

    private final String[] keys = new String[SLOTS];
    private final int[] counts = new int[SLOTS];
    private int selected = Codes.UNKNOWN;
    private String carried;

    public InventoryMirror() {
        Arrays.fill(counts, Codes.UNKNOWN);
    }

    public static int fromInventoryIndex(int index) {
        if (index >= 0 && index <= 8) {
            return HOTBAR_FIRST + index;
        }
        if (index >= 9 && index <= 35) {
            return index;
        }
        if (index >= 36 && index <= 39) {
            return 8 - (index - 36);
        }
        if (index == 40) {
            return OFFHAND;
        }
        return Codes.UNKNOWN;
    }

    public void set(int slot, String key, int count) {
        if (slot < 0 || slot >= SLOTS) {
            return;
        }
        keys[slot] = key == null ? null : Codes.normalize(key);
        counts[slot] = count;
    }

    public String key(int slot) {
        return slot < 0 || slot >= SLOTS ? null : keys[slot];
    }

    public int itemClass(int slot) {
        String key = key(slot);
        return key == null ? Codes.UNKNOWN : Codes.item(key);
    }

    public int count(int slot) {
        return slot < 0 || slot >= SLOTS ? Codes.UNKNOWN : counts[slot];
    }

    public void select(int slot) {
        selected = slot >= 0 && slot <= 8 ? slot : Codes.UNKNOWN;
    }

    public int selected() {
        return selected;
    }

    public int mainSlot() {
        return selected < 0 ? Codes.UNKNOWN : HOTBAR_FIRST + selected;
    }

    public String mainKey() {
        return key(mainSlot());
    }

    public int mainClass() {
        return itemClass(mainSlot());
    }

    public String offKey() {
        return key(OFFHAND);
    }

    public int offClass() {
        return itemClass(OFFHAND);
    }

    public String handKey(int hand) {
        if (hand == Codes.HAND_OFF) {
            return offKey();
        }
        return mainKey();
    }

    public int handClass(int hand) {
        String key = handKey(hand);
        return key == null ? Codes.UNKNOWN : Codes.item(key);
    }

    public void swapHands() {
        int main = mainSlot();
        if (main < 0) {
            return;
        }
        String key = keys[main];
        int count = counts[main];
        keys[main] = keys[OFFHAND];
        counts[main] = counts[OFFHAND];
        keys[OFFHAND] = key;
        counts[OFFHAND] = count;
    }

    public void carried(String key) {
        carried = key == null ? null : Codes.normalize(key);
    }

    public String carried() {
        return carried;
    }
}
