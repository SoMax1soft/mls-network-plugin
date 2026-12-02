// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.events;

import com.github.retrooper.packetevents.protocol.entity.type.EntityType;
import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.world.damagetype.DamageType;
import com.github.retrooper.packetevents.protocol.world.states.WrappedBlockState;
import com.github.retrooper.packetevents.protocol.world.states.type.StateType;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3i;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerAcknowledgeBlockChanges;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerAcknowledgePlayerDigging;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBlockBreakAnimation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBlockChange;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerCloseWindow;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDamageEvent;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityStatus;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityVelocity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerExplosion;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerHeldItemChange;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerMultiBlockChange;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerOpenWindow;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetCursorItem;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetPlayerInventory;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSetSlot;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnPlayer;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerUpdateHealth;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerWindowItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class StimulusDecoder {

    @FunctionalInterface
    public interface Near {

        boolean test(int x, int y, int z);
    }

    private StimulusDecoder() {
    }

    public static Outbound spawn(WrapperPlayServerSpawnEntity w) {
        Outbound o = new Outbound(Outbound.Kind.SPAWN);
        o.entityId = w.getEntityId();
        EntityType type = w.getEntityType();
        o.key = type == null ? "" : Codes.normalize(type.getName().toString());
        Vector3d at = w.getPosition();
        if (at != null) {
            o.x = at.getX();
            o.y = at.getY();
            o.z = at.getZ();
        }
        o.value = w.getData();
        return o;
    }

    public static Outbound spawnPlayer(WrapperPlayServerSpawnPlayer w) {
        Outbound o = new Outbound(Outbound.Kind.SPAWN);
        o.entityId = w.getEntityId();
        o.key = "player";
        Vector3d at = w.getPosition();
        if (at != null) {
            o.x = at.getX();
            o.y = at.getY();
            o.z = at.getZ();
        }
        return o;
    }

    public static Outbound destroy(WrapperPlayServerDestroyEntities w) {
        Outbound o = new Outbound(Outbound.Kind.DESTROY);
        int[] ids = w.getEntityIds();
        o.ids = ids == null ? new int[0] : ids.clone();
        return o;
    }

    @FunctionalInterface
    public interface Feed {

        void block(Outbound.BlockChange change);
    }

    public static Outbound block(WrapperPlayServerBlockChange w, Near near) {
        return block(w, near, null);
    }

    public static Outbound block(WrapperPlayServerBlockChange w, Near near, Feed feed) {
        Vector3i at = w.getBlockPosition();
        if (at == null) {
            return null;
        }
        boolean isNear = near.test(at.getX(), at.getY(), at.getZ());
        if (!isNear && feed == null) {
            return null;
        }
        Outbound.BlockChange change = change(at.getX(), at.getY(), at.getZ(), w.getBlockState());
        if (feed != null) {
            feed.block(change);
        }
        if (!isNear) {
            return null;
        }
        Outbound o = new Outbound(Outbound.Kind.BLOCK);
        o.blocks.add(change);
        return o;
    }

    public static Outbound multiBlock(WrapperPlayServerMultiBlockChange w, Near near, Gate gate) {
        return multiBlock(w, near, gate, null);
    }

    public static Outbound multiBlock(WrapperPlayServerMultiBlockChange w, Near near, Gate gate, Feed feed) {
        WrapperPlayServerMultiBlockChange.EncodedBlock[] encoded = w.getBlocks();
        if (encoded == null || encoded.length == 0) {
            return null;
        }
        ClientVersion version = gate.serverOrLatest();
        Outbound o = null;
        for (WrapperPlayServerMultiBlockChange.EncodedBlock block : encoded) {
            boolean isNear = near.test(block.getX(), block.getY(), block.getZ());
            if (!isNear && feed == null) {
                continue;
            }
            Outbound.BlockChange change = change(block.getX(), block.getY(), block.getZ(),
                    block.getBlockState(version));
            if (feed != null) {
                feed.block(change);
            }
            if (!isNear) {
                continue;
            }
            if (o == null) {
                o = new Outbound(Outbound.Kind.BLOCK);
            }
            o.blocks.add(change);
        }
        return o;
    }

    public static Outbound.BlockChange change(int x, int y, int z, WrappedBlockState state) {
        StateType type = state == null ? null : state.getType();
        if (type == null) {
            return change(x, y, z, "", false, Codes.UNKNOWN);
        }
        String key = type.isAir() ? "air" : Codes.normalize(type.getName());
        int charges = Codes.UNKNOWN;
        if ("respawn_anchor".equals(key)) {
            try {
                charges = state.getCharges();
            } catch (RuntimeException ignored) {
                charges = Codes.UNKNOWN;
            }
        }
        return change(x, y, z, key, type.isSolid() || type.isBlocking(), charges);
    }

    public static Outbound.BlockChange change(int x, int y, int z, String key, boolean solid, int charges) {
        return new Outbound.BlockChange(x, y, z, key == null ? "" : key, solid, charges);
    }

    public static Outbound explosion(WrapperPlayServerExplosion w, Gate gate) {
        Outbound o = new Outbound(Outbound.Kind.EXPLOSION);
        Vector3d at = w.getPosition();
        if (at != null) {
            o.x = at.getX();
            o.y = at.getY();
            o.z = at.getZ();
        }
        boolean strength = !gate.serverHas(ClientVersion.V_1_21_2) || gate.serverHas(ClientVersion.V_1_21_9);
        o.power = strength ? w.getStrength() : Float.NaN;
        Vector3d knock = w.getKnockback();
        if (knock != null) {
            o.vx = knock.getX();
            o.vy = knock.getY();
            o.vz = knock.getZ();
        }
        try {
            o.value = strength ? w.getBlockCount() : Codes.UNKNOWN;
        } catch (RuntimeException e) {
            o.value = Codes.UNKNOWN;
        }
        return o;
    }

    public static Outbound status(WrapperPlayServerEntityStatus w) {
        Outbound o = new Outbound(Outbound.Kind.STATUS);
        o.entityId = w.getEntityId();
        o.value = w.getStatus();
        return o;
    }

    public static Outbound health(WrapperPlayServerUpdateHealth w) {
        Outbound o = new Outbound(Outbound.Kind.HEALTH);
        o.health = w.getHealth();
        o.food = w.getFood();
        o.saturation = w.getFoodSaturation();
        return o;
    }

    public static Outbound velocity(WrapperPlayServerEntityVelocity w) {
        Outbound o = new Outbound(Outbound.Kind.VELOCITY);
        o.entityId = w.getEntityId();
        Vector3d v = w.getVelocity();
        if (v != null) {
            o.vx = v.getX();
            o.vy = v.getY();
            o.vz = v.getZ();
        }
        return o;
    }

    public static Outbound damage(WrapperPlayServerDamageEvent w) {
        Outbound o = new Outbound(Outbound.Kind.DAMAGE);
        o.entityId = w.getEntityId();
        DamageType type = w.getSourceType();
        try {
            o.key = type == null ? "" : Codes.normalize(type.getName().toString());
        } catch (RuntimeException e) {
            o.key = "";
        }
        o.value = w.getSourceCauseId() - 1;
        o.value2 = w.getSourceDirectId() - 1;
        Vector3d at = w.getSourcePosition();
        if (at != null) {
            o.x = at.getX();
            o.y = at.getY();
            o.z = at.getZ();
        }
        return o;
    }

    public static Outbound setSlot(WrapperPlayServerSetSlot w, Gate gate) {
        ItemStack item = w.getItem();
        return setSlot(w.getWindowId(), gate.serverHas(ClientVersion.V_1_17_1) ? w.getStateId() : Codes.UNKNOWN,
                w.getSlot(), ActionDecoder.key(item), ActionDecoder.count(item));
    }

    public static Outbound setSlot(int window, int stateId, int slot, String key, int count) {
        Outbound o = new Outbound(Outbound.Kind.SLOT);
        o.window = window;
        o.stateId = stateId;
        o.slot = slot;
        o.key = key;
        o.count = count;
        return o;
    }

    public static Outbound playerInventory(WrapperPlayServerSetPlayerInventory w) {
        ItemStack item = w.getStack();
        return playerInventory(w.getSlot(), ActionDecoder.key(item), ActionDecoder.count(item));
    }

    public static Outbound playerInventory(int inventoryIndex, String key, int count) {
        Outbound o = new Outbound(Outbound.Kind.SLOT);
        o.window = 0;
        o.value = inventoryIndex;
        o.slot = InventoryMirror.fromInventoryIndex(inventoryIndex);
        o.key = key;
        o.count = count;
        o.value2 = 1;
        return o;
    }

    public static Outbound windowItems(WrapperPlayServerWindowItems w, Gate gate) {
        List<Outbound.Item> items = new ArrayList<>();
        List<ItemStack> stacks = w.getItems();
        if (stacks != null) {
            for (int i = 0; i < stacks.size(); i++) {
                ItemStack item = stacks.get(i);
                items.add(new Outbound.Item(i, ActionDecoder.key(item), ActionDecoder.count(item)));
            }
        }
        Optional<ItemStack> carried = w.getCarriedItem();
        ItemStack c = carried == null ? null : carried.orElse(null);
        return windowItems(w.getWindowId(), gate.serverHas(ClientVersion.V_1_17_1) ? w.getStateId()
                : Codes.UNKNOWN, items, c == null ? null : ActionDecoder.key(c), c == null ? Codes.UNKNOWN
                : ActionDecoder.count(c));
    }

    public static Outbound windowItems(int window, int stateId, List<Outbound.Item> items, String carriedKey,
            int carriedCount) {
        Outbound o = new Outbound(Outbound.Kind.WINDOW_ITEMS);
        o.window = window;
        o.stateId = stateId;
        if (items != null) {
            o.items.addAll(items);
        }
        o.count = o.items.size();
        o.key = carriedKey;
        o.value = carriedCount;
        return o;
    }

    public static Outbound cursor(WrapperPlayServerSetCursorItem w) {
        ItemStack item = w.getStack();
        return cursor(ActionDecoder.key(item), ActionDecoder.count(item));
    }

    public static Outbound cursor(String key, int count) {
        Outbound o = new Outbound(Outbound.Kind.CURSOR);
        o.key = key;
        o.count = count;
        return o;
    }

    public static Outbound heldSlot(WrapperPlayServerHeldItemChange w) {
        Outbound o = new Outbound(Outbound.Kind.HELD_SLOT);
        o.slot = w.getSlot();
        return o;
    }

    public static Outbound openWindow(WrapperPlayServerOpenWindow w, Gate gate) {
        Outbound o = new Outbound(Outbound.Kind.OPEN_WINDOW);
        o.window = w.getContainerId();
        if (gate.serverHas(ClientVersion.V_1_14)) {
            o.value = w.getType();
        } else {
            String legacy = w.getLegacyType();
            o.key = legacy == null ? "" : Codes.normalize(legacy);
        }
        return o;
    }

    public static Outbound closeWindow(WrapperPlayServerCloseWindow w) {
        Outbound o = new Outbound(Outbound.Kind.CLOSE_WINDOW);
        o.window = w.getWindowId();
        return o;
    }

    public static Outbound ack(WrapperPlayServerAcknowledgeBlockChanges w) {
        Outbound o = new Outbound(Outbound.Kind.ACK);
        o.value = w.getSequence();
        return o;
    }

    public static Outbound digAck(WrapperPlayServerAcknowledgePlayerDigging w) {
        Outbound o = new Outbound(Outbound.Kind.ACK);
        Vector3i at = w.getBlockPosition();
        if (at != null) {
            o.x = at.getX();
            o.y = at.getY();
            o.z = at.getZ();
        }
        o.key = w.getAction() == null ? "" : w.getAction().name().toLowerCase(Locale.ROOT);
        o.value2 = w.isSuccessful() ? 1 : 0;
        return o;
    }

    public static Outbound breakProgress(WrapperPlayServerBlockBreakAnimation w, Near near) {
        Vector3i at = w.getBlockPosition();
        if (at == null || !near.test(at.getX(), at.getY(), at.getZ())) {
            return null;
        }
        Outbound o = new Outbound(Outbound.Kind.BREAK_PROGRESS);
        o.entityId = w.getEntityId();
        o.x = at.getX();
        o.y = at.getY();
        o.z = at.getZ();
        int stage = w.getDestroyStage();
        o.value = stage >= 0 && stage <= 9 ? stage : Codes.UNKNOWN;
        return o;
    }
}
