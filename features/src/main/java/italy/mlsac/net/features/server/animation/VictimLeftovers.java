// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.features.server.animation;

import italy.mlsac.net.features.server.EventBinding;
import italy.mlsac.net.features.server.OwningThread;
import italy.mlsac.net.schedule.TaskTiming;
import italy.mlsac.net.features.server.catalog.PotionKinds;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;

/**
 * What an animation put on its victim (the freeze: slowness, no jump; the Warden's invisibility) must come off when
 * the animation ends, also when he left in the middle of it or was kicked at the punish tick. If he is still
 * reachable it comes off at once (the quit event still has him); if not, it is kept here and taken off when he joins
 * again, so nobody comes back slowed or invisible. Kept in memory: after a restart the effects have run out anyway
 * except for their remaining seconds, and the no-jump modifier is transient where Paper allows it.
 */
public final class VictimLeftovers implements EventBinding {

    private final Set<UUID> frozen = ConcurrentHashMap.newKeySet();
    private final Set<UUID> hidden = ConcurrentHashMap.newKeySet();
    private final VictimFreeze freezes;
    private final PotionKinds potions;
    private final OwningThread threads;

    public VictimLeftovers(VictimFreeze freezes, PotionKinds potions, OwningThread threads) {
        this.freezes = freezes;
        this.potions = potions;
        this.threads = threads;
    }

    public void frozen(UUID player) {
        frozen.add(player);
    }

    public void hidden(UUID player) {
        hidden.add(player);
    }

    public boolean holdsSomething(UUID player) {
        return frozen.contains(player) || hidden.contains(player);
    }

    /** The animation is over: take everything off now if the player can be reached, otherwise when he joins. */
    public void release(UUID player) {
        if (!holdsSomething(player)) {
            return;
        }
        Player found = Bukkit.getPlayer(player);
        if (found == null) {
            return;
        }
        if (threads.owns(found)) {
            clean(found);
        } else {
            threads.withPlayer(player, this::clean);
        }
    }

    void clean(Player player) {
        UUID id = player.getUniqueId();
        if (frozen.remove(id)) {
            freezes.lift(player);
        }
        if (hidden.remove(id)) {
            potions.find(PotionKinds.INVISIBILITY).ifPresent(player::removePotionEffect);
        }
    }

    @Override
    public void bindTo(Plugin plugin, PluginManager events) {
        events.registerEvent(PlayerJoinEvent.class, this, EventPriority.MONITOR, (listener, event) -> {
            if (event instanceof PlayerJoinEvent join && holdsSomething(join.getPlayer().getUniqueId())) {
                threads.laterWithPlayer(join.getPlayer().getUniqueId(), TaskTiming.after(1), this::clean);
            }
        }, plugin);
    }
}
