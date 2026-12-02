// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.sharedbuffer;

import italy.mlsac.net.scoring.SuspectRecord;
import italy.mlsac.net.scoring.SuspectRoster;
import italy.mlsac.net.scoring.ViolationLedger;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SharedBufferSync {

    static final int FETCH_BATCH = 512;
    // A proxy joins the next server before it drops the last one, so the last server's
    // leave write may land just after the player shows up here.
    static final long ADOPT_GRACE_MILLIS = 1000L;

    private final SuspectRoster roster;
    private final ViolationLedger ledger;
    private final BufferStore store;
    private final long refreshMillis;
    private final long graceMillis;
    private final Map<UUID, Written> known = new HashMap<>();
    private final Map<UUID, Sighting> arriving = new HashMap<>();
    private final Set<UUID> departures = ConcurrentHashMap.newKeySet();

    public SharedBufferSync(SuspectRoster roster, ViolationLedger ledger, BufferStore store, long keepMillis) {
        this(roster, ledger, store, keepMillis, ADOPT_GRACE_MILLIS);
    }

    SharedBufferSync(SuspectRoster roster, ViolationLedger ledger, BufferStore store, long keepMillis,
                     long graceMillis) {
        this.roster = roster;
        this.ledger = ledger;
        this.store = store;
        this.refreshMillis = Math.max(1L, keepMillis / 2);
        this.graceMillis = Math.max(0L, graceMillis);
    }

    public void left(UUID player) {
        departures.add(player);
    }

    public void round(long nowMillis) throws IOException {
        List<SuspectRecord> active = roster.activeRecords();
        Set<UUID> online = new HashSet<>();
        active.forEach(record -> online.add(record.id()));
        Set<UUID> leaving = new HashSet<>(departures);
        departures.removeAll(leaving);
        known.keySet().stream().filter(id -> !online.contains(id)).forEach(leaving::add);
        arriving.keySet().retainAll(online);
        settle(leaving);
        adopt(active, nowMillis);
        publish(active, nowMillis);
    }

    public void finish() throws IOException {
        Set<UUID> leaving = new HashSet<>(known.keySet());
        departures.clear();
        settle(leaving);
    }

    int tracked() {
        return known.size();
    }

    private void settle(Set<UUID> leaving) throws IOException {
        Map<UUID, SharedEntry> last = new LinkedHashMap<>();
        for (UUID player : leaving) {
            Written written = known.get(player);
            if (written == null) {
                continue;
            }
            roster.retained(player).map(this::entry)
                    .filter(entry -> !entry.empty() || !entry.equals(written.entry()))
                    .ifPresent(entry -> last.put(player, entry));
        }
        try {
            store.write(last);
        } catch (IOException failure) {
            leaving.stream().filter(known::containsKey).forEach(departures::add);
            throw failure;
        }
        leaving.forEach(known::remove);
    }

    private void adopt(List<SuspectRecord> active, long nowMillis) throws IOException {
        List<SuspectRecord> newcomers = new ArrayList<>();
        for (SuspectRecord record : active) {
            if (known.containsKey(record.id())) {
                continue;
            }
            Sighting sighting = arriving.computeIfAbsent(record.id(), id -> new Sighting(entry(record), nowMillis));
            if (nowMillis - sighting.at() >= graceMillis) {
                newcomers.add(record);
            }
        }
        for (int from = 0; from < newcomers.size(); from += FETCH_BATCH) {
            List<SuspectRecord> batch = newcomers.subList(from, Math.min(newcomers.size(), from + FETCH_BATCH));
            Map<UUID, Optional<SharedEntry>> stored = store.fetch(batch.stream().map(SuspectRecord::id).toList());
            for (SuspectRecord record : batch) {
                Optional<SharedEntry> remote = stored.getOrDefault(record.id(), Optional.empty());
                Sighting sighting = arriving.remove(record.id());
                remote.ifPresent(entry -> restore(record, entry, sighting.local()));
                known.put(record.id(), new Written(remote.orElse(SharedEntry.EMPTY), nowMillis));
            }
        }
    }

    private void publish(List<SuspectRecord> active, long nowMillis) throws IOException {
        Map<UUID, SharedEntry> changed = new LinkedHashMap<>();
        for (SuspectRecord record : active) {
            Written written = known.get(record.id());
            if (written == null) {
                continue;
            }
            SharedEntry entry = entry(record);
            boolean stale = !entry.empty() && nowMillis - written.at() >= refreshMillis;
            if (!entry.equals(written.entry()) || stale) {
                changed.put(record.id(), entry);
            }
        }
        store.write(changed);
        changed.forEach((player, entry) -> known.put(player, new Written(entry, nowMillis)));
    }

    // Keeps what the player gained here since they were first seen, on top of the stored entry.
    private void restore(SuspectRecord record, SharedEntry stored, SharedEntry seen) {
        record.moveBuffer(current -> Math.max(0.0, stored.buffer() + current - seen.buffer()));
        ledger.restore(record.id(), current -> stored.offenceLevel() + current - seen.offenceLevel());
    }

    private SharedEntry entry(SuspectRecord record) {
        return new SharedEntry(record.buffer(), ledger.level(record.id()));
    }

    private record Written(SharedEntry entry, long at) {
    }

    private record Sighting(SharedEntry local, long at) {
    }
}
