// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.sharedbuffer;

import italy.mlsac.net.response.ReductionStage;
import italy.mlsac.net.scoring.Handoff;
import italy.mlsac.net.scoring.RecordMark;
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
            roster.retained(player).ifPresent(record -> {
                Handing handing = handing(record);
                if (!handing.mark().empty() || !handing.mark().equals(written.mark())) {
                    last.put(player, handing.entry());
                }
            });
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
            Sighting sighting = arriving.computeIfAbsent(record.id(),
                    id -> new Sighting(record.mark(), ledger.level(id), nowMillis));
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
                remote.ifPresent(entry -> restore(record, entry, sighting));
                known.put(record.id(), new Written(alreadyStored(record, remote, sighting), nowMillis));
            }
        }
    }

    private void publish(List<SuspectRecord> active, long nowMillis) throws IOException {
        Map<UUID, SharedEntry> changed = new LinkedHashMap<>();
        Map<UUID, Mark> marks = new HashMap<>();
        for (SuspectRecord record : active) {
            Written written = known.get(record.id());
            if (written == null) {
                continue;
            }
            Mark mark = mark(record);
            boolean stale = !mark.empty() && nowMillis - written.at() >= refreshMillis;
            if (!mark.equals(written.mark()) || stale) {
                Handing handing = handing(record);
                changed.put(record.id(), handing.entry());
                marks.put(record.id(), handing.mark());
            }
        }
        store.write(changed);
        marks.forEach((player, mark) -> known.put(player, new Written(mark, nowMillis)));
    }

    private void restore(SuspectRecord record, SharedEntry stored, Sighting seen) {
        record.carryOver(stored.buffer(), stored.checks(), stored.firedLatches(), seen.local());
        ledger.restore(record.id(), current -> stored.offenceLevel() + current - seen.level());
    }

    // The mark of what Redis holds after adoption, so the next round writes only what differs from it.
    private Mark alreadyStored(SuspectRecord record, Optional<SharedEntry> remote, Sighting seen) {
        Mark now = mark(record);
        if (remote.isEmpty()) {
            return now.empty() ? now : Mark.UNWRITTEN;
        }
        SharedEntry stored = remote.get();
        boolean sameAmounts = now.buffer() == stored.buffer() && now.level() == stored.offenceLevel();
        boolean sameChecks = stored.checks().empty() ? !now.checked()
                : now.revision() == seen.local().revision() + 1;
        return sameAmounts && sameChecks ? now : Mark.UNWRITTEN;
    }

    private Mark mark(SuspectRecord record) {
        RecordMark local = record.mark();
        return new Mark(local.buffer(), ledger.level(record.id()), local.revision(), local.checked());
    }

    // One consistent read of the record, so the entry written and the mark kept for it agree.
    // Damage-reduction stages are left out: the next server applies its own reduction again.
    private Handing handing(SuspectRecord record) {
        Handoff handoff = record.handoff();
        int level = ledger.level(record.id());
        Set<String> fired = new HashSet<>();
        handoff.firedLatches().stream()
                .filter(name -> !name.startsWith(ReductionStage.LATCH_PREFIX))
                .forEach(fired::add);
        return new Handing(new SharedEntry(handoff.buffer(), level, handoff.checks(), fired),
                new Mark(handoff.buffer(), level, handoff.revision(), !handoff.checks().empty()));
    }

    private record Handing(SharedEntry entry, Mark mark) {
    }

    // Cheap stand-in for an entry: the check history only changes together with the revision.
    private record Mark(double buffer, int level, long revision, boolean checked) {

        static final Mark UNWRITTEN = new Mark(Double.NaN, -1, Long.MIN_VALUE, true);

        boolean empty() {
            return buffer == 0.0 && level == 0 && !checked;
        }
    }

    private record Written(Mark mark, long at) {
    }

    private record Sighting(RecordMark local, int level, long at) {
    }
}
