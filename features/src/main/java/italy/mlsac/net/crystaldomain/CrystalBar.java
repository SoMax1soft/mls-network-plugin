// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystaldomain;

import italy.mlsac.net.scoring.Trend;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

public final class CrystalBar implements Function<UUID, Optional<String>> {

    public static final long FRESH_MILLIS = 10_000L;

    private final CrystalDomain domain;

    public CrystalBar(CrystalDomain domain) {
        this.domain = domain;
    }

    @Override
    public Optional<String> apply(UUID target) {
        Optional<Long> last = domain.lastVerdictMillis(target);
        if (last.isEmpty() || domain.nowMillis() - last.get() > FRESH_MILLIS) {
            return Optional.empty();
        }
        return domain.snapshot(target).map(s -> domain.texts().actionBar(s.name(), domain.lastKind(target),
                s.latestScore(), s.buffer(), domain.offenceLevel(target), s.trend() == Trend.RISING));
    }
}
