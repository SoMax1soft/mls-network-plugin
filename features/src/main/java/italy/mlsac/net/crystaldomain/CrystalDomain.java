// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystaldomain;

import italy.mlsac.net.alerting.SubscriberBroadcast;
import italy.mlsac.net.alerting.SubscriberSet;
import italy.mlsac.net.bus.EventBus;
import italy.mlsac.net.bus.Subscription;
import italy.mlsac.net.clock.Clock;
import italy.mlsac.net.config.ConfigApplied;
import italy.mlsac.net.config.EffectiveConfig;
import italy.mlsac.net.detection.CrystalVerdict;
import italy.mlsac.net.detection.DetectionStates;
import italy.mlsac.net.features.live.PenaltyDesk;
import italy.mlsac.net.features.live.RosterStates;
import italy.mlsac.net.features.live.StagePenalties;
import italy.mlsac.net.guard.ConsoleGate;
import italy.mlsac.net.handoff.AuthorityRoute;
import italy.mlsac.net.handoff.PenaltyAuthority;
import italy.mlsac.net.logbook.Logbook;
import italy.mlsac.net.penalty.PenaltyCommands;
import italy.mlsac.net.player.PlayerDirectory;
import italy.mlsac.net.player.PlayerLeft;
import italy.mlsac.net.player.PlayerStanding;
import italy.mlsac.net.player.PlayerView;
import italy.mlsac.net.player.StandingCache;
import italy.mlsac.net.punishment.AnimationStage;
import italy.mlsac.net.punishment.CommandRunner;
import italy.mlsac.net.punishment.KickHistory;
import italy.mlsac.net.punishment.LadderPenalties;
import italy.mlsac.net.punishment.PenaltyRules;
import italy.mlsac.net.punishment.PunishCooldown;
import italy.mlsac.net.punishment.RungRunner;
import italy.mlsac.net.punishment.ServerPenaltyDispatch;
import italy.mlsac.net.region.RegionExemptions;
import italy.mlsac.net.schedule.TaskLane;
import italy.mlsac.net.schedule.TaskScheduler;
import italy.mlsac.net.schedule.TaskTicket;
import italy.mlsac.net.schedule.TaskTiming;
import italy.mlsac.net.scoring.AlertEvent;
import italy.mlsac.net.scoring.BufferReactions;
import italy.mlsac.net.scoring.CollectionFacts;
import italy.mlsac.net.scoring.CollectionVerdict;
import italy.mlsac.net.scoring.DetectionFlow;
import italy.mlsac.net.scoring.DetectionReports;
import italy.mlsac.net.scoring.FlagProcessor;
import italy.mlsac.net.scoring.PlayerThread;
import italy.mlsac.net.scoring.ScoringRules;
import italy.mlsac.net.scoring.SuspectKind;
import italy.mlsac.net.scoring.SuspectRecord;
import italy.mlsac.net.scoring.SuspectRoster;
import italy.mlsac.net.scoring.SuspectSnapshot;
import italy.mlsac.net.scoring.Verdict;
import italy.mlsac.net.scoring.VerdictScreen;
import italy.mlsac.net.scoring.ViolationDecayRun;
import italy.mlsac.net.scoring.ViolationLedger;
import italy.mlsac.net.text.MessageBook;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

public final class CrystalDomain {

    public static final long FIGHT_MEMORY_MILLIS = 60_000L;
    private static final String ROSTER_CLOCK = "crystal.roster";
    private static final long ROSTER_PURGE_TICKS = 1200L;

    public record Parts(EventBus bus, TaskScheduler scheduler, Clock clock, MessageBook messages,
                        PlayerDirectory players, StandingCache standings, RegionExemptions regions,
                        SubscriberSet alertSubscribers, SubscriberSet monitorSubscribers,
                        SubscriberBroadcast broadcast, PenaltyDesk desk, AnimationStage animations,
                        KickHistory removalLog, PunishCooldown punishCooldown, ConsoleGate consoleGate,
                        PlayerThread playerThreads, Logbook log) {
    }

    private final Parts parts;
    private final SuspectRoster roster = new SuspectRoster(SuspectRoster.REJOIN_RETENTION);
    private final ViolationLedger ledger = new ViolationLedger();
    private final CrystalTexts texts;
    private final CrystalAlerts alerts;
    private final RungRunner rungs;
    private final Map<String, DetectionFlow> flows = new LinkedHashMap<>();
    private final Map<UUID, Long> lastVerdict = new ConcurrentHashMap<>();
    private final List<Subscription> subscriptions = new ArrayList<>();
    private final List<TaskTicket> timers = new ArrayList<>();
    private final ViolationDecayRun decay;
    private volatile CrystalRules rules;
    private volatile TaskTicket decayTimer;

    public CrystalDomain(Parts parts, EffectiveConfig initial) {
        this.parts = parts;
        this.rules = CrystalRules.of(initial);
        this.texts = new CrystalTexts(parts.messages());
        this.alerts = new CrystalAlerts(parts.alertSubscribers(), parts.monitorSubscribers(), texts,
                parts.broadcast(), () -> rules.settings().violation().threshold(), ledger::level);
        Supplier<PenaltyRules> penaltyRules = () -> rules.penalties();
        CrystalPenaltyServer server = new CrystalPenaltyServer(parts.desk());
        CommandRunner runner = new CommandRunner(penaltyRules, server, new ServerPenaltyDispatch(server,
                parts.animations(), parts.desk(), parts.messages(), penaltyRules, parts.log()), parts.removalLog(),
                parts.desk(), parts.log(), parts.consoleGate());
        this.rungs = new RungRunner(runner, parts.punishCooldown(), parts.desk(), parts.log());
        AuthorityRoute route = new AuthorityRoute(() -> PenaltyAuthority.of(rules.engineOwnsPenalties()),
                new LadderPenalties(penaltyRules, rungs), BufferReactions.NONE,
                new CrystalHandoff(parts.bus(), roster, ledger));
        FlagProcessor flags = new FlagProcessor(ledger, parts.playerThreads(), alerts, route);
        VerdictScreen screen = new VerdictScreen(() -> new CrystalSwitchboard(rules), parts.log());
        DetectionReports reports = this::report;
        for (String kind : rules.settings().kinds().keySet()) {
            flows.put(kind, new DetectionFlow(() -> scoring(kind), () -> rules.reporting(), screen, alerts, reports,
                    route, parts.playerThreads(), flags, parts.log()));
        }
        this.decay = new ViolationDecayRun(ledger, () -> rules.vlDecay(), this::inFight);
    }

