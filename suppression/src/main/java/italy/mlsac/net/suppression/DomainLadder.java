// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.suppression;

import italy.mlsac.net.suppression.chain.ChainBoard;
import italy.mlsac.net.suppression.chain.LadderChain;
import italy.mlsac.net.suppression.execution.BufferTriggerRunner;
import italy.mlsac.net.suppression.execution.CurrentPlan;
import italy.mlsac.net.suppression.execution.StageRunner;
import italy.mlsac.net.suppression.plan.BufferRulePlan;
import italy.mlsac.net.suppression.plan.LadderStep;
import italy.mlsac.net.suppression.plan.SuppressionPlan;
import italy.mlsac.net.suppression.suspect.BufferReadout;
import italy.mlsac.net.suppression.time.MonotonicClock;
import italy.mlsac.net.suppression.trigger.BufferAnswer;
import italy.mlsac.net.suppression.trigger.BufferTrigger;
import italy.mlsac.net.suppression.trigger.FlagEvent;
import italy.mlsac.net.suppression.trigger.RuleLatches;
import italy.mlsac.net.suppression.trigger.SuspectOrigin;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class DomainLadder {

    private final CurrentPlan plan;
    private final ChainBoard chains;
    private final StageRunner stages;
    private final BufferTriggerRunner bufferTriggers;
    private final MonotonicClock clock;
    private final Map<UUID, RuleLatches> latches = new ConcurrentHashMap<>();
    private volatile boolean active;

    public DomainLadder(CurrentPlan plan, ChainBoard chains, StageRunner stages, BufferTriggerRunner bufferTriggers,
                        MonotonicClock clock) {
        this.plan = plan;
        this.chains = chains;
        this.stages = stages;
        this.bufferTriggers = bufferTriggers;
        this.clock = clock;
    }

    public SuppressionPlan plan() {
        return plan.get();
    }

    public boolean active() {
        return active;
    }

    public void apply(Optional<SuppressionPlan> next, BufferReadout readout) {
        if (next.isEmpty()) {
            active = false;
            plan.replace(SuppressionPlan.idle());
            latches.clear();
            return;
        }
        plan.replace(next.get());
        latches.replaceAll((id, old) -> RuleLatches.forCurrentBuffer(next.get(), readout.currentBuffer(id).orElse(0.0)));
        active = true;
    }

    public void onFlag(FlagEvent flag) {
        if (!active || flag.origin() == SuspectOrigin.BENCH) {
            return;
        }
        Optional<LadderStep> step = plan.get().ladder().stepFor(flag.context().vl());
        if (step.isEmpty()) {
            return;
        }
        long now = clock.clockMillis();
        chains.start(LadderChain.start(flag.context(), step.get(), now), now).forEach(stages::run);
    }

    public Optional<BufferTrigger> onAnswer(BufferAnswer answer) {
        if (!active || !answer.evaluatesRules()) {
            return Optional.empty();
        }
        SuppressionPlan current = plan.get();
        UUID id = answer.context().suspectId();
        RuleLatches own = latches.computeIfAbsent(id, key -> RuleLatches.armed(current));
        List<BufferRulePlan> fired;
        synchronized (own) {
            fired = own.evaluate(answer.context().buffer(), clock.clockMillis(), current);
        }
        if (fired.isEmpty()) {
            return Optional.empty();
        }
        BufferTrigger trigger = new BufferTrigger(answer.context(), fired);
        bufferTriggers.run(trigger);
        return Optional.of(trigger);
    }

    public void onBufferLowered(UUID suspectId, double buffer) {
        RuleLatches own = latches.get(suspectId);
        if (own != null) {
            synchronized (own) {
                own.rearmBelow(buffer);
            }
        }
    }

    public void tick() {
        if (active) {
            chains.due(clock.clockMillis()).forEach(stages::run);
        }
    }

    public void quitSeen(UUID suspectId) {
        latches.remove(suspectId);
    }

    public int pendingCommands() {
        return chains.pendingCommands();
    }

    public void release() {
        chains.clear();
        latches.clear();
    }
}
