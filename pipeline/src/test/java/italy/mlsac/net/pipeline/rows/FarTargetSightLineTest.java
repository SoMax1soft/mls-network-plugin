// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.pipeline.rows;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import italy.mlsac.net.pipeline.compensation.ClientSightRewind;
import italy.mlsac.net.pipeline.compensation.CompensationBook;
import italy.mlsac.net.pipeline.environment.RayVerdict;
import italy.mlsac.net.pipeline.environment.WorldSightLines;
import italy.mlsac.net.pipeline.geometry.Box;
import italy.mlsac.net.pipeline.input.AttackPacket;
import italy.mlsac.net.pipeline.input.MovementPacket;
import italy.mlsac.net.pipeline.occlusion.LiveOcclusion;
import italy.mlsac.net.pipeline.occlusion.OcclusionCell;
import italy.mlsac.net.pipeline.occlusion.OcclusionKind;
import italy.mlsac.net.pipeline.occlusion.OcclusionProbe;
import italy.mlsac.net.pipeline.occlusion.OcclusionQueue;
import italy.mlsac.net.pipeline.occlusion.WallCheckRequest;
import italy.mlsac.net.pipeline.player.PlayerPosture;
import italy.mlsac.net.pipeline.player.PlayerSample;
import italy.mlsac.net.pipeline.player.ServerSamples;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * The wall check must never ask the world for a sight line across the map. A target that has just teleported next
 * to the viewer is still "seen" at his old place for one ping (the rewind), and on a server that loads chunks for
 * ray traces a line to that old place is a main-thread freeze any two players could cause with /tpa.
 */
class FarTargetSightLineTest {

    private static final UUID WORLD = new UUID(9, 9);
    private static final int VICTIM_ENTITY = 77;
    private static final long MS = 1_000_000L;

    private final UUID attacker = new UUID(1, 2);
    private final UUID victim = new UUID(3, 4);
    private final List<Double> askedLengths = new ArrayList<>();
    private final List<TickRow> rows = new ArrayList<>();
    private final List<ClickRow> clicks = new ArrayList<>();
    private final ServerSamples samples = new ServerSamples();
    private final WorldSightLines world = (id, from, to) -> {
        askedLengths.add(Math.sqrt(from.squaredDistanceTo(to)));
        return RayVerdict.BLOCKED;
    };
    private final RowProducer producer = new RowProducer(attacker, 0, new RowSink() {
        public void tickRow(TickRow row) { rows.add(row); }
        public void clickRow(ClickRow row) { clicks.add(row); }
        public void fightStarted() { }
        public void segmentBroken() { }
    }, samples, new ClientSightRewind(new CompensationBook((p, id) -> { }, purpose -> 0), samples),
            new OcclusionQueue(new LiveOcclusion(new OcclusionProbe(world))), NoPacketRowInput.CARRIED_TO_NEXT_PACKET);

    @Test
    void aHitOnANearbyPlayerIsWallCheckedAsBefore() {
        victimStandsAt(4.0, 800, 1200);
        attackerStandsAtTheOriginWithPing(50);
        producer.movement(lookingAlongX(1200));
        producer.attack(new AttackPacket(attacker, 1201 * MS, VICTIM_ENTITY, false));
        producer.movement(lookingAlongX(1210));
        producer.gameTick();
        assertEquals(1, clicks.size());
        assertTrue(clicks.get(0).measurement().valid());
        assertFalse(askedLengths.isEmpty(), "a normal hit must still be wall checked");
        assertTrue(askedLengths.stream().allMatch(length -> length < 8.0), askedLengths.toString());
        assertEquals(1.0, clicks.get(0).occlusion().wallMargin());
        assertEquals(1, clicks.get(0).occlusion().rayOccluded());
        assertEquals(0.0, rows.get(rows.size() - 1).occlusion().exposure());
    }

