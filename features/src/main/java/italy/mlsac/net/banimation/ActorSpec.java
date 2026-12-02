// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.banimation;

/**
 * {@code instantUnderCover}: a flying actor does not fly in when the victim has no open sky over him (cave, trap,
 * building, pit); the animation starts at its punishment tick instead, with the actor already at the victim.
 */
public record ActorSpec(ActorKind kind, double distanceBehind, double height, boolean instantUnderCover) {

    public ActorSpec {
        instantUnderCover = instantUnderCover && kind.flies();
    }

    public ActorSpec(ActorKind kind, double distanceBehind) {
        this(kind, distanceBehind, 0.0);
    }

    public ActorSpec(ActorKind kind, double distanceBehind, double height) {
        this(kind, distanceBehind, height, true);
    }
}
