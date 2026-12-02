// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.sharedbuffer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import italy.mlsac.net.scoring.SuspectKind;
import italy.mlsac.net.scoring.SuspectRecord;
import italy.mlsac.net.scoring.SuspectRoster;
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

        assertEquals(Optional.of(new SharedEntry(3.0, 0)), redis.stored(player));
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
        assertEquals(Optional.of(SharedEntry.EMPTY), redis.stored(player));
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
        assertEquals(Optional.of(SharedEntry.EMPTY), redis.stored(player));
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
        redis.values.put(player, new SharedEntry(5.0, 1));
        redis.down = true;
        SuspectRecord onDuels = duels.join(player);
        onDuels.count("ultra", 0.99, before -> 0.5);
        assertThrows(IOException.class, () -> duels.sync.round(0));
        redis.down = false;
        duels.sync.round(5_000);
        assertEquals(5.0, onDuels.buffer());
        assertEquals(Optional.of(new SharedEntry(5.0, 1)), redis.stored(player));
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
        assertEquals(Optional.of(new SharedEntry(2.5, 0)), redis.stored(player));
    }

    @Test
    void finishSavesEveryoneStillOnline() throws Exception {
        SuspectRecord onLobby = lobby.join(player);
        lobby.sync.round(0);
        onLobby.count("ultra", 0.99, before -> 1.25);
        lobby.sync.finish();
        assertEquals(Optional.of(new SharedEntry(1.25, 0)), redis.stored(player));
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
        assertEquals(Optional.of(new SharedEntry(6.0, 1)), redis.stored(player));
    }

    @Test
    void whatThePlayerGainedBeforeTheStoredEntryWasReadIsKept() throws Exception {
        redis.values.put(player, new SharedEntry(4.0, 2));
        Server arena = new Server(redis, SharedBufferSync.ADOPT_GRACE_MILLIS);
        SuspectRecord onArena = arena.join(player);
        arena.sync.round(0);
        onArena.count("ultra", 0.99, before -> before + 1.5);
        arena.ledger.raise(player);
        arena.sync.round(1_000);

        assertEquals(5.5, onArena.buffer());
        assertEquals(3, arena.ledger.level(player));
        assertEquals(Optional.of(new SharedEntry(5.5, 3)), redis.stored(player));
    }

    @Test
    void aPlayerWhoLeavesBeforeTheGraceEndsLeavesTheStoredEntryAlone() throws Exception {
        redis.values.put(player, new SharedEntry(4.0, 2));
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
        assertEquals(Optional.of(new SharedEntry(4.0, 2)), redis.stored(player));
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
            this.sync = new SharedBufferSync(roster, ledger, store, KEEP, graceMillis);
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

        private final Map<UUID, SharedEntry> values = new HashMap<>();
        private final List<Integer> fetchSizes = new ArrayList<>();
        private boolean down;
        private int writes;

        @Override
        public Map<UUID, Optional<SharedEntry>> fetch(List<UUID> players) throws IOException {
            if (down) {
                throw new IOException("down");
            }
            fetchSizes.add(players.size());
            Map<UUID, Optional<SharedEntry>> found = new LinkedHashMap<>();
            players.forEach(id -> found.put(id, Optional.ofNullable(values.get(id))));
            return found;
        }

        @Override
        public void write(Map<UUID, SharedEntry> entries) throws IOException {
            if (entries.isEmpty()) {
                return;
            }
            if (down) {
                throw new IOException("down");
            }
            entries.forEach((id, entry) -> {
                writes++;
                values.put(id, entry);
            });
        }

        @Override
        public void close() {
        }

        private Optional<SharedEntry> stored(UUID id) {
            return Optional.ofNullable(values.get(id));
        }
    }
}
