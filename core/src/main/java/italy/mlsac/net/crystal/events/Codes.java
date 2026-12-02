// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.events;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class Codes {

    public static final int UNKNOWN = -1;
    public static final int ITEM_EMPTY = 0;
    public static final int ITEM_END_CRYSTAL = 1;
    public static final int ITEM_OBSIDIAN = 2;
    public static final int ITEM_RESPAWN_ANCHOR = 3;
    public static final int ITEM_GLOWSTONE = 4;
    public static final int ITEM_TOTEM = 5;
    public static final int ITEM_COBWEB = 6;
    public static final int ITEM_PICKAXE = 7;
    public static final int ITEM_SHOVEL = 8;
    public static final int ITEM_AXE = 9;
    public static final int ITEM_SWORD = 10;
    public static final int ITEM_GOLDEN_APPLE = 11;
    public static final int ITEM_EXP_BOTTLE = 12;
    public static final int ITEM_OTHER = 13;
    public static final int BLOCK_AIR = 0;
    public static final int BLOCK_OBSIDIAN = 1;
    public static final int BLOCK_BEDROCK = 2;
    public static final int BLOCK_RESPAWN_ANCHOR = 3;
    public static final int BLOCK_GLOWSTONE = 4;
    public static final int BLOCK_COBWEB = 5;
    public static final int BLOCK_OTHER_SOLID = 6;
    public static final int BLOCK_OTHER = 7;
    public static final int ENTITY_OTHER = 0;
    public static final int ENTITY_END_CRYSTAL = 1;
    public static final int ENTITY_PLAYER = 2;
    public static final int STATE_NEVER_SEEN = 0;
    public static final int STATE_SPAWN_SENT = 1;
    public static final int STATE_LIVE = 2;
    public static final int STATE_DESTROY_SENT = 3;
    public static final int STATE_FORMER = 4;
    public static final int HAND_MAIN = 0;
    public static final int HAND_OFF = 1;

    private Codes() {
    }

    public static String normalize(String key) {
        if (key == null) {
            return "";
        }
        String k = key.trim().toLowerCase(Locale.ROOT);
        int colon = k.indexOf(':');
        if (colon >= 0) {
            k = k.substring(colon + 1);
        }
        return k;
    }

    public static int item(String key) {
        String k = normalize(key);
        if (k.isEmpty()) {
            return UNKNOWN;
        }
        switch (k) {
            case "air", "cave_air", "void_air":
                return ITEM_EMPTY;
            case "end_crystal":
                return ITEM_END_CRYSTAL;
            case "obsidian", "crying_obsidian":
                return ITEM_OBSIDIAN;
            case "respawn_anchor":
                return ITEM_RESPAWN_ANCHOR;
            case "glowstone":
                return ITEM_GLOWSTONE;
            case "totem_of_undying", "totem":
                return ITEM_TOTEM;
            case "cobweb", "web":
                return ITEM_COBWEB;
            case "golden_apple", "enchanted_golden_apple":
                return ITEM_GOLDEN_APPLE;
            case "experience_bottle", "exp_bottle":
                return ITEM_EXP_BOTTLE;
            default:
                if (k.endsWith("_pickaxe") || k.equals("pickaxe")) {
                    return ITEM_PICKAXE;
                }
                if (k.endsWith("_shovel") || k.endsWith("_spade")) {
                    return ITEM_SHOVEL;
                }
                if (k.endsWith("_axe")) {
                    return ITEM_AXE;
                }
                if (k.endsWith("_sword")) {
                    return ITEM_SWORD;
                }
                return ITEM_OTHER;
        }
    }

    public static int block(String key, boolean solid) {
        String k = normalize(key);
        if (k.isEmpty()) {
            return UNKNOWN;
        }
        switch (k) {
            case "air", "cave_air", "void_air":
                return BLOCK_AIR;
            case "obsidian":
                return BLOCK_OBSIDIAN;
            case "bedrock":
                return BLOCK_BEDROCK;
            case "respawn_anchor":
                return BLOCK_RESPAWN_ANCHOR;
            case "glowstone":
                return BLOCK_GLOWSTONE;
            case "cobweb", "web":
                return BLOCK_COBWEB;
            default:
                return solid ? BLOCK_OTHER_SOLID : BLOCK_OTHER;
        }
    }

    public static boolean crystalBase(int blockClass) {
        return blockClass == BLOCK_OBSIDIAN || blockClass == BLOCK_BEDROCK;
    }

    public static int entity(String key) {
        String k = normalize(key);
        if (k.isEmpty()) {
            return UNKNOWN;
        }
        return switch (k) {
            case "end_crystal", "ender_crystal" -> ENTITY_END_CRYSTAL;
            case "player" -> ENTITY_PLAYER;
            default -> ENTITY_OTHER;
        };
    }

    public static Map<String, Object> describe() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("item_class", ordered(UNKNOWN, "unknown", ITEM_EMPTY, "empty", ITEM_END_CRYSTAL, "end_crystal",
                ITEM_OBSIDIAN, "obsidian (incl. crying_obsidian)", ITEM_RESPAWN_ANCHOR, "respawn_anchor",
                ITEM_GLOWSTONE, "glowstone", ITEM_TOTEM, "totem_of_undying", ITEM_COBWEB, "cobweb",
                ITEM_PICKAXE, "pickaxe", ITEM_SHOVEL, "shovel", ITEM_AXE, "axe", ITEM_SWORD, "sword",
                ITEM_GOLDEN_APPLE, "golden_apple (incl. enchanted)", ITEM_EXP_BOTTLE, "experience_bottle",
                ITEM_OTHER, "other"));
        out.put("block_class", ordered(UNKNOWN, "unknown", BLOCK_AIR, "air", BLOCK_OBSIDIAN, "obsidian",
                BLOCK_BEDROCK, "bedrock", BLOCK_RESPAWN_ANCHOR, "respawn_anchor (charges column)",
                BLOCK_GLOWSTONE, "glowstone", BLOCK_COBWEB, "cobweb", BLOCK_OTHER_SOLID, "other solid",
                BLOCK_OTHER, "other (fluids, plants, replaceable, partial non-solid)"));
        out.put("crystal_base", "block_class 1 (obsidian) or 2 (bedrock)");
        out.put("entity_class", ordered(UNKNOWN, "never seen by this client", ENTITY_OTHER, "other",
                ENTITY_END_CRYSTAL, "end_crystal", ENTITY_PLAYER, "player"));
        out.put("entity_state", ordered(STATE_NEVER_SEEN, "never seen",
                STATE_SPAWN_SENT, "spawn sent, its probe not answered yet",
                STATE_LIVE, "live (spawn probe answered, or present when the recording started)",
                STATE_DESTROY_SENT, "destroy sent, its probe not answered",
                STATE_FORMER, "former (destroy probe answered)"));
        out.put("hand", ordered(UNKNOWN, "not sent", HAND_MAIN, "main", HAND_OFF, "off"));
        out.put("face", ordered(UNKNOWN, "not sent", 0, "down", 1, "up", 2, "north (-z)", 3, "south (+z)",
                4, "west (-x)", 5, "east (+x)"));
        return out;
    }

    private static Map<String, String> ordered(Object... pairs) {
        Map<String, String> out = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            out.put(String.valueOf(pairs[i]), String.valueOf(pairs[i + 1]));
        }
        return out;
    }
}
