// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.events;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public final class PlayerFacts {

    public static final double SURVIVAL_BLOCK_REACH = 4.5;
    public static final double CREATIVE_BLOCK_REACH = 5.0;

    private PlayerFacts() {
    }

    public record Inventory(String[] keys, int[] counts, int selected) {
    }

    public static String key(ItemStack item) {
        if (item == null) {
            return "air";
        }
        try {
            return MaterialKeys.key(item.getType());
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    public static int count(ItemStack item) {
        return item == null ? 0 : item.getAmount();
    }

    public static Inventory inventory(Player player) {
        String[] keys = new String[InventoryMirror.SLOTS];
        int[] counts = new int[InventoryMirror.SLOTS];
        try {
            PlayerInventory inv = player.getInventory();
            for (int i = 0; i <= 40; i++) {
                int slot = InventoryMirror.fromInventoryIndex(i);
                if (slot < 0) {
                    continue;
                }
                ItemStack item = inv.getItem(i);
                keys[slot] = key(item);
                counts[slot] = count(item);
            }
            return new Inventory(keys, counts, inv.getHeldItemSlot());
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    public static String mainItem(Player player) {
        try {
            return key(player.getInventory().getItemInMainHand());
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    public static String offItem(Player player) {
        try {
            return key(player.getInventory().getItemInOffHand());
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    public static int heldSlot(Player player) {
        try {
            return player.getInventory().getHeldItemSlot();
        } catch (RuntimeException | LinkageError e) {
            return Codes.UNKNOWN;
        }
    }

    public static double absorption(Player player) {
        try {
            return player.getAbsorptionAmount();
        } catch (RuntimeException | LinkageError e) {
            return Double.NaN;
        }
    }

    public static double blockReach(Player player) {
        for (Attribute attribute : BlockReach.RESOLVED) {
            try {
                AttributeInstance instance = player.getAttribute(attribute);
                if (instance != null) {
                    return instance.getValue();
                }
            } catch (RuntimeException | LinkageError ignored) {
            }
        }
        try {
            return player.getGameMode() == GameMode.CREATIVE ? CREATIVE_BLOCK_REACH : SURVIVAL_BLOCK_REACH;
        } catch (RuntimeException | LinkageError e) {
            return SURVIVAL_BLOCK_REACH;
        }
    }

    private static final class BlockReach {

        static final Attribute[] RESOLVED = resolve();

        private static Attribute[] resolve() {
            List<Attribute> found = new ArrayList<>(2);
            for (String key : new String[] {"block_interaction_range", "player.block_interaction_range"}) {
                try {
                    Attribute attribute = Registry.ATTRIBUTE.get(NamespacedKey.minecraft(key));
                    if (attribute != null && !found.contains(attribute)) {
                        found.add(attribute);
                    }
                } catch (RuntimeException | LinkageError ignored) {
                }
            }
            return found.toArray(new Attribute[0]);
        }
    }
}
