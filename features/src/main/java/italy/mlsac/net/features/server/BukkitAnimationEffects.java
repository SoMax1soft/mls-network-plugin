// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.features.server;

import italy.mlsac.net.banimation.ActorGesture;
import italy.mlsac.net.banimation.ActorKind;
import italy.mlsac.net.banimation.ActorPose;
import italy.mlsac.net.banimation.AnimationEffects;
import italy.mlsac.net.banimation.Emission;
import italy.mlsac.net.banimation.FreezeSpec;
import italy.mlsac.net.banimation.ParticleLook;
import italy.mlsac.net.banimation.Placement;
import italy.mlsac.net.banimation.Point;
import italy.mlsac.net.banimation.TitleCue;
import italy.mlsac.net.banimation.WorldSpot;
import italy.mlsac.net.features.live.ConsoleCommands;
import italy.mlsac.net.features.server.animation.FakeActors;
import italy.mlsac.net.features.server.animation.ParticleBurst;
import italy.mlsac.net.features.server.animation.SkyCover;
import italy.mlsac.net.features.server.animation.TakenItems;
import italy.mlsac.net.features.server.animation.VictimFreeze;
import italy.mlsac.net.features.server.catalog.SoundBoard;
import italy.mlsac.net.packet.ClientVersions;
import italy.mlsac.net.platform.GameVersion;
import italy.mlsac.net.player.PlayerDirectory;
import italy.mlsac.net.player.PlayerView;
import italy.mlsac.net.schedule.TaskTiming;
import italy.mlsac.net.text.LegacyColorizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class BukkitAnimationEffects implements AnimationEffects {

    static final int PICKUP_DELAY_TICKS = 20;
    static final String DROP_SOUND = "ENTITY_ITEM_PICKUP";
    static final float DROP_VOLUME = 0.5f;
    static final float DROP_PITCH = 1.0f;
    static final double ACTOR_AUDIENCE_RADIUS = 64.0;
    static final int GROUND_SEARCH_UP = 2;
    static final double[] SPOT_TURNS = {0, 35, -35, 70, -70, 110, -110, 145, -145, 180};
    static final double[] SPOT_DISTANCES = {0, -0.5, 0.7, -1.0};
    static final int[] SPOT_HEIGHTS = {0, 1, -1, 2, -2};
    static final double SPOT_MIN_DISTANCE = 1.5;
    static final int ACTOR_ROOM = 3;
    static final int GROUND_SEARCH_DOWN = 6;

    private final PlayerDirectory players;
    private final OwningThread threads;
    private final ConsoleCommands console;
    private final SoundBoard sounds;
    private final ParticleBurst particles;
    private final VictimFreeze freezes;
    private final LegacyColorizer colors;
    private final FakeActors actors;
    private final ClientVersions clients;
    private final TakenItems taken = new TakenItems();
    private final Map<UUID, UUID> detachedWorlds = new ConcurrentHashMap<>();
    private final italy.mlsac.net.features.server.animation.VictimTeleports teleports =
            new italy.mlsac.net.features.server.animation.VictimTeleports();
    private final italy.mlsac.net.features.server.animation.VictimLeftovers leftovers;

    public BukkitAnimationEffects(PlayerDirectory players, OwningThread threads, ConsoleCommands console,
                                  SoundBoard sounds, ParticleBurst particles, VictimFreeze freezes,
                                  LegacyColorizer colors, FakeActors actors, ClientVersions clients) {
        this.players = players;
        this.threads = threads;
        this.console = console;
        this.sounds = sounds;
        this.particles = particles;
        this.freezes = freezes;
        this.colors = colors;
        this.actors = actors;
        this.clients = clients;
        this.leftovers = new italy.mlsac.net.features.server.animation.VictimLeftovers(freezes, freezes.potions(),
                threads);
    }

    public italy.mlsac.net.features.server.animation.VictimLeftovers leftovers() {
        return leftovers;
    }

    @Override
    public void release(UUID player, boolean frozen) {
        teleports.forget(player);
        leftovers.release(player);
    }

    @Override
    public boolean online(UUID player) {
        return players.byId(player).map(PlayerView::online).orElse(false);
    }

    @Override
    public Optional<Placement> location(UUID player) {
        return present(player).map(found -> {
            Location at = found.getLocation();
            return new Placement(new Point(at.getX(), at.getY(), at.getZ()), at.getYaw(), at.getPitch());
        });
    }

    @Override
    public Optional<WorldSpot> spot(UUID player) {
        return present(player).map(found -> {
            Location at = found.getLocation();
            UUID world = found.getWorld().getUID();
            detachedWorlds.put(player, world);
            return new WorldSpot(world, new Point(at.getX(), at.getY(), at.getZ()));
        });
    }

    @Override
    public void closeInventory(UUID player) {
        present(player).ifPresent(Player::closeInventory);
    }

    @Override
    public void resyncInventory(UUID player) {
        present(player).ifPresent(Player::updateInventory);
    }

    @Override
    public void resyncInventoryNextTick(UUID player) {
        threads.laterWithPlayer(player, TaskTiming.after(1L), Player::updateInventory);
    }

    @Override
    public void freeze(UUID player, FreezeSpec freeze) {
        present(player).ifPresent(found -> {
            leftovers.frozen(player);
            freezes.apply(found, freeze);
        });
    }

    @Override
    public void unfreeze(UUID player) {
        threads.withPlayer(player, freezes::lift);
    }

    @Override
    public int stripInventory(UUID player) {
        return present(player).map(taken::strip).orElse(0);
    }

    @Override
    public void dropItem(UUID player, int index, Point at) {
        present(player).ifPresent(found -> taken.take(player, index).ifPresent(item -> {
            Location place = new Location(found.getWorld(), at.x(), at.y(), at.z());
            drop(place, item);
            sounds.playAt(place, DROP_SOUND, DROP_VOLUME, DROP_PITCH);
        }));
    }

    @Override
    public void dropRemainingItems(UUID player, int fromIndex, Point at) {
        taken.release(player).ifPresent(stash -> {
            World world = Bukkit.getWorld(stash.world());
            List<ItemStack> rest = stash.from(fromIndex);
            if (world == null || rest.isEmpty()) {
                return;
            }
            Location place = new Location(world, at.x(), at.y(), at.z());
            threads.atLocation(place, () -> rest.forEach(item -> drop(place, item)));
        });
    }

    /** Blocks the victim's own teleports during an animation; the animation's moves are marked by {@link #teleport}. */
    public italy.mlsac.net.features.server.animation.VictimTeleports teleports() {
        return teleports;
    }

    @Override
    public void teleport(UUID player, Placement target) {
        present(player).ifPresent(found -> {
            Point point = target.point();
            Location destination = new Location(found.getWorld(), point.x(), point.y(), point.z(), target.yaw(),
                    target.pitch());
            teleports.markOwnMove(player);
            if (threads.folia()) {
                found.teleportAsync(destination);
            } else {
                found.teleport(destination);
            }
        });
    }

    @Override
    public void sound(UUID player, Point at, String sound, float volume, float pitch) {
        placeBeside(player, at).ifPresent(place -> sounds.playAt(place, sound, volume, pitch));
    }

    @Override
    @SuppressWarnings("deprecation")
    public void title(UUID player, TitleCue title) {
        present(player).ifPresent(found -> found.sendTitle(colors.colorize(title.title()),
                colors.colorize(title.subtitle()), title.fadeIn(), title.stay(), title.fadeOut()));
    }

    @Override
    public void lightning(UUID player, Point at) {
        placeBeside(player, at).ifPresent(place -> place.getWorld().strikeLightningEffect(place));
    }

    @Override
    public void particles(UUID player, ParticleLook look, List<Emission> emissions, Point spread, double speed) {
        if (emissions.isEmpty()) {
            return;
        }
        placeBeside(player, emissions.get(0).at()).ifPresent(place -> particles.emit(place.getWorld(), look, emissions, spread,
                speed));
    }

    @Override
    public void spawnActor(UUID player, ActorKind kind, Placement at, ActorPose pose) {
        present(player).ifPresent(found -> {
            World world = found.getWorld();
            Point point = at.point();
            Location place = new Location(world, point.x(), point.y(), point.z());
            if (!kind.flies() && !standsAt(place)) {
                place.setY(groundUnder(place));
            }
            Location heard = kind.flies() ? found.getLocation() : place;
            actors.spawn(player, kind, new Placement(new Point(place.getX(), place.getY(), place.getZ()), at.yaw(),
                    at.pitch()), pose, audience(world, heard, kind));
        });
    }

    @Override
    public void poseActor(UUID player, ActorPose pose) {
        actors.pose(player, pose);
    }

    @Override
    public void moveActor(UUID player, Placement to) {
        actors.move(player, to);
    }

    @Override
    public void gestureActor(UUID player, ActorGesture gesture) {
        actors.gesture(player, gesture);
    }

    @Override
    public void removeActor(UUID player) {
        actors.remove(player);
        detachedWorlds.remove(player);
    }

    @Override
    public void blast(UUID player, Point at) {
        placeBeside(player, at).ifPresent(place -> actors.blast(player, at,
                audience(place.getWorld(), place, ActorKind.DRONE)));
    }

    @Override
    public void blastAged(UUID player, int age) {
        actors.blastAged(player, age);
    }

    @Override
    public void endActors(UUID player) {
        actors.removeBlast(player);
        removeActor(player);
    }

    @Override
    public void hideVictim(UUID player, int ticks) {
        present(player).ifPresent(found -> {
            leftovers.hidden(player);
            freezes.hide(found, ticks);
        });
    }

    @Override
    public void runCommand(String command) {
        threads.onGlobal(() -> console.dispatch(command));
    }

    // Reads the height map, so only on the thread that owns the player (on Folia his region): the animation asks on
    // its first tick, which runs there. Anywhere else, and for a column in another region or an unloaded chunk, the
    // answer is "cannot tell" and the animation plays in full, as it did before.
    @Override
    public boolean underCover(UUID player) {
        Optional<Player> found = present(player);
        if (found.isEmpty()) {
            return false;
        }
        try {
            if (!threads.owns(found.get())) {
                return false;
            }
            World world = found.get().getWorld();
            Location at = found.get().getLocation();
            return SkyCover.covers(new Point(at.getX(), at.getY(), at.getZ()), (x, z) -> {
                if (threads.folia() && !Bukkit.isOwnedByCurrentRegion(world, x >> 4, z >> 4)) {
                    return OptionalInt.empty();
                }
                if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                    return OptionalInt.empty();
                }
                return OptionalInt.of(world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES));
            });
        } catch (RuntimeException | LinkageError unreadable) {
            return false;
        }
    }

    @Override
    public Optional<Point> standingSpot(UUID player, Placement victim, double distance) {
        Optional<Player> found = present(player);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        World world = found.get().getWorld();
        Point feet = victim.point();
        try {
            if (threads.folia() && !Bukkit.isOwnedByCurrentRegion(new Location(world, feet.x(), feet.y(), feet.z()))) {
                return Optional.empty();
            }
            for (boolean needSight : new boolean[] {true, false}) {
                for (double turn : SPOT_TURNS) {
                    double yaw = Math.toRadians(victim.yaw() + turn);
                    double dx = Math.sin(yaw);
                    double dz = -Math.cos(yaw);
                    for (double extra : SPOT_DISTANCES) {
                        double reach = Math.max(SPOT_MIN_DISTANCE, distance + extra);
                        Optional<Point> spot = floorAt(world, feet, feet.x() + dx * reach, feet.z() + dz * reach,
                                needSight);
                        if (spot.isPresent()) {
                            return spot;
                        }
                    }
                }
            }
        } catch (RuntimeException unreadable) {
            return Optional.empty();
        }
        return Optional.empty();
    }

    // A block column next to the victim whose floor is within two blocks of his feet, with ACTOR_ROOM free blocks on
    // it, and (when asked) a clear straight line from his chest to the actor's, so the actor does not stand in a wall,
    // on a roof or down a hole.
    private static Optional<Point> floorAt(World world, Point feet, double x, double z, boolean needSight) {
        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        int base = (int) Math.floor(feet.y() + 1e-6);
        if (bx == (int) Math.floor(feet.x()) && bz == (int) Math.floor(feet.z())) {
            return Optional.empty();
        }
        for (int dy : SPOT_HEIGHTS) {
            int y = base + dy;
            if (!world.getBlockAt(bx, y - 1, bz).getType().isSolid() || !room(world, bx, y, bz)) {
                continue;
            }
            Point spot = new Point(bx + 0.5, y, bz + 0.5);
            if (!needSight || clearBetween(world, feet.plus(0, 1.2, 0), spot.plus(0, 1.2, 0))) {
                return Optional.of(spot);
            }
        }
        return Optional.empty();
    }

    private static boolean room(World world, int x, int y, int z) {
        for (int up = 0; up < ACTOR_ROOM; up++) {
            org.bukkit.Material type = world.getBlockAt(x, y + up, z).getType();
            if (type.isSolid() || type == org.bukkit.Material.LAVA) {
                return false;
            }
        }
        return true;
    }

    private static boolean clearBetween(World world, Point from, Point to) {
        double length = Math.sqrt(Math.pow(to.x() - from.x(), 2) + Math.pow(to.y() - from.y(), 2)
                + Math.pow(to.z() - from.z(), 2));
        int steps = Math.max(1, (int) Math.ceil(length / 0.25));
        for (int i = 1; i < steps; i++) {
            double t = (double) i / steps;
            int x = (int) Math.floor(from.x() + (to.x() - from.x()) * t);
            int y = (int) Math.floor(from.y() + (to.y() - from.y()) * t);
            int z = (int) Math.floor(from.z() + (to.z() - from.z()) * t);
            if (world.getBlockAt(x, y, z).getType().isSolid()) {
                return false;
            }
        }
        return true;
    }

    private boolean standsAt(Location place) {
        try {
            if (threads.folia() && !Bukkit.isOwnedByCurrentRegion(place)) {
                return false;
            }
            World world = place.getWorld();
            int x = place.getBlockX();
            int z = place.getBlockZ();
            double y = place.getY();
            return Math.abs(y - Math.rint(y)) < 1e-6 && world.getBlockAt(x, (int) y - 1, z).getType().isSolid()
                    && room(world, x, (int) y, z);
        } catch (RuntimeException unreadable) {
            return false;
        }
    }

    private List<UUID> audience(World world, Location place, ActorKind kind) {
        GameVersion since = GameVersion.of(1, kind.sinceMinor(), kind.sincePatch());
        double reach = ACTOR_AUDIENCE_RADIUS * ACTOR_AUDIENCE_RADIUS;
        List<UUID> viewers = new ArrayList<>();
        for (Player watcher : world.getPlayers()) {
            UUID id = watcher.getUniqueId();
            if (watcher.getLocation().distanceSquared(place) <= reach
                    && clients.version(id).map(version -> version.atLeast(since)).orElse(true)) {
                viewers.add(id);
            }
        }
        return viewers;
    }

    private double groundUnder(Location place) {
        World world = place.getWorld();
        int x = place.getBlockX();
        int z = place.getBlockZ();
        int feet = place.getBlockY();
        try {
            if (threads.folia() && !Bukkit.isOwnedByCurrentRegion(place)) {
                return place.getY();
            }
            for (int y = feet + GROUND_SEARCH_UP; y >= feet - GROUND_SEARCH_DOWN; y--) {
                if (world.getBlockAt(x, y - 1, z).getType().isSolid() && !world.getBlockAt(x, y, z).getType().isSolid()
                        && !world.getBlockAt(x, y + 1, z).getType().isSolid()) {
                    return y;
                }
            }
        } catch (RuntimeException unreadable) {
            return place.getY();
        }
        return place.getY();
    }

    private Optional<Location> placeBeside(UUID player, Point at) {
        Optional<World> world = Optional.ofNullable(detachedWorlds.get(player)).map(Bukkit::getWorld)
                .or(() -> present(player).map(Player::getWorld));
        return world.map(found -> new Location(found, at.x(), at.y(), at.z()));
    }

    private static Optional<Player> present(UUID player) {
        return Optional.ofNullable(Bukkit.getPlayer(player));
    }

    private static void drop(Location place, ItemStack item) {
        Item dropped = place.getWorld().dropItemNaturally(place, item);
        dropped.setPickupDelay(PICKUP_DELAY_TICKS);
    }
}
