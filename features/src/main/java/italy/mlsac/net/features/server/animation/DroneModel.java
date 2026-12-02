// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.features.server.animation;

import java.util.List;

/**
 * The shaxed drone as block displays: a cropped delta wing with swept wingtip fins, a fuselage with a nose and fuze,
 * a rear engine and a two-blade pusher propeller. Every part sits at the entity position; its transformation
 * (translation, left rotation, scale, right rotation, as Minecraft applies them) places it in model space, where the
 * nose points to +Z and Y is up, so the entity yaw and pitch turn the whole drone. The swept wing strips and fins are
 * sheared boxes, written as the SVD of their affine matrix. Generated from the model script, 1.25 blocks per metre of
 * the original sketch (about 3.9 blocks long, 3.1 wide).
 */
final class DroneModel {

    static final String BLADE_BLOCK = "minecraft:black_concrete";
    static final float[] BLADE_SIZE = {1.12500f, 0.11250f, 0.03750f};
    static final float[] BLADE_CENTER = {0.00000f, 0.01250f, -2.21875f};

    static final List<Part> PARTS = List.of(
            new Part("minecraft:light_gray_concrete", new float[] {-0.21250f, -0.18750f, -1.93750f}, new float[] {0.50000f, 0.50000f, 0.50000f, -0.50000f}, new float[] {3.43750f, 0.42500f, 0.40000f}, new float[] {0.50000f, 0.50000f, 0.50000f, 0.50000f}),
            new Part("minecraft:light_gray_concrete", new float[] {-0.15000f, -0.13750f, 1.50000f}, new float[] {0.00000f, -0.70711f, 0.00000f, 0.70711f}, new float[] {0.31250f, 0.30000f, 0.30000f}, new float[] {-0.00000f, 0.70711f, 0.00000f, 0.70711f}),
            new Part("minecraft:gray_concrete", new float[] {-0.07500f, -0.06250f, 1.81250f}, new float[] {0.70711f, 0.70711f, 0.00000f, -0.00000f}, new float[] {0.15000f, 0.15000f, 0.13750f}, new float[] {0.70711f, 0.70711f, 0.00000f, 0.00000f}),
            new Part("minecraft:gray_concrete", new float[] {-0.16250f, -0.15000f, -2.15000f}, new float[] {0.70711f, 0.70711f, 0.00000f, -0.00000f}, new float[] {0.32500f, 0.32500f, 0.21250f}, new float[] {0.70711f, 0.70711f, 0.00000f, 0.00000f}),
            new Part("minecraft:black_concrete", new float[] {-0.05000f, -0.03750f, -2.25000f}, new float[] {0.00000f, -0.70711f, 0.00000f, 0.70711f}, new float[] {0.10000f, 0.10000f, 0.10000f}, new float[] {-0.00000f, 0.70711f, 0.00000f, 0.70711f}),
            new Part("minecraft:light_gray_concrete", new float[] {0.00000f, -0.01250f, -1.18750f}, new float[] {0.49027f, 0.50955f, 0.50955f, -0.49027f}, new float[] {2.51434f, 0.37869f, 0.07500f}, new float[] {0.43354f, 0.55861f, 0.55861f, 0.43354f}),
            new Part("minecraft:light_gray_concrete", new float[] {0.39062f, -0.01250f, -1.18750f}, new float[] {0.48311f, 0.51633f, 0.51633f, -0.48311f}, new float[] {1.93112f, 0.36979f, 0.07500f}, new float[] {0.40979f, 0.57626f, 0.57626f, 0.40979f}),
            new Part("minecraft:light_gray_concrete", new float[] {0.78125f, -0.01250f, -1.18750f}, new float[] {0.46481f, 0.53287f, 0.53287f, -0.46481f}, new float[] {1.37452f, 0.34636f, 0.07500f}, new float[] {0.36131f, 0.60783f, 0.60783f, 0.36131f}),
            new Part("minecraft:light_gray_concrete", new float[] {1.17188f, -0.01250f, -1.18750f}, new float[] {0.40837f, 0.57727f, 0.57727f, -0.40837f}, new float[] {0.90924f, 0.26180f, 0.07500f}, new float[] {0.23717f, 0.66615f, 0.66615f, 0.23717f}),
            new Part("minecraft:light_gray_concrete", new float[] {0.00000f, -0.00625f, -1.93750f}, new float[] {0.70711f, -0.00000f, 0.00000f, 0.70711f}, new float[] {1.56250f, 0.75000f, 0.06250f}, new float[] {-0.70711f, 0.00000f, 0.00000f, 0.70711f}),
            new Part("minecraft:gray_concrete", new float[] {1.53750f, -0.35000f, -1.81250f}, new float[] {0.37857f, -0.59723f, -0.37857f, 0.59723f}, new float[] {0.86811f, 0.59396f, 0.05000f}, new float[] {-0.41617f, 0.57167f, 0.41617f, 0.57167f}),
            new Part("minecraft:light_gray_concrete", new float[] {-0.39062f, -0.01250f, -1.79688f}, new float[] {-0.49027f, -0.50955f, 0.50955f, -0.49027f}, new float[] {2.51434f, 0.37869f, 0.07500f}, new float[] {-0.43354f, -0.55861f, 0.55861f, 0.43354f}),
            new Part("minecraft:light_gray_concrete", new float[] {-0.78125f, -0.01250f, -1.79688f}, new float[] {-0.48311f, -0.51633f, 0.51633f, -0.48311f}, new float[] {1.93112f, 0.36979f, 0.07500f}, new float[] {-0.40979f, -0.57626f, 0.57626f, 0.40979f}),
            new Part("minecraft:light_gray_concrete", new float[] {-1.17188f, -0.01250f, -1.79688f}, new float[] {-0.46481f, -0.53287f, 0.53287f, -0.46481f}, new float[] {1.37452f, 0.34636f, 0.07500f}, new float[] {-0.36131f, -0.60783f, 0.60783f, 0.36131f}),
            new Part("minecraft:light_gray_concrete", new float[] {-1.56250f, -0.01250f, -1.79688f}, new float[] {-0.40837f, -0.57727f, 0.57727f, -0.40837f}, new float[] {0.90924f, 0.26180f, 0.07500f}, new float[] {-0.23717f, -0.66615f, 0.66615f, 0.23717f}),
            new Part("minecraft:light_gray_concrete", new float[] {-1.56250f, -0.00625f, -1.93750f}, new float[] {0.70711f, -0.00000f, 0.00000f, 0.70711f}, new float[] {1.56250f, 0.75000f, 0.06250f}, new float[] {-0.70711f, 0.00000f, 0.00000f, 0.70711f}),
            new Part("minecraft:gray_concrete", new float[] {-1.58750f, -0.35000f, -1.81250f}, new float[] {0.37857f, -0.59723f, -0.37857f, 0.59723f}, new float[] {0.86811f, 0.59396f, 0.05000f}, new float[] {-0.41617f, 0.57167f, 0.41617f, 0.57167f}));

    private DroneModel() {
    }

    /** Translation and left rotation of a propeller blade turned by {@code angle} radians around the drone axis. */
    static Part blade(double angle) {
        float half = (float) (angle / 2);
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        float cx = BLADE_SIZE[0] / 2;
        float cy = BLADE_SIZE[1] / 2;
        float cz = BLADE_SIZE[2] / 2;
        float[] translation = {BLADE_CENTER[0] - (cos * cx - sin * cy), BLADE_CENTER[1] - (sin * cx + cos * cy),
                BLADE_CENTER[2] - cz};
        return new Part(BLADE_BLOCK, translation, new float[] {0f, 0f, (float) Math.sin(half), (float) Math.cos(half)},
                BLADE_SIZE.clone(), new float[] {0f, 0f, 0f, 1f});
    }

    record Part(String block, float[] translation, float[] left, float[] scale, float[] right) {
    }
}
