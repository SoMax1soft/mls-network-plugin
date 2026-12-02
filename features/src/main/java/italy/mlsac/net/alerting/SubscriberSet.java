// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.alerting;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

public final class SubscriberSet {

    public static final long REPEAT_GUARD_NANOS = 1_500_000_000L;

    private final Set<UUID> members = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> lastToggle = new ConcurrentHashMap<>();
    private final LongSupplier nanos;

    public SubscriberSet() {
        this(System::nanoTime);
    }

    public SubscriberSet(LongSupplier nanos) {
        this.nanos = nanos;
    }

    public void add(UUID player) {
        members.add(player);
    }

    public void remove(UUID player) {
        members.remove(player);
        lastToggle.remove(player);
    }

    public synchronized boolean toggle(UUID player) {
        long now = nanos.getAsLong();
        Long last = lastToggle.get(player);
        if (last != null && now - last < REPEAT_GUARD_NANOS) {
            return members.contains(player);
        }
        lastToggle.put(player, now);
        if (members.remove(player)) {
            return false;
        }
        members.add(player);
        return true;
    }

    public boolean contains(UUID player) {
        return members.contains(player);
    }

    public boolean isEmpty() {
        return members.isEmpty();
    }

    public List<UUID> members() {
        return List.copyOf(members);
    }

    public void clear() {
        members.clear();
        lastToggle.clear();
    }
}
