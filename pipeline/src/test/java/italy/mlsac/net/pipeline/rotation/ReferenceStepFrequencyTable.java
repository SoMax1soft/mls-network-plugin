// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.pipeline.rotation;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/** The 2.1.7 implementation, kept unchanged as the reference for StepFrequencyTableEquivalenceTest. */
final class ReferenceStepFrequencyTable {

    private static final int REMEMBERED = 80;

    private final Map<Double, int[]> tallies = new HashMap<>();
    private final Double[] remembered = new Double[REMEMBERED];
    private final double[] sortedKeys = new double[REMEMBERED + 1];
    private int keyCount;
    private int firstRemembered;
    private int rememberedCount;

    public void add(double divisor, double tolerance) {
        if (rememberedCount == REMEMBERED) {
            release(remembered[firstRemembered]);
            firstRemembered = (firstRemembered + 1) % REMEMBERED;
            rememberedCount--;
        }
        Map.Entry<Double, int[]> near = anyKeyNear(divisor, tolerance) ? entryNear(divisor, tolerance) : null;
        Double key;
        int[] tally;
        if (near == null) {
            key = divisor;
            tally = new int[1];
            if (tallies.put(key, tally) == null) {
                rememberKey(divisor);
            }
        } else {
            key = near.getKey();
            tally = near.getValue();
        }
        tally[0]++;
        remembered[(firstRemembered + rememberedCount) % REMEMBERED] = key;
        rememberedCount++;
    }

    public int size() {
        return rememberedCount;
    }

    public StepFrequencyTable.Peak mostPopular() {
        double bestKey = StepFrequencyTable.Peak.NONE.key();
        int bestCount = StepFrequencyTable.Peak.NONE.count();
        for (Map.Entry<Double, int[]> tally : tallies.entrySet()) {
            int count = tally.getValue()[0];
            if (count > bestCount) {
                bestKey = tally.getKey();
                bestCount = count;
            }
        }
        return bestCount == StepFrequencyTable.Peak.NONE.count() ? StepFrequencyTable.Peak.NONE : new StepFrequencyTable.Peak(bestKey, bestCount);
    }

    public void clear() {
        tallies.clear();
        keyCount = 0;
        firstRemembered = 0;
        rememberedCount = 0;
    }

    private boolean anyKeyNear(double divisor, double tolerance) {
        int above = Arrays.binarySearch(sortedKeys, 0, keyCount, divisor);
        if (above >= 0) {
            return 0.0 < tolerance;
        }
        above = -above - 1;
        return above < keyCount && Math.abs(sortedKeys[above] - divisor) < tolerance
                || above > 0 && Math.abs(sortedKeys[above - 1] - divisor) < tolerance;
    }

    private Map.Entry<Double, int[]> entryNear(double divisor, double tolerance) {
        for (Map.Entry<Double, int[]> tally : tallies.entrySet()) {
            if (Math.abs(tally.getKey() - divisor) < tolerance) {
                return tally;
            }
        }
        return null;
    }

    private void release(Double key) {
        int[] tally = tallies.get(key);
        tally[0]--;
        if (tally[0] == 0) {
            tallies.remove(key);
            forgetKey(key);
        }
    }

    private void rememberKey(double key) {
        int at = -Arrays.binarySearch(sortedKeys, 0, keyCount, key) - 1;
        System.arraycopy(sortedKeys, at, sortedKeys, at + 1, keyCount - at);
        sortedKeys[at] = key;
        keyCount++;
    }

    private void forgetKey(double key) {
        int at = Arrays.binarySearch(sortedKeys, 0, keyCount, key);
        keyCount--;
        System.arraycopy(sortedKeys, at + 1, sortedKeys, at, keyCount - at);
    }
}
