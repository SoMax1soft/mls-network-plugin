// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.pipeline.geometry;

public final class RayCast {
    private static final double REACH = 8.0;
    private static final double PARALLEL_LIMIT = 1e-12;
    private static final int SEARCH_STEPS = 55;
    private static final double GOLDEN_RATIO = (Math.sqrt(5.0) - 1.0) / 2.0;
    private static final int AXES = 3;
    private static final double MISSED = Double.NEGATIVE_INFINITY;

    private RayCast() {
    }

    public static Vec3 entryOrNull(Box box, Vec3 origin, Vec3 direction) {
        if (box.contains(origin)) {
            return origin;
        }
        double distance = entryDistance(box, origin.x(), origin.y(), origin.z(), direction);
        return distance == MISSED ? null : origin.alongRay(direction, distance);
    }

    public static boolean hits(Box box, Vec3 origin, Vec3 direction) {
        return hits(box, origin.x(), origin.y(), origin.z(), direction);
    }

    public static boolean hits(Box box, double originX, double originY, double originZ, Vec3 direction) {
        return box.contains(originX, originY, originZ)
                || entryDistance(box, originX, originY, originZ, direction) != MISSED;
    }

    private static double entryDistance(Box box, double originX, double originY, double originZ, Vec3 direction) {
        double near = 0.0;
        double far = REACH;
        for (int axis = 0; axis < AXES; axis++) {
            double start = axis == 0 ? originX : axis == 1 ? originY : originZ;
            double step = component(direction, axis);
            double lowBound = component(box.low(), axis);
            double highBound = component(box.high(), axis);
            if (Math.abs(step) < PARALLEL_LIMIT) {
                if (!(start >= lowBound && start <= highBound)) {
                    return MISSED;
                }
                continue;
            }
            double first = (lowBound - start) / step;
            double second = (highBound - start) / step;
            boolean flipped = first > second;
            near = Math.max(near, flipped ? second : first);
            far = Math.min(far, flipped ? first : second);
            if (near > far) {
                return MISSED;
            }
        }
        return near;
    }

    private static double component(Vec3 vector, int axis) {
        return switch (axis) {
            case 0 -> vector.x();
            case 1 -> vector.y();
            default -> vector.z();
        };
    }

    public static double miss(Box box, Vec3 origin, Vec3 direction) {
        double fromX = origin.x();
        double fromY = origin.y();
        double fromZ = origin.z();
        double stepX = direction.x();
        double stepY = direction.y();
        double stepZ = direction.z();
        double low = 0.0;
        double high = REACH;
        double near = high - high * GOLDEN_RATIO;
        double far = high * GOLDEN_RATIO;
        double nearGap = box.gapTo(fromX + stepX * near, fromY + stepY * near, fromZ + stepZ * near);
        double farGap = box.gapTo(fromX + stepX * far, fromY + stepY * far, fromZ + stepZ * far);
        for (int step = 0; step < SEARCH_STEPS; step++) {
            if (nearGap == 0.0 || farGap == 0.0) {
                return 0.0;
            }
            if (nearGap <= farGap) {
                high = far;
                far = near;
                farGap = nearGap;
                near = high - (high - low) * GOLDEN_RATIO;
                nearGap = box.gapTo(fromX + stepX * near, fromY + stepY * near, fromZ + stepZ * near);
            } else {
                low = near;
                near = far;
                nearGap = farGap;
                far = low + (high - low) * GOLDEN_RATIO;
                farGap = box.gapTo(fromX + stepX * far, fromY + stepY * far, fromZ + stepZ * far);
            }
        }
        double middle = (low + high) / 2.0;
        return box.gapTo(fromX + stepX * middle, fromY + stepY * middle, fromZ + stepZ * middle);
    }
}
