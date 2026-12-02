// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.features;

import java.util.Arrays;

final class Bag {

    private final double[] v;
    private int n;

    Bag(int capacity) {
        v = new double[capacity];
    }

    void clear() {
        n = 0;
    }

    void add(double x) {
        if (Double.isFinite(x) && n < v.length) {
            v[n++] = x;
        }
    }

    int size() {
        return n;
    }

    double mean() {
        if (n == 0) {
            return Double.NaN;
        }
        double s = 0.0;
        for (int i = 0; i < n; i++) {
            s += v[i];
        }
        return s / n;
    }

    double sd() {
        if (n < 2) {
            return Double.NaN;
        }
        double m = mean();
        double s = 0.0;
        for (int i = 0; i < n; i++) {
            double d = v[i] - m;
            s += d * d;
        }
        return Math.sqrt(s / (n - 1));
    }

    double median() {
        if (n == 0) {
            return Double.NaN;
        }
        Arrays.sort(v, 0, n);
        if ((n & 1) == 1) {
            return v[n / 2];
        }
        return (v[n / 2 - 1] + v[n / 2]) / 2.0;
    }

    double modeShare() {
        if (n == 0) {
            return Double.NaN;
        }
        Arrays.sort(v, 0, n);
        int best = 1;
        int run = 1;
        for (int i = 1; i < n; i++) {
            run = v[i] == v[i - 1] ? run + 1 : 1;
            if (run > best) {
                best = run;
            }
        }
        return (double) best / n;
    }

    double max() {
        if (n == 0) {
            return Double.NaN;
        }
        double m = v[0];
        for (int i = 1; i < n; i++) {
            if (v[i] > m) {
                m = v[i];
            }
        }
        return m;
    }

    double min() {
        if (n == 0) {
            return Double.NaN;
        }
        double m = v[0];
        for (int i = 1; i < n; i++) {
            if (v[i] < m) {
                m = v[i];
            }
        }
        return m;
    }
}
