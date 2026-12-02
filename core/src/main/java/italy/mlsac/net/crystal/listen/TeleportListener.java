// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.listen;

import italy.mlsac.net.crystal.session.CrystalSessions;
import java.util.Locale;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerTeleportEvent;

public class TeleportListener implements Listener {

    private final CrystalSessions sessionManager;

    public TeleportListener(CrystalSessions sessionManager) {
        this.sessionManager = sessionManager;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        sessionManager.onTeleport(event.getPlayer());
        sessionManager.systemMarker(event.getPlayer(), "teleport " + event.getCause().name().toLowerCase(Locale.ROOT));
    }
}
