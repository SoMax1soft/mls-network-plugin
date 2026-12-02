// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.pipeline.rotation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.SplittableRandom;
import java.util.function.DoubleSupplier;
import org.junit.jupiter.api.Test;

/** The faster table must answer exactly like the 2.1.7 one: same peak key bits, same count, same size. */
class StepFrequencyTableEquivalenceTest {

    private static final int SEEDS = 150;
    private static final int STEPS = 4000;

    @Test
    void mouseLikeDivisorsWithAFixedBucket() {
        for (int seed = 0; seed < SEEDS; seed++) {
            SplittableRandom random = new SplittableRandom(seed);
            double base = 0.02 + random.nextDouble() * 0.2;
            double jitter = random.nextInt(4) == 0 ? 0.0 : base * 0.02;
            compare(seed, random, () -> base * (1 + random.nextInt(4)) + (random.nextDouble() - 0.5) * jitter,
                    () -> base * 0.03);
        }
    }

    @Test
    void fewKeysThatKeepTyingForTheLead() {
        for (int seed = 0; seed < SEEDS; seed++) {
            SplittableRandom random = new SplittableRandom(1000 + seed);
            int keys = 2 + random.nextInt(5);
            compare(seed, random, () -> 0.1 * (1 + random.nextInt(keys)), () -> 0.001);
        }
    }

    @Test
    void manyDistinctKeysThatGrowAndShrinkTheMap() {
        for (int seed = 0; seed < SEEDS; seed++) {
            SplittableRandom random = new SplittableRandom(2000 + seed);
            int spread = 20 + random.nextInt(400);
            compare(seed, random, () -> 0.005 * (1 + random.nextInt(spread)), () -> 0.0005);
        }
    }

    @Test
    void bucketsWideEnoughToCoverSeveralKeys() {
        for (int seed = 0; seed < SEEDS; seed++) {
            SplittableRandom random = new SplittableRandom(3000 + seed);
            compare(seed, random, () -> 0.01 * (1 + random.nextInt(60)) + random.nextDouble() * 0.004,
                    () -> random.nextInt(3) == 0 ? 0.05 : 0.0015);
        }
    }

    @Test
    void oddDivisorsAndTolerancesBehaveTheSameIncludingFailures() {
        double[] divisors = {0.0, -0.0, 0.1, 0.1, 0.2, 0.3, Double.NaN, Double.POSITIVE_INFINITY,
                Double.NEGATIVE_INFINITY, Double.MIN_VALUE, 1e300, -0.1};
        double[] tolerances = {0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY, 0.05, 0.05, 0.15, 1e-12};
        for (int seed = 0; seed < SEEDS; seed++) {
            SplittableRandom random = new SplittableRandom(4000 + seed);
            compare(seed, random, () -> divisors[random.nextInt(divisors.length)],
                    () -> tolerances[random.nextInt(tolerances.length)]);
        }
    }

    private static void compare(int seed, SplittableRandom random, DoubleSupplier divisors, DoubleSupplier tolerances) {
        ReferenceStepFrequencyTable reference = new ReferenceStepFrequencyTable();
        StepFrequencyTable table = new StepFrequencyTable();
        for (int step = 0; step < STEPS; step++) {
            String where = "seed " + seed + " step " + step;
            int action = random.nextInt(400);
            if (action == 0) {
                reference.clear();
                table.clear();
            } else {
                double divisor = divisors.getAsDouble();
                double tolerance = tolerances.getAsDouble();
                RuntimeException expected = failureOf(() -> reference.add(divisor, tolerance));
                RuntimeException actual = failureOf(() -> table.add(divisor, tolerance));
                if (expected != null) {
                    assertNotNull(actual, where + ": the reference failed with " + expected);
                    assertEquals(expected.getClass(), actual.getClass(), where);
                    return;
                }
                assertNull(actual, where);
            }
            assertEquals(reference.size(), table.size(), where);
            int looks = random.nextInt(3);
            for (int look = 0; look < looks; look++) {
                StepFrequencyTable.Peak expected = reference.mostPopular();
                StepFrequencyTable.Peak actual = table.mostPopular();
                assertEquals(expected.count(), actual.count(), where);
                assertEquals(Double.doubleToRawLongBits(expected.key()), Double.doubleToRawLongBits(actual.key()),
                        where + " expected " + expected.key() + " got " + actual.key());
            }
        }
    }

    private static RuntimeException failureOf(Runnable action) {
        try {
            action.run();
            return null;
        } catch (RuntimeException failure) {
            return failure;
        }
    }
}
