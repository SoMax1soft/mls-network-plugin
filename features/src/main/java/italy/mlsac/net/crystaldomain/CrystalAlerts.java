// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystaldomain;

import italy.mlsac.net.alerting.SubscriberBroadcast;
import italy.mlsac.net.alerting.SubscriberSet;
import italy.mlsac.net.scoring.AlertStep;
import italy.mlsac.net.scoring.DetectionAudience;
import italy.mlsac.net.scoring.FlagContext;
import italy.mlsac.net.scoring.ScreenedVerdict;
import italy.mlsac.net.scoring.SuspectRecord;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.DoubleSupplier;
import java.util.function.ToIntFunction;

public final class CrystalAlerts implements DetectionAudience {

    private final SubscriberSet alertSubscribers;
    private final SubscriberSet monitorSubscribers;
    private final CrystalTexts texts;
    private final SubscriberBroadcast broadcast;
    private final DoubleSupplier flagThreshold;
    private final ToIntFunction<UUID> offenceLevel;
    private final Map<UUID, String> lastKind = new ConcurrentHashMap<>();

    public CrystalAlerts(SubscriberSet alertSubscribers, SubscriberSet monitorSubscribers, CrystalTexts texts,
                         SubscriberBroadcast broadcast, DoubleSupplier flagThreshold,
                         ToIntFunction<UUID> offenceLevel) {
        this.alertSubscribers = alertSubscribers;
        this.monitorSubscribers = monitorSubscribers;
        this.texts = texts;
        this.broadcast = broadcast;
        this.flagThreshold = flagThreshold;
        this.offenceLevel = offenceLevel;
    }

    @Override
    public void answerSeen(SuspectRecord suspect, ScreenedVerdict verdict) {
        String kind = CrystalRules.kindOf(verdict.model()).orElse("");
        lastKind.put(suspect.id(), kind);
        broadcast.quietly(monitorSubscribers, texts.monitor(suspect.name(), kind, verdict.probability(),
                bufferPercent(suspect.buffer()), offenceLevel.applyAsInt(suspect.id())));
    }

    @Override
    public void stepsCrossed(SuspectRecord suspect, ScreenedVerdict verdict, List<AlertStep> steps, double buffer) {
        String kind = CrystalRules.kindOf(verdict.model()).orElse("");
        Set<String> distinct = new LinkedHashSet<>();
        for (AlertStep step : steps) {
            distinct.add(texts.alert(suspect.name(), kind, verdict.probability(), bufferPercent(buffer),
                    step.percent()));
        }
        distinct.forEach(line -> broadcast.alert(alertSubscribers, line));
    }

    @Override
    public void flagRaised(FlagContext flag) {
        String kind = lastKind.getOrDefault(flag.player(), "");
        broadcast.alert(alertSubscribers, texts.flag(flag.playerNick(), kind, flag.probability(),
                bufferPercent(flag.buffer()), flag.offenceLevel()));
        broadcast.quietly(monitorSubscribers, texts.monitor(flag.playerNick(), kind, flag.probability(),
                bufferPercent(flag.buffer()), flag.offenceLevel()));
    }

    long bufferPercent(double buffer) {
        double capacity = flagThreshold.getAsDouble();
        if (!(capacity > 0.0) || Double.isNaN(buffer)) {
            return 0L;
        }
        return Math.round(Math.max(0.0, Math.min(100.0, buffer / capacity * 100.0)));
    }

    public String lastKind(UUID player) {
        return lastKind.getOrDefault(player, "");
    }

    public void forget(UUID player) {
        lastKind.remove(player);
    }
}
