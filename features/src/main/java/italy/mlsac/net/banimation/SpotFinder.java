// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.banimation;

import java.util.Optional;

/** Finds where a walking actor can stand near the victim: floor near his feet, room to stand, nothing in between. */
@FunctionalInterface
public interface SpotFinder {

    SpotFinder NONE = (victim, distance) -> Optional.empty();

    Optional<Point> near(Placement victim, double distance);
}
