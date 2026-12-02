// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.banimation;

public record ActorCue(int cueTick, ActorAction action, ActorPose pose, double distance, int ticks, double height,
                       double diveAngle) {

    public ActorCue(int cueTick, ActorAction action, ActorPose pose, double distance, int ticks) {
        this(cueTick, action, pose, distance, ticks, 0.0, 0.0);
    }

    public ActorCue(int cueTick, ActorAction action, ActorPose pose, double distance, int ticks, double height) {
        this(cueTick, action, pose, distance, ticks, height, 0.0);
    }
}
