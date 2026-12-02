// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.events;

import com.github.retrooper.packetevents.protocol.item.ItemStack;
import com.github.retrooper.packetevents.protocol.player.ClientVersion;
import com.github.retrooper.packetevents.protocol.player.InteractionHand;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3f;
import com.github.retrooper.packetevents.util.Vector3i;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientAnimation;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientAttack;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientClickWindow;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientCloseWindow;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientEntityAction;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientHeldItemChange;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientInteractEntity;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPickItem;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPickItemFromBlock;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPickItemFromEntity;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerBlockPlacement;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerDigging;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientPlayerInput;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientTeleportConfirm;
import com.github.retrooper.packetevents.wrapper.play.client.WrapperPlayClientUseItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

public final class ActionDecoder {

    public static final int MAX_CHANGED_SLOTS = 16;

    private ActionDecoder() {
    }

    public static Action place(WrapperPlayClientPlayerBlockPlacement w, Gate gate) {
        Action a = new Action(Action.Kind.PLACE);
        a.hand = gate.has(ClientVersion.V_1_9) ? hand(w.getHand()) : -1;
        Vector3i at = w.getBlockPosition();
        if (at != null) {
            a.x = at.getX();
            a.y = at.getY();
            a.z = at.getZ();
        }
        a.face = face(w.getFaceId());
        Vector3f cursor = w.getCursorPosition();
        if (cursor != null) {
            a.cursorX = cursor.getX();
            a.cursorY = cursor.getY();
            a.cursorZ = cursor.getZ();
        }
        a.insideBlock = gate.has(ClientVersion.V_1_14) ? flag(w.getInsideBlock()) : -1;
        a.borderHit = gate.has(ClientVersion.V_1_21_2) ? flag(w.getWorldBorderHit()) : -1;
        a.sequence = gate.has(ClientVersion.V_1_19) ? w.getSequence() : -1;
        return a;
    }

    public static Action useItem(WrapperPlayClientUseItem w, Gate gate) {
        Action a = new Action(Action.Kind.USE_ITEM);
        a.hand = hand(w.getHand());
        a.sequence = gate.has(ClientVersion.V_1_19) ? w.getSequence() : -1;
        if (gate.has(ClientVersion.V_1_21)) {
            a.useYaw = w.getYaw();
            a.usePitch = w.getPitch();
        }
        return a;
    }

    public static Action dig(WrapperPlayClientPlayerDigging w, Gate gate) {
        Action a = new Action(Action.Kind.DIG);
        a.action = name(w.getAction());
        Vector3i at = w.getBlockPosition();
        if (at != null) {
            a.x = at.getX();
            a.y = at.getY();
            a.z = at.getZ();
        }
        a.face = face(w.getBlockFaceId());
        a.sequence = gate.has(ClientVersion.V_1_19) ? w.getSequence() : -1;
        return a;
    }

    public static Action interact(WrapperPlayClientInteractEntity w, Gate gate) {
        Action a = new Action(Action.Kind.INTERACT);
        a.entityId = w.getEntityId();
        WrapperPlayClientInteractEntity.InteractAction action = w.getAction();
        a.action = name(action);
        boolean attack = action == WrapperPlayClientInteractEntity.InteractAction.ATTACK;
        a.hand = attack || !gate.has(ClientVersion.V_1_9) ? -1 : hand(w.getHand());
        if (action == WrapperPlayClientInteractEntity.InteractAction.INTERACT_AT) {
            Vector3d at = w.getLocation();
            if (at != null) {
                a.hitX = at.getX();
                a.hitY = at.getY();
                a.hitZ = at.getZ();
            }
        }
        a.sneaking = gate.has(ClientVersion.V_1_16) ? flag(w.isSneaking()) : -1;
        return a;
    }

    public static Action attack(WrapperPlayClientAttack w) {
        Action a = new Action(Action.Kind.INTERACT);
        a.entityId = w.getEntityId();
        a.action = "attack";
        a.hand = -1;
        a.sneaking = -1;
        return a;
    }

    public static Action swing(WrapperPlayClientAnimation w) {
        Action a = new Action(Action.Kind.SWING);
        a.hand = hand(w.getHand());
        return a;
    }

    public static Action heldSlot(WrapperPlayClientHeldItemChange w) {
        Action a = new Action(Action.Kind.HELD_SLOT);
        a.slot = w.getSlot();
        return a;
    }

