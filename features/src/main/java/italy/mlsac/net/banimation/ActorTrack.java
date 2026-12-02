// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.banimation;

import java.util.List;
import java.util.Optional;

final class ActorTrack {

    static final double EYE_HEIGHT = 1.62;
    static final int HIDDEN_AFTER_END_TICKS = 40;
    static final double DEFAULT_DIVE_ANGLE = 35.0;

    private final ActorSpec spec;
    private final SpotFinder spots;
    private Placement at;
    private Point stride = new Point(0, 0, 0);
    private int strideLeft;
    private int flightLeft;
    private double flightHeight;
    private double diveSlope;
    private boolean diving;
    private int blastAge = -1;
    private boolean unseen;

    ActorTrack(ActorSpec spec) {
        this(spec, SpotFinder.NONE);
    }

    ActorTrack(ActorSpec spec, SpotFinder spots) {
        this.spec = spec;
        this.spots = spots;
    }

    Optional<Point> position() {
        return Optional.ofNullable(at).map(Placement::point);
    }

    /**
     * The flight is skipped (the victim is under cover): the actor is already where it was flying to, {@code height}
     * above the victim's feet, and was never shown to anybody, so what it does next (EXPLODE) happens there.
     */
    void arriveUnseen(Placement victim, double height) {
        at = new Placement(victim.point().plus(0, height, 0), victim.yaw(), 0f);
        unseen = true;
        strideLeft = 0;
        flightLeft = 0;
    }

    void walk(Placement victim, List<AnimationCue> cues) {
        if (blastAge >= 0) {
            cues.add(new AnimationCue.BlastAged(++blastAge));
        }
        if (at != null && flightLeft > 0) {
            fly(victim, cues);
            return;
        }
        if (at == null || strideLeft <= 0) {
            return;
        }
        strideLeft--;
        at = new Placement(at.point().plus(stride), at.yaw(), at.pitch());
        cues.add(new AnimationCue.ActorMoved(at));
    }

    void play(ActorCue cue, Placement victim, int ticksLeft, List<AnimationCue> cues) {
        switch (cue.action()) {
            case SPAWN -> spawn(cue.pose(), victim, cues);
            case SWALLOW_VICTIM -> cues.add(new AnimationCue.VictimHidden(ticksLeft + HIDDEN_AFTER_END_TICKS));
            case REMOVE -> remove(cues);
            default -> {
                if (at != null) {
                    act(cue, victim, cues);
                }
            }
        }
    }

    private void spawn(ActorPose pose, Placement victim, List<AnimationCue> cues) {
        if (at != null) {
            return;
        }
        double yaw = Math.toRadians(victim.yaw());
        Point behind = victim.point().plus(Math.sin(yaw) * spec.distanceBehind(), 0,
                -Math.cos(yaw) * spec.distanceBehind());
        if (spec.kind().flies()) {
            at = new Placement(behind.plus(0, spec.height(), 0), yawToward(behind, victim.point()), 0f);
        } else {
            Optional<Point> spot = spots.near(victim, spec.distanceBehind());
            Point stand = spot.orElse(behind);
            at = new Placement(stand, spot.isPresent() ? yawToward(stand, victim.point()) : victim.yaw(), 0f);
        }
        cues.add(new AnimationCue.ActorSpawned(spec.kind(), at, pose));
    }

    private void remove(List<AnimationCue> cues) {
        if (at == null) {
            return;
        }
        at = null;
        strideLeft = 0;
        flightLeft = 0;
        if (unseen) {
            unseen = false;
            return;
        }
        cues.add(new AnimationCue.ActorRemoved());
    }

    private void act(ActorCue cue, Placement victim, List<AnimationCue> cues) {
        switch (cue.action()) {
            case POSE -> cues.add(new AnimationCue.ActorPosed(cue.pose()));
            case FACE_VICTIM -> face(victim, cues);
            case STEP -> step(cue, victim, cues);
            case ATTACK -> cues.add(new AnimationCue.ActorGestured(ActorGesture.ATTACK));
            case SHAKE_TENDRILS -> cues.add(new AnimationCue.ActorGestured(ActorGesture.SHAKE_TENDRILS));
            case SONIC_BOOM -> cues.add(new AnimationCue.ActorGestured(ActorGesture.SONIC_BOOM));
            case TURN_VICTIM -> turnVictim(victim, cues);
            case EXPLODE -> {
                blastAge = 0;
                cues.add(new AnimationCue.BlastAt(at.point()));
            }
            case FLY_TO_VICTIM -> {
                flightLeft = Math.max(1, cue.ticks());
                flightHeight = cue.height();
                diveSlope = 0;
                strideLeft = 0;
            }
            case STRIKE_VICTIM -> {
                diving = false;
                flightLeft = Math.max(1, cue.ticks());
                flightHeight = cue.height();
                double angle = cue.diveAngle() > 0 ? cue.diveAngle() : DEFAULT_DIVE_ANGLE;
                diveSlope = Math.tan(Math.toRadians(Math.max(5, Math.min(85, angle))));
                strideLeft = 0;
            }
            default -> {
            }
        }
    }

