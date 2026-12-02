// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.windows;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public record WindowConfig(boolean enabled, Mode mode, double enemyRadius, long combatMemoryNs, int queueCapacity,
        int historyCapacity, int cycleCapacity, int maxPending, boolean tailWindows, long spawnMatchNs,
        Cycles crystal, Cycles anchor, Sample totem, Sample web, double webRadius, Surround surround,
        long webMergeNs) {
    public static final String VERSION = "flare-windows-3";
    public static final long SECOND = 1_000_000_000L;

    public enum Mode {
        RECORD("record"), LIVE("live");

        private final String code;

        Mode(String code) {
            this.code = code;
        }

        public String code() {
            return code;
        }

        public static Mode parse(String text) {
            if (text != null && text.trim().toLowerCase(Locale.ROOT).equals("live")) {
                return LIVE;
            }
            return RECORD;
        }
    }

    public record Cycles(long idleNs, int cycles, long capNs, int step, long memoryNs, int recordCycles,
            long recordCapNs, long recordMemoryNs) {
        public Cycles {
            idleNs = Math.max(SECOND / 20, Math.min(600 * SECOND, idleNs));
            cycles = Math.max(1, Math.min(4096, cycles));
            capNs = Math.max(SECOND / 20, Math.min(600 * SECOND, capNs));
            step = Math.max(1, Math.min(4096, step));
            memoryNs = Math.max(0, Math.min(3600 * SECOND, memoryNs));
            recordCycles = Math.max(cycles, Math.min(8192, recordCycles));
            recordCapNs = Math.max(capNs, Math.min(1200 * SECOND, recordCapNs));
            recordMemoryNs = Math.max(memoryNs, Math.min(7200 * SECOND, recordMemoryNs));
        }

        public int storedCycles(Mode mode) {
            return mode == Mode.RECORD ? recordCycles : cycles;
        }

        public long storedCapNs(Mode mode) {
            return mode == Mode.RECORD ? recordCapNs : capNs;
        }

        public long storedMemoryNs(Mode mode) {
            return mode == Mode.RECORD ? recordMemoryNs : memoryNs;
        }

        Map<String, Object> describe() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("idle_seconds", seconds(idleNs));
            m.put("cycles", cycles);
            m.put("cap_seconds", seconds(capNs));
            m.put("step_cycles", step);
            m.put("memory_seconds", seconds(memoryNs));
            m.put("record_cycles", recordCycles);
            m.put("record_cap_seconds", seconds(recordCapNs));
            m.put("record_memory_seconds", seconds(recordMemoryNs));
            return m;
        }
    }

    public record Sample(long preNs, long postNs, long recordPreNs, long recordPostNs) {
        public Sample {
            preNs = Math.max(0, Math.min(60 * SECOND, preNs));
            postNs = Math.max(0, Math.min(60 * SECOND, postNs));
            recordPreNs = Math.max(preNs, Math.min(120 * SECOND, recordPreNs));
            recordPostNs = Math.max(postNs, Math.min(120 * SECOND, recordPostNs));
        }

        public long storedPreNs(Mode mode) {
            return mode == Mode.RECORD ? recordPreNs : preNs;
        }

        public long storedPostNs(Mode mode) {
            return mode == Mode.RECORD ? recordPostNs : postNs;
        }

        Map<String, Object> describe() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("pre_seconds", seconds(preNs));
            m.put("post_seconds", seconds(postNs));
            m.put("record_pre_seconds", seconds(recordPreNs));
            m.put("record_post_seconds", seconds(recordPostNs));
            return m;
        }
    }

    public record Surround(long idleNs, long maxNs, long recordPadNs, boolean includeBelow, Set<String> blocks,
            int minBlocks, long minGapNs) {
        public static final List<String> DEFAULT_BLOCKS = List.of("obsidian", "crying_obsidian", "ender_chest",
                "netherite_block", "ancient_debris", "enchanting_table", "anvil", "chipped_anvil",
                "damaged_anvil", "lodestone", "reinforced_deepslate");

        public Surround {
            idleNs = Math.max(SECOND / 20, Math.min(60 * SECOND, idleNs));
            maxNs = Math.max(idleNs, Math.min(600 * SECOND, maxNs));
            recordPadNs = Math.max(0, Math.min(60 * SECOND, recordPadNs));
            Set<String> clean = new TreeSet<>();
            for (String b : blocks == null ? DEFAULT_BLOCKS : blocks) {
                if (b != null && !b.isBlank()) {
                    String k = b.trim().toLowerCase(Locale.ROOT);
                    int colon = k.indexOf(':');
                    clean.add(colon >= 0 ? k.substring(colon + 1) : k);
                }
            }
            blocks = Set.copyOf(clean);
            minBlocks = Math.max(1, Math.min(64, minBlocks));
            minGapNs = Math.max(SECOND / 20, Math.min(60 * SECOND, minGapNs));
        }

        public Surround(long idleNs, long maxNs, long recordPadNs, boolean includeBelow, Set<String> blocks) {
            this(idleNs, maxNs, recordPadNs, includeBelow, blocks, 2, SECOND);
        }

        public long storedPadNs(Mode mode) {
            return mode == Mode.RECORD ? recordPadNs : 0;
        }

        Map<String, Object> describe() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("idle_seconds", seconds(idleNs));
            m.put("max_seconds", seconds(maxNs));
            m.put("record_pad_seconds", seconds(recordPadNs));
            m.put("include_below", includeBelow);
            m.put("blocks", new TreeSet<>(blocks));
            m.put("min_blocks", minBlocks);
            m.put("min_gap_seconds", seconds(minGapNs));
            return m;
        }
    }

    public static final WindowConfig DEFAULTS = new WindowConfig(true, Mode.RECORD, 12.0, 10 * SECOND, 65536, 4096,
            2048, 64, true, SECOND,
            new Cycles(5 * SECOND, 24, 8 * SECOND, 4, 30 * SECOND, 48, 16 * SECOND, 60 * SECOND),
            new Cycles(5 * SECOND, 8, 8 * SECOND, 1, 30 * SECOND, 16, 16 * SECOND, 60 * SECOND),
            new Sample(1500 * 1_000_000L, 1500 * 1_000_000L, 3 * SECOND, 3 * SECOND),
            new Sample(2 * SECOND, 2 * SECOND, 4 * SECOND, 4 * SECOND), 3.0,
            new Surround(2 * SECOND, 10 * SECOND, 2 * SECOND, false, null), 2 * SECOND);

    public WindowConfig {
        mode = mode == null ? Mode.RECORD : mode;
        enemyRadius = Double.isFinite(enemyRadius) ? Math.max(1.0, Math.min(128.0, enemyRadius)) : 12.0;
        combatMemoryNs = Math.max(0, Math.min(600 * SECOND, combatMemoryNs));
        queueCapacity = Math.max(1024, Math.min(4_000_000, queueCapacity));
        historyCapacity = Math.max(256, Math.min(1 << 20, historyCapacity));
        cycleCapacity = Math.max(64, Math.min(1 << 18, cycleCapacity));
        maxPending = Math.max(1, Math.min(4096, maxPending));
        spawnMatchNs = Math.max(SECOND / 20, Math.min(30 * SECOND, spawnMatchNs));
        webRadius = Double.isFinite(webRadius) ? Math.max(0.5, Math.min(64.0, webRadius)) : 3.0;
        crystal = crystal == null ? new Cycles(5 * SECOND, 24, 8 * SECOND, 4, 30 * SECOND, 48, 16 * SECOND,
                60 * SECOND) : crystal;
        anchor = anchor == null ? new Cycles(5 * SECOND, 8, 8 * SECOND, 1, 30 * SECOND, 16, 16 * SECOND,
                60 * SECOND) : anchor;
        totem = totem == null ? new Sample(1500 * 1_000_000L, 1500 * 1_000_000L, 3 * SECOND, 3 * SECOND) : totem;
        web = web == null ? new Sample(2 * SECOND, 2 * SECOND, 4 * SECOND, 4 * SECOND) : web;
        surround = surround == null ? new Surround(2 * SECOND, 10 * SECOND, 2 * SECOND, false, null) : surround;
        webMergeNs = Math.max(0, Math.min(60 * SECOND, webMergeNs));
    }

    public WindowConfig(boolean enabled, Mode mode, double enemyRadius, long combatMemoryNs, int queueCapacity,
            int historyCapacity, int cycleCapacity, int maxPending, boolean tailWindows, long spawnMatchNs,
            Cycles crystal, Cycles anchor, Sample totem, Sample web, double webRadius, Surround surround) {
        this(enabled, mode, enemyRadius, combatMemoryNs, queueCapacity, historyCapacity, cycleCapacity, maxPending,
                tailWindows, spawnMatchNs, crystal, anchor, totem, web, webRadius, surround, 2 * SECOND);
    }

    public WindowConfig withMode(Mode newMode) {
        return new WindowConfig(enabled, newMode, enemyRadius, combatMemoryNs, queueCapacity, historyCapacity,
                cycleCapacity, maxPending, tailWindows, spawnMatchNs, crystal, anchor, totem, web, webRadius,
                surround, webMergeNs);
    }

    public static long nanos(double seconds) {
        if (!Double.isFinite(seconds)) {
            return 0;
        }
        return Math.round(seconds * SECOND);
    }

    static double seconds(long ns) {
        return ns / (double) SECOND;
    }

    public Map<String, Object> describe() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("version", VERSION);
        m.put("enabled", enabled);
        m.put("mode", mode.code());
        m.put("enemy_radius_blocks", enemyRadius);
        m.put("combat_memory_seconds", seconds(combatMemoryNs));
        m.put("queue_capacity", queueCapacity);
        m.put("history_capacity", historyCapacity);
        m.put("cycle_capacity", cycleCapacity);
        m.put("max_pending", maxPending);
        m.put("tail_windows", tailWindows);
        m.put("spawn_match_seconds", seconds(spawnMatchNs));
        m.put("crystal", crystal.describe());
        m.put("anchor", anchor.describe());
        m.put("totem", totem.describe());
        Map<String, Object> w = web.describe();
        w.put("radius_blocks", webRadius);
        w.put("merge_seconds", seconds(webMergeNs));
        m.put("web", w);
        m.put("surround", surround.describe());
        return m;
    }
}
