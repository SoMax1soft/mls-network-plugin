// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.pipeline;

import italy.mlsac.net.detection.AimProfiles;
import italy.mlsac.net.module.CoreServices;
import italy.mlsac.net.module.PipelineModule;
import italy.mlsac.net.module.PipelinePorts;
import italy.mlsac.net.pipeline.engine.DataPipeline;
import italy.mlsac.net.pipeline.engine.InputTapSource;
import italy.mlsac.net.pipeline.engine.JointTapSource;
import italy.mlsac.net.pipeline.engine.PipelineInput;
import italy.mlsac.net.pipeline.environment.CountedStates;
import italy.mlsac.net.pipeline.integrity.PacketIntegrityGuard;
import italy.mlsac.net.pipeline.live.AnimatingPlayers;
import italy.mlsac.net.pipeline.live.ConfiguredRestoreLimits;
import italy.mlsac.net.pipeline.live.ConfiguredSwitches;
import italy.mlsac.net.pipeline.live.CoreTimeSources;
import italy.mlsac.net.pipeline.live.DiskFiles;
import italy.mlsac.net.pipeline.live.LifeFeed;
import italy.mlsac.net.pipeline.live.PacketFeed;
import italy.mlsac.net.pipeline.live.PipelineBodies;
import italy.mlsac.net.pipeline.live.PlayerFacts;
import italy.mlsac.net.pipeline.live.PlayerOrderedInput;
import italy.mlsac.net.pipeline.live.RestoreLogbook;
import italy.mlsac.net.pipeline.live.SenderPings;
import italy.mlsac.net.pipeline.live.ServedModelWatch;
import italy.mlsac.net.pipeline.live.ServerHooks;
import italy.mlsac.net.pipeline.live.ServerSide;
import italy.mlsac.net.pipeline.live.WindowDispatch;
import italy.mlsac.net.pipeline.restore.RestoreDesk;
import italy.mlsac.net.pipeline.server.BukkitServerSide;
import italy.mlsac.net.pipeline.workload.MeteredInput;
import italy.mlsac.net.workload.WorkloadCounters;
import java.util.Objects;

public final class PipelineAssembly implements PipelineModule {
    private final PlayerOrderedInput pipeline;
    private final PacketFeed packetFeed;
    private final PacketIntegrityGuard integrityGuard;
    private final LifeFeed lifeFeed;
    private final ServerHooks serverHooks;
    private final PipelinePorts ports;

    public PipelineAssembly(CoreServices core) {
        this(core, InputTapSource.NONE);
    }

    public PipelineAssembly(CoreServices core, InputTapSource taps) {
        this(core, new BukkitServerSide(core).ports(), taps);
    }

    public PipelineAssembly(CoreServices core, ServerSide realServer) {
        this(core, realServer, InputTapSource.NONE);
    }

    public PipelineAssembly(CoreServices core, ServerSide realServer, InputTapSource taps) {
        Objects.requireNonNull(core, "core");
        CountedStates states = new CountedStates(realServer.states());
        ServerSide server = new ServerSide(states, realServer.rays(), realServer.facts(), realServer.hooks(),
                realServer.pace());
        AnimatingPlayers animations = new AnimatingPlayers();
        PlayerFacts facts = new PlayerFacts(core.standings(), core.regions(), animations, core.packets().clients(),
                core.players(), server.facts());
        CoreTimeSources time = new CoreTimeSources(core.clock(), core.random());
        DiskFiles storage = new DiskFiles(core.storageRoot());
        ConfiguredSwitches switches = new ConfiguredSwitches(core.config(), core.backend(), core.modelSelection());
        WindowDispatch windows = new WindowDispatch(core.backend(), core.bus(), facts::name, core.log(),
                core.workload(), System::nanoTime, new ServedModelWatch(core.modelSelection(), core.modelSelection()));
        RestoreDesk restore = new RestoreDesk(new ConfiguredRestoreLimits(core.config()),
                new RestoreLogbook(core.log()));
        DataPipeline engine = new DataPipeline(new italy.mlsac.net.pipeline.engine.PipelinePorts(server.states(),
                facts, facts, server.rays(), time, time, time, storage, storage, switches, switches, windows,
                windows.legacy(), new SenderPings(() -> core.packets().sender())),
                new JointTapSource(Objects.requireNonNull(taps, "taps"), restore));
        this.pipeline = new PlayerOrderedInput(engine);
        PipelineInput metered = WorkloadCounters.METERING
                ? new MeteredInput(pipeline, core.workload(), System::nanoTime, states::lastRosterSize)
                : pipeline;
        this.packetFeed = new PacketFeed(core.packets(), metered, core.bus());
        this.integrityGuard = new PacketIntegrityGuard(core.packets(), core.bus(),
                () -> core.config().get().core().badPackets(), facts, server.pace(), System::nanoTime);
        this.lifeFeed = new LifeFeed(core.bus(), metered, animations);
        this.serverHooks = server.hooks();
        this.ports = new PipelinePorts(restore, AimProfiles.NONE, pipeline::inLegacyCombat,
                new PipelineBodies(pipeline));
    }

    @Override
    public String name() {
        return "pipeline";
    }

    @Override
    public void start() {
        serverHooks.start();
        lifeFeed.start();
        integrityGuard.start();
        packetFeed.start();
        pipeline.enabled();
    }

    @Override
    public void stop() {
        packetFeed.stop();
        integrityGuard.stop();
        lifeFeed.stop();
        serverHooks.stop();
        pipeline.disabled();
    }

    @Override
    public PipelinePorts ports() {
        return ports;
    }
}
