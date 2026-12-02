// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.scoring;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public final class ThresholdLatches {

    private final Map<String, Boolean> fired = new HashMap<>();

    public synchronized boolean crossed(String name, double value, double threshold) {
        if (value < threshold) {
            fired.put(name, Boolean.FALSE);
            return false;
        }
        if (Boolean.TRUE.equals(fired.get(name))) {
            return false;
        }
        fired.put(name, Boolean.TRUE);
        return true;
    }

    public synchronized boolean armed(String name) {
        return !Boolean.TRUE.equals(fired.get(name));
    }

    public synchronized void clear() {
        fired.clear();
    }

    public synchronized Set<String> firedNames() {
        Set<String> names = new TreeSet<>();
        fired.forEach((name, on) -> {
            if (on) {
                names.add(name);
            }
        });
        return names;
    }

    // Marks as already fired what fired on another server, so the same step does not fire twice.
    public synchronized void carryOver(Set<String> names) {
        names.forEach(name -> fired.put(name, Boolean.TRUE));
    }
}
