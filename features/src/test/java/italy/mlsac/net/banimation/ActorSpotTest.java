// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.banimation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ActorSpotTest {

    private final Placement victim = new Placement(new Point(10, 64, 10), 0f, 0f);

    private static ActorCue spawn() {
        return new ActorCue(0, ActorAction.SPAWN, ActorPose.EMERGING, 1, 1);
    }

    @Test
    void wardenStandsWhereTheFinderSaysAndFacesTheVictim() {
        List<Double> asked = new ArrayList<>();
        ActorTrack track = new ActorTrack(new ActorSpec(ActorKind.WARDEN, 2.5), (who, distance) -> {
            asked.add(distance);
            return Optional.of(new Point(12.5, 65, 10.5));
        });
        List<AnimationCue> cues = new ArrayList<>();
        track.play(spawn(), victim, 100, cues);
        AnimationCue.ActorSpawned spawned = (AnimationCue.ActorSpawned) cues.get(0);
        assertEquals(List.of(2.5), asked);
        assertEquals(new Point(12.5, 65, 10.5), spawned.at().point());
        assertEquals(ActorTrack.yawToward(new Point(12.5, 65, 10.5), victim.point()), spawned.at().yaw(), 1e-6);
    }

    @Test
    void withoutASpotTheWardenStandsBehindAsBefore() {
        ActorTrack track = new ActorTrack(new ActorSpec(ActorKind.WARDEN, 2.5), SpotFinder.NONE);
        List<AnimationCue> cues = new ArrayList<>();
        track.play(spawn(), victim, 100, cues);
        AnimationCue.ActorSpawned spawned = (AnimationCue.ActorSpawned) cues.get(0);
        assertEquals(new Point(10, 64, 7.5), spawned.at().point());
        assertEquals(0f, spawned.at().yaw(), 1e-6);
    }

    @Test
    void theDroneNeverAsksForAFloorSpot() {
        ActorTrack track = new ActorTrack(new ActorSpec(ActorKind.DRONE, 75, 22), (who, distance) -> {
            throw new AssertionError("a flying actor does not stand");
        });
        List<AnimationCue> cues = new ArrayList<>();
        track.play(spawn(), victim, 100, cues);
        assertEquals(64 + 22, ((AnimationCue.ActorSpawned) cues.get(0)).at().point().y(), 1e-9);
    }
}
