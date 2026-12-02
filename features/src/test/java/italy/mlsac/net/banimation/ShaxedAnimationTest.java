// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.banimation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import italy.mlsac.net.testkit.BundledResources;
import italy.mlsac.net.testkit.RecordingLog;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ShaxedAnimationTest {

    private final RecordingLog log = new RecordingLog();
    private final Set<String> particles = Set.of("FLAME", "SMOKE", "LARGE_SMOKE", "EXPLOSION_EMITTER", "LAVA");
    private final Set<String> sounds = Set.of("ENTITY_BEE_LOOP_AGGRESSIVE", "ENTITY_PHANTOM_SWOOP",
            "ENTITY_FIREWORK_ROCKET_LAUNCH", "ENTITY_GENERIC_EXPLODE", "ENTITY_DRAGON_FIREBALL_EXPLODE",
            "ENTITY_EXPERIENCE_ORB_PICKUP");
    private boolean drones = true;
    private final EffectRegistry registry = new EffectRegistry() {
        @Override
        public boolean hasParticle(String name) {
            return particles.contains(name);
        }

        @Override
        public boolean hasSound(String name) {
            return sounds.contains(name);
        }

        @Override
        public boolean modernParticleNames() {
            return true;
        }

        @Override
        public boolean hasActor(ActorKind kind) {
            return drones;
        }
    };
    private final RecordingEffects effects = new RecordingEffects();
    private final UUID player = UUID.randomUUID();
    private final Placement origin = new Placement(new Point(10, 64, 10), 0f, 0f);

    private AnimationScript shaxed() {
        ScriptReader reader = new ScriptReader(new ParticleNames(registry, log), registry,
                StageExtras.IGNORED_AS_BEFORE, log);
        return reader.read("shaxed.yml", BundledResources.yaml("animations/shaxed.yml"));
    }

    @Test
    void scriptLoadsWithoutWarningsAndKeepsThePlayerFree() {
        AnimationScript shaxed = shaxed();
        assertEquals("shaxed", shaxed.name());
        assertEquals(134, shaxed.lengthTicks());
        assertEquals(80, shaxed.punishAtTick());
        assertEquals(Optional.of(new ActorSpec(ActorKind.DRONE, 75, 22)), shaxed.actor());
        assertFalse(shaxed.holdVictimStill());
        assertFalse(shaxed.unequipVictim());
        assertFalse(shaxed.lightningAtEnd());
        assertTrue(shaxed.stages().stream().allMatch(stage -> stage.titles().isEmpty()));
        assertEquals(List.of(), log.warnings);
    }

    @Test
    void droneAppearsHighBehindAndHitsThePlayerWhereverHeRan() {
        effects.online.put(player, origin);
        AnimationDirector director = new AnimationDirector(effects, () -> 0.5, log);
        assertEquals(AnimationLaunch.STARTED, director.start(player, shaxed(), "ban Steve"));
        assertFalse(effects.calls.stream().anyMatch(call -> call.startsWith("freeze")));

        int ticks = 0;
        Point feet = origin.point();
        while (effects.commands.isEmpty()) {
            assertTrue(director.tick(player));
            ticks++;
            if (ticks == 1) {
                assertEquals("actor-spawn DRONE STANDING", effects.calls.stream()
                        .filter(call -> call.startsWith("actor-spawn")).findFirst().orElseThrow());
                Point spawn = effects.actorSpawns.get(0).point();
                assertEquals(64 + 22, spawn.y(), 1e-9);
                assertEquals(10 - 75, spawn.z(), 1e-9);
            }
            feet = feet.plus(0.25, 0, 0.1);
            effects.online.put(player, new Placement(feet, 0f, 0f));
        }
        assertEquals(80, ticks);
        assertEquals(List.of("ban Steve"), effects.commands);

        Placement hit = effects.actorMoves.get(effects.actorMoves.size() - 1);
        Point victimAtImpact = feet.plus(-0.25, 0, -0.1);
        assertEquals(victimAtImpact.x(), hit.point().x(), 1e-6);
        assertEquals(victimAtImpact.y() + 0.9, hit.point().y(), 1e-6);
        assertEquals(victimAtImpact.z(), hit.point().z(), 1e-6);
        assertTrue(hit.pitch() > 10f && hit.pitch() < 60f, "the drone dives nose down, pitch " + hit.pitch());
        assertTrue(effects.calls.contains("actor-remove"));
        assertTrue(effects.soundsHeard.contains("ENTITY_GENERIC_EXPLODE"));
        assertFalse(effects.soundsHeard.contains("ENTITY_BEE_LOOP_AGGRESSIVE"), "the drone flies in silently");
        assertFalse(effects.soundsHeard.contains("ENTITY_PHANTOM_SWOOP"));
        assertFalse(effects.soundsHeard.contains("ENTITY_FIREWORK_ROCKET_LAUNCH"));
        double highest = effects.actorMoves.stream().mapToDouble(move -> move.point().y()).max().orElseThrow();
        assertTrue(highest <= 64 + 22 + 1e-9);

        assertTrue(effects.calls.contains("blast at " + hit.point()));
        while (director.tick(player)) {
            ticks++;
        }
        assertEquals(List.of("ban Steve"), effects.commands);
        assertEquals(133, ticks);
        assertEquals(134 - 80, effects.calls.stream().filter(call -> call.startsWith("blast-age")).count());
        assertTrue(effects.calls.get(effects.calls.size() - 1).startsWith("end-actors")
                || effects.calls.contains("end-actors"));
    }

    @Test
    void againstAStandingPlayerItCruisesLevelThenDivesAtThirtyFiveDegrees() throws java.io.IOException {
        effects.online.put(player, origin);
        AnimationDirector director = new AnimationDirector(effects, () -> 0.5, log);
        director.start(player, shaxed(), "ban Steve");
        while (effects.commands.isEmpty()) {
            director.tick(player);
        }
        List<Placement> path = effects.actorMoves;
        assertEquals(79, path.size());
        int bend = 0;
        while (path.get(bend).pitch() < 1e-3f) {
            assertEquals(64 + 22, path.get(bend).point().y(), 1e-9);
            bend++;
        }
        assertTrue(bend > 25 && bend < 60, "level flight for " + bend + " ticks");
        for (int i = bend + 1; i < path.size(); i++) {
            assertEquals(35f, path.get(i).pitch(), 0.01f);
        }
        Point hit = path.get(path.size() - 1).point();
        assertEquals(10, hit.x(), 1e-6);
        assertEquals(64.9, hit.y(), 1e-6);
        assertEquals(10, hit.z(), 1e-6);
        StringBuilder csv = new StringBuilder("tick,x,y,z,pitch\n");
        for (int i = 0; i < path.size(); i++) {
            Point p = path.get(i).point();
            csv.append(i + 2).append(',').append(p.x()).append(',').append(p.y()).append(',').append(p.z())
                    .append(',').append(path.get(i).pitch()).append('\n');
        }
        java.nio.file.Files.createDirectories(java.nio.file.Path.of("build"));
        java.nio.file.Files.writeString(java.nio.file.Path.of("build/strike-path.csv"), csv);
    }

    @Test
    void aStartedDiveIsNeverBrokenOffTheDroneJustFliesFaster() {
        effects.online.put(player, origin);
        AnimationDirector director = new AnimationDirector(effects, () -> 0.5, log);
        director.start(player, shaxed(), "ban Steve");
        Point feet = origin.point();
        int ticks = 0;
        int diveFrom = -1;
        while (effects.commands.isEmpty()) {
            director.tick(player);
            ticks++;
            List<Placement> path = effects.actorMoves;
            if (diveFrom < 0 && !path.isEmpty() && path.get(path.size() - 1).pitch() > 1e-3f) {
                diveFrom = path.size() - 1;
            }
            if (diveFrom >= 0) {
                feet = feet.plus(0, 0, 0.6);
                effects.online.put(player, new Placement(feet, 0f, 0f));
            }
        }
        assertEquals(80, ticks);
        assertTrue(diveFrom > 0);
        List<Placement> path = effects.actorMoves;
        for (int i = diveFrom; i < path.size(); i++) {
            assertTrue(path.get(i).pitch() > 1e-3f, "the dive went level again at move " + i);
        }
        double first = speed(path, diveFrom + 1);
        double last = speed(path, path.size() - 1);
        assertTrue(last > first, "the drone speeds up after a runner: " + first + " -> " + last);
        Point hit = path.get(path.size() - 1).point();
        Point victim = feet.plus(0, 0, -0.6);
        assertEquals(victim.z(), hit.z(), 1e-6);
        assertEquals(victim.y() + 0.9, hit.y(), 1e-6);
    }

    @Test
    void theDirectorHoldsTheVictimUntilThePunishmentRuns() {
        effects.online.put(player, origin);
        AnimationDirector director = new AnimationDirector(effects, () -> 0.5, log);
        assertFalse(director.holds(player));
        director.start(player, shaxed(), "ban Steve");
        assertTrue(director.holds(player));
        while (effects.commands.isEmpty()) {
            director.tick(player);
        }
        assertFalse(director.holds(player));
    }

    private static double speed(List<Placement> path, int i) {
        Point a = path.get(i - 1).point();
        Point b = path.get(i).point();
        return Math.sqrt(Math.pow(b.x() - a.x(), 2) + Math.pow(b.y() - a.y(), 2) + Math.pow(b.z() - a.z(), 2));
    }

    @Test
    void leavingMidFlightPunishesAtOnce() {
        effects.online.put(player, origin);
        AnimationDirector director = new AnimationDirector(effects, () -> 0.5, log);
        director.start(player, shaxed(), "ban Steve");
        for (int i = 0; i < 40; i++) {
            director.tick(player);
        }
        assertTrue(effects.commands.isEmpty());
        effects.online.remove(player);
        director.quit(player);
        assertEquals(List.of("ban Steve"), effects.commands);
        assertTrue(effects.calls.contains("actor-remove"));
        assertFalse(director.tick(player));
    }

    @Test
    void underCoverThereIsNoDroneThePlayerIsBlownUpAndPunishedAtOnce() {
        effects.online.put(player, origin);
        effects.underCover = true;
        AnimationDirector director = new AnimationDirector(effects, () -> 0.5, log);
        assertEquals(AnimationLaunch.STARTED, director.start(player, shaxed(), "ban Steve"));
        assertEquals(0, effects.coverAsked, "the world is read on the first tick, not where the penalty started");
        assertTrue(effects.commands.isEmpty());

        assertTrue(director.tick(player));
        assertEquals(1, effects.coverAsked);
        assertEquals(List.of("ban Steve"), effects.commands);
        assertTrue(effects.calls.contains("blast at " + origin.point().plus(0, 0.9, 0)));
        assertTrue(effects.soundsHeard.contains("ENTITY_GENERIC_EXPLODE"));
        assertFalse(effects.soundsHeard.contains("ENTITY_BEE_LOOP_AGGRESSIVE"));
        assertFalse(effects.soundsHeard.contains("ENTITY_PHANTOM_SWOOP"));
        assertEquals(List.of(), effects.actorSpawns);
        assertEquals(List.of(), effects.actorMoves);
        assertFalse(effects.calls.contains("actor-remove"), "nothing was shown, so nothing is removed at the hit");
        assertFalse(director.holds(player));

        int ticks = 1;
        while (director.tick(player)) {
            ticks++;
        }
        assertEquals(134 - 80, ticks, "after the hit only the blast burns out");
        assertEquals(134 - 80, effects.calls.stream().filter(call -> call.startsWith("blast-age")).count());
        assertEquals(List.of("ban Steve"), effects.commands);
        assertEquals(1, effects.coverAsked);
        assertEquals(List.of(), effects.actorSpawns);
        assertTrue(effects.calls.contains("end-actors"));
        assertEquals(List.of(), log.warnings);
    }

    @Test
    void underOpenSkyTheCheckIsMadeOnceAndTheDroneFliesAsBefore() {
        effects.online.put(player, origin);
        AnimationDirector director = new AnimationDirector(effects, () -> 0.5, log);
        director.start(player, shaxed(), "ban Steve");
        int ticks = 0;
        while (effects.commands.isEmpty()) {
            director.tick(player);
            ticks++;
        }
        assertEquals(80, ticks);
        assertEquals(1, effects.coverAsked);
        assertEquals(1, effects.actorSpawns.size());
    }

    @Test
    void theFileCanKeepTheFlightUnderCover() {
        java.util.Map<Object, Object> document = new java.util.LinkedHashMap<>(BundledResources.yaml("animations/shaxed.yml"));
        java.util.Map<Object, Object> actor = new java.util.LinkedHashMap<>((java.util.Map<?, ?>) document.get("actor"));
        actor.put("instantUnderCover", false);
        document.put("actor", actor);
        AnimationScript flying = new ScriptReader(new ParticleNames(registry, log), registry,
                StageExtras.IGNORED_AS_BEFORE, log).read("shaxed.yml", document);
        assertEquals(Optional.of(new ActorSpec(ActorKind.DRONE, 75, 22, false)), flying.actor());

        effects.online.put(player, origin);
        effects.underCover = true;
        AnimationDirector director = new AnimationDirector(effects, () -> 0.5, log);
        director.start(player, flying, "ban Steve");
        int ticks = 0;
        while (effects.commands.isEmpty()) {
            director.tick(player);
            ticks++;
        }
        assertEquals(80, ticks);
        assertEquals(0, effects.coverAsked);
        assertEquals(1, effects.actorSpawns.size());
    }

    @Test
    void underCoverATestRunPunishesNobody() {
        effects.online.put(player, origin);
        effects.underCover = true;
        AnimationDirector director = new AnimationDirector(effects, () -> 0.5, log);
        director.start(player, shaxed(), "");
        int ticks = 0;
        while (director.tick(player)) {
            ticks++;
        }
        assertEquals(134 - 80, ticks);
        assertEquals(List.of(), effects.commands);
        assertTrue(effects.calls.contains("blast at " + origin.point().plus(0, 0.9, 0)));
    }

    @Test
    void leavingBeforeTheFirstTickStillPunishesOnce() {
        effects.online.put(player, origin);
        effects.underCover = true;
        AnimationDirector director = new AnimationDirector(effects, () -> 0.5, log);
        director.start(player, shaxed(), "ban Steve");
        effects.online.remove(player);
        director.quit(player);
        assertEquals(List.of("ban Steve"), effects.commands);
        assertFalse(director.tick(player));
        assertEquals(0, effects.coverAsked);
    }

    @Test
    void walkingActorsNeverSkipTheirAnimation() {
        assertFalse(new ActorSpec(ActorKind.WARDEN, 2.5, 0.0, true).instantUnderCover());
        assertTrue(new ActorSpec(ActorKind.DRONE, 75, 22).instantUnderCover());
    }

    @Test
    void oldServersGetTheFallback() {
        drones = false;
        AnimationScript shaxed = shaxed();
        assertEquals(Optional.of("classic_ban"), shaxed.playsInstead());
    }
}
