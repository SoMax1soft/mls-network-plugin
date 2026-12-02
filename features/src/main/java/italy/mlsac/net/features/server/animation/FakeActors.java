// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.features.server.animation;

import italy.mlsac.net.banimation.ActorGesture;
import italy.mlsac.net.banimation.ActorKind;
import italy.mlsac.net.banimation.ActorPose;
import italy.mlsac.net.banimation.Placement;
import italy.mlsac.net.banimation.Point;
import italy.mlsac.net.packet.MetadataEntry;
import italy.mlsac.net.packet.PacketSender;
import italy.mlsac.net.packet.VirtualEntity;
import italy.mlsac.net.packet.VirtualEntityType;
import italy.mlsac.net.packet.VirtualPose;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public final class FakeActors {

    static final int FIRST_ID = 1_500_000_000;
    static final int POSE_INDEX = 6;
    static final byte ATTACK_EVENT = 4;
    static final byte TENDRILS_EVENT = 61;
    static final byte SONIC_BOOM_EVENT = 62;
    static final double MAX_RELATIVE_MOVE = 7.9;
    // Display entity metadata, 1.20.2+ layout (the drone needs 1.20.2, see ActorKind.DRONE)
    static final int INTERPOLATION_DELAY_INDEX = 8;
    static final int TRANSFORM_INTERPOLATION_INDEX = 9;
    static final int MOVE_INTERPOLATION_INDEX = 10;
    static final int TRANSLATION_INDEX = 11;
    static final int SCALE_INDEX = 12;
    static final int LEFT_ROTATION_INDEX = 13;
    static final int RIGHT_ROTATION_INDEX = 14;
    static final int BRIGHTNESS_INDEX = 16;
    static final int VIEW_RANGE_INDEX = 17;
    static final int BLOCK_STATE_INDEX = 23;
    static final int FULL_BRIGHT = (15 << 4) | (15 << 20);
    static final float DRONE_VIEW_RANGE = 3.0f;
    static final int DRONE_MOVE_SMOOTHING_TICKS = 2;
    static final double PROPELLER_STEP = Math.toRadians(37);

    private final PacketSender sender;
    private final AtomicInteger next = new AtomicInteger(FIRST_ID);
    private final Map<UUID, Actor> actors = new ConcurrentHashMap<>();
    private final Map<UUID, FakeBlast> blasts = new ConcurrentHashMap<>();

    public FakeActors(PacketSender sender) {
        this.sender = sender;
    }

    public void spawn(UUID victim, ActorKind kind, Placement at, ActorPose pose, List<UUID> viewers) {
        remove(victim);
        if (kind == ActorKind.DRONE) {
            spawnDrone(victim, at, viewers);
            return;
        }
        Actor actor = new Actor(new int[] {next.getAndDecrement()}, kind, List.copyOf(viewers), at);
        actors.put(victim, actor);
        Point point = at.point();
        VirtualEntity entity = new VirtualEntity(actor.id(), UUID.randomUUID(), type(kind), point.x(), point.y(),
                point.z());
        for (UUID viewer : actor.viewers) {
            sender.spawnVirtualFacing(viewer, entity, at.yaw());
            sender.updateVirtualMetadata(viewer, actor.id(), List.of(pose(pose)));
            sender.flush(viewer);
        }
    }

    public void pose(UUID victim, ActorPose pose) {
        Actor actor = actors.get(victim);
        if (actor == null || actor.kind == ActorKind.DRONE) {
            return;
        }
        for (UUID viewer : actor.viewers) {
            sender.updateVirtualMetadata(viewer, actor.id(), List.of(pose(pose)));
            sender.flush(viewer);
        }
    }

    public void move(UUID victim, Placement to) {
        Actor actor = actors.get(victim);
        if (actor == null) {
            return;
        }
        if (actor.kind.flies()) {
            fly(actor, to);
            return;
        }
        Point from = actor.at.point();
        Point target = new Point(to.point().x(), from.y(), to.point().z());
        actor.at = new Placement(target, to.yaw(), to.pitch());
        for (UUID viewer : actor.viewers) {
            sender.moveVirtualFacing(viewer, actor.id(), target.x() - from.x(), 0, target.z() - from.z(), to.yaw());
            sender.flush(viewer);
        }
    }

    public void gesture(UUID victim, ActorGesture gesture) {
        Actor actor = actors.get(victim);
        if (actor == null || actor.kind == ActorKind.DRONE) {
            return;
        }
        byte event = switch (gesture) {
            case ATTACK -> ATTACK_EVENT;
            case SHAKE_TENDRILS -> TENDRILS_EVENT;
            case SONIC_BOOM -> SONIC_BOOM_EVENT;
        };
        for (UUID viewer : actor.viewers) {
            sender.playVirtualEvent(viewer, actor.id(), event);
            sender.flush(viewer);
        }
    }

    public void remove(UUID victim) {
        Actor actor = actors.remove(victim);
        if (actor == null) {
            return;
        }
        for (UUID viewer : actor.viewers) {
            sender.destroyVirtual(viewer, actor.ids.clone());
            sender.flush(viewer);
        }
    }

    public void blast(UUID victim, Point at, List<UUID> viewers) {
        removeBlast(victim);
        FakeBlast blast = FakeBlast.random(at, List.copyOf(viewers), next, java.util.concurrent.ThreadLocalRandom.current());
        blasts.put(victim, blast);
        blast.spawn(sender);
    }

    public void blastAged(UUID victim, int age) {
        FakeBlast blast = blasts.get(victim);
        if (blast == null) {
            return;
        }
        if (!blast.age(sender, age)) {
            blasts.remove(victim, blast);
        }
    }

    public void removeBlast(UUID victim) {
        FakeBlast blast = blasts.remove(victim);
        if (blast != null) {
            blast.destroy(sender);
        }
    }

    // The drone is one block display per model part plus two propeller blades, all at the same spot. The entity yaw
    // and pitch turn every part around that spot, so moving and turning them together moves the whole model.
    private void spawnDrone(UUID victim, Placement at, List<UUID> viewers) {
        int count = DroneModel.PARTS.size() + 2;
        int[] ids = new int[count];
        for (int i = 0; i < count; i++) {
            ids[i] = next.getAndDecrement();
        }
        Actor actor = new Actor(ids, ActorKind.DRONE, List.copyOf(viewers), at);
        actors.put(victim, actor);
        Point point = at.point();
        for (UUID viewer : actor.viewers) {
            for (int i = 0; i < count; i++) {
                sender.spawnVirtualFacing(viewer, new VirtualEntity(ids[i], UUID.randomUUID(),
                        VirtualEntityType.BLOCK_DISPLAY, point.x(), point.y(), point.z()), at.yaw());
                sender.updateVirtualMetadata(viewer, ids[i], partMetadata(part(actor, i)));
            }
            sender.flush(viewer);
        }
    }

    private void fly(Actor actor, Placement to) {
        Point from = actor.at.point();
        Point target = to.point();
        actor.at = to;
        double dx = target.x() - from.x();
        double dy = target.y() - from.y();
        double dz = target.z() - from.z();
        boolean jump = Math.abs(dx) > MAX_RELATIVE_MOVE || Math.abs(dy) > MAX_RELATIVE_MOVE
                || Math.abs(dz) > MAX_RELATIVE_MOVE;
        actor.propeller += PROPELLER_STEP;
        int parts = DroneModel.PARTS.size();
        for (UUID viewer : actor.viewers) {
            for (int id : actor.ids) {
                if (jump) {
                    sender.teleportVirtualLooking(viewer, id, target.x(), target.y(), target.z(), to.yaw(), to.pitch());
                } else {
                    sender.moveVirtualLooking(viewer, id, dx, dy, dz, to.yaw(), to.pitch());
                }
            }
            for (int i = parts; i < actor.ids.length; i++) {
                sender.updateVirtualMetadata(viewer, actor.ids[i], spin(part(actor, i)));
            }
            sender.flush(viewer);
        }
    }

    private static DroneModel.Part part(Actor actor, int index) {
        int parts = DroneModel.PARTS.size();
        if (index < parts) {
            return DroneModel.PARTS.get(index);
        }
        return DroneModel.blade(actor.propeller + (index - parts) * Math.PI / 2);
    }

    private static List<MetadataEntry> partMetadata(DroneModel.Part part) {
        return List.of(new MetadataEntry.IntValue(MOVE_INTERPOLATION_INDEX, DRONE_MOVE_SMOOTHING_TICKS),
                vector(TRANSLATION_INDEX, part.translation()), vector(SCALE_INDEX, part.scale()),
                quaternion(LEFT_ROTATION_INDEX, part.left()), quaternion(RIGHT_ROTATION_INDEX, part.right()),
                new MetadataEntry.IntValue(BRIGHTNESS_INDEX, FULL_BRIGHT),
                new MetadataEntry.FloatValue(VIEW_RANGE_INDEX, DRONE_VIEW_RANGE),
                new MetadataEntry.BlockStateValue(BLOCK_STATE_INDEX, part.block()));
    }

    private static List<MetadataEntry> spin(DroneModel.Part blade) {
        return List.of(new MetadataEntry.IntValue(INTERPOLATION_DELAY_INDEX, 0),
                new MetadataEntry.IntValue(TRANSFORM_INTERPOLATION_INDEX, 1),
                vector(TRANSLATION_INDEX, blade.translation()), quaternion(LEFT_ROTATION_INDEX, blade.left()));
    }

    private static MetadataEntry vector(int index, float[] value) {
        return new MetadataEntry.VectorValue(index, value[0], value[1], value[2]);
    }

    private static MetadataEntry quaternion(int index, float[] value) {
        return new MetadataEntry.QuaternionValue(index, value[0], value[1], value[2], value[3]);
    }

    private static MetadataEntry pose(ActorPose pose) {
        return new MetadataEntry.PoseValue(POSE_INDEX, VirtualPose.valueOf(pose.name()));
    }

    private static VirtualEntityType type(ActorKind kind) {
        return switch (kind) {
            case WARDEN -> VirtualEntityType.WARDEN;
            case DRONE -> VirtualEntityType.BLOCK_DISPLAY;
        };
    }

    private static final class Actor {

        private final int[] ids;
        private final ActorKind kind;
        private final List<UUID> viewers;
        private volatile Placement at;
        private double propeller;

        private Actor(int[] ids, ActorKind kind, List<UUID> viewers, Placement at) {
            this.ids = ids;
            this.kind = kind;
            this.viewers = viewers;
            this.at = at;
        }

        private int id() {
            return ids[0];
        }
    }
}
