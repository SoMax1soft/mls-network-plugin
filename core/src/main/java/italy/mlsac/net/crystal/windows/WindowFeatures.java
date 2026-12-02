// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.windows;

import java.util.List;

public interface WindowFeatures {

    List<String> columns();

    void compute(Window window, Object[] out, int offset);
}
