// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.features.server.animation;

import italy.mlsac.net.banimation.FreezeSpec;
import italy.mlsac.net.features.server.catalog.PotionKinds;
import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;

public final class VictimFreeze {

    // Jump Boost 128 stopped jumping only while the amplifier went to clients as a byte (it arrived as -128). Since
    // 1.20.5 it is a VarInt, the client gets +128 and a frozen player could launch himself into the air. Where the
    // jump_strength attribute exists (1.20.5+) a -100% modifier takes the jump away instead; older servers keep the
    // old effect, which still works there.
    static final UUID NO_JUMP_ID = UUID.fromString("5d1f3c2e-8a47-4b0e-9c51-6d4c0e2a91b3");
    static final String NO_JUMP_NAME = "mlsac_animation_no_jump";

    private static final Optional<Attribute> JUMP_STRENGTH = jumpStrength();
    private static final Optional<Method> ADD_TRANSIENT = addTransient();

    private final PotionKinds potions;

    public VictimFreeze(PotionKinds potions) {
        this.potions = potions;
    }

    public void apply(Player player, FreezeSpec freeze) {
        give(player, PotionKinds.SLOWNESS, freeze.slowTicks(), freeze.slownessAmplifier());
        if (!takeJump(player)) {
            give(player, PotionKinds.JUMP_BOOST, freeze.slowTicks(), freeze.jumpAmplifier());
        }
        give(player, PotionKinds.LEVITATION, freeze.levitationTicks(), freeze.levitationAmplifier());
        GameMode mode = player.getGameMode();
        if (mode != GameMode.CREATIVE && mode != GameMode.SPECTATOR) {
            player.setFlying(false);
            player.setAllowFlight(false);
        }
    }

    public PotionKinds potions() {
        return potions;
    }

    public void hide(Player player, int ticks) {
        give(player, PotionKinds.INVISIBILITY, ticks, 0);
    }

    public void lift(Player player) {
        potions.find(PotionKinds.SLOWNESS).ifPresent(player::removePotionEffect);
        potions.find(PotionKinds.JUMP_BOOST).ifPresent(player::removePotionEffect);
        giveJumpBack(player);
    }

    /** Removes a leftover no-jump modifier, e.g. after a crash in the middle of an animation on a server without transient modifiers. */
    public void giveJumpBack(Player player) {
        jumpInstance(player).ifPresent(instance -> {
            for (AttributeModifier modifier : instance.getModifiers()) {
                if (NO_JUMP_NAME.equals(modifier.getName()) || NO_JUMP_ID.equals(modifier.getUniqueId())) {
                    instance.removeModifier(modifier);
                }
            }
        });
    }

    private boolean takeJump(Player player) {
        Optional<AttributeInstance> instance = jumpInstance(player);
        if (instance.isEmpty()) {
            return false;
        }
        try {
            giveJumpBack(player);
            @SuppressWarnings("deprecation")
            AttributeModifier noJump = new AttributeModifier(NO_JUMP_ID, NO_JUMP_NAME, -1.0,
                    AttributeModifier.Operation.MULTIPLY_SCALAR_1);
            if (ADD_TRANSIENT.isPresent()) {
                ADD_TRANSIENT.get().invoke(instance.get(), noJump);
            } else {
                instance.get().addModifier(noJump);
            }
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failed) {
            return false;
        }
    }

    private static Optional<AttributeInstance> jumpInstance(Player player) {
        try {
            return JUMP_STRENGTH.map(player::getAttribute);
        } catch (RuntimeException | LinkageError unavailable) {
            return Optional.empty();
        }
    }

    private static Optional<Attribute> jumpStrength() {
        for (String key : new String[] {"jump_strength", "generic.jump_strength"}) {
            try {
                Attribute attribute = Registry.ATTRIBUTE.get(NamespacedKey.minecraft(key));
                if (attribute != null) {
                    return Optional.of(attribute);
                }
            } catch (RuntimeException | LinkageError ignored) {
            }
        }
        return Optional.empty();
    }

    // Paper's transient modifiers are not saved with the player, so a crash mid-animation cannot keep him jumpless.
    private static Optional<Method> addTransient() {
        try {
            return Optional.of(AttributeInstance.class.getMethod("addTransientModifier", AttributeModifier.class));
        } catch (NoSuchMethodException | RuntimeException | LinkageError missing) {
            return Optional.empty();
        }
    }

    private void give(Player player, String kind, int ticks, int amplifier) {
        if (ticks <= 0) {
            return;
        }
        potions.find(kind).ifPresent(type -> player.addPotionEffect(
                new PotionEffect(type, ticks, amplifier, false, false)));
    }
}
