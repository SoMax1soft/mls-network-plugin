// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.events;

import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;

public record Gate(ClientVersion server, ClientVersion client) {

    public static final Gate MODERN = new Gate(null, null);

    public static Gate of(ServerVersion server, ClientVersion client) {
        ClientVersion s = null;
        if (server != null && server != ServerVersion.ERROR) {
            try {
                s = server.toClientVersion();
            } catch (RuntimeException ignored) {
                s = null;
            }
        }
        return new Gate(s, client);
    }

    public boolean has(ClientVersion version) {
        return known(server, version) && known(client, version);
    }

    public boolean serverHas(ClientVersion version) {
        return known(server, version);
    }

    public ClientVersion serverOrLatest() {
        return server == null || server == ClientVersion.UNKNOWN ? ClientVersion.getLatest() : server;
    }

    public boolean clientTickEnd() {
        return client != null && client != ClientVersion.UNKNOWN && has(ClientVersion.V_1_21_2);
    }

    private static boolean known(ClientVersion side, ClientVersion version) {
        if (side == null || side == ClientVersion.UNKNOWN || !side.isRelease()) {
            return true;
        }
        return side.isNewerThanOrEquals(version);
    }
}
