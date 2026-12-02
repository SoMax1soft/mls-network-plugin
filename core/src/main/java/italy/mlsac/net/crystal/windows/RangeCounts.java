// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.windows;

import java.util.ArrayList;
import java.util.List;

public final class RangeCounts implements WindowFeatures {

    private static final List<String> COLUMNS = build();

    private static List<String> build() {
        List<String> out = new ArrayList<>();
        for (Window.Range range : Window.Range.values()) {
            for (String name : Counts.NAMES) {
                out.add(range.prefix() + "_" + name);
            }
        }
        return List.copyOf(out);
    }

    @Override
    public List<String> columns() {
        return COLUMNS;
    }

    @Override
    public void compute(Window window, Object[] out, int offset) {
        int i = offset;
        for (Window.Range range : Window.Range.values()) {
            for (int c = 0; c < Counts.N; c++) {
                long v = window.count(c, range);
                out[i++] = v < 0 ? null : v;
            }
        }
    }
}
