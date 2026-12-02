// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.features.server.animation;

import italy.mlsac.net.banimation.AnimationDirector;
import italy.mlsac.net.features.server.EventBinding;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;

/**
 * No teleport of any kind for a player in a ban animation until its punishment runs: commands (/tp, /spawn,
 * /home, /tpa), ender pearls, chorus fruit, portals (PlayerPortalEvent is a PlayerTeleportEvent), other plugins.
 * The animation's own moves of the victim (lift, turning his view) are let through: BukkitAnimationEffects marks
 * them just before teleporting. The mark lives a short while because on Folia the teleport happens later, on the
 * player's region thread.
 */
public final class VictimTeleports implements EventBinding {

    static final long OWN_MOVE_GRACE_MILLIS = 1_500;

    private final Map<UUID, Long> ownUntil = new ConcurrentHashMap<>();
    private final LongSupplier clock;
    private volatile AnimationDirector animations;

    public VictimTeleports() {
        this(System::currentTimeMillis);
    }

    VictimTeleports(LongSupplier clock) {
        this.clock = clock;
    }

    /** The next teleport of this player comes from the animation itself. */
    public void markOwnMove(UUID player) {
        ownUntil.put(player, clock.getAsLong() + OWN_MOVE_GRACE_MILLIS);
    }

    public void forget(UUID player) {
        ownUntil.remove(player);
    }

    public VictimTeleports watching(AnimationDirector director) {
        this.animations = director;
        return this;
    }

    @Override
    public void bindTo(Plugin plugin, PluginManager events) {
        events.registerEvent(PlayerTeleportEvent.class, this, EventPriority.HIGHEST, (listener, event) -> {
            if (event instanceof PlayerTeleportEvent teleport) {
                if (refuses(teleport.getPlayer().getUniqueId())) {
                    teleport.setCancelled(true);
                }
            }
        }, plugin);
    }

    boolean refuses(UUID player) {
        AnimationDirector director = animations;
        if (director == null || !director.anyAnimating() || !director.holds(player)) {
            ownUntil.remove(player);
            return false;
        }
        Long until = ownUntil.get(player);
        return until == null || until < clock.getAsLong();
    }
}
