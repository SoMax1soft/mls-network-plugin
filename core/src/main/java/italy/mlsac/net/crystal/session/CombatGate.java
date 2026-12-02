// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.session;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public final class CombatGate {

    public static final String REASON_IDLE = "idle";
    private static final int HOTBAR = 9;
    public static final int SLICES = 20;

    public record Decision(List<Player> start, List<UUID> stop) {
    }

    private record Spot(Player player, UUID id, UUID world, String worldName, double x, double y, double z) {
    }

    private final double radius;
    private final long idleNanos;
    private final Set<Material> items;
    private final Map<UUID, Long> lastEligible = new HashMap<>();
    private final Map<UUID, Long> combatSeen = new HashMap<>();
    private final Map<UUID, Spot> spots = new HashMap<>();
    private Map<UUID, Map<Long, List<Spot>>> grid = Map.of();
    private final List<List<Spot>> buckets = new ArrayList<>();
    private long ticks;
    private long checks;
    private long kitChecks;
    private long started;
    private long stopped;

    public CombatGate(double radius, long idleNanos, Collection<String> itemKeys) {
        this.radius = Math.max(1.0, radius);
        this.idleNanos = Math.max(0L, idleNanos);
        Set<Material> found = EnumSet.noneOf(Material.class);
        for (String key : itemKeys) {
            Material m = Material.matchMaterial(key);
            if (m != null) {
                found.add(m);
            }
        }
        this.items = found;
        for (int i = 0; i < SLICES; i++) {
            buckets.add(new ArrayList<>());
        }
    }

    public Decision decide(Collection<? extends Player> online, CrystalSessions sessions, long now,
            Predicate<String> worldAllowed, Predicate<UUID> placeAllowed) {
        int slice = (int) (ticks++ % SLICES);
        if (slice == 0) {
            rebuild(online, sessions);
        }
        List<Player> start = new ArrayList<>(2);
        List<UUID> stop = new ArrayList<>(2);
        for (Spot b : buckets.get(slice)) {
            Player p = b.player();
            UUID id = b.id();
            Spot s = locate(p, id);
            if (s == null) {
                continue;
            }
            checks++;
            spots.put(id, s);
            CrystalSession session = sessions.getSession(id);
            boolean active = session != null;
            if (!worldAllowed.test(s.worldName()) || !placeAllowed.test(id)) {
                if (active) {
                    stop.add(id);
                    lastEligible.remove(id);
                    stopped++;
                }
                continue;
            }
            boolean eligible = false;
            if (active) {
                long combat = session.combatActions();
                Long seen = combatSeen.put(session.getSessionId(), combat);
                eligible = combat > (seen == null ? 0 : seen);
            }
            if (!eligible && nearOther(s)) {
                kitChecks++;
                eligible = kit(p);
            }
            if (eligible) {
                lastEligible.put(id, now);
            }
            if (!active) {
                if (eligible) {
                    start.add(p);
                    started++;
                }
            } else {
                long since = lastEligible.getOrDefault(id, session.getStartNanos());
                if (now - since >= idleNanos) {
                    stop.add(id);
                    lastEligible.remove(id);
                    stopped++;
                }
            }
        }
        return new Decision(start, stop);
    }

    private Spot locate(Player p, UUID id) {
        try {
            if (!p.isOnline()) {
                return null;
            }
            Location l = p.getLocation();
            World world = p.getWorld();
            return new Spot(p, id, world.getUID(), world.getName(), l.getX(), l.getY(), l.getZ());
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    private void rebuild(Collection<? extends Player> online, CrystalSessions sessions) {
        Set<UUID> present = new HashSet<>();
        for (List<Spot> bucket : buckets) {
            bucket.clear();
        }
        for (Player p : online) {
            try {
                UUID id = p.getUniqueId();
                present.add(id);
                buckets.get(Math.floorMod(id.hashCode(), SLICES)).add(new Spot(p, id, null, null, 0, 0, 0));
            } catch (RuntimeException | LinkageError ignored) {
            }
        }
        spots.keySet().retainAll(present);
        lastEligible.keySet().retainAll(present);
        Set<UUID> sessionIds = new HashSet<>();
        for (CrystalSession session : sessions.getActiveSessions()) {
            sessionIds.add(session.getSessionId());
        }
        combatSeen.keySet().retainAll(sessionIds);
        Map<UUID, Map<Long, List<Spot>>> cells = new HashMap<>();
        for (Spot s : spots.values()) {
            cells.computeIfAbsent(s.world(), w -> new HashMap<>()).computeIfAbsent(cell(s.x(), s.z()),
                    k -> new ArrayList<>()).add(s);
        }
        grid = cells;
    }

    private long cell(double x, double z) {
        long cx = (long) Math.floor(x / radius);
        long cz = (long) Math.floor(z / radius);
        return (cx << 32) ^ (cz & 0xFFFFFFFFL);
    }

    private boolean nearOther(Spot s) {
        Map<Long, List<Spot>> world = grid.get(s.world());
        if (world == null) {
            return false;
        }
        long cx = (long) Math.floor(s.x() / radius);
        long cz = (long) Math.floor(s.z() / radius);
        double r2 = radius * radius;
        for (long dx = -1; dx <= 1; dx++) {
            for (long dz = -1; dz <= 1; dz++) {
                List<Spot> near = world.get(((cx + dx) << 32) ^ ((cz + dz) & 0xFFFFFFFFL));
                if (near == null) {
                    continue;
                }
                for (Spot o : near) {
                    if (o.id().equals(s.id())) {
                        continue;
                    }
                    double ddx = o.x() - s.x(), ddy = o.y() - s.y(), ddz = o.z() - s.z();
                    if (ddx * ddx + ddy * ddy + ddz * ddz <= r2) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private boolean kit(Player p) {
        try {
            PlayerInventory inv = p.getInventory();
            for (int slot = 0; slot < HOTBAR; slot++) {
                if (holds(inv.getItem(slot))) {
                    return true;
                }
            }
            return holds(inv.getItemInOffHand());
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    private boolean holds(ItemStack item) {
        return item != null && items.contains(item.getType());
    }

    public Map<String, Object> stats() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("radius", radius);
        m.put("idle_seconds", idleNanos / 1e9);
        m.put("items", items.toString());
        m.put("checks", checks);
        m.put("kit_checks", kitChecks);
        m.put("started", started);
        m.put("stopped", stopped);
        return m;
    }
}
