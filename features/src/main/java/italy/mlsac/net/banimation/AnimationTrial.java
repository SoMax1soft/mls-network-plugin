// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.banimation;

import italy.mlsac.net.command.CommandActor;
import italy.mlsac.net.commands.Completions;
import italy.mlsac.net.commands.PlayerLookup;
import italy.mlsac.net.commands.Target;
import italy.mlsac.net.text.MessageBook;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * {@code /mlsac animation test <animation> [player]}: plays a ban animation for staff to look at. No punishment
 * command runs (not at the punish tick, not when the player leaves) and the player's items are never taken.
 * With a trailing {@code kick} the player is kicked where the punishment would run, e.g. for filming.
 */
final class AnimationTrial implements AnimationVerb {

    static final String KICK = "kick";
    static final String KICK_REASON = "MLSAC";

    private final AnimationLibrary library;
    private final AnimationDirector director;
    private final PlayerLookup players;
    private final MessageBook messages;

    AnimationTrial(AnimationLibrary library, AnimationDirector director, PlayerLookup players, MessageBook messages) {
        this.library = library;
        this.director = director;
        this.players = players;
        this.messages = messages;
    }

    @Override
    public void run(CommandActor invoker, List<String> rest) {
        if (rest.isEmpty()) {
            invoker.send(messages.prefixedLiteral("&7Usage: &f/mlsac animation test <animation> [player] [kick]"));
            return;
        }
        boolean kick = rest.size() > 1 && KICK.equalsIgnoreCase(rest.get(rest.size() - 1));
        if (kick) {
            rest = rest.subList(0, rest.size() - 1);
        }
        Optional<AnimationScript> found = library.find(rest.get(0));
        if (found.isEmpty()) {
            invoker.send(messages.prefixedLiteral("&cNo animation is called &f" + rest.get(0)
                    + "&c, see &f/mlsac animation list"));
            return;
        }
        Optional<Target> target = rest.size() > 1 ? players.byNamePrefix(rest.get(1))
                : invoker.actorUuid().map(id -> new Target(id, invoker.name()));
        if (target.isEmpty()) {
            invoker.send(messages.prefixedLiteral(rest.size() > 1 ? "&cPlayer &f" + rest.get(1) + " &cis not online"
                    : "&7From the console name a player: &f/mlsac animation test <animation> <player>"));
            return;
        }
        AnimationScript script = harmless(found.get());
        UUID id = target.get().id();
        String command = kick ? "kick " + target.get().name() + " " + KICK_REASON : "";
        AnimationLaunch launch = director.start(id, script, command);
        invoker.send(messages.prefixedLiteral(switch (launch) {
            case STARTED -> "&aPlaying &f" + script.name() + " &aon &f" + target.get().name()
                    + (kick ? " &7(test, kicked at the hit)" : " &7(test, nobody is punished)");
            case ALREADY_ANIMATING -> "&e" + target.get().name() + " &eis already in an animation";
            default -> "&c" + target.get().name() + " &cis not online";
        }));
    }

    @Override
    public List<String> suggest(CommandActor invoker, List<String> rest) {
        if (rest.size() <= 1) {
            return Completions.matching(library.names(), Completions.last(rest));
        }
        if (rest.size() == 2) {
            List<String> options = new java.util.ArrayList<>(players.onlineNames());
            options.add(KICK);
            return Completions.matching(options, rest.get(1));
        }
        return rest.size() == 3 ? Completions.matching(List.of(KICK), rest.get(2)) : List.of();
    }

    private static AnimationScript harmless(AnimationScript script) {
        return new AnimationScript(script.name(), script.lengthTicks(), script.holdVictimStill(),
                script.lightningAtEnd(), false, script.dropEveryTicks(), script.levitationAmplifier(),
                script.levitates(), script.movement(), script.actor(), script.playsInstead(), script.punishAtTick(),
                script.stages());
    }
}
