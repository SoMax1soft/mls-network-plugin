// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.events;

import italy.mlsac.net.crystal.session.CrystalSession;
import italy.mlsac.net.crystal.session.CrystalSessions;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public final class ServerEventListener implements Listener {

    private final CrystalSessions sessions;

    public ServerEventListener(CrystalSessions sessions) {
        this.sessions = sessions;
    }

    private CrystalSession own(Entity entity) {
        if (!(entity instanceof Player player)) {
            return null;
        }
        return sessions.getSession(player.getUniqueId());
    }

    private List<CrystalSession> near(Location at) {
        if (at == null || at.getWorld() == null || sessions.getActiveSessionCount() == 0) {
            return List.of();
        }
        double radius = sessions.eventSettings().nearRadius();
        return sessions.sessionsNear(at.getWorld().getUID(), at.getX(), at.getY(), at.getZ(), radius);
    }

    private static String type(Entity entity) {
        if (entity == null || entity.getType() == null) {
            return null;
        }
        try {
            return entity.getType().getKey().getKey();
        } catch (RuntimeException | LinkageError e) {
            return entity.getType().name().toLowerCase(Locale.ROOT);
        }
    }

    private static int hand(EquipmentSlot slot) {
        if (slot == null) {
            return Codes.UNKNOWN;
        }
        return slot == EquipmentSlot.OFF_HAND ? Codes.HAND_OFF : slot == EquipmentSlot.HAND ? Codes.HAND_MAIN
                : Codes.UNKNOWN;
    }

    private static void at(EventRow row, Location loc) {
        if (loc != null) {
            row.set("x", loc.getX()).set("y", loc.getY()).set("z", loc.getZ());
        }
    }

    private static void at(EventRow row, Block block) {
        if (block != null) {
            row.set("x", block.getX()).set("y", block.getY()).set("z", block.getZ());
        }
    }

    private static void item(EventRow row, ItemStack item) {
        String key = PlayerFacts.key(item);
        row.set("item", key).set("item_class", key == null ? Codes.UNKNOWN : Codes.item(key));
    }

    private static void emit(CrystalSession session, EventRow row) {
        if (session != null) {
            session.events().emit(row, System.nanoTime());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDamage(EntityDamageEvent event) {
        Entity victim = event.getEntity();
        Entity damager = event instanceof EntityDamageByEntityEvent byEntity ? byEntity.getDamager() : null;
        String cause = event.getCause().name().toLowerCase(Locale.ROOT);
        CrystalSession victimSession = own(victim);
        if (victimSession != null) {
            EventRow row = base("damage", event.isCancelled(), victim, damager, victimSession).set("cause", cause)
                    .set("amount", event.getDamage()).set("final_amount", event.getFinalDamage());
            if (victim instanceof LivingEntity living) {
                row.set("health", living.getHealth());
            }
            if (victim instanceof Player p) {
                row.set("absorption", PlayerFacts.absorption(p));
            }
            if (damager != null) {
                at(row, damager.getLocation());
            }
            emit(victimSession, row);
        }
        CrystalSession damagerSession = own(damager);
        if (victim instanceof EnderCrystal) {
            for (CrystalSession s : near(victim.getLocation())) {
                EventRow row = base("crystal_damage", event.isCancelled(), victim, damager, s).set("cause", cause)
                        .set("amount", event.getDamage());
                at(row, victim.getLocation());
                emit(s, row);
            }
            if (damagerSession != null && !near(victim.getLocation()).contains(damagerSession)) {
                EventRow row = base("crystal_damage", event.isCancelled(), victim, damager, damagerSession)
                        .set("cause", cause).set("amount", event.getDamage());
                at(row, victim.getLocation());
                emit(damagerSession, row);
            }
        } else if (damagerSession != null && victimSession != damagerSession && victim instanceof LivingEntity) {
            EventRow row = base("dealt", event.isCancelled(), victim, damager, damagerSession).set("cause", cause)
                    .set("amount", event.getDamage()).set("final_amount", event.getFinalDamage())
                    .set("health", ((LivingEntity) victim).getHealth());
            at(row, victim.getLocation());
            emit(damagerSession, row);
        }
    }

    private EventRow base(String kind, boolean cancelled, Entity subject, Entity other, CrystalSession session) {
        UUID self = session.getUuid();
        EventRow row = EventTable.SERVER.row().set("kind", kind).set("cancelled", cancelled);
        if (subject != null) {
            row.set("entity_id", subject.getEntityId()).set("entity_type", type(subject))
                    .set("entity_self", subject.getUniqueId().equals(self));
        }
        if (other != null) {
            row.set("other_id", other.getEntityId()).set("other_type", type(other))
                    .set("other_self", other.getUniqueId().equals(self));
        }
        return row;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onResurrect(EntityResurrectEvent event) {
        LivingEntity entity = event.getEntity();
        for (CrystalSession s : near(entity.getLocation())) {
            EventRow row = base("resurrect", event.isCancelled(), entity, null, s);
            try {
                row.set("hand", hand(event.getHand()));
            } catch (LinkageError e) {
                row.set("hand", Codes.UNKNOWN);
            }
            row.set("health", entity.getHealth());
            at(row, entity.getLocation());
            emit(s, row);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntityPlace(EntityPlaceEvent event) {
        Entity entity = event.getEntity();
        if (!(entity instanceof EnderCrystal)) {
            return;
        }
        Player placer = event.getPlayer();
        List<CrystalSession> targets = new ArrayList<>(near(entity.getLocation()));
        CrystalSession placerSession = own(placer);
        if (placerSession != null && !targets.contains(placerSession)) {
            targets.add(placerSession);
        }
        for (CrystalSession s : targets) {
            EventRow row = base("crystal_place", event.isCancelled(), entity, placer, s);
            at(row, entity.getLocation());
            Block base = event.getBlock();
            if (base != null) {
                row.set("key", MaterialKeys.key(base.getType()));
            }
            emit(s, row);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntityExplode(EntityExplodeEvent event) {
        Entity entity = event.getEntity();
        for (CrystalSession s : near(event.getLocation())) {
            EventRow row = base("explode", event.isCancelled(), entity, null, s).set("amount", event.getYield())
                    .set("value", event.blockList().size());
            at(row, event.getLocation());
            emit(s, row);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onBlockExplode(BlockExplodeEvent event) {
        Block block = event.getBlock();
        String key = MaterialKeys.key(block.getType());
        try {
            BlockState state = event.getExplodedBlockState();
            if (state != null) {
                key = MaterialKeys.key(state.getType());
            }
        } catch (LinkageError ignored) {
        }
        for (CrystalSession s : near(block.getLocation())) {
            EventRow row = EventTable.SERVER.row().set("kind", "block_explode").set("cancelled", event.isCancelled())
                    .set("key", key).set("amount", event.getYield()).set("value", event.blockList().size());
            at(row, block);
            emit(s, row);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onBlockPlace(BlockPlaceEvent event) {
        CrystalSession s = own(event.getPlayer());
        if (s == null) {
            return;
        }
        Block placed = event.getBlockPlaced();
        EventRow row = EventTable.SERVER.row().set("kind", "place_result")
                .set("cancelled", event.isCancelled() || !event.canBuild())
                .set("key", MaterialKeys.key(placed.getType()))
                .set("other_type", MaterialKeys.key(event.getBlockReplacedState().getType()))
                .set("hand", hand(event.getHand()));
        at(row, placed);
        item(row, event.getItemInHand());
        emit(s, row);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onBlockBreak(BlockBreakEvent event) {
        CrystalSession s = own(event.getPlayer());
        if (s == null) {
            return;
        }
        Block block = event.getBlock();
        EventRow row = EventTable.SERVER.row().set("kind", "break_result").set("cancelled", event.isCancelled())
                .set("key", MaterialKeys.key(block.getType()));
        at(row, block);
        try {
            item(row, event.getPlayer().getInventory().getItemInMainHand());
        } catch (RuntimeException | LinkageError ignored) {
        }
        emit(s, row);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInteract(PlayerInteractEvent event) {
        CrystalSession s = own(event.getPlayer());
        if (s == null) {
            return;
        }
        EventRow row = EventTable.SERVER.row().set("kind", "interact_event")
                .set("cancelled", event.isCancelled())
                .set("cause", event.getAction().name().toLowerCase(Locale.ROOT)).set("hand", hand(event.getHand()));
        Block clicked = event.getClickedBlock();
        if (clicked != null) {
            at(row, clicked);
            row.set("key", MaterialKeys.key(clicked.getType()));
        }
        row.set("value", face(event.getBlockFace()));
        item(row, event.getItem());
        emit(s, row);
    }

    static int face(BlockFace face) {
        if (face == null) {
            return Codes.UNKNOWN;
        }
        return switch (face) {
            case DOWN -> 0;
            case UP -> 1;
            case NORTH -> 2;
            case SOUTH -> 3;
            case WEST -> 4;
            case EAST -> 5;
            default -> Codes.UNKNOWN;
        };
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        CrystalSession s = own(event.getPlayer());
        if (s == null) {
            return;
        }
        EventRow row = EventTable.SERVER.row().set("kind", "swap_hands").set("cancelled", event.isCancelled())
                .set("key", PlayerFacts.key(event.getOffHandItem()));
        item(row, event.getMainHandItem());
        emit(s, row);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onHeld(PlayerItemHeldEvent event) {
        CrystalSession s = own(event.getPlayer());
        if (s == null) {
            return;
        }
        EventRow row = EventTable.SERVER.row().set("kind", "held_event").set("cancelled", event.isCancelled())
                .set("slot", event.getNewSlot()).set("value", event.getPreviousSlot());
        try {
            item(row, event.getPlayer().getInventory().getItem(event.getNewSlot()));
        } catch (RuntimeException | LinkageError ignored) {
        }
        emit(s, row);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onOpen(InventoryOpenEvent event) {
        CrystalSession s = own(event.getPlayer());
        if (s == null) {
            return;
        }
        emit(s, EventTable.SERVER.row().set("kind", "inventory_open").set("cancelled", event.isCancelled())
                .set("key", event.getInventory().getType().name().toLowerCase(Locale.ROOT)));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onClose(InventoryCloseEvent event) {
        CrystalSession s = own(event.getPlayer());
        if (s == null) {
            return;
        }
        emit(s, EventTable.SERVER.row().set("kind", "inventory_close").set("cancelled", false)
                .set("key", event.getInventory().getType().name().toLowerCase(Locale.ROOT)));
    }
}
