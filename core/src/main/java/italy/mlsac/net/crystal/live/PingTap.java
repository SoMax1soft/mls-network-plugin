// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.live;

import italy.mlsac.net.crystal.events.EventRecorder;
import italy.mlsac.net.crystal.session.CrystalSession;
import italy.mlsac.net.crystal.session.CrystalSessions;
import italy.mlsac.net.detection.ViewedBodies;
import italy.mlsac.net.packet.InboundContext;
import italy.mlsac.net.packet.ListenerOrder;
import italy.mlsac.net.packet.OutboundContext;
import italy.mlsac.net.packet.PacketLayer;
import italy.mlsac.net.packet.PongPacket;
import italy.mlsac.net.packet.Registration;
import italy.mlsac.net.packet.TransactionPingPacket;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.LongSupplier;

public final class PingTap {

    private final PacketLayer packets;
    private final CrystalSessions sessions;
    private final ViewedBodies bodies;
    private final LongSupplier clock;
    private final List<Registration> registrations = new ArrayList<>();

    public PingTap(PacketLayer packets, CrystalSessions sessions, ViewedBodies bodies, LongSupplier clock) {
        this.packets = packets;
        this.sessions = sessions;
        this.bodies = bodies;
        this.clock = clock;
    }

    public synchronized void start() {
        if (!registrations.isEmpty()) {
            return;
        }
        registrations.add(packets.onOutbound(TransactionPingPacket.class, ListenerOrder.OBSERVE, this::queued));
        registrations.add(packets.onInbound(PongPacket.class, ListenerOrder.OBSERVE, this::answered));
    }

    public synchronized void stop() {
        registrations.forEach(Registration::unregister);
        registrations.clear();
    }

    void queued(OutboundContext<TransactionPingPacket> context) {
        if (context.cancelled()) {
            return;
        }
        TransactionPingPacket ping = context.packet();
        EventRecorder events = recorder(ping.viewer(), ping.id());
        if (events == null) {
            return;
        }
        int id = ping.id();
        events.pingQueued(id, clock.getAsLong());
        context.afterSend(() -> events.pingWritten(id, clock.getAsLong()));
    }

    void answered(InboundContext<PongPacket> context) {
        PongPacket pong = context.packet();
        EventRecorder events = recorder(pong.player(), pong.id());
        if (events != null) {
            events.pongReceived(pong.id(), clock.getAsLong());
        }
    }

    private EventRecorder recorder(UUID player, int id) {
        if (!bodies.ownsPing(id)) {
            return null;
        }
        CrystalSession session = sessions.getSession(player);
        return session == null ? null : session.events();
    }
}