    public static Action windowClick(WrapperPlayClientClickWindow w, Gate gate) {
        List<Action.SlotItem> changed = new ArrayList<>();
        int changedCount = -1;
        if (gate.has(ClientVersion.V_1_17)) {
            Optional<Map<Integer, ItemStack>> slots = w.getSlots();
            if (slots != null && slots.isPresent()) {
                Map<Integer, ItemStack> sorted = new TreeMap<>(slots.get());
                changedCount = sorted.size();
                for (Map.Entry<Integer, ItemStack> entry : sorted.entrySet()) {
                    ItemStack stack = entry.getValue();
                    changed.add(new Action.SlotItem(entry.getKey(), key(stack), count(stack)));
                }
            }
        }
        ItemStack carried = w.getCarriedItemStack();
        return windowClick(w.getWindowId(), gate.has(ClientVersion.V_1_17_1) ? orMinus(w.getStateId()) : -1,
                w.getSlot(), w.getButton(), name(w.getWindowClickType()), changedCount, changed, key(carried),
                count(carried));
    }

    public static Action windowClick(int window, int stateId, int slot, int button, String mode, int changedCount,
                                     List<Action.SlotItem> changed, String carried, int carriedCount) {
        Action a = new Action(Action.Kind.WINDOW_CLICK);
        a.window = window;
        a.stateId = stateId;
        a.slot = slot;
        a.button = button;
        a.mode = mode;
        a.changedCount = changedCount;
        if (changed != null) {
            List<Action.SlotItem> sorted = new ArrayList<>(changed);
            sorted.sort((l, r) -> Integer.compare(l.slot(), r.slot()));
            for (Action.SlotItem item : sorted) {
                if (a.changed.size() >= MAX_CHANGED_SLOTS) {
                    break;
                }
                a.changed.add(item);
            }
        }
        a.carried = carried;
        a.carriedCount = carriedCount;
        return a;
    }

    public static Action closeWindow(WrapperPlayClientCloseWindow w) {
        Action a = new Action(Action.Kind.CLOSE_WINDOW);
        a.window = w.getWindowId();
        return a;
    }

    public static Action pickSlot(WrapperPlayClientPickItem w) {
        Action a = new Action(Action.Kind.PICK_ITEM);
        a.action = "slot";
        a.value = w.getSlot();
        return a;
    }

    public static Action pickBlock(WrapperPlayClientPickItemFromBlock w) {
        Action a = new Action(Action.Kind.PICK_ITEM);
        a.action = "block";
        Vector3i at = w.getBlockPos();
        if (at != null) {
            a.x = at.getX();
            a.y = at.getY();
            a.z = at.getZ();
        }
        return a;
    }

    public static Action pickEntity(WrapperPlayClientPickItemFromEntity w) {
        Action a = new Action(Action.Kind.PICK_ITEM);
        a.action = "entity";
        a.entityId = w.getEntityId();
        return a;
    }

    public static Action entityAction(WrapperPlayClientEntityAction w) {
        Action a = new Action(Action.Kind.ENTITY_ACTION);
        a.action = name(w.getAction());
        a.value = w.getJumpBoost();
        return a;
    }

    public static Action input(WrapperPlayClientPlayerInput w) {
        Action a = new Action(Action.Kind.INPUT);
        a.inputFlags = (w.isForward() ? 1 : 0)
                | (w.isBackward() ? 2 : 0)
                | (w.isLeft() ? 4 : 0)
                | (w.isRight() ? 8 : 0)
                | (w.isJump() ? 16 : 0)
                | (w.isShift() ? 32 : 0)
                | (w.isSprint() ? 64 : 0);
        return a;
    }

    public static Action teleportConfirm(WrapperPlayClientTeleportConfirm w) {
        Action a = new Action(Action.Kind.TELEPORT_CONFIRM);
        a.value = w.getTeleportId();
        return a;
    }

    static int hand(InteractionHand hand) {
        if (hand == null) {
            return -1;
        }
        return hand == InteractionHand.OFF_HAND ? Codes.HAND_OFF : Codes.HAND_MAIN;
    }

    static int face(int id) {
        return id >= 0 && id <= 5 ? id : -1;
    }

    static int flag(Optional<Boolean> value) {
        if (value == null || value.isEmpty()) {
            return -1;
        }
        return value.get() ? 1 : 0;
    }

    static int orMinus(Optional<Integer> value) {
        return value == null || value.isEmpty() ? -1 : value.get();
    }

    static String name(Enum<?> value) {
        return value == null ? "unknown" : value.name().toLowerCase(Locale.ROOT);
    }

    public static String key(ItemStack stack) {
        if (stack == null) {
            return "";
        }
        try {
            if (stack.isEmpty() || stack.getType() == null) {
                return "air";
            }
            return Codes.normalize(stack.getType().getName().toString());
        } catch (RuntimeException e) {
            return "";
        }
    }

    public static int count(ItemStack stack) {
        if (stack == null) {
            return -1;
        }
        try {
            return stack.isEmpty() ? 0 : stack.getAmount();
        } catch (RuntimeException e) {
            return -1;
        }
    }
}
