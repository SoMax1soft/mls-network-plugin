// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.listen;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerFlying;
import italy.mlsac.net.crystal.session.CrystalSessions;
import italy.mlsac.net.crystal.session.Movement;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Player;

public class RotationListener extends PacketListenerAbstract {

    private static final double SAME_SPOT_SQUARED = 1.0E-14;
    private final CrystalSessions sessions;
    private final Map<UUID, double[]> lastPlacement = new ConcurrentHashMap<>();

    public RotationListener(CrystalSessions sessions) {
        super(PacketListenerPriority.MONITOR);
        this.sessions = sessions;
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        long receivedNanos = PacketClock.nanos(event);
        try {
            if (event.getPacketType() == PacketType.Play.Client.CLIENT_TICK_END) {
                if (sessions.noSessions()) {
                    return;
                }
                Player player = event.getPlayer();
                if (player != null && event.getUser() != null && sendsTickEnd(event.getUser().getClientVersion())
                        && sessions.needsMovementEvents(player)) {
                    sessions.onClientTickEnd(player, receivedNanos);
                }
                return;
            }
            if (event.getPacketType() == PacketType.Play.Client.TELEPORT_CONFIRM) {
                if (sessions.noSessions()) {
                    return;
                }
                Player player = event.getPlayer();
                if (player != null && sessions.needsMovementEvents(player)) {
                    sessions.onTeleportConfirm(player);
                }
                return;
            }
            if (!WrapperPlayClientPlayerFlying.isFlying(event.getPacketType())) {
                return;
            }
            ClientVersion version = event.getUser() == null ? null : event.getUser().getClientVersion();
            boolean echoes = echoesPlacement(version);
            if (!echoes && sessions.noSessions()) {
                return;
            }
            Player player = event.getPlayer();
            if (player == null || !echoes && !sessions.needsMovementEvents(player)) {
                return;
            }
            WrapperPlayClientPlayerFlying packet = new WrapperPlayClientPlayerFlying(event);
            if (echoes && !accepts(player.getUniqueId(), version, packet, event.isCancelled())) {
                return;
            }
            if (sessions.needsMovementEvents(player)) {
                Vector3d position = packet.getLocation().getPosition();
                sessions.onMovement(player, new Movement(
                        receivedNanos, packet.getLocation().getYaw(), packet.getLocation().getPitch(),
                        packet.hasRotationChanged(), position.getX(), position.getY(), position.getZ(),
                        packet.hasPositionChanged(), event.isCancelled(), packet.isOnGround()));
            }
        } catch (RuntimeException ignored) {
        }
    }

    private boolean accepts(UUID player, ClientVersion version, WrapperPlayClientPlayerFlying packet,
            boolean cancelled) {
        if (!packet.hasPositionChanged() || cancelled) {
            return true;
        }
        Vector3d at = packet.getLocation().getPosition();
        double grounded = packet.isOnGround() ? 1.0 : 0.0;
        double[] last = lastPlacement.get(player);
        boolean echo = packet.hasRotationChanged() && echoesPlacement(version) && last != null
                && last[3] == grounded && squared(last, at) < SAME_SPOT_SQUARED;
        if (!echo) {
            lastPlacement.put(player, new double[]{at.getX(), at.getY(), at.getZ(), grounded});
        }
        return !echo;
    }

    private static double squared(double[] last, Vector3d at) {
        double dx = last[0] - at.getX();
        double dy = last[1] - at.getY();
        double dz = last[2] - at.getZ();
        return dx * dx + dy * dy + dz * dz;
    }

    private static boolean echoesPlacement(ClientVersion version) {
        return version != null && version != ClientVersion.UNKNOWN && version.isNewerThanOrEquals(ClientVersion.V_1_17)
                && version.isOlderThan(ClientVersion.V_1_21);
    }

    static boolean sendsTickEnd(ClientVersion version) {
        return version != null && version != ClientVersion.UNKNOWN
                && version.isNewerThanOrEquals(ClientVersion.V_1_21_2);
    }

    public void handlePlayerQuit(Player player) {
        lastPlacement.remove(player.getUniqueId());
    }
}
