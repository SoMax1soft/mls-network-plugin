// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.banimation;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public enum ActorKind {
    WARDEN(2.6, false, 19, 0),
    DRONE(0.0, true, 20, 2);

    private final double headHeight;
    private final boolean flies;
    private final int sinceMinor;
    private final int sincePatch;

    ActorKind(double headHeight, boolean flies, int sinceMinor, int sincePatch) {
        this.headHeight = headHeight;
        this.flies = flies;
        this.sinceMinor = sinceMinor;
        this.sincePatch = sincePatch;
    }

    public double headHeight() {
        return headHeight;
    }

    public boolean flies() {
        return flies;
    }

    /** First 1.x minor version whose server and client can show this actor. */
    public int sinceMinor() {
        return sinceMinor;
    }

    public int sincePatch() {
        return sincePatch;
    }

    static Optional<ActorKind> named(String name) {
        String wanted = name.trim().toUpperCase(Locale.ROOT);
        return Arrays.stream(values()).filter(kind -> kind.name().equals(wanted)).findFirst();
    }
}
