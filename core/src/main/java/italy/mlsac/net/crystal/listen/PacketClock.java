// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.listen;

import com.github.retrooper.packetevents.event.PacketEvent;

final class PacketClock {

    private PacketClock() {
    }

    static long nanos(PacketEvent event) {
        long stamp = event.getTimestamp();
        return stamp > 0 ? stamp : System.nanoTime();
    }
}
