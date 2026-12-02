// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.features.server.animation;

import italy.mlsac.net.banimation.Point;
import italy.mlsac.net.packet.MetadataEntry;
import italy.mlsac.net.packet.PacketSender;
import italy.mlsac.net.packet.VirtualEntity;
import italy.mlsac.net.packet.VirtualEntityType;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * An explosion made of block displays at one spot: a white-hot flash, a fireball of orange, yellow and red blocks
 * that swells and burns out while rising, a column of grey and black smoke blocks, and debris that flies out on
 * arcs, tumbles and lands. Each block gets a few keyframes; between them the client interpolates the transformation
 * by itself, so a keyframe is one metadata packet per block.
 */
final class FakeBlast {

    static final int END_AGE = 52;
    static final double GROUND = -0.9;
    private static final String[] FIRE = {"minecraft:orange_concrete", "minecraft:yellow_concrete",
            "minecraft:red_concrete", "minecraft:shroomlight", "minecraft:orange_concrete", "minecraft:magma_block",
            "minecraft:yellow_concrete", "minecraft:red_concrete", "minecraft:shroomlight", "minecraft:orange_concrete",
            "minecraft:yellow_concrete", "minecraft:magma_block"};
    private static final String[] SMOKE = {"minecraft:gray_concrete", "minecraft:black_concrete",
            "minecraft:gray_wool", "minecraft:coal_block", "minecraft:black_wool", "minecraft:gray_concrete",
            "minecraft:light_gray_wool", "minecraft:black_concrete", "minecraft:gray_wool", "minecraft:coal_block",
            "minecraft:gray_concrete", "minecraft:light_gray_wool", "minecraft:black_wool", "minecraft:gray_wool"};
    private static final String[] DEBRIS = {"minecraft:light_gray_concrete", "minecraft:gray_concrete",
            "minecraft:black_concrete", "minecraft:orange_concrete", "minecraft:light_gray_concrete",
            "minecraft:magma_block"};

    private final Point at;
    private final List<UUID> viewers;
    private final List<Piece> pieces;

    private FakeBlast(Point at, List<UUID> viewers, List<Piece> pieces) {
        this.at = at;
        this.viewers = viewers;
        this.pieces = pieces;
    }

    static FakeBlast random(Point at, List<UUID> viewers, AtomicInteger ids, Random random) {
        List<Piece> pieces = new ArrayList<>();
        pieces.add(flash(ids.getAndDecrement()));
        for (int i = 0; i < FIRE.length; i++) {
            pieces.add(fire(ids.getAndDecrement(), FIRE[i], random));
        }
        for (int i = 0; i < SMOKE.length; i++) {
            pieces.add(smoke(ids.getAndDecrement(), SMOKE[i], random));
        }
        for (int i = 0; i < 14; i++) {
            pieces.add(debris(ids.getAndDecrement(), DEBRIS[i % DEBRIS.length], random));
        }
        return new FakeBlast(at, viewers, pieces);
    }

    void spawn(PacketSender sender) {
        for (UUID viewer : viewers) {
            for (Piece piece : pieces) {
                sender.spawnVirtual(viewer, new VirtualEntity(piece.id, UUID.randomUUID(),
                        VirtualEntityType.BLOCK_DISPLAY, at.x(), at.y(), at.z()));
                Key first = piece.keys.get(0);
                List<MetadataEntry> entries = new ArrayList<>(transform(first));
                entries.add(new MetadataEntry.BlockStateValue(FakeActors.BLOCK_STATE_INDEX, piece.block));
                entries.add(new MetadataEntry.FloatValue(FakeActors.VIEW_RANGE_INDEX, FakeActors.DRONE_VIEW_RANGE));
                if (piece.glows) {
                    entries.add(new MetadataEntry.IntValue(FakeActors.BRIGHTNESS_INDEX, FakeActors.FULL_BRIGHT));
                }
                sender.updateVirtualMetadata(viewer, piece.id, entries);
            }
            sender.flush(viewer);
        }
    }

