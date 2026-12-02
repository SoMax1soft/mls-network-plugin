// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.session;

import java.util.Collection;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public final class RegionGate {

    private static final int HOTBAR = 9;
    private static final long STALE_NANOS = 3000000000L;

    private final double radius;
    private final long idleNanos;
    private final Set<Material> items;
    private final Map<UUID, Spot> spots = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastEligible = new ConcurrentHashMap<>();
    private final Map<UUID, Long> combatSeen = new ConcurrentHashMap<>();
    private final Map<UUID, Long> ticks = new ConcurrentHashMap<>();

    public RegionGate(double radius, long idleNanos, Collection<String> itemKeys) {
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
    }

    public Decision decideOne(Player p, CrystalSession session, long now, Predicate<String> worldAllowed,
            Predicate<UUID> placeAllowed) {
        UUID id = p.getUniqueId();
        long tick = ticks.merge(id, 1L, Long::sum);
        if (Math.floorMod(tick + id.hashCode(), 20) != 0) {
            return Decision.NOTHING;
        }
        Spot s;
        String worldName;
        try {
            Location l = p.getLocation();
            World world = p.getWorld();
            worldName = world.getName();
            s = new Spot(world.getUID(), l.getX(), l.getY(), l.getZ(), now);
        } catch (RuntimeException | LinkageError e) {
            return Decision.NOTHING;
        }
        spots.put(id, s);
        boolean active = session != null;
        if (!worldAllowed.test(worldName) || !placeAllowed.test(id)) {
            lastEligible.remove(id);
            return active ? Decision.STOP : Decision.NOTHING;
        }
        boolean eligible = false;
        if (active) {
            long combat = session.combatActions();
            Long seen = combatSeen.put(session.getSessionId(), combat);
            eligible = combat > (seen == null ? 0L : seen);
        }
        if (!eligible && nearOther(id, s) && kit(p)) {
            eligible = true;
        }
        if (eligible) {
            lastEligible.put(id, now);
        }
        if (!active) {
            return eligible ? Decision.START : Decision.NOTHING;
        }
        long since = lastEligible.getOrDefault(id, session.getStartNanos());
        if (now - since >= idleNanos) {
            lastEligible.remove(id);
            combatSeen.remove(session.getSessionId());
            return Decision.STOP;
        }
        return Decision.NOTHING;
    }

    public void forget(UUID id) {
        spots.remove(id);
        lastEligible.remove(id);
        ticks.remove(id);
    }

    private boolean nearOther(UUID self, Spot s) {
        double r2 = radius * radius;
        for (Map.Entry<UUID, Spot> e : spots.entrySet()) {
            Spot o = e.getValue();
            if (e.getKey().equals(self) || !o.world().equals(s.world()) || s.at() - o.at() > STALE_NANOS) {
                continue;
            }
            double dx = o.x() - s.x();
            double dy = o.y() - s.y();
            double dz = o.z() - s.z();
            if (dx * dx + dy * dy + dz * dz <= r2) {
                return true;
            }
        }
        return false;
    }

    private boolean kit(Player p) {
        try {
            PlayerInventory inv = p.getInventory();
            for (int slot = 0; slot < HOTBAR; slot++) {
                ItemStack item = inv.getItem(slot);
                if (item != null && items.contains(item.getType())) {
                    return true;
                }
            }
            ItemStack off = inv.getItemInOffHand();
            return off != null && items.contains(off.getType());
        } catch (RuntimeException | LinkageError e) {
            return false;
        }
    }

    public enum Decision {
        NOTHING,
        START,
        STOP
    }

    private record Spot(UUID world, double x, double y, double z, long at) {
    }
}