    @Test
    void aHitOnAPlayerAcrossTheMapAsksForNoSightLine() {
        victimStandsAt(5_000.0, 800, 1200);
        attackerStandsAtTheOriginWithPing(50);
        producer.movement(lookingAlongX(1200));
        producer.attack(new AttackPacket(attacker, 1201 * MS, VICTIM_ENTITY, false));
        producer.movement(lookingAlongX(1210));
        producer.gameTick();
        assertEquals(1, clicks.size());
        assertTrue(clicks.get(0).measurement().valid(), "the far player is still measured from his own history");
        assertTrue(askedLengths.isEmpty(), askedLengths.toString());
        assertEquals(-1.0, clicks.get(0).occlusion().wallMargin());
    }

    @Test
    void aPlayerWhoJustTeleportedNextToTheViewerIsNotTracedAtHisOldPlace() {
        victimStandsAt(5_000.0, 800, 1100);
        victimStandsAt(4.0, 1120, 1200);
        attackerStandsAtTheOriginWithPing(150);
        producer.movement(lookingAlongX(1200));
        producer.movement(lookingAlongX(1210));
        producer.gameTick();
        TickRow row = rows.get(rows.size() - 1);
        assertTrue(row.measurement().valid(), "the rewind still places the target where the viewer last saw him");
        assertTrue(row.measurement().lens().tight().low().x() > 4_000.0, "the rewound box is the old, far place");
        assertTrue(askedLengths.stream().allMatch(length -> length <= WorldSightLines.LONGEST_SIGHT_LINE),
                "sight lines asked: " + askedLengths);
        assertEquals(-1.0, row.occlusion().exposure(), "an over-long line is answered as unknown");
    }

    @Test
    void theProbeAsksUpToTheLimitAndNotBeyond() {
        assertTrue(WorldSightLines.LONGEST_SIGHT_LINE >= 64.0, "entity interaction range can be set up to 64");
        assertTrue(WorldSightLines.LONGEST_SIGHT_LINE <= 128.0, "a few chunks at most");
        OcclusionProbe probe = new OcclusionProbe(world);
        assertEquals(0.0, probe.exposure(requestWithTargetAt(WorldSightLines.LONGEST_SIGHT_LINE - 3.0)));
        assertEquals(9, askedLengths.size());
        assertEquals(1, probe.centreVerdict(requestWithTargetAt(WorldSightLines.LONGEST_SIGHT_LINE - 3.0)));
        askedLengths.clear();
        assertEquals(-1.0, probe.exposure(requestWithTargetAt(WorldSightLines.LONGEST_SIGHT_LINE + 3.0)));
        assertEquals(-1, probe.centreVerdict(requestWithTargetAt(WorldSightLines.LONGEST_SIGHT_LINE + 3.0)));
        assertEquals(-1.0, probe.exposure(requestWithTargetAt(30_000_000.0)));
        assertEquals(-1, probe.centreVerdict(requestWithTargetAt(Double.MAX_VALUE / 4)));
        assertTrue(askedLengths.isEmpty(), askedLengths.toString());
    }

    private void victimStandsAt(double x, long fromMillis, long toMillis) {
        for (long at = fromMillis; at <= toMillis; at += 20) {
            samples.capture(sample(victim, VICTIM_ENTITY, at * MS, x));
        }
    }

    private void attackerStandsAtTheOriginWithPing(int ping) {
        samples.capture(sample(attacker, 1, 1190 * MS, 0.0));
        samples.storePing(attacker, ping);
    }

    private MovementPacket lookingAlongX(long millis) {
        return new MovementPacket(attacker, millis * MS, -90f, 0f, true, 0.0, 64.0, 0.0, true, true, false);
    }

    private static WallCheckRequest requestWithTargetAt(double x) {
        Box tight = Box.player(x, 64.0, 0.0, 0.6, 1.8);
        return WallCheckRequest.of(OcclusionKind.TICK, new OcclusionCell(), sample(new UUID(1, 2), 1, 0L, 0.0), null,
                tight, tight, -90f, 0f);
    }

    private static PlayerSample sample(UUID who, int entity, long at, double x) {
        return new PlayerSample(who, WORLD, entity, at, x, 64.0, 0.0, 0f, 0f, 1.62, 1.8, 0.6, 0.0, 1f, true, false,
                PlayerPosture.NEUTRAL, "air", null, null, null);
    }
}
