// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.banimation;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AnimationEffects {

    boolean online(UUID player);

    Optional<Placement> location(UUID player);

    Optional<WorldSpot> spot(UUID player);

    void closeInventory(UUID player);

    void resyncInventory(UUID player);

    void resyncInventoryNextTick(UUID player);

    void freeze(UUID player, FreezeSpec freeze);

    void unfreeze(UUID player);

    int stripInventory(UUID player);

    void dropItem(UUID player, int index, Point at);

    void dropRemainingItems(UUID player, int fromIndex, Point at);

    void teleport(UUID player, Placement target);

    void sound(UUID player, Point at, String sound, float volume, float pitch);

    void title(UUID player, TitleCue title);

    void lightning(UUID player, Point at);

    void particles(UUID player, ParticleLook look, List<Emission> emissions, Point spread, double speed);

    void spawnActor(UUID player, ActorKind kind, Placement at, ActorPose pose);

    void poseActor(UUID player, ActorPose pose);

    void moveActor(UUID player, Placement to);

    void gestureActor(UUID player, ActorGesture gesture);

    void removeActor(UUID player);

    /**
     * A floor spot about {@code distance} blocks from the victim, preferably behind him, where a walking actor fits
     * and sees him. Empty: no such spot was found (or the world cannot be read here), the actor uses the spot behind.
     */
    default Optional<Point> standingSpot(UUID player, Placement victim, double distance) {
        return Optional.empty();
    }

    /**
     * True when a flying actor cannot reach the victim from the sky: there is a roof over his head (cave, trap,
     * building, the Nether) or walls all around him (pit, shaft). It reads the world, so it is asked on the thread
     * that owns the victim (the animation's first tick). False when that cannot be told.
     */
    default boolean underCover(UUID player) {
        return false;
    }

    /** A block explosion where the actor is now; it plays on by itself as {@link #blastAged} ticks it. */
    default void blast(UUID player, Point at) {
    }

    default void blastAged(UUID player, int age) {
    }

    /**
     * The animation is over (also when the victim left or was kicked): take its freeze and invisibility off him, at
     * once if he can be reached, otherwise the next time he joins.
     */
    default void release(UUID player, boolean frozen) {
        if (frozen && online(player)) {
            unfreeze(player);
        }
    }

    /** The animation is over: remove the actor and anything it left behind. */
    default void endActors(UUID player) {
        removeActor(player);
    }

    void hideVictim(UUID player, int ticks);

    void runCommand(String command);
}
