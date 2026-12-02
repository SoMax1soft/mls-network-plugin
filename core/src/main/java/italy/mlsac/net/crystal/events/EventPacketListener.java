// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.events;

import com.github.retrooper.packetevents.event.PacketEvent;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketReceiveEvent;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientAnimation;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientAttack;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientClickWindow;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientCloseWindow;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientEntityAction;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientHeldItemChange;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPickItem;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPickItemFromBlock;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPickItemFromEntity;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerBlockPlacement;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerDigging;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerInput;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientTeleportConfirm;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientUseItem;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerAcknowledgeBlockChanges;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerAcknowledgePlayerDigging;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBlockBreakAnimation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBlockChange;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerCloseWindow;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDamageEvent;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityStatus;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityVelocity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerExplosion;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerHeldItemChange;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerMultiBlockChange;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerOpenWindow;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetCursorItem;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetPlayerInventory;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetSlot;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnPlayer;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerUpdateHealth;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerWindowItems;
import italy.mlsac.net.crystal.live.CrystalSightings;
import italy.mlsac.net.crystal.session.CrystalSession;
import italy.mlsac.net.crystal.session.CrystalSessions;
import italy.mlsac.net.detection.ViewedBodies;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

public final class EventPacketListener extends PacketListenerAbstract {

    private final CrystalSessions sessions;
    private final CrystalSightings crystals;
    private final ViewedBodies bodies;
    private final Logger logger;
    private volatile boolean warned;

    public EventPacketListener(CrystalSessions sessions, CrystalSightings crystals, ViewedBodies bodies,
            Logger logger) {
        super(PacketListenerPriority.MONITOR);
        this.sessions = sessions;
        this.crystals = crystals;
        this.bodies = bodies;
        this.logger = logger;
    }

    private CrystalSession session(User user) {
        if (user == null) {
            return null;
        }
        UUID id = user.getUUID();
        return id == null ? null : sessions.getSession(id);
    }

    static long nanos(PacketEvent event) {
        long t = event.getTimestamp();
        return t > 0 ? t : System.nanoTime();
    }

    @Override
    public void onPacketReceive(PacketReceiveEvent event) {
        if (sessions.noSessions()) {
            return;
        }
        CrystalSession session = session(event.getUser());
        if (session == null) {
            return;
        }
        try {
            Action action = decode(event, event.getPacketType());
            if (action == null) {
                return;
            }
            EventRecorder.Seen seen = action.entityId != null && action.kind == Action.Kind.INTERACT
                    ? seen(event.getUser().getUUID(), action.entityId) : null;
            if (session.events().onAction(action, nanos(event), event.isCancelled(), seen)) {
                session.onCombatAction();
            }
        } catch (RuntimeException e) {
            warnOnce(e);
        }
    }

    private static Action decode(PacketReceiveEvent event, PacketTypeCommon type) {
        if (type == PacketType.Play.Client.PLAYER_BLOCK_PLACEMENT) {
            return ActionDecoder.place(new WrapperPlayClientPlayerBlockPlacement(event), gate(event));
        }
        if (type == PacketType.Play.Client.ANIMATION) {
            return ActionDecoder.swing(new WrapperPlayClientAnimation(event));
        }
        if (type == PacketType.Play.Client.INTERACT_ENTITY) {
            return ActionDecoder.interact(new WrapperPlayClientInteractEntity(event), gate(event));
        }
        if (type == PacketType.Play.Client.ATTACK) {
            return ActionDecoder.attack(new WrapperPlayClientAttack(event));
        }
        if (type == PacketType.Play.Client.HELD_ITEM_CHANGE) {
            return ActionDecoder.heldSlot(new WrapperPlayClientHeldItemChange(event));
        }
        if (type == PacketType.Play.Client.USE_ITEM) {
            return ActionDecoder.useItem(new WrapperPlayClientUseItem(event), gate(event));
        }
        if (type == PacketType.Play.Client.PLAYER_DIGGING) {
            return ActionDecoder.dig(new WrapperPlayClientPlayerDigging(event), gate(event));
        }
        if (type == PacketType.Play.Client.PLAYER_INPUT) {
            return ActionDecoder.input(new WrapperPlayClientPlayerInput(event));
        }
        if (type == PacketType.Play.Client.ENTITY_ACTION) {
            return ActionDecoder.entityAction(new WrapperPlayClientEntityAction(event));
        }
        if (type == PacketType.Play.Client.CLICK_WINDOW) {
            return ActionDecoder.windowClick(new WrapperPlayClientClickWindow(event), gate(event));
        }
        if (type == PacketType.Play.Client.CLOSE_WINDOW) {
            return ActionDecoder.closeWindow(new WrapperPlayClientCloseWindow(event));
        }
        if (type == PacketType.Play.Client.PICK_ITEM) {
            return ActionDecoder.pickSlot(new WrapperPlayClientPickItem(event));
        }
        if (type == PacketType.Play.Client.PICK_ITEM_FROM_BLOCK) {
            return ActionDecoder.pickBlock(new WrapperPlayClientPickItemFromBlock(event));
        }
        if (type == PacketType.Play.Client.PICK_ITEM_FROM_ENTITY) {
            return ActionDecoder.pickEntity(new WrapperPlayClientPickItemFromEntity(event));
        }
        if (type == PacketType.Play.Client.TELEPORT_CONFIRM) {
            return ActionDecoder.teleportConfirm(new WrapperPlayClientTeleportConfirm(event));
        }
        return null;
    }

