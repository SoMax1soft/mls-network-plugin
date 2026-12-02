// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.events;

import italy.mlsac.net.crystal.tables.TableRegistry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class EventTable {

    public static final String VERSION = "flare-events-3";
    public static final String LABEL_COLUMN = "is_cheating";
    public static final List<String> PREFIX = List.of(
        "seq", "segment_id", "elapsed_ns", "server_tick", "client_tick", "moves", "phase_ns", "sent_txn", "ack_txn"
    );
    public static final EventTable ACTIONS = new EventTable(
        "actions",
        List.of(
            "kind",
            "cancelled",
            "hand",
            "x",
            "y",
            "z",
            "face",
            "cursor_x",
            "cursor_y",
            "cursor_z",
            "inside_block",
            "border_hit",
            "sequence",
            "action",
            "entity_id",
            "entity_class",
            "entity_state",
            "entity_age_ns",
            "entity_age_ticks",
            "entity_x",
            "entity_y",
            "entity_z",
            "hit_x",
            "hit_y",
            "hit_z",
            "sneaking",
            "slot",
            "prev_slot",
            "button",
            "mode",
            "window",
            "state_id",
            "changed_count",
            "changed",
            "carried_class",
            "carried",
            "input_flags",
            "value",
            "use_yaw",
            "use_pitch",
            "item_class",
            "item",
            "main_class",
            "off_class",
            "held_slot",
            "combat"
        )
    );
    public static final EventTable STIMULI = new EventTable(
        "stimuli",
        List.of(
            "kind",
            "write_ns",
            "probe_txn",
            "probe_id",
            "probe_extra",
            "probe_write_ns",
            "pong_ns",
            "pong_client_tick",
            "pong_moves",
            "pong_exact",
            "entity_id",
            "entity_class",
            "self",
            "x",
            "y",
            "z",
            "block_old",
            "block_new",
            "charges",
            "key",
            "power",
            "vx",
            "vy",
            "vz",
            "value",
            "value2",
            "slot",
            "window",
            "state_id",
            "item_class",
            "count",
            "health",
            "food",
            "saturation"
        )
    );
    public static final EventTable SERVER = new EventTable(
        "server",
        List.of(
            "kind",
            "cancelled",
            "entity_id",
            "entity_type",
            "entity_self",
            "other_id",
            "other_type",
            "other_self",
            "cause",
            "amount",
            "final_amount",
            "health",
            "absorption",
            "x",
            "y",
            "z",
            "key",
            "value",
            "hand",
            "item_class",
            "item",
            "slot"
        )
    );
    public static final EventTable CONTEXT = new EventTable("context", contextColumns());
    public static final EventTable PINGS = new EventTable(
        "pings", List.of("txn", "ping_id", "reason", "written_ns", "pong_ns", "rtt_ns", "pong_client_tick", "pong_moves", "answered")
    );
    public static final EventTable PLAYERS = new EventTable(
        "players",
        List.of(
            "entity_id",
            "self",
            "x",
            "y",
            "z",
            "width",
            "height",
            "eye_height",
            "sneaking",
            "sprinting",
            "riding",
            "game_mode",
            "alive",
            "dist",
            "seen_valid",
            "seen_x",
            "seen_y",
            "seen_z",
            "health",
            "absorption"
        )
    );
    public static final EventTable MARKERS = new EventTable("markers", List.of("source", "text", "operator"));
    public static final EventTable MOVES = new EventTable(
        "moves", List.of("kind", "has_rot", "has_pos", "yaw", "pitch", "x", "y", "z", "on_ground", "cancelled")
    );
    public static final EventTable PONGS = new EventTable("pongs", List.of("txn", "ping_id", "closed"));
    public static final List<EventTable> ALL = List.of(ACTIONS, STIMULI, SERVER, CONTEXT, PINGS, PLAYERS, MARKERS, MOVES, PONGS);

    private final String name;
    private final List<String> columns;
    private final Map<String, Integer> index = new HashMap<>();

    private EventTable(String name, List<String> own) {
        this.name = name;
        List<String> all = new ArrayList<>(PREFIX.size() + own.size());
        all.addAll(PREFIX);
        all.addAll(own);
        this.columns = List.copyOf(all);
        for (int i = 0; i < columns.size(); i++) {
            if (index.put(columns.get(i), i) != null) {
                throw new IllegalArgumentException("duplicate column " + columns.get(i) + " in " + name);
            }
        }
    }

    private static List<String> contextColumns() {
        List<String> c = new ArrayList<>(
            List.of(
                "ref_seq",
                "ref_kind",
                "ref_elapsed_ns",
                "world_valid",
                "eye_x",
                "eye_y",
                "eye_z",
                "eye_height",
                "reach_block",
                "reach_entity",
                "yaw_prev",
                "pitch_prev",
                "yaw_pre",
                "pitch_pre",
                "yaw_post",
                "pitch_post",
                "post_source",
                "target_x",
                "target_y",
                "target_z",
                "target_dist",
                "face_visible",
                "wall_blocks",
                "through_wall",
                "block_class",
                "block_charges",
                "block_key",
                "fill_class"
            )
        );
        for (String ray : new String[]{"prev", "pre", "post"}) {
            c.add(ray + "_hit");
            c.add(ray + "_block_x");
            c.add(ray + "_block_y");
            c.add(ray + "_block_z");
            c.add(ray + "_block_face");
            c.add(ray + "_block_dist");
            c.add(ray + "_box_dist");
        }

        c.addAll(List.of("server_slot", "server_main_class", "server_main_item", "server_off_class", "server_off_item", "enemies"));

        for (String e : new String[]{"e1", "e2"}) {
            for (String f : new String[]{"id", "dx", "dy", "dz", "dist", "box_dist", "width", "height", "seen_dx", "seen_dy", "seen_dz"}) {
                c.add(e + "_" + f);
            }
        }
        return c;
    }

    public String name() {
        return name;
    }

    public List<String> columns() {
        return columns;
    }

    public List<String> labelled() {
        List<String> out = new ArrayList<>(columns.size() + 1);
        out.add(LABEL_COLUMN);
        out.addAll(columns);
        return out;
    }

    int index(String column) {
        Integer i = index.get(column);
        if (i == null) {
            throw new IllegalArgumentException("unknown column " + column + " in " + name);
        }
        return i;
    }

    public boolean has(String column) {
        return index.containsKey(column);
    }

    public EventRow row() {
        return new EventRow(this);
    }

    public EventRow parse(Map<String, String> cells) {
        EventRow row = new EventRow(this);
        for (Map.Entry<String, String> cell : cells.entrySet()) {
            Integer i = index.get(cell.getKey());
            if (i != null && cell.getValue() != null && !cell.getValue().isEmpty()) {
                row.set(cell.getKey(), cell.getValue());
            }
        }
        return row;
    }

    public static EventTable byName(String name) {
        for (EventTable table : ALL) {
            if (table.name.equals(name)) {
                return table;
            }
        }
        return null;
    }

    public static void registerAll(TableRegistry registry) {
        for (EventTable table : ALL) {
            registry.register(table.name, table.labelled());
        }
    }

    public static Map<String, Object> describeColumns() {
        Map<String, Object> out = new LinkedHashMap<>();

        for (EventTable table : ALL) {
            out.put(table.name, table.labelled());
        }
        return out;
    }
}
