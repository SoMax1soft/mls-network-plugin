// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.session;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;

public record PlayerSnapshot(UUID playerId, UUID worldId, int entityId, long capturedNanos,
        double x, double y, double z, double eyeHeight, double height, double width, float yaw, float pitch,
        double fallDistance, float attackCooldown, boolean alive, boolean sprinting, boolean sneaking,
        boolean climbing, boolean inWater, boolean blind, boolean riding, String heldItem,
        double attackSpeed, int gameMode, double reach) {

    public static final long MAX_AGE_NANOS = 250_000_000L;
    public static final String UNKNOWN_ITEM = "unknown";

    public static final double SURVIVAL_REACH = 3.0;
    public static final double CREATIVE_REACH = 5.0;

    public PlayerSnapshot(UUID playerId, UUID worldId, int entityId, long capturedNanos,
            double x, double y, double z, double eyeHeight, double height, double width, float yaw, float pitch,
            double fallDistance, float attackCooldown, boolean alive, boolean sprinting, boolean sneaking,
            boolean climbing, boolean inWater, boolean blind, boolean riding, String heldItem,
            double attackSpeed) {
        this(playerId, worldId, entityId, capturedNanos, x, y, z, eyeHeight, height, width, yaw, pitch,
                fallDistance, attackCooldown, alive, sprinting, sneaking, climbing, inWater, blind, riding,
                heldItem, attackSpeed, -1, -1);
    }

    public PlayerSnapshot(UUID playerId, UUID worldId, int entityId, long capturedNanos,
            double x, double y, double z, double eyeHeight, double height, double width, float yaw, float pitch,
            double fallDistance, float attackCooldown, boolean alive, boolean sprinting, boolean sneaking,
            boolean climbing, boolean inWater, boolean blind, boolean riding) {
        this(playerId, worldId, entityId, capturedNanos, x, y, z, eyeHeight, height, width, yaw, pitch,
                fallDistance, attackCooldown, alive, sprinting, sneaking, climbing, inWater, blind, riding,
                UNKNOWN_ITEM, -1);
    }

    public PlayerSnapshot(UUID playerId, UUID worldId, int entityId, long capturedNanos,
            double x, double y, double z, double eyeHeight, double height, double width, float yaw, float pitch,
            double fallDistance, float attackCooldown, boolean alive) {
        this(playerId, worldId, entityId, capturedNanos, x, y, z, eyeHeight, height, width, yaw, pitch,
                fallDistance, attackCooldown, alive, false, false, false, false, false, false);
    }

    public PlayerSnapshot(UUID playerId, UUID worldId, int entityId, long capturedNanos,
            double x, double y, double z, double eyeHeight, double height, double width, float yaw, float pitch,
            double fallDistance, boolean alive) {
        this(playerId, worldId, entityId, capturedNanos, x, y, z, eyeHeight, height, width, yaw, pitch,
                fallDistance, 1.0f, alive);
    }

    public static PlayerSnapshot capture(Player player, long now, boolean full) {
        if (full) {
            return capture(player, now);
        }
        Location location = player.getLocation();
        return new PlayerSnapshot(player.getUniqueId(), player.getWorld().getUID(), player.getEntityId(),
                now, location.getX(), location.getY(), location.getZ(), player.getEyeHeight(),
                player.getHeight(), player.getWidth(), location.getYaw(), location.getPitch(), 0.0, 1.0f,
                player.isValid() && !player.isDead(), player.isSprinting(), player.isSneaking(), false, false, false,
                player.isInsideVehicle(), UNKNOWN_ITEM, -1, gameMode(player), reach(player));
    }

    public static PlayerSnapshot capture(Player player, long now) {
        Location location = player.getLocation();
        return new PlayerSnapshot(player.getUniqueId(), player.getWorld().getUID(), player.getEntityId(),
                now, location.getX(), location.getY(), location.getZ(), player.getEyeHeight(),
                player.getHeight(), player.getWidth(), location.getYaw(), location.getPitch(), player.getFallDistance(),
                player.getAttackCooldown(), player.isValid() && !player.isDead(), player.isSprinting(),
                player.isSneaking(), climbing(player), player.isInWater(),
                player.hasPotionEffect(org.bukkit.potion.PotionEffectType.BLINDNESS),
                player.isInsideVehicle(), heldItem(player), attackSpeed(player), gameMode(player),
                reach(player));
    }

    private static int gameMode(Player player) {
        try {
            GameMode mode = player.getGameMode();
            return switch (mode) {
                case SURVIVAL -> 0;
                case CREATIVE -> 1;
                case ADVENTURE -> 2;
                case SPECTATOR -> 3;
            };
        } catch (RuntimeException | LinkageError e) {
            return -1;
        }
    }

    private static double reach(Player player) {
        for (Attribute attribute : ReachAttributes.RESOLVED) {
            try {
                AttributeInstance instance = player.getAttribute(attribute);
                if (instance != null) {
                    return instance.getValue();
                }
            } catch (RuntimeException | LinkageError ignored) {
            }
        }
        int mode = gameMode(player);
        return mode == 1 ? CREATIVE_REACH : mode >= 0 ? SURVIVAL_REACH : -1;
    }

    private static final class ReachAttributes {

        static final Attribute[] RESOLVED = resolve();

        private static Attribute[] resolve() {
            java.util.List<Attribute> found = new java.util.ArrayList<>(2);
            for (String key : new String[] {"entity_interaction_range", "player.entity_interaction_range"}) {
                try {
                    Attribute attribute = Registry.ATTRIBUTE.get(NamespacedKey.minecraft(key));
                    if (attribute != null && !found.contains(attribute)) {
                        found.add(attribute);
                    }
                } catch (RuntimeException | LinkageError ignored) {
                }
            }
            return found.toArray(new Attribute[0]);
        }
    }

    private static final class MaterialNames {

        static final String[] BY_ORDINAL = build();

        private static String[] build() {
            try {
                Material[] all = Material.values();
                String[] names = new String[all.length];
                for (Material material : all) {
                    names[material.ordinal()] = material.name().toLowerCase(Locale.ROOT);
                }
                return names;
            } catch (RuntimeException | LinkageError e) {
                return new String[0];
            }
        }

        static String of(Material material) {
            int i = material.ordinal();
            String[] names = BY_ORDINAL;
            return i < names.length && names[i] != null ? names[i] : material.name().toLowerCase(Locale.ROOT);
        }
    }

    private static String heldItem(Player player) {
        try {
            ItemStack item = player.getInventory().getItemInMainHand();
            return item == null ? "air" : MaterialNames.of(item.getType());
        } catch (RuntimeException | LinkageError e) {
            return UNKNOWN_ITEM;
        }
    }

    private static double attackSpeed(Player player) {
        try {
            float period = player.getCooldownPeriod();
            return period > 0 && Float.isFinite(period) ? 20.0 / period : -1;
        } catch (RuntimeException | LinkageError e) {
            return -1;
        }
    }

    private static boolean climbing(Player player) {
        try {
            return player.isClimbing();
        } catch (NoSuchMethodError e) {
            return false;
        }
    }

    public boolean isFresh(long now) {
        long age = now - capturedNanos;
        return alive && age >= 0 && age <= MAX_AGE_NANOS
                && Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)
                && Double.isFinite(eyeHeight) && Double.isFinite(height) && Double.isFinite(width)
                && Double.isFinite(fallDistance) && Float.isFinite(attackCooldown);
    }

    public PlayerSnapshot withPosition(double px, double py, double pz) {
        return new PlayerSnapshot(playerId, worldId, entityId, capturedNanos,
                px, py, pz, eyeHeight, height, width, yaw, pitch, fallDistance, attackCooldown, alive,
                sprinting, sneaking, climbing, inWater, blind, riding, heldItem, attackSpeed, gameMode,
                reach);
    }
}
