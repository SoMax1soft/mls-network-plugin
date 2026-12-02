// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.pipeline.rotation;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Counts how often each step divisor was seen among the last 80 additions.
 *
 * <p>The hash map stays the source of truth: when several keys share the highest count, or several keys lie within the
 * tolerance of a new divisor, the answer is the first of them in the map's own iteration order, exactly as before. The
 * sorted arrays and the remembered peak only skip that walk when it cannot change the answer.</p>
 */
public final class StepFrequencyTable {

    private static final int REMEMBERED = 80;

    private final Map<Double, int[]> tallies = new HashMap<>();
    private final Double[] remembered = new Double[REMEMBERED];
    private final double[] sortedKeys = new double[REMEMBERED + 1];
    private final Double[] sortedBoxes = new Double[REMEMBERED + 1];
    private final int[][] sortedTallies = new int[REMEMBERED + 1][];
    private int keyCount;
    private int firstRemembered;
    private int rememberedCount;
    private Peak peak = Peak.NONE;
    private boolean peakKnown = true;

    public void add(double divisor, double tolerance) {
        if (rememberedCount == REMEMBERED) {
            release(remembered[firstRemembered]);
            firstRemembered = (firstRemembered + 1) % REMEMBERED;
            rememberedCount--;
        }
        Double key;
        int[] tally;
        int only = Double.isFinite(divisor) ? onlyKeyNear(divisor, tolerance) : SEVERAL;
        if (only >= 0) {
            key = sortedBoxes[only];
            tally = sortedTallies[only];
        } else {
            Map.Entry<Double, int[]> near = only == SEVERAL && anyKeyNear(divisor, tolerance)
                    ? entryNear(divisor, tolerance) : null;
            if (near == null) {
                key = divisor;
                tally = new int[1];
                if (tallies.put(key, tally) == null) {
                    rememberKey(divisor, key, tally);
                } else {
                    sortedTallies[Arrays.binarySearch(sortedKeys, 0, keyCount, divisor)] = tally;
                }
                peakKnown = false;
            } else {
                key = near.getKey();
                tally = near.getValue();
            }
        }
        tally[0]++;
        if (peakKnown) {
            raised(key, tally[0]);
        }
        remembered[(firstRemembered + rememberedCount) % REMEMBERED] = key;
        rememberedCount++;
    }

    public int size() {
        return rememberedCount;
    }

    public Peak mostPopular() {
        if (!peakKnown) {
            peak = walk();
            peakKnown = true;
        }
        return peak;
    }

    public void clear() {
        tallies.clear();
        Arrays.fill(sortedBoxes, 0, keyCount, null);
        Arrays.fill(sortedTallies, 0, keyCount, null);
        keyCount = 0;
        firstRemembered = 0;
        rememberedCount = 0;
        peak = Peak.NONE;
        peakKnown = true;
    }

    private Peak walk() {
        double bestKey = Peak.NONE.key();
        int bestCount = Peak.NONE.count();
        for (Map.Entry<Double, int[]> tally : tallies.entrySet()) {
            int count = tally.getValue()[0];
            if (count > bestCount) {
                bestKey = tally.getKey();
                bestCount = count;
            }
        }
        return bestCount == Peak.NONE.count() ? Peak.NONE : new Peak(bestKey, bestCount);
    }

    /** An existing key's count went up to {@code count}; no key was added or removed. */
    private void raised(Double key, int count) {
        if (peak != Peak.NONE && sameKey(peak.key(), key)) {
            peak = new Peak(peak.key(), count);
        } else if (count > peak.count()) {
            peak = new Peak(key, count);
        } else if (count == peak.count()) {
            peakKnown = false;
        }
    }

    private static boolean sameKey(double left, double right) {
        return Double.doubleToLongBits(left) == Double.doubleToLongBits(right);
    }

    private static final int NONE_NEAR = -1;
    private static final int SEVERAL = -2;

    /**
     * Index in the sorted arrays of the single key within the tolerance, {@link #NONE_NEAR} when there is none, or
     * {@link #SEVERAL} when the map's order has to pick. Keys within the tolerance of a finite divisor are neighbours
     * in sorted order, so only the keys around its place are tested.
     */
    private int onlyKeyNear(double divisor, double tolerance) {
        int found = Arrays.binarySearch(sortedKeys, 0, keyCount, divisor);
        int place = found >= 0 ? found : -found - 1;
        int below = place - 1;
        while (below >= 0 && Math.abs(sortedKeys[below] - divisor) < tolerance) {
            below--;
        }
        int above = place;
        while (above < keyCount && Math.abs(sortedKeys[above] - divisor) < tolerance) {
            above++;
        }
        int near = above - below - 1;
        if (near == 0) {
            return NONE_NEAR;
        }
        return near == 1 ? below + 1 : SEVERAL;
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
            peakKnown = false;
        } else if (peakKnown && peak != Peak.NONE && sameKey(peak.key(), key)) {
            peakKnown = false;
        }
    }

    private void rememberKey(double key, Double box, int[] tally) {
        int at = -Arrays.binarySearch(sortedKeys, 0, keyCount, key) - 1;
        System.arraycopy(sortedKeys, at, sortedKeys, at + 1, keyCount - at);
        System.arraycopy(sortedBoxes, at, sortedBoxes, at + 1, keyCount - at);
        System.arraycopy(sortedTallies, at, sortedTallies, at + 1, keyCount - at);
        sortedKeys[at] = key;
        sortedBoxes[at] = box;
        sortedTallies[at] = tally;
        keyCount++;
    }

    private void forgetKey(double key) {
        int at = Arrays.binarySearch(sortedKeys, 0, keyCount, key);
        keyCount--;
        System.arraycopy(sortedKeys, at + 1, sortedKeys, at, keyCount - at);
        System.arraycopy(sortedBoxes, at + 1, sortedBoxes, at, keyCount - at);
        System.arraycopy(sortedTallies, at + 1, sortedTallies, at, keyCount - at);
        sortedBoxes[keyCount] = null;
        sortedTallies[keyCount] = null;
    }

    public record Peak(double key, int count) {

        static final Peak NONE = new Peak(0.0, 0);
    }
}
