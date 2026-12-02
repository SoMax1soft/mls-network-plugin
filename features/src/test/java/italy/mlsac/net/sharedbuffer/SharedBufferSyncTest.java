// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.sharedbuffer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import italy.mlsac.net.scoring.CheckTrail;
import italy.mlsac.net.scoring.ModelResult;
import italy.mlsac.net.scoring.SuspectKind;
import italy.mlsac.net.scoring.SuspectRecord;
import italy.mlsac.net.scoring.SuspectRoster;
import italy.mlsac.net.scoring.SuspectSnapshot;
import italy.mlsac.net.scoring.Trend;
import italy.mlsac.net.scoring.ViolationLedger;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SharedBufferSyncTest {

    private static final long KEEP = Duration.ofMinutes(15).toMillis();

    private final UUID player = UUID.randomUUID();
    private final MemoryStore redis = new MemoryStore();
    private final Server lobby = new Server(redis);
    private final Server duels = new Server(redis);

    @Test
    void bufferAndViolationLevelFollowThePlayerToAnotherServer() throws Exception {
        SuspectRecord onLobby = lobby.join(player);
        lobby.sync.round(0);
        onLobby.count("ultra", 0.99, before -> 4.5);
        lobby.ledger.raise(player);
        lobby.ledger.raise(player);
        lobby.sync.round(500);
        lobby.leave(player);
        lobby.sync.round(1_000);

        SuspectRecord onDuels = duels.join(player);
        assertEquals(0.0, onDuels.buffer());
        duels.sync.round(1_000);

        assertEquals(4.5, onDuels.buffer());
        assertEquals(2, duels.ledger.level(player));
    }

    @Test
    void theLatestServerWinsWhenThePlayerComesBack() throws Exception {
        SuspectRecord onLobby = lobby.join(player);
        lobby.sync.round(0);
        onLobby.count("ultra", 0.99, before -> 6.0);
        lobby.sync.round(500);
        lobby.leave(player);
        lobby.sync.round(1_000);

        SuspectRecord onDuels = duels.join(player);
        duels.sync.round(1_000);
        onDuels.count("ultra", 0.99, before -> before + 1.5);
        duels.sync.round(1_500);
        duels.leave(player);
        duels.sync.round(2_000);

        SuspectRecord back = lobby.join(player);
        assertEquals(6.0, back.buffer());
        lobby.sync.round(2_500);
        assertEquals(7.5, back.buffer());
    }

    @Test
    void lastChangesAreSavedWhenThePlayerLeavesBetweenRounds() throws Exception {
        SuspectRecord onLobby = lobby.join(player);
        lobby.sync.round(0);
        onLobby.count("ultra", 0.99, before -> 3.0);
        lobby.leave(player);
        lobby.sync.round(500);

        assertEquals(Optional.of(new SharedEntry(3.0, 0)), redis.amounts(player));
        assertEquals(0, lobby.sync.tracked());
    }

    @Test
    void unchangedBuffersAreNotRewrittenUntilHalfTheKeepTimePassed() throws Exception {
        SuspectRecord onLobby = lobby.join(player);
        lobby.sync.round(0);
        onLobby.count("ultra", 0.99, before -> 2.0);
        lobby.sync.round(500);
        int writes = redis.writes;
        lobby.sync.round(1_000);
        lobby.sync.round(KEEP / 2);
        assertEquals(writes, redis.writes);
        lobby.sync.round(500 + KEEP / 2);
        assertEquals(writes + 1, redis.writes);
    }

    @Test
    void aCleanPlayerIsNotWrittenUntilTheBufferMoves() throws Exception {
        SuspectRecord onLobby = lobby.join(player);
        lobby.sync.round(0);
        lobby.leave(player);
        lobby.sync.round(500);
        assertEquals(0, redis.writes);
        assertFalse(redis.stored(player).isPresent());
        onLobby = lobby.join(player);
        lobby.sync.round(1_000);
        onLobby.count("ultra", 0.99, before -> 1.0);
        lobby.sync.round(1_500);
        onLobby.resetBuffer(0.0);
        lobby.sync.round(2_000);
        assertEquals(Optional.of(SharedEntry.EMPTY), redis.amounts(player));
    }

    @Test
    void aBufferClearedElsewhereIsNotRevivedFromAnOldVisit() throws Exception {
        SuspectRecord onDuels = duels.join(player);
        duels.sync.round(0);
        onDuels.count("ultra", 0.99, before -> 5.0);
        duels.sync.round(500);
        duels.leave(player);
        duels.sync.round(1_000);

        SuspectRecord onLobby = lobby.join(player);
        lobby.sync.round(1_000);
        assertEquals(5.0, onLobby.buffer());
        onLobby.resetBuffer(0.0);
        lobby.sync.round(1_500);
        lobby.leave(player);
        lobby.sync.round(2_000);

        SuspectRecord back = duels.join(player);
        assertEquals(5.0, back.buffer());
        duels.sync.round(2_000);
        assertEquals(0.0, back.buffer());
        assertEquals(Optional.of(SharedEntry.EMPTY), redis.amounts(player));
    }

    @Test
    void leavingRestartsTheKeepTimeOfAnUnchangedBuffer() throws Exception {
        SuspectRecord onLobby = lobby.join(player);
        lobby.sync.round(0);
        onLobby.count("ultra", 0.99, before -> 2.0);
        lobby.sync.round(500);
        int writes = redis.writes;
        lobby.leave(player);
        lobby.sync.round(KEEP / 2 - 1);
        assertEquals(writes + 1, redis.writes);
    }

    @Test
    void aBufferIsNotPushedBeforeTheStoredOneWasRead() throws Exception {
        redis.put(player, new SharedEntry(5.0, 1));
        redis.down = true;
        SuspectRecord onDuels = duels.join(player);
        onDuels.count("ultra", 0.99, before -> 0.5);
        assertThrows(IOException.class, () -> duels.sync.round(0));
        redis.down = false;
        duels.sync.round(5_000);
        assertEquals(5.0, onDuels.buffer());
        assertEquals(Optional.of(new SharedEntry(5.0, 1)), redis.amounts(player));
    }

    @Test
    void aFailedLastWriteIsRetried() throws Exception {
        SuspectRecord onLobby = lobby.join(player);
        lobby.sync.round(0);
        onLobby.count("ultra", 0.99, before -> 2.5);
        lobby.leave(player);
        redis.down = true;
        assertThrows(IOException.class, () -> lobby.sync.round(500));
        redis.down = false;
        lobby.sync.round(5_000);
        assertEquals(Optional.of(new SharedEntry(2.5, 0)), redis.amounts(player));
    }

    @Test
    void finishSavesEveryoneStillOnline() throws Exception {
        SuspectRecord onLobby = lobby.join(player);
        lobby.sync.round(0);
        onLobby.count("ultra", 0.99, before -> 1.25);
        lobby.sync.finish();
        assertEquals(Optional.of(new SharedEntry(1.25, 0)), redis.amounts(player));
        assertEquals(0, lobby.sync.tracked());
    }

    @Test
    void manyNewPlayersAreReadInBatches() throws Exception {
        for (int i = 0; i < SharedBufferSync.FETCH_BATCH + 3; i++) {
            lobby.join(UUID.randomUUID());
        }
        lobby.sync.round(0);
        assertEquals(List.of(SharedBufferSync.FETCH_BATCH, 3), redis.fetchSizes);
        assertEquals(SharedBufferSync.FETCH_BATCH + 3, lobby.sync.tracked());
    }

    @Test
    void aLeaveWriteThatLandsAfterTheJoinIsStillAdopted() throws Exception {
        Server arena = new Server(redis, SharedBufferSync.ADOPT_GRACE_MILLIS);
        SuspectRecord onLobby = lobby.join(player);
        lobby.sync.round(0);
        onLobby.count("ultra", 0.99, before -> 4.0);
        lobby.sync.round(500);

        SuspectRecord onArena = arena.join(player);
        arena.sync.round(600);
        assertEquals(0.0, onArena.buffer());
        assertEquals(0, arena.sync.tracked());
        onLobby.count("ultra", 0.99, before -> 6.0);
        lobby.ledger.raise(player);
        lobby.leave(player);
        lobby.sync.round(700);

        arena.sync.round(1_100);
        assertEquals(0.0, onArena.buffer());
        arena.sync.round(1_600);
        assertEquals(6.0, onArena.buffer());
        assertEquals(1, arena.ledger.level(player));
        assertEquals(Optional.of(new SharedEntry(6.0, 1)), redis.amounts(player));
    }

    @Test
    void whatThePlayerGainedBeforeTheStoredEntryWasReadIsKept() throws Exception {
        redis.put(player, new SharedEntry(4.0, 2));
        Server arena = new Server(redis, SharedBufferSync.ADOPT_GRACE_MILLIS);
        SuspectRecord onArena = arena.join(player);
        arena.sync.round(0);
        onArena.count("ultra", 0.99, before -> before + 1.5);
        arena.ledger.raise(player);
        arena.sync.round(1_000);

        assertEquals(5.5, onArena.buffer());
        assertEquals(3, arena.ledger.level(player));
        assertEquals(Optional.of(new SharedEntry(5.5, 3)), redis.amounts(player));
    }

    @Test
    void aPlayerWhoLeavesBeforeTheGraceEndsLeavesTheStoredEntryAlone() throws Exception {
        redis.put(player, new SharedEntry(4.0, 2));
        Server arena = new Server(redis, SharedBufferSync.ADOPT_GRACE_MILLIS);
        arena.join(player);
        arena.sync.round(0);
        arena.leave(player);
        arena.sync.round(500);
        arena.join(player);
        arena.sync.round(1_000);
        arena.sync.round(1_500);
        assertEquals(0, arena.sync.tracked());
        arena.sync.round(2_000);

        assertEquals(1, arena.sync.tracked());
        assertEquals(0, redis.writes);
        assertEquals(Optional.of(new SharedEntry(4.0, 2)), redis.amounts(player));
    }

    @Test
    void theAverageAndCheckHistoryFollowThePlayer() throws Exception {
        SuspectRecord onLobby = lobby.join(player);
        lobby.sync.round(0);
        onLobby.count("ultra", 0.91, before -> before + 1.0);
        onLobby.count("pro", 0.84, before -> before + 1.0);
        onLobby.count("fast", 0.35, before -> before - 0.5);
        lobby.sync.round(500);
        SuspectSnapshot before = onLobby.snapshot();
        lobby.leave(player);
        lobby.sync.round(1_000);

        SuspectRecord onDuels = duels.join(player);
        duels.sync.round(1_000);
        SuspectSnapshot after = onDuels.snapshot();

        assertEquals(before.modelHistory(), after.modelHistory());
        assertEquals(before.average(), after.average());
        assertEquals(before.lastScores(), after.lastScores());
        assertEquals(before.lastByModel(), after.lastByModel());
        assertEquals(before.historyByModel(), after.historyByModel());
        assertEquals(0.35, after.latestScore());
        assertEquals(2, after.highProbabilityCount());
        assertEquals(Trend.FALLING, after.trend());
        assertEquals(1.5, after.buffer());
        assertTrue(after.historyRevision() > 0);
        int writes = redis.writes;
        duels.sync.round(1_500);
        assertEquals(writes, redis.writes);
    }

    @Test
    void checksMadeHereBeforeTheReadComeAfterTheStoredOnes() throws Exception {
        List<ModelResult> earlier = List.of(new ModelResult("ultra", 0.9), new ModelResult("pro", 0.85));
        redis.put(player, new SharedEntry(4.0, 2, new CheckTrail(earlier, 0.85, 2, Trend.RISING)));
        Server arena = new Server(redis, SharedBufferSync.ADOPT_GRACE_MILLIS);
        SuspectRecord onArena = arena.join(player);
        arena.sync.round(0);
        onArena.count("fast", 0.5, before -> before + 0.25);
        arena.sync.round(1_000);

        SuspectSnapshot after = onArena.snapshot();
        assertEquals(List.of(new ModelResult("ultra", 0.9), new ModelResult("pro", 0.85),
                new ModelResult("fast", 0.5)), after.modelHistory());
        assertEquals(0.5, after.latestScore());
        assertEquals(2, after.highProbabilityCount());
        assertEquals(4.25, after.buffer());
        assertEquals(after.modelHistory(), redis.stored(player).orElseThrow().checks().recent());
    }

    @Test
    void anOldBufferOnlyEntryKeepsTheChecksMadeHere() throws Exception {
        redis.put(player, new SharedEntry(3.0, 1));
        SuspectRecord onArena = lobby.join(player);
        onArena.count("ultra", 0.7, before -> before);
        lobby.sync.round(0);

        assertEquals(List.of(new ModelResult("ultra", 0.7)), onArena.snapshot().modelHistory());
        assertEquals(3.0, onArena.buffer());
        lobby.sync.round(500);
        assertEquals(onArena.snapshot().modelHistory(), redis.stored(player).orElseThrow().checks().recent());
    }

    @Test
    void onlyTheLastFiftyChecksTravel() throws Exception {
        SuspectRecord onLobby = lobby.join(player);
        lobby.sync.round(0);
        for (int i = 0; i < CheckTrail.LIMIT + 7; i++) {
            onLobby.count(i % 2 == 0 ? "ultra" : "pro", i / 100.0, before -> before);
        }
        lobby.leave(player);
        lobby.sync.round(500);

        List<ModelResult> stored = redis.stored(player).orElseThrow().checks().recent();
        assertEquals(CheckTrail.LIMIT, stored.size());
        assertEquals(0.07, stored.get(0).probability());
        SuspectRecord onDuels = duels.join(player);
        duels.sync.round(500);
        assertEquals(onLobby.snapshot().lastScores(), onDuels.snapshot().lastScores());
        assertEquals(onLobby.snapshot().modelHistory(), onDuels.snapshot().modelHistory());
    }

    @Test
    void alertStepsAreNotSentAgainAfterASwitchButDamageReductionIs() throws Exception {
        SuspectRecord onLobby = lobby.join(player);
        lobby.sync.round(0);
        onLobby.count("ultra", 0.99, before -> 10.0);
        assertTrue(onLobby.latches().crossed("alert-step-50", 10.0, 5.0));
        assertTrue(onLobby.latches().crossed("troll-LAUNCH-8.0", 10.0, 8.0));
        assertTrue(onLobby.latches().crossed("dr-6.0", 10.0, 6.0));
        lobby.leave(player);
        lobby.sync.round(500);

        SuspectRecord onDuels = duels.join(player);
        duels.sync.round(500);
        assertFalse(onDuels.latches().crossed("alert-step-50", 10.0, 5.0));
        assertFalse(onDuels.latches().crossed("troll-LAUNCH-8.0", 10.0, 8.0));
        assertTrue(onDuels.latches().crossed("dr-6.0", 10.0, 6.0));
        assertTrue(onDuels.latches().crossed("alert-step-100", 10.0, 10.0));
    }

    @Test
    void aNewerHistoryReplacesTheOneKeptFromAnEarlierVisit() throws Exception {
        SuspectRecord onLobby = lobby.join(player);
        lobby.sync.round(0);
        onLobby.count("ultra", 0.9, before -> 1.0);
        lobby.leave(player);
        lobby.sync.round(500);

        SuspectRecord onDuels = duels.join(player);
        duels.sync.round(500);
        onDuels.count("pro", 0.8, before -> before + 1.0);
        duels.leave(player);
        duels.sync.round(1_000);

        SuspectRecord back = lobby.join(player);
        assertEquals(List.of(new ModelResult("ultra", 0.9)), back.snapshot().modelHistory());
        lobby.sync.round(1_000);
        assertEquals(List.of(new ModelResult("ultra", 0.9), new ModelResult("pro", 0.8)),
                back.snapshot().modelHistory());
        assertEquals(2.0, back.buffer());
        assertEquals(0.8, back.snapshot().latestScore());
    }

    @Test
    void entriesWithLatchesSurviveTheirTextFormAndOlderLayoutsStillRead() {
        CheckTrail checks = new CheckTrail(List.of(new ModelResult("ultra", 0.5)), 0.5, 1, Trend.RISING);
        SharedEntry entry = new SharedEntry(9.0, 2, checks, java.util.Set.of("alert-step-50", "troll-LAUNCH-8.0"));
        assertEquals(Optional.of(entry), SharedEntry.decode(entry.encode()));
        assertEquals(Optional.of(new SharedEntry(9.0, 2, checks)),
                SharedEntry.decode("2;9.0;2;0.5;1;RISING;ultra:0.5"));
        assertEquals(Optional.empty(), SharedEntry.decode("3;9.0;2;0.5;1;RISING;"
                + "m".repeat(SharedEntry.NAME_LIMIT + 1) + ":0.5;"));
        assertEquals(Optional.empty(), SharedEntry.decode("3;9.0;2;0.5;1;RISING;ultra:0.5;a,,b"));
        assertFalse(entry.empty());
    }

    @Test
    void entriesWithChecksSurviveTheirTextForm() {
        CheckTrail checks = new CheckTrail(List.of(new ModelResult("ultra", 0.9731), new ModelResult("my;od:el,x", 0.1),
                new ModelResult("pro", 1.0E-4)), 1.0E-4, 4, Trend.RISING);
        SharedEntry entry = new SharedEntry(12.5, 3, checks);
        assertEquals(Optional.of(entry), SharedEntry.decode(entry.encode()));
        assertEquals(Optional.of(new SharedEntry(2.0, 1)), SharedEntry.decode("1;2.0;1"));
        assertEquals(Optional.empty(), SharedEntry.decode("2;1.0;1;0.5;0;SIDEWAYS;ultra:0.5"));
        assertEquals(Optional.empty(), SharedEntry.decode("2;1.0;1;0.5;0;RISING;0.5"));
        assertEquals(Optional.empty(), SharedEntry.decode("2;1.0;1;0.5;0;RISING;ultra:-0.5"));
        assertEquals(Optional.empty(), SharedEntry.decode("2;1.0;1;0.5;0;RISING;ultra:0.5;x"));
        assertEquals(Optional.empty(), SharedEntry.decode("2;1.0;1;0.5;0;RISING;"
                + String.join(",", java.util.Collections.nCopies(CheckTrail.LIMIT + 1, "pro:0.5"))));
    }

    @Test
    void theCrystalBufferTravelsApartFromTheMainOne() throws Exception {
        Server crystalLobby = new Server(redis, "crystal", 0L);
        Server crystalDuels = new Server(redis, "crystal", 0L);
        lobby.join(player).count("ultra", 0.99, before -> 3.0);
        crystalLobby.join(player).count("flare", 0.9, before -> 8.0);
        crystalLobby.ledger.raise(player);
        lobby.sync.round(0);
        crystalLobby.sync.round(0);
        lobby.leave(player);
        crystalLobby.leave(player);
        lobby.sync.round(500);
        crystalLobby.sync.round(500);

        SuspectRecord onDuels = duels.join(player);
        SuspectRecord crystalOnDuels = crystalDuels.join(player);
        duels.sync.round(1_000);
        crystalDuels.sync.round(1_000);

        assertEquals(3.0, onDuels.buffer());
        assertEquals(0, duels.ledger.level(player));
        assertEquals(8.0, crystalOnDuels.buffer());
        assertEquals(1, crystalDuels.ledger.level(player));
        assertEquals(3.0, redis.stored(player).orElseThrow().buffer());
        assertEquals(8.0, redis.stored("crystal", player).orElseThrow().buffer());
    }

    @Test
    void entriesSurviveTheirTextForm() {
        SharedEntry entry = new SharedEntry(3.141592653589793, 7);
        assertEquals(Optional.of(entry), SharedEntry.decode(entry.encode()));
        assertEquals(Optional.empty(), SharedEntry.decode("2;1.0;1"));
        assertEquals(Optional.empty(), SharedEntry.decode("1;NaN;1"));
        assertEquals(Optional.empty(), SharedEntry.decode("1;-1.0;1"));
        assertEquals(Optional.empty(), SharedEntry.decode("1;1.0;-2"));
        assertEquals(Optional.empty(), SharedEntry.decode("1;1.0"));
        assertEquals(Optional.empty(), SharedEntry.decode("garbage"));
        assertEquals(Optional.empty(), SharedEntry.decode(null));
        assertTrue(new SharedEntry(Double.NaN, -3).empty());
    }

    private static final class Server {

        private final SuspectRoster roster = new SuspectRoster(SuspectRoster.REJOIN_RETENTION);
        private final ViolationLedger ledger = new ViolationLedger();
        private final SharedBufferSync sync;

        private Server(BufferStore store) {
            this(store, 0L);
        }

        private Server(BufferStore store, long graceMillis) {
            this(store, "", graceMillis);
        }

        private Server(BufferStore store, String scope, long graceMillis) {
            this.sync = new SharedBufferSync(scope, roster, ledger, store, KEEP, graceMillis);
        }

        private SuspectRecord join(UUID id) {
            return roster.admit(id, "Steve", SuspectKind.JAVA, 0);
        }

        private void leave(UUID id) {
            roster.depart(id, 0);
            sync.left(id);
        }
    }

    private static final class MemoryStore implements BufferStore {

        private final Map<String, Map<UUID, SharedEntry>> values = new HashMap<>();
        private final List<Integer> fetchSizes = new ArrayList<>();
        private boolean down;
        private int writes;

        @Override
        public Map<UUID, Optional<SharedEntry>> fetch(String scope, List<UUID> players) throws IOException {
            if (down) {
                throw new IOException("down");
            }
            fetchSizes.add(players.size());
            Map<UUID, Optional<SharedEntry>> found = new LinkedHashMap<>();
            players.forEach(id -> found.put(id, stored(scope, id)));
            return found;
        }

        @Override
        public void write(String scope, Map<UUID, SharedEntry> entries) throws IOException {
            if (entries.isEmpty()) {
                return;
            }
            if (down) {
                throw new IOException("down");
            }
            entries.forEach((id, entry) -> {
                writes++;
                values.computeIfAbsent(scope, name -> new HashMap<>()).put(id, entry);
            });
        }

        @Override
        public void close() {
        }

        private void put(UUID id, SharedEntry entry) {
            values.computeIfAbsent("", name -> new HashMap<>()).put(id, entry);
        }

        private Optional<SharedEntry> stored(UUID id) {
            return stored("", id);
        }

        private Optional<SharedEntry> stored(String scope, UUID id) {
            return Optional.ofNullable(values.getOrDefault(scope, Map.of()).get(id));
        }

        private Optional<SharedEntry> amounts(UUID id) {
            return stored(id).map(entry -> new SharedEntry(entry.buffer(), entry.offenceLevel()));
        }
    }
}