    /** Sends the keyframes that start at {@code age}; false once the blast is over and its blocks are gone. */
    boolean age(PacketSender sender, int age) {
        if (age >= END_AGE) {
            destroy(sender);
            return false;
        }
        for (UUID viewer : viewers) {
            boolean sent = false;
            for (Piece piece : pieces) {
                for (int k = 1; k < piece.keys.size(); k++) {
                    Key key = piece.keys.get(k);
                    if (key.age == age) {
                        List<MetadataEntry> entries = new ArrayList<>();
                        entries.add(new MetadataEntry.IntValue(FakeActors.INTERPOLATION_DELAY_INDEX, 0));
                        entries.add(new MetadataEntry.IntValue(FakeActors.TRANSFORM_INTERPOLATION_INDEX, key.ticks));
                        entries.addAll(transform(key));
                        sender.updateVirtualMetadata(viewer, piece.id, entries);
                        sent = true;
                    }
                }
            }
            if (sent) {
                sender.flush(viewer);
            }
        }
        return true;
    }

    void destroy(PacketSender sender) {
        int[] ids = pieces.stream().mapToInt(piece -> piece.id).toArray();
        for (UUID viewer : viewers) {
            sender.destroyVirtual(viewer, ids.clone());
            sender.flush(viewer);
        }
    }

    int blocks() {
        return pieces.size();
    }

    List<Piece> pieces() {
        return pieces;
    }

    // A cube of edge "scale" centred on "center" and turned by "rotation": the display maps the unit cube with
    // translation + rotation * scale, so the translation is the centre minus the turned half diagonal.
    private static List<MetadataEntry> transform(Key key) {
        float half = key.scale / 2;
        float[] h = rotate(key.rotation, half, half, half);
        return List.of(new MetadataEntry.VectorValue(FakeActors.TRANSLATION_INDEX, key.center[0] - h[0],
                        key.center[1] - h[1], key.center[2] - h[2]),
                new MetadataEntry.VectorValue(FakeActors.SCALE_INDEX, key.scale, key.scale, key.scale),
                new MetadataEntry.QuaternionValue(FakeActors.LEFT_ROTATION_INDEX, key.rotation[0], key.rotation[1],
                        key.rotation[2], key.rotation[3]));
    }

    static float[] rotate(float[] q, float x, float y, float z) {
        float qx = q[0];
        float qy = q[1];
        float qz = q[2];
        float qw = q[3];
        float tx = 2 * (qy * z - qz * y);
        float ty = 2 * (qz * x - qx * z);
        float tz = 2 * (qx * y - qy * x);
        return new float[] {x + qw * tx + (qy * tz - qz * ty), y + qw * ty + (qz * tx - qx * tz),
                z + qw * tz + (qx * ty - qy * tx)};
    }

    private static Piece flash(int id) {
        float[] none = {0f, 0f, 0f, 1f};
        return new Piece(id, "minecraft:white_concrete", true, List.of(
                new Key(0, new float[] {0f, 0.2f, 0f}, 0.4f, none, 0),
                new Key(1, new float[] {0f, 0.6f, 0f}, 4.2f, spin(none, 0f, 0.6f, 0.2f, 0.6f), 2),
                new Key(3, new float[] {0f, 0.9f, 0f}, 0.0f, spin(none, 0.3f, 0.9f, 0f, 1.0f), 3)));
    }

    private static Piece fire(int id, String block, Random random) {
        double[] d = direction(random, 0.25);
        float r = (float) (0.9 + random.nextDouble() * 1.2);
        float size = (float) (1.5 + random.nextDouble() * 1.2);
        float[] q0 = randomRotation(random);
        float[] q1 = spin(q0, random, 0.7f);
        float[] q2 = spin(q1, random, 0.7f);
        float[] q3 = spin(q2, random, 0.7f);
        return new Piece(id, block, true, List.of(
                new Key(0, new float[] {0f, 0f, 0f}, 0.3f, q0, 0),
                new Key(1, at(d, r, 0.6f), size, q1, 3),
                new Key(5, at(d, r * 1.3f, 1.6f), size * 1.1f, q2, 6),
                new Key(11, at(d, r * 1.5f, 3.2f), size * 1.15f, spin(q2, random, 0.7f), 7),
                new Key(18, at(d, r * 1.6f, 5.0f), 0f, q3, 8)));
    }