    private static Gate gate(PacketReceiveEvent event) {
        return Gate.of(event.getServerVersion(), event.getUser() == null ? null : event.getUser().getClientVersion());
    }

    private static Gate gate(PacketSendEvent event) {
        return Gate.of(event.getServerVersion(), event.getUser() == null ? null : event.getUser().getClientVersion());
    }

    private EventRecorder.Seen seen(UUID viewerId, int entityId) {
        double[] crystal = crystals.crystal(viewerId, entityId);
        if (crystal != null) {
            return new EventRecorder.Seen(Codes.ENTITY_END_CRYSTAL, crystal[0], crystal[1], crystal[2],
                    HitBox.hitbox(crystal[0], crystal[1], crystal[2], EventRecorder.CRYSTAL_SIZE,
                            EventRecorder.CRYSTAL_SIZE));
        }
        double[] player = bodies.acknowledged(viewerId, entityId).orElse(null);
        if (player == null) {
            return null;
        }
        return new EventRecorder.Seen(Codes.ENTITY_PLAYER, player[0], player[1], player[2],
                HitBox.hitbox(player[0], player[1], player[2], EventRecorder.PLAYER_WIDTH, EventRecorder.PLAYER_HEIGHT));
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (event.isCancelled() || sessions.noSessions()) {
            return;
        }
        CrystalSession session = session(event.getUser());
        if (session == null) {
            return;
        }
        try {
            EventRecorder recorder = session.events();
            PacketTypeCommon type = event.getPacketType();
            if (type == PacketType.Play.Server.RESPAWN || type == PacketType.Play.Server.JOIN_GAME) {
                recorder.onRespawnOrJoin(nanos(event));
                recorder.marker("system", type == PacketType.Play.Server.RESPAWN ? "respawn_packet" : "join_packet",
                        "", nanos(event));
                return;
            }
            StimulusDecoder.Feed feed = null;
            if (type == PacketType.Play.Server.BLOCK_CHANGE || type == PacketType.Play.Server.MULTI_BLOCK_CHANGE) {
                UUID viewer = event.getUser().getUUID();
                feed = c -> sessions.onBlockChange(viewer, c.x(), c.y(), c.z(), c.key(), c.solid(), c.charges());
            }
            Outbound outbound = decode(event, type, recorder, feed);
            if (outbound == null) {
                return;
            }
            List<Stimulus> stimuli = recorder.onOutbound(outbound, nanos(event));
            if (stimuli.isEmpty()) {
                return;
            }
            event.getTasksAfterSend().add(() -> afterWrite(recorder, stimuli));
        } catch (RuntimeException e) {
            warnOnce(e);
        }
    }

    void afterWrite(EventRecorder recorder, List<Stimulus> stimuli) {
        try {
            recorder.written(stimuli, System.nanoTime());
        } catch (RuntimeException e) {
            warnOnce(e);
        }
    }

