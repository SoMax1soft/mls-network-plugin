// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.events;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public final class Enricher {

    public static final double PICK_RANGE = 8.0;
    public static final double NEAR_PLAYER_BLOCKS = 2.0;

    private Enricher() {
    }

    public static Result build(EnrichJob job, Env env) {
        EventRow row = EventTable.CONTEXT.row();
        Action a = job.action;
        row.set("ref_seq", job.refSeq)
                .set("ref_kind", a.kind.code() + (a.action == null ? "" : ":" + a.action))
                .set("ref_elapsed_ns", job.refElapsedNs);
        double eh = Double.isFinite(env.eyeHeight()) && env.eyeHeight() > 0.0 ? env.eyeHeight() : 1.62;
        boolean pos = job.posValid;
        double ex = job.x;
        double ey = job.y + eh;
        double ez = job.z;
        row.set("eye_height", eh).set("reach_block", env.reachBlock()).set("reach_entity", env.reachEntity());
        if (pos) {
            row.set("eye_x", ex).set("eye_y", ey).set("eye_z", ez);
        }
        if (job.prevValid) {
            row.set("yaw_prev", job.yawPrev).set("pitch_prev", job.pitchPrev);
        }
        if (job.preValid) {
            row.set("yaw_pre", job.yawPre).set("pitch_pre", job.pitchPre);
        }
        boolean postValid = job.postSource != EnrichJob.POST_NONE
                && (job.postSource == EnrichJob.POST_PACKET || job.preValid);
        if (postValid) {
            row.set("yaw_post", job.yawPost).set("pitch_post", job.pitchPost);
        }
        row.set("post_source", job.postSource);

        double[] target = null;
        boolean block = a.blockTarget();
        boolean entity = a.entityTarget();
        int face = a.face == null ? -1 : a.face;
        if (block && pos) {
            if (a.kind == Action.Kind.PLACE && a.cursorX != null) {
                target = new double[]{a.x + a.cursorX, a.y + a.cursorY, a.z + a.cursorZ};
            } else {
                target = Sight.closestOnFace(a.x, a.y, a.z, face, ex, ey, ez);
            }
        } else if (entity && pos && job.entityBox != null) {
            target = Sight.closestOnBox(job.entityBox, ex, ey, ez);
        }
        if (target != null) {
            double dx = target[0] - ex;
            double dy = target[1] - ey;
            double dz = target[2] - ez;
            row.set("target_x", target[0]).set("target_y", target[1]).set("target_z", target[2])
                    .set("target_dist", Math.sqrt(dx * dx + dy * dy + dz * dz));
        }
        row.set("face_visible", block && pos ? Sight.faceVisible(a.x, a.y, a.z, face, ex, ey, ez) : -1);

        int walls = -1;
        boolean worldOk = true;
        if (target != null) {
            int[] fillN = a.kind == Action.Kind.PLACE && block ? Sight.normal(face) : null;
            walls = Sight.walls(env.view(), env.world(), ex, ey, ez, target[0], target[1], target[2],
                    block ? a.x : 0, block ? a.y : 0, block ? a.z : 0, block,
                    fillN == null ? 0 : a.x + fillN[0], fillN == null ? 0 : a.y + fillN[1],
                    fillN == null ? 0 : a.z + fillN[2], fillN != null);
            worldOk = walls >= 0;
        }
        row.set("wall_blocks", walls).set("through_wall", walls < 0 ? -1 : (walls > 0 ? 1 : 0));

        WorldView.BlockShape clicked = null;
        WorldView.BlockShape fill = null;
        if (block) {
            clicked = env.view().shape(env.world(), a.x, a.y, a.z);
            int[] n = Sight.normal(face);
            if (a.kind == Action.Kind.PLACE && n != null) {
                fill = env.view().shape(env.world(), a.x + n[0], a.y + n[1], a.z + n[2]);
            }
        } else if (entity && job.entityBox != null) {
            HitBox b = job.entityBox;
            clicked = env.view().shape(env.world(), (int) Math.floor(b.cx()), (int) Math.floor(b.minY() - 0.5),
                    (int) Math.floor(b.cz()));
        }
        if (clicked != null) {
            row.set("block_class", clicked.blockClass()).set("block_charges", clicked.charges())
                    .set("block_key", clicked.key());
        } else {
            row.set("block_class", -1).set("block_charges", -1);
            if (block || entity && job.entityBox != null) {
                worldOk = false;
            }
        }
        row.set("fill_class", fill == null ? -1 : fill.blockClass());

        int[] placed = a.kind == Action.Kind.PLACE && block ? Sight.normal(face) : null;
        if (placed != null) {
            placed = new int[]{a.x + placed[0], a.y + placed[1], a.z + placed[2]};
        }
        ray(row, "prev", job.prevValid && pos, job.yawPrev, job.pitchPrev, ex, ey, ez, a, job.entityBox, env, placed);
        ray(row, "pre", job.preValid && pos, job.yawPre, job.pitchPre, ex, ey, ez, a, job.entityBox, env, placed);
        double px = job.postPosValid ? job.postX : job.x;
        double py = (job.postPosValid ? job.postY : job.y) + eh;
        double pz = job.postPosValid ? job.postZ : job.z;
        ray(row, "post", postValid && pos, job.yawPost, job.pitchPost, px, py, pz, a, job.entityBox, env, placed);
        row.set("world_valid", worldOk ? 1 : 0);

        row.set("server_slot", env.serverSlot())
                .set("server_main_class", env.serverMainItem() == null ? -1 : Codes.item(env.serverMainItem()))
                .set("server_main_item", env.serverMainItem())
                .set("server_off_class", env.serverOffItem() == null ? -1 : Codes.item(env.serverOffItem()))
                .set("server_off_item", env.serverOffItem());

        double[] anchor;
        if (block) {
            anchor = new double[]{a.x + 0.5, a.y + 0.5, a.z + 0.5};
        } else if (entity && job.entityBox != null) {
            anchor = new double[]{job.entityBox.cx(), job.entityBox.minY(), job.entityBox.cz()};
        } else {
            anchor = pos ? new double[]{ex, ey, ez} : null;
        }
        boolean near = enemies(row, env.enemies(), anchor, ex, ey, ez, pos);
        return new Result(row, near && a.kind == Action.Kind.DIG);
    }

    private static void ray(EventRow row, String prefix, boolean valid, float yaw, float pitch, double ox, double oy,
                            double oz, Action a, HitBox box, Env env, int[] placed) {
        if (!valid) {
            row.set(prefix + "_hit", -1);
            return;
        }
        double[] d = Sight.look(yaw, pitch);
        Sight.Pick pick = placed == null
                ? Sight.pick(env.view(), env.world(), ox, oy, oz, d[0], d[1], d[2], PICK_RANGE)
                : Sight.pick(env.view(), env.world(), ox, oy, oz, d[0], d[1], d[2], PICK_RANGE,
                        placed[0], placed[1], placed[2], true);
        if (pick.hit()) {
            row.set(prefix + "_block_x", pick.x())
                    .set(prefix + "_block_y", pick.y())
                    .set(prefix + "_block_z", pick.z())
                    .set(prefix + "_block_face", pick.face())
                    .set(prefix + "_block_dist", pick.dist());
        }
        double boxT = box == null ? Double.NaN : Sight.rayBox(ox, oy, oz, d[0], d[1], d[2], box, PICK_RANGE);
        if (Double.isFinite(boxT)) {
            row.set(prefix + "_box_dist", boxT);
        }
        int hit;
        if (pick.status() == -1) {
            hit = -1;
        } else if (a.blockTarget()) {
            hit = pick.hit() && pick.x() == a.x && pick.y() == a.y && pick.z() == a.z
                    && (a.face == null || a.face < 0 || pick.face() == a.face) ? 1 : 0;
        } else if (a.entityTarget()) {
            if (box == null) {
                hit = -1;
            } else {
                hit = Double.isFinite(boxT) && (!pick.hit() || boxT <= pick.dist()) ? 1 : 0;
            }
        } else {
            hit = -1;
        }
        row.set(prefix + "_hit", hit);
    }

    private static boolean enemies(EventRow row, List<Enemy> enemies, double[] anchor, double ex, double ey,
                                   double ez, boolean pos) {
        List<Enemy> sorted = new ArrayList<>(enemies == null ? List.of() : enemies);
        row.set("enemies", sorted.size());
        if (anchor == null) {
            return false;
        }
        sorted.sort(Comparator.comparingDouble(e -> e.box().distanceTo(anchor[0], anchor[1], anchor[2])));
        boolean near = false;
        for (int i = 0; i < 2 && i < sorted.size(); i++) {
            Enemy e = sorted.get(i);
            String p = "e" + (i + 1) + "_";
            double boxDist = e.box().distanceTo(anchor[0], anchor[1], anchor[2]);
            row.set(p + "id", e.id())
                    .set(p + "dx", e.x() - anchor[0])
                    .set(p + "dy", e.y() - anchor[1])
                    .set(p + "dz", e.z() - anchor[2])
                    .set(p + "box_dist", boxDist)
                    .set(p + "width", e.width())
                    .set(p + "height", e.height());
            if (pos) {
                row.set(p + "dist", e.box().distanceTo(ex, ey, ez));
            }
            if (e.seenValid()) {
                row.set(p + "seen_dx", e.seenX() - anchor[0]).set(p + "seen_dy", e.seenY() - anchor[1])
                        .set(p + "seen_dz", e.seenZ() - anchor[2]);
            }
            if (boxDist <= NEAR_PLAYER_BLOCKS) {
                near = true;
            }
        }
        return near;
    }

    public record Enemy(int id, double x, double y, double z, double width, double height, boolean seenValid,
                        double seenX, double seenY, double seenZ) {

        HitBox box() {
            return HitBox.hitbox(x, y, z, width, height);
        }
    }

    public record Env(WorldView view, UUID world, double eyeHeight, double reachBlock, double reachEntity,
                      int serverSlot, String serverMainItem, String serverOffItem, List<Enemy> enemies) {
    }

    public record Result(EventRow row, boolean nearPlayer) {
    }
}
