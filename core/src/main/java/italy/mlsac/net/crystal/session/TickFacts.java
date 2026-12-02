// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.session;

import italy.mlsac.net.crystal.events.PlayerFacts;
import org.bukkit.entity.Player;

public record TickFacts(int entityId, double health, double absorption, double blockReach, int heldSlot,
        String mainItem, String offItem, PlayerFacts.Inventory inventory) {

    public static TickFacts capture(Player player, boolean withInventory) {
        int id = -1;
        double health = Double.NaN;
        try {
            id = player.getEntityId();
            health = player.getHealth();
        } catch (RuntimeException | LinkageError ignored) {
        }
        return new TickFacts(id, health, PlayerFacts.absorption(player), PlayerFacts.blockReach(player),
                PlayerFacts.heldSlot(player), PlayerFacts.mainItem(player), PlayerFacts.offItem(player),
                withInventory ? PlayerFacts.inventory(player) : null);
    }
}
