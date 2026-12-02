// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.pipeline.server;

import java.util.List;
import java.util.Optional;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;

final class PaperChargePeriod implements ChargePeriod {

    private static final List<String> KEYS_IN_LOOKUP_ORDER = List.of("attack_speed", "generic.attack_speed");

    private volatile Optional<Attribute> resolved;

    @Override
    public Float ticks(Player player) {
        return player.getCooldownPeriod();
    }

    @Override
    public Float ticks(ServerPlayerSlot slot) {
        AttributeInstance speed = slot.attackSpeed();
        if (speed != null) {
            return period(speed);
        }
        Player player = slot.player();
        float served = player.getCooldownPeriod();
        if (!slot.attackSpeedUnfit()) {
            AttributeInstance found = attribute().map(player::getAttribute).orElse(null);
            if (found != null && Float.floatToRawIntBits(period(found)) == Float.floatToRawIntBits(served)) {
                slot.attackSpeed(found);
            } else {
                slot.markAttackSpeedUnfit();
            }
        }
        return served;
    }

    private static float period(AttributeInstance speed) {
        return (float) (1.0 / speed.getValue() * 20.0);
    }

    private Optional<Attribute> attribute() {
        Optional<Attribute> known = resolved;
        if (known == null) {
            known = lookUp();
            resolved = known;
        }
        return known;
    }

    private static Optional<Attribute> lookUp() {
        try {
            for (String key : KEYS_IN_LOOKUP_ORDER) {
                Attribute found = Registry.ATTRIBUTE.get(NamespacedKey.minecraft(key));
                if (found != null) {
                    return Optional.of(found);
                }
            }
            return Optional.empty();
        } catch (RuntimeException | LinkageError unsupported) {
            return Optional.empty();
        }
    }
}
