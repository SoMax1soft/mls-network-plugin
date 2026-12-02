// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystaldomain;

import italy.mlsac.net.alerting.SubscriberSet;
import italy.mlsac.net.command.CommandActor;
import italy.mlsac.net.command.Subcommand;
import italy.mlsac.net.command.SubcommandName;
import italy.mlsac.net.commands.Completions;
import italy.mlsac.net.text.MessageBook;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class FlareSubcommand implements Subcommand {

    static final String MONITOR_ACTION = "monitor";
    static final List<String> ACTIONS = List.of(MONITOR_ACTION);

    private final SubscriberSet monitors;
    private final MessageBook messages;

    public FlareSubcommand(SubscriberSet monitors, MessageBook messages) {
        this.monitors = monitors;
        this.messages = messages;
    }

    @Override
    public SubcommandName name() {
        return SubcommandName.FLARE;
    }

    @Override
    public void execute(CommandActor invoker, List<String> args) {
        String action = args.isEmpty() ? "" : args.get(0).toLowerCase(Locale.ROOT);
        if (action.equals(MONITOR_ACTION)) {
            toggleMonitor(invoker, invoker.actorUuid().orElseThrow());
        } else {
            invoker.send(messages.prefixed("flare-usage"));
        }
    }

    private void toggleMonitor(CommandActor invoker, UUID viewer) {
        invoker.send(messages.prefixed(monitors.toggle(viewer) ? "flare-monitor-enabled" : "flare-monitor-disabled"));
    }

    @Override
    public List<String> complete(CommandActor invoker, List<String> args) {
        if (args.size() == 1) {
            return Completions.matching(ACTIONS, args.get(0));
        }
        return List.of();
    }
}
