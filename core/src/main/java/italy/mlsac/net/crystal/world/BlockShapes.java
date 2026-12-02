// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.world;

import italy.mlsac.net.crystal.events.Codes;
import italy.mlsac.net.crystal.events.WorldView;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.RespawnAnchor;
import org.bukkit.block.data.type.Slab;

public final class BlockShapes {

    public static final double[] BOTTOM_HALF = {0, 0, 0, 1, 0.5, 1};
    public static final double[] TOP_HALF = {0, 0.5, 0, 1, 1, 1};

    private static final ConcurrentHashMap<BlockData, WorldView.BlockShape> BY_DATA = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, WorldView.BlockShape> BY_KEY = new ConcurrentHashMap<>();

    private BlockShapes() {
    }

    public static WorldView.BlockShape of(BlockData data) {
        if (data == null) {
            return null;
        }
        WorldView.BlockShape known = BY_DATA.get(data);
        if (known != null) {
            return known;
        }
        WorldView.BlockShape shape = build(data);
        if (BY_DATA.size() < 65536) {
            BY_DATA.put(data, shape);
        }
        return shape;
    }

    private static WorldView.BlockShape build(BlockData data) {
        Material m = data.getMaterial();
        if (m.isAir()) {
            return WorldView.BlockShape.AIR;
        }
        String key = key(m);
        int charges = Codes.UNKNOWN;
        if (data instanceof RespawnAnchor anchor) {
            charges = anchor.getCharges();
        }
        double[] boxes = boxes(m);
        if (data instanceof Slab slab) {
            boxes = switch (slab.getType()) {
                case BOTTOM -> BOTTOM_HALF;
                case TOP -> TOP_HALF;
                default -> WorldView.BlockShape.FULL;
            };
        }
        boolean solid = m.isSolid();
        return new WorldView.BlockShape(key, Codes.block(key, solid), charges, solid, boxes);
    }

    public static WorldView.BlockShape of(String key, boolean solidHint, int charges) {
        if (key == null || key.isEmpty() || key.equals("air") || key.equals("cave_air") || key.equals("void_air")) {
            return WorldView.BlockShape.AIR;
        }
        String memo = charges < 0 ? key : null;
        WorldView.BlockShape known = memo == null ? null : BY_KEY.get(memo);
        if (known != null) {
            return known;
        }
        Material m = Material.matchMaterial(key);
        boolean solid = m != null ? m.isSolid() : solidHint;
        double[] boxes = m != null ? boxes(m) : solid ? WorldView.BlockShape.FULL : WorldView.BlockShape.NONE;
        WorldView.BlockShape shape = new WorldView.BlockShape(key, Codes.block(key, solid), charges, solid, boxes);
        if (memo != null && BY_KEY.size() < 65536) {
            BY_KEY.put(memo, shape);
        }
        return shape;
    }

    static double[] boxes(Material m) {
        if (m.isSolid() || m == Material.COBWEB) {
            return WorldView.BlockShape.FULL;
        }
        return WorldView.BlockShape.NONE;
    }

    static String key(Material m) {
        try {
            return m.getKey().getKey();
        } catch (RuntimeException | LinkageError e) {
            return m.name().toLowerCase(Locale.ROOT);
        }
    }
}