    private ScoringRules scoring(String kind) {
        return rules.scoringFor(kind).orElseGet(ScoringRules::pluginDefaults);
    }

    private void report(AlertEvent event) {
        parts.desk().alert(new AlertEvent(event.player(), event.playerNick(), CrystalRules.MODEL, event.probability(),
                event.buffer()));
    }

    public void start() {
        subscriptions.add(parts.bus().subscribe(CrystalVerdict.class, this::answered));
        subscriptions.add(parts.bus().subscribe(ConfigApplied.class, applied -> refresh(applied.current())));
        subscriptions.add(parts.bus().subscribe(PlayerLeft.class, left -> left(left.player())));
        timers.add(parts.scheduler().submit(TaskLane.BACKGROUND,
                TaskTiming.repeating(ROSTER_PURGE_TICKS, ROSTER_PURGE_TICKS),
                () -> roster.purgeExpired(parts.clock().wallMillis(ROSTER_CLOCK))));
        restartDecay();
    }

    public void stop() {
        subscriptions.forEach(Subscription::cancel);
        subscriptions.clear();
        timers.forEach(TaskTicket::cancel);
        timers.clear();
        TaskTicket current = decayTimer;
        if (current != null) {
            current.cancel();
        }
        decayTimer = null;
        roster.clear();
        ledger.clear();
        lastVerdict.clear();
    }

    public void refresh(EffectiveConfig config) {
        rules = CrystalRules.of(config);
        restartDecay();
    }

    private void restartDecay() {
        TaskTicket current = decayTimer;
        if (current != null) {
            current.cancel();
        }
        long every = Math.max(1L, rules.vlDecay().everyTicks());
        decayTimer = parts.scheduler().submit(TaskLane.MAIN, TaskTiming.repeating(every, every), decay);
    }

    void answered(CrystalVerdict verdict) {
        CrystalRules current = rules;
        if (!current.scores(verdict.kind())) {
            return;
        }
        Optional<SuspectRecord> suspect = admit(verdict.player(), verdict.playerNick());
        if (suspect.isEmpty()) {
            return;
        }
        DetectionFlow flow = flows.get(verdict.kind());
        if (flow == null) {
            return;
        }
        lastVerdict.put(verdict.player(), parts.clock().monotonicMillis(ROSTER_CLOCK));
        flow.process(suspect.get(), new Verdict(CrystalRules.modelOf(verdict.kind()), verdict.probability()));
    }

    private Optional<SuspectRecord> admit(UUID player, String nick) {
        Optional<SuspectRecord> known = roster.active(player);
        if (known.isPresent()) {
            return known;
        }
        Optional<PlayerView> view = parts.players().byId(player).filter(PlayerView::online);
        if (view.isEmpty()) {
            return Optional.empty();
        }
        PlayerStanding standing = parts.standings().standing(player);
        SuspectKind kind = standing.bedrock() ? SuspectKind.BEDROCK : SuspectKind.JAVA;
        CollectionFacts facts = new CollectionFacts(rules.detectionEnabled(), standing.bypass(), kind,
                parts.regions().lastKnownCrystal(player));
        if (!CollectionVerdict.of(facts).collects()) {
            return Optional.empty();
        }
        return Optional.of(roster.admit(player, nick == null ? view.get().name() : nick, kind,
                parts.clock().wallMillis(ROSTER_CLOCK)));
    }

    private boolean inFight(UUID player) {
        Long last = lastVerdict.get(player);
        return last != null && parts.clock().monotonicMillis(ROSTER_CLOCK) - last < FIGHT_MEMORY_MILLIS;
    }

    private void left(UUID player) {
        roster.depart(player, parts.clock().wallMillis(ROSTER_CLOCK));
        alerts.forget(player);
        lastVerdict.remove(player);
    }

    public Optional<SuspectSnapshot> snapshot(UUID player) {
        return roster.active(player).filter(SuspectRecord::hasChecks).map(SuspectRecord::snapshot);
    }

    public Optional<Long> lastVerdictMillis(UUID player) {
        return Optional.ofNullable(lastVerdict.get(player));
    }

    public long nowMillis() {
        return parts.clock().monotonicMillis(ROSTER_CLOCK);
    }

    public String lastKind(UUID player) {
        return alerts.lastKind(player);
    }

    public int offenceLevel(UUID player) {
        return ledger.level(player);
    }

    public CrystalTexts texts() {
        return texts;
    }

    public CrystalRules rules() {
        return rules;
    }

    public PenaltyCommands penalties() {
        return new StagePenalties(rungs);
    }

    public DetectionStates states() {
        return new RosterStates(roster, ledger);
    }

    public SuspectRoster roster() {
        return roster;
    }

    public ViolationLedger ledger() {
        return ledger;
    }
}
