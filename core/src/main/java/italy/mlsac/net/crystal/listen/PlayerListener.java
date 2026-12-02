// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.listen;

import italy.mlsac.net.crystal.live.CrystalSightings;
import italy.mlsac.net.crystal.session.CrystalSessions;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerKickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

public class PlayerListener implements Listener {

    private final CrystalSessions sessionManager;
    private final CrystalSightings crystals;
    private final RotationListener rotationListener;

    public PlayerListener(CrystalSessions sessionManager, CrystalSightings crystals,
            RotationListener rotationListener) {
        this.sessionManager = sessionManager;
        this.crystals = crystals;
        this.rotationListener = rotationListener;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        sessionManager.systemMarker(player, "join");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        handlePlayerLeave(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerKick(PlayerKickEvent event) {
        handlePlayerLeave(event.getPlayer());
    }

    private void handlePlayerLeave(Player player) {
        sessionManager.systemMarker(player, "quit");
        crystals.forget(player.getUniqueId());
        rotationListener.handlePlayerQuit(player);
        sessionManager.handlePlayerQuit(player.getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(PlayerDeathEvent event) {
        sessionManager.onDiscontinuity(event.getEntity());
        sessionManager.systemMarker(event.getEntity(), "death");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        sessionManager.onDiscontinuity(event.getPlayer());
        sessionManager.systemMarker(event.getPlayer(), "respawn");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerChangedWorld(PlayerChangedWorldEvent event) {
        sessionManager.onDiscontinuity(event.getPlayer());
        sessionManager.systemMarker(event.getPlayer(), "world_change");
    }
}
