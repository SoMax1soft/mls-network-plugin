// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.pipeline.engine;

import italy.mlsac.net.pipeline.turn.PlayerTurn;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;

final class TurnPass {
    static final long RETRY_NANOS = 200_000L;

    private final List<UUID> busy = new ArrayList<>();

    void run(Iterable<UUID> players, PlayerTurns turns, BiConsumer<UUID, PlayerTurn> work) {
        try {
            for (UUID player : players) {
                PlayerTurn turn = turns.of(player);
                if (turn.tryLock()) {
                    perform(player, turn, work);
                } else {
                    busy.add(player);
                }
            }
            retryBusy(turns, work);
            for (UUID player : busy) {
                PlayerTurn turn = turns.of(player);
                turn.lock();
                perform(player, turn, work);
            }
        } finally {
            busy.clear();
        }
    }

    private void retryBusy(PlayerTurns turns, BiConsumer<UUID, PlayerTurn> work) {
        long giveUpAt = System.nanoTime() + RETRY_NANOS;
        while (!busy.isEmpty()) {
            for (int i = busy.size() - 1; i >= 0; i--) {
                UUID player = busy.get(i);
                PlayerTurn turn = turns.of(player);
                if (turn.tryLock()) {
                    busy.remove(i);
                    perform(player, turn, work);
                }
            }
            if (System.nanoTime() - giveUpAt >= 0) {
                return;
            }
            Thread.onSpinWait();
        }
    }

    private static void perform(UUID player, PlayerTurn turn, BiConsumer<UUID, PlayerTurn> work) {
        try {
            work.accept(player, turn);
        } finally {
            turn.unlock();
        }
    }
}
