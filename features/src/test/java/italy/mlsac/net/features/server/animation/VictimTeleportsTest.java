// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.features.server.animation;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import italy.mlsac.net.banimation.ActorGesture;
import italy.mlsac.net.banimation.ActorKind;
import italy.mlsac.net.banimation.ActorPose;
import italy.mlsac.net.banimation.AnimationDirector;
import italy.mlsac.net.banimation.AnimationEffects;
import italy.mlsac.net.banimation.AnimationScript;
import italy.mlsac.net.banimation.Emission;
import italy.mlsac.net.banimation.FreezeSpec;
import italy.mlsac.net.banimation.ParticleLook;
import italy.mlsac.net.banimation.Placement;
import italy.mlsac.net.banimation.Point;
import italy.mlsac.net.banimation.TitleCue;
import italy.mlsac.net.banimation.WorldSpot;
import italy.mlsac.net.testkit.RecordingLog;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class VictimTeleportsTest {

    private final UUID victim = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();
    private final AtomicLong now = new AtomicLong(10_000);
    private final List<String> commands = new java.util.ArrayList<>();

    private final AnimationEffects effects = new AnimationEffects() {
        public boolean online(UUID p) { return true; }
        public Optional<Placement> location(UUID p) { return Optional.of(new Placement(new Point(0, 64, 0), 0f, 0f)); }
        public Optional<WorldSpot> spot(UUID p) { return Optional.of(new WorldSpot(UUID.randomUUID(), new Point(0, 64, 0))); }
        public void closeInventory(UUID p) { }
        public void resyncInventory(UUID p) { }
        public void resyncInventoryNextTick(UUID p) { }
        public void freeze(UUID p, FreezeSpec f) { }
        public void unfreeze(UUID p) { }
        public int stripInventory(UUID p) { return 0; }
        public void dropItem(UUID p, int i, Point at) { }
        public void dropRemainingItems(UUID p, int i, Point at) { }
        public void teleport(UUID p, Placement t) { }
        public void sound(UUID p, Point at, String s, float v, float pi) { }
        public void title(UUID p, TitleCue t) { }
        public void lightning(UUID p, Point at) { }
        public void particles(UUID p, ParticleLook l, List<Emission> e, Point s, double sp) { }
        public void spawnActor(UUID p, ActorKind k, Placement at, ActorPose pose) { }
        public void poseActor(UUID p, ActorPose pose) { }
        public void moveActor(UUID p, Placement to) { }
        public void gestureActor(UUID p, ActorGesture g) { }
        public void removeActor(UUID p) { }
        public void hideVictim(UUID p, int t) { }
        public void runCommand(String c) { commands.add(c); }
    };

    @Test
    void noTeleportUntilThePunishmentExceptTheAnimationsOwnMoves() {
        AnimationDirector director = new AnimationDirector(effects, () -> 0.5, new RecordingLog());
        VictimTeleports lock = new VictimTeleports(now::get).watching(director);
        assertFalse(lock.refuses(victim));

        AnimationScript script = new AnimationScript("t", 20, false, false, false, 5, -1, Optional.empty(), List.of());
        director.start(victim, script, "ban Steve");
        assertTrue(lock.refuses(victim), "a pearl, /tp or a portal is refused during the animation");
        assertFalse(lock.refuses(other), "players outside the animation keep teleporting");

        lock.markOwnMove(victim);
        assertFalse(lock.refuses(victim), "the animation's own move goes through");
        now.addAndGet(VictimTeleports.OWN_MOVE_GRACE_MILLIS + 1);
        assertTrue(lock.refuses(victim), "the mark runs out");

        while (director.tick(victim)) {
        }
        assertFalse(lock.refuses(victim), "free again once the animation is over");

        director.start(victim, script, "ban Steve");
        director.quit(victim);
        assertFalse(lock.refuses(victim), "free once he left and the command ran");
        assertTrue(commands.contains("ban Steve"));
    }
}