    private static Outbound decode(PacketSendEvent event, PacketTypeCommon type, EventRecorder recorder,
            StimulusDecoder.Feed feed) {
        if (type == PacketType.Play.Server.BLOCK_CHANGE) {
            return StimulusDecoder.block(new WrapperPlayServerBlockChange(event), recorder::near, feed);
        }
        if (type == PacketType.Play.Server.MULTI_BLOCK_CHANGE) {
            return StimulusDecoder.multiBlock(new WrapperPlayServerMultiBlockChange(event), recorder::near,
                    gate(event), feed);
        }
        if (type == PacketType.Play.Server.SPAWN_ENTITY) {
            return StimulusDecoder.spawn(new WrapperPlayServerSpawnEntity(event));
        }
        if (type == PacketType.Play.Server.SPAWN_PLAYER) {
            return StimulusDecoder.spawnPlayer(new WrapperPlayServerSpawnPlayer(event));
        }
        if (type == PacketType.Play.Server.DESTROY_ENTITIES) {
            return StimulusDecoder.destroy(new WrapperPlayServerDestroyEntities(event));
        }
        if (type == PacketType.Play.Server.ENTITY_VELOCITY) {
            return StimulusDecoder.velocity(new WrapperPlayServerEntityVelocity(event));
        }
        if (type == PacketType.Play.Server.ENTITY_STATUS) {
            return StimulusDecoder.status(new WrapperPlayServerEntityStatus(event));
        }
        if (type == PacketType.Play.Server.UPDATE_HEALTH) {
            return StimulusDecoder.health(new WrapperPlayServerUpdateHealth(event));
        }
        if (type == PacketType.Play.Server.EXPLOSION) {
            return StimulusDecoder.explosion(new WrapperPlayServerExplosion(event), gate(event));
        }
        if (type == PacketType.Play.Server.DAMAGE_EVENT) {
            return StimulusDecoder.damage(new WrapperPlayServerDamageEvent(event));
        }
        if (type == PacketType.Play.Server.SET_SLOT) {
            return StimulusDecoder.setSlot(new WrapperPlayServerSetSlot(event), gate(event));
        }
        if (type == PacketType.Play.Server.SET_PLAYER_INVENTORY) {
            return StimulusDecoder.playerInventory(new WrapperPlayServerSetPlayerInventory(event));
        }
        if (type == PacketType.Play.Server.WINDOW_ITEMS) {
            return StimulusDecoder.windowItems(new WrapperPlayServerWindowItems(event), gate(event));
        }
        if (type == PacketType.Play.Server.SET_CURSOR_ITEM) {
            return StimulusDecoder.cursor(new WrapperPlayServerSetCursorItem(event));
        }
        if (type == PacketType.Play.Server.HELD_ITEM_CHANGE) {
            return StimulusDecoder.heldSlot(new WrapperPlayServerHeldItemChange(event));
        }
        if (type == PacketType.Play.Server.OPEN_WINDOW) {
            return StimulusDecoder.openWindow(new WrapperPlayServerOpenWindow(event), gate(event));
        }
        if (type == PacketType.Play.Server.CLOSE_WINDOW) {
            return StimulusDecoder.closeWindow(new WrapperPlayServerCloseWindow(event));
        }
        if (type == PacketType.Play.Server.ACKNOWLEDGE_BLOCK_CHANGES) {
            return StimulusDecoder.ack(new WrapperPlayServerAcknowledgeBlockChanges(event));
        }
        if (type == PacketType.Play.Server.ACKNOWLEDGE_PLAYER_DIGGING) {
            return StimulusDecoder.digAck(new WrapperPlayServerAcknowledgePlayerDigging(event));
        }
        if (type == PacketType.Play.Server.BLOCK_BREAK_ANIMATION) {
            return StimulusDecoder.breakProgress(new WrapperPlayServerBlockBreakAnimation(event), recorder::near);
        }
        return null;
    }

    private void warnOnce(RuntimeException e) {
        if (!warned) {
            warned = true;
            logger.warning("[Flare] event packet handling failed, continuing: " + e);
        }
    }
}
