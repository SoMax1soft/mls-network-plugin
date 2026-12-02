// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.pipeline.compensation;

import italy.mlsac.net.pipeline.geometry.Box;

final class SteppedBoxes {
    private Box start;
    private final Box target;
    private final int steps;
    private int low;
    private int high;
    private Box possible;

    SteppedBoxes(Box start, Box target, int steps, int low, int high) {
        this.start = start;
        this.target = target;
        this.steps = steps;
        this.low = low;
        this.high = high;
    }

    Box start() {
        return start;
    }

    void start(Box replacement) {
        start = replacement;
        possible = null;
    }

    Box target() {
        return target;
    }

    void advance() {
        moveTo(low, steps);
    }

    void advanceWithLow() {
        moveTo(Math.min(low + 1, steps), steps);
    }

    private void moveTo(int nextLow, int nextHigh) {
        if (nextLow != low || nextHigh != high) {
            low = nextLow;
            high = nextHigh;
            possible = null;
        }
    }

    Box possible() {
        if (possible == null) {
            possible = unionOfSteps();
        }
        return possible;
    }

    private Box unionOfSteps() {
        double fromX = start.low().x();
        double fromY = start.low().y();
        double fromZ = start.low().z();
        double upFromX = start.high().x();
        double upFromY = start.high().y();
        double upFromZ = start.high().z();
        double toX = target.low().x();
        double toY = target.low().y();
        double toZ = target.low().z();
        double upToX = target.high().x();
        double upToY = target.high().y();
        double upToZ = target.high().z();
        double lowX = bound(fromX, toX, low);
        double lowY = bound(fromY, toY, low);
        double lowZ = bound(fromZ, toZ, low);
        double highX = bound(upFromX, upToX, low);
        double highY = bound(upFromY, upToY, low);
        double highZ = bound(upFromZ, upToZ, low);
        for (int step = low + 1; step <= high; step++) {
            lowX = Math.min(lowX, bound(fromX, toX, step));
            lowY = Math.min(lowY, bound(fromY, toY, step));
            lowZ = Math.min(lowZ, bound(fromZ, toZ, step));
            highX = Math.max(highX, bound(upFromX, upToX, step));
            highY = Math.max(highY, bound(upFromY, upToY, step));
            highZ = Math.max(highZ, bound(upFromZ, upToZ, step));
        }
        return new Box(lowX, lowY, lowZ, highX, highY, highZ);
    }

    private double bound(double from, double to, int step) {
        double slope = (to - from) / steps;
        return from + step * slope;
    }
}
