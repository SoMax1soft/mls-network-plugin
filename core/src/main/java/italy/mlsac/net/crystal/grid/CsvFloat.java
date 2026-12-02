// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.grid;

import italy.mlsac.net.crystal.events.EventRow;
import italy.mlsac.net.crystal.windows.Signals;

final class CsvFloat {

    private static final int MAX_DIGITS = 17;
    private static final double[] POW10 = new double[309];

    static {
        for (int i = 0; i < POW10.length; i++) {
            POW10[i] = Double.parseDouble("1e" + i);
        }
    }

    private CsvFloat() {
    }

    static double value(Object v) {
        double d = Signals.num(v);
        if (Double.isNaN(d)) {
            return d;
        }
        String text;
        if (v instanceof CharSequence cs) {
            text = cs.toString().trim();
        } else {
            StringBuilder out = new StringBuilder(24);
            EventRow.append(out, v);
            text = out.toString();
        }
        double p = parse(text);
        return Double.isFinite(p) ? p : d;
    }

    static double parse(String s) {
        int n = s.length();
        int p = 0;
        boolean negative = false;
        if (p < n && (s.charAt(p) == '-' || s.charAt(p) == '+')) {
            negative = s.charAt(p) == '-';
            p++;
        }
        double number = 0.0;
        int exponent = 0;
        int digits = 0;
        int decimals = 0;
        while (p < n && digit(s.charAt(p))) {
            if (digits < MAX_DIGITS) {
                number = number * 10.0 + (s.charAt(p) - '0');
                digits++;
            } else {
                exponent++;
            }
            p++;
        }
        if (p < n && s.charAt(p) == '.') {
            p++;
            while (digits < MAX_DIGITS && p < n && digit(s.charAt(p))) {
                number = number * 10.0 + (s.charAt(p) - '0');
                p++;
                digits++;
                decimals++;
            }
            while (p < n && digit(s.charAt(p))) {
                p++;
            }
            exponent -= decimals;
        }
        if (digits == 0) {
            return Double.NaN;
        }
        if (negative) {
            number = -number;
        }
        if (p < n && (s.charAt(p) == 'e' || s.charAt(p) == 'E')) {
            p++;
            boolean expNegative = false;
            if (p < n && (s.charAt(p) == '-' || s.charAt(p) == '+')) {
                expNegative = s.charAt(p) == '-';
                p++;
            }
            int k = 0;
            int m = 0;
            while (m < MAX_DIGITS && p < n && digit(s.charAt(p))) {
                k = k * 10 + (s.charAt(p) - '0');
                m++;
                p++;
            }
            exponent = expNegative ? exponent - k : exponent + k;
        }
        if (exponent > 308) {
            return negative ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY;
        }
        if (exponent > 0) {
            return number * POW10[exponent];
        }
        if (exponent < -308) {
            if (exponent < -616) {
                return negative ? -0.0 : 0.0;
            }
            return number / POW10[-308 - exponent] / POW10[308];
        }
        return number / POW10[-exponent];
    }

    private static boolean digit(char c) {
        return c >= '0' && c <= '9';
    }
}
