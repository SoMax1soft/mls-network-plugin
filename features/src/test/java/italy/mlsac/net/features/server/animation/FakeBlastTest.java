// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.features.server.animation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import italy.mlsac.net.banimation.Point;
import italy.mlsac.net.platform.GameVersion;
import italy.mlsac.net.testkit.FakePacketLayer;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class FakeBlastTest {

    private static final UUID WATCHER = UUID.fromString("6d4c0e2a-91b3-4f57-8c2e-0000000b0b00");

    @Test
    void blastSpawnsBlocksPlaysKeyframesAndCleansUp() throws IOException {
        FakePacketLayer packets = new FakePacketLayer(GameVersion.of(1, 21, 4));
        FakeBlast blast = FakeBlast.random(new Point(0, 70, 0), List.of(WATCHER), new AtomicInteger(1000),
                new Random(7));
        blast.spawn(packets.sender());
        int blocks = blast.blocks();
        assertEquals(blocks, packets.sent().stream().filter(line -> line.startsWith("spawn")
                && line.contains("type=BLOCK_DISPLAY")).count());
        boolean alive = true;
        int age = 0;
        while (alive) {
            alive = blast.age(packets.sender(), ++age);
        }
        assertEquals(FakeBlast.END_AGE, age);
        assertTrue(packets.sent().stream().filter(line -> line.startsWith("metadata")
                && line.contains("IntValue[index=9")).count() > blocks * 2L);
        assertEquals(1, packets.sent().stream().filter(line -> line.startsWith("destroy")).count());
        for (FakeBlast.Piece piece : blast.pieces()) {
            assertTrue(piece.keys().get(piece.keys().size() - 1).scale() == 0f, piece.block() + " burns out");
            assertTrue(piece.keys().stream().allMatch(key -> key.age() < FakeBlast.END_AGE));
        }
        Files.createDirectories(Path.of("build"));
        Files.writeString(Path.of("build/blast-keys.json"), json(blast));
    }

    private static String json(FakeBlast blast) {
        return blast.pieces().stream().map(piece -> "{\"block\":\"" + piece.block() + "\",\"keys\":["
                + piece.keys().stream().map(key -> "[" + key.age() + "," + key.ticks() + "," + key.scale() + ","
                        + floats(key.center()) + "," + floats(key.rotation()) + "]").collect(Collectors.joining(","))
                + "]}").collect(Collectors.joining(",\n", "[", "]"));
    }

    private static String floats(float[] values) {
        StringBuilder out = new StringBuilder("[");
        for (int i = 0; i < values.length; i++) {
            out.append(i == 0 ? "" : ",").append(values[i]);
        }
        return out.append(']').toString();
    }
}
