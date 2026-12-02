// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.live;

import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.packettype.PacketType;
import com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class CrystalSightings extends PacketListenerAbstract {

    private final Map<UUID, Map<Integer, double[]>> byViewer = new ConcurrentHashMap<>();

    public CrystalSightings() {
        super(PacketListenerPriority.MONITOR);
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        PacketTypeCommon type = event.getPacketType();
        if (type != PacketType.Play.Server.SPAWN_ENTITY && type != PacketType.Play.Server.DESTROY_ENTITIES
                && type != PacketType.Play.Server.RESPAWN && type != PacketType.Play.Server.JOIN_GAME) {
            return;
        }
        if (event.isCancelled() || event.getUser() == null || event.getUser().getUUID() == null) {
            return;
        }
        UUID viewer = event.getUser().getUUID();
        try {
            if (type == PacketType.Play.Server.SPAWN_ENTITY) {
                WrapperPlayServerSpawnEntity spawn = new WrapperPlayServerSpawnEntity(event);
                if (spawn.getEntityType() == EntityTypes.END_CRYSTAL) {
                    Vector3d p = spawn.getPosition();
                    spawned(viewer, spawn.getEntityId(), p.getX(), p.getY(), p.getZ());
                }
            } else if (type == PacketType.Play.Server.DESTROY_ENTITIES) {
                Map<Integer, double[]> own = byViewer.get(viewer);
                if (own != null) {
                    destroyed(own, new WrapperPlayServerDestroyEntities(event).getEntityIds());
                }
            } else if (type == PacketType.Play.Server.RESPAWN || type == PacketType.Play.Server.JOIN_GAME) {
                clear(viewer);
            }
        } catch (RuntimeException ignored) {
        }
    }

    void spawned(UUID viewer, int entityId, double x, double y, double z) {
        Map<Integer, double[]> own = byViewer.computeIfAbsent(viewer, id -> new HashMap<>());
        synchronized (own) {
            own.put(entityId, new double[]{x, y, z});
        }
    }

    private static void destroyed(Map<Integer, double[]> own, int[] ids) {
        synchronized (own) {
            for (int id : ids) {
                own.remove(id);
            }
        }
    }

    public double[] crystal(UUID viewer, int entityId) {
        Map<Integer, double[]> own = byViewer.get(viewer);
        if (own == null) {
            return null;
        } else {
            synchronized (own) {
                double[] at = own.get(entityId);
                return at == null ? null : (double[])at.clone();
            }
        }
    }

    public Map<Integer, double[]> crystals(UUID viewer) {
        Map<Integer, double[]> own = byViewer.get(viewer);
        if (own == null) {
            return Map.of();
        } else {
            synchronized (own) {
                Map<Integer, double[]> out = new HashMap<>();
                own.forEach((id, at) -> out.put(id, (double[])at.clone()));
                return out;
            }
        }
    }

    public void clear(UUID viewer) {
        Map<Integer, double[]> own = byViewer.get(viewer);
        if (own != null) {
            synchronized (own) {
                own.clear();
            }
        }
    }

    public void forget(UUID viewer) {
        byViewer.remove(viewer);
    }

    public void forgetAll() {
        byViewer.clear();
    }
}