    private static Piece smoke(int id, String block, Random random) {
        double[] d = direction(random, 0.2);
        float size = (float) (1.5 + random.nextDouble() * 1.1);
        float late = (float) (random.nextDouble() * 3);
        float wide = (float) random.nextDouble();
        float[] q0 = randomRotation(random);
        float[] q1 = spin(q0, random, 0.4f);
        float[] q2 = spin(q1, random, 0.4f);
        float[] q3 = spin(q2, random, 0.4f);
        float[] q4 = spin(q3, random, 0.4f);
        return new Piece(id, block, false, List.of(
                new Key(0, new float[] {0f, 0f, 0f}, 0f, q0, 0),
                new Key(3, at(d, 1.0f + wide, 1.0f), size, q1, 5),
                new Key(10, at(d, 1.8f + wide * 1.2f, 3.5f + late), size + 0.9f, q2, 12),
                new Key(24, at(d, 2.2f + wide * 1.5f, 7.0f + late), size + 1.3f, q3, 14),
                new Key(40, at(d, 2.4f + wide * 1.5f, 10.0f + late), 0f, q4, 11)));
    }

    // Debris flies out on a parabola (speed per tick, gravity per tick squared), tumbles, lands and burns out.
    private static Piece debris(int id, String block, Random random) {
        double angle = random.nextDouble() * Math.PI * 2;
        double out = 0.35 + random.nextDouble() * 0.3;
        double up = 0.35 + random.nextDouble() * 0.4;
        double gravity = 0.08;
        float size = (float) (0.18 + random.nextDouble() * 0.2);
        List<Key> keys = new ArrayList<>();
        float[] q = randomRotation(random);
        keys.add(new Key(0, new float[] {0f, 0f, 0f}, size, q, 0));
        boolean landed = false;
        for (int t = 3; t <= 30 && !landed; t += 3) {
            double y = up * t - 0.5 * gravity * t * t;
            if (y <= GROUND + size / 2) {
                y = GROUND + size / 2;
                landed = true;
            }
            float[] center = {(float) (Math.cos(angle) * out * t), (float) y, (float) (Math.sin(angle) * out * t)};
            q = spin(q, random, 1.0f);
            keys.add(new Key(t, center, size, q, 3));
        }
        Key last = keys.get(keys.size() - 1);
        keys.add(new Key(last.age + 14, last.center, 0f, last.rotation, 8));
        return new Piece(id, block, block.contains("orange") || block.contains("magma"), List.copyOf(keys));
    }

    private static double[] direction(Random random, double lift) {
        double angle = random.nextDouble() * Math.PI * 2;
        double tilt = (random.nextDouble() * 2 - 1) * 0.8 + lift;
        double flat = Math.sqrt(Math.max(0, 1 - tilt * tilt));
        return new double[] {Math.cos(angle) * flat, tilt, Math.sin(angle) * flat};
    }

    private static float[] at(double[] d, float r, float rise) {
        return new float[] {(float) (d[0] * r), (float) (d[1] * r + rise), (float) (d[2] * r)};
    }

    private static float[] randomRotation(Random random) {
        double u1 = random.nextDouble();
        double u2 = random.nextDouble() * Math.PI * 2;
        double u3 = random.nextDouble() * Math.PI * 2;
        double a = Math.sqrt(1 - u1);
        double b = Math.sqrt(u1);
        return new float[] {(float) (a * Math.sin(u2)), (float) (a * Math.cos(u2)), (float) (b * Math.sin(u3)),
                (float) (b * Math.cos(u3))};
    }

    // Turns q by a random axis and an angle up to "most" radians (kept under pi so interpolation goes the short way).
    private static float[] spin(float[] q, Random random, float most) {
        double[] axis = direction(random, 0);
        return spin(q, (float) axis[0], (float) axis[1], (float) axis[2], (float) (most * (0.5 + random.nextDouble() / 2)));
    }

    private static float[] spin(float[] q, float ax, float ay, float az, float angle) {
        float norm = (float) Math.sqrt(ax * ax + ay * ay + az * az);
        float s = (float) Math.sin(angle / 2) / norm;
        float bx = ax * s;
        float by = ay * s;
        float bz = az * s;
        float bw = (float) Math.cos(angle / 2);
        return new float[] {bw * q[0] + bx * q[3] + by * q[2] - bz * q[1],
                bw * q[1] - bx * q[2] + by * q[3] + bz * q[0],
                bw * q[2] + bx * q[1] - by * q[0] + bz * q[3],
                bw * q[3] - bx * q[0] - by * q[1] - bz * q[2]};
    }

    record Key(int age, float[] center, float scale, float[] rotation, int ticks) {
    }

    record Piece(int id, String block, boolean glows, List<Key> keys) {
    }
}