    // Homing flight: every tick the actor covers 1/ticksLeft of the gap to a point above the victim's current
    // position, so it arrives exactly on the last tick wherever the victim has walked to.
    private void fly(Placement victim, List<AnimationCue> cues) {
        Point target = victim.point().plus(0, flightHeight, 0);
        Point from = at.point();
        Point next = diveSlope > 0 ? strikeStep(from, target, flightLeft)
                : from.plus(new Point(target.x() - from.x(), target.y() - from.y(), target.z() - from.z())
                        .times(1.0 / flightLeft));
        flightLeft--;
        Point step = new Point(next.x() - from.x(), next.y() - from.y(), next.z() - from.z());
        float yaw = Math.hypot(step.x(), step.z()) < 1e-6 ? at.yaw() : yawToward(from, next);
        float pitch = step.length() < 1e-6 ? at.pitch()
                : (float) -Math.toDegrees(Math.atan2(step.y(), Math.hypot(step.x(), step.z())));
        at = new Placement(next, yaw, pitch);
        cues.add(new AnimationCue.ActorMoved(at));
    }

    // Strike flight, the way a loitering munition attacks: level flight at its altitude straight at the target, then
    // a straight dive at the dive angle from the point where that line meets the target. Every tick the remaining
    // path (level part plus dive) is measured to where the target is now and 1/ticksLeft of it is flown, so the hit
    // lands exactly on the last tick even if the target runs.
    private Point strikeStep(Point from, Point target, int ticksLeft) {
        double dx = target.x() - from.x();
        double dz = target.z() - from.z();
        double flat = Math.hypot(dx, dz);
        double drop = from.y() - target.y();
        double diveStart = Math.max(0, drop) / diveSlope;
        // Once the dive has begun it is never broken off: if the target runs out of the dive cone the drone
        // keeps going straight at him and simply flies faster, as the remaining path is spread over the ticks left.
        if (diving || flat <= diveStart || drop <= 0 || flat < 1e-6) {
            diving = true;
            return from.plus(new Point(dx, target.y() - from.y(), dz).times(1.0 / ticksLeft));
        }
        double level = flat - diveStart;
        double dive = Math.hypot(diveStart, drop);
        double stride = (level + dive) / ticksLeft;
        double ux = dx / flat;
        double uz = dz / flat;
        if (stride <= level) {
            return from.plus(ux * stride, 0, uz * stride);
        }
        diving = true;
        double rest = (stride - level) / dive;
        Point bend = from.plus(ux * level, 0, uz * level);
        return bend.plus(ux * diveStart * rest, -drop * rest, uz * diveStart * rest);
    }

    private void face(Placement victim, List<AnimationCue> cues) {
        at = new Placement(at.point(), yawToward(at.point(), victim.point()), 0f);
        cues.add(new AnimationCue.ActorMoved(at));
    }

    private void step(ActorCue cue, Placement victim, List<AnimationCue> cues) {
        Point toward = new Point(victim.point().x() - at.point().x(), 0, victim.point().z() - at.point().z());
        double gap = toward.length();
        if (gap < 1e-6) {
            return;
        }
        int ticks = Math.max(1, cue.ticks());
        stride = toward.times(Math.min(cue.distance(), gap) / gap / ticks);
        strideLeft = ticks;
        face(victim, cues);
    }

    private void turnVictim(Placement victim, List<AnimationCue> cues) {
        Point eye = victim.point().plus(0, EYE_HEIGHT, 0);
        Point head = at.point().plus(0, spec.kind().headHeight(), 0);
        double flat = Math.hypot(head.x() - eye.x(), head.z() - eye.z());
        float pitch = (float) -Math.toDegrees(Math.atan2(head.y() - eye.y(), flat));
        cues.add(new AnimationCue.MovedTo(new Placement(victim.point(), yawToward(victim.point(), at.point()), pitch)));
    }

    static float yawToward(Point from, Point to) {
        return (float) Math.toDegrees(Math.atan2(-(to.x() - from.x()), to.z() - from.z()));
    }
}
