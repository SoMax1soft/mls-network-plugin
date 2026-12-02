// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.score;

import italy.mlsac.net.crystal.grid.GridSpec;
import italy.mlsac.net.json.JsonNull;
import italy.mlsac.net.json.JsonNumber;
import italy.mlsac.net.json.JsonObject;
import italy.mlsac.net.json.JsonObjectBuilder;
import italy.mlsac.net.json.JsonWriter;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Base64;
import java.util.Map;

public record FlareWindow(long windowId, long episodeId, String kind, String playerUuid, String playerName,
        long timeMillis, long triggerSeq, int tl, int length, int valid, float[] input, String pluginVersion,
        Map<String, Double> features, String preset, String spec, int channels) {

    private static final JsonWriter WRITER = JsonWriter.compact();

    public FlareWindow(long windowId, long episodeId, String kind, String playerUuid, String playerName,
            long timeMillis, long triggerSeq, int tl, int length, int valid, float[] input, String pluginVersion,
            Map<String, Double> features, String preset) {
        this(windowId, episodeId, kind, playerUuid, playerName, timeMillis, triggerSeq, tl, length, valid, input,
                pluginVersion, features, preset, GridSpec.VERSION, GridSpec.C);
    }

    public static String encode(float[] values) {
        ByteBuffer bb = ByteBuffer.allocate(values.length * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (float v : values) {
            bb.putFloat(v);
        }
        return Base64.getEncoder().encodeToString(bb.array());
    }

    public JsonObject json() {
        JsonObjectBuilder o = JsonObject.builder()
                .put("window_id", windowId)
                .put("episode_id", episodeId)
                .put("kind", kind)
                .put("kind_id", (long) GridSpec.kindId(kind))
                .put("player_uuid", playerUuid)
                .put("player_name", playerName)
                .put("t", timeMillis)
                .put("trigger_seq", triggerSeq)
                .put("tl", (long) tl)
                .put("length", (long) length)
                .put("valid", (long) valid)
                .put("T", (long) GridSpec.T)
                .put("C", (long) channels)
                .put("grid", encode(input))
                .put("plugin_version", pluginVersion)
                .put("spec_version", spec);
        if (features != null && !features.isEmpty()) {
            JsonObjectBuilder f = JsonObject.builder();
            for (Map.Entry<String, Double> e : features.entrySet()) {
                Double v = e.getValue();
                f.put(e.getKey(), v == null || !Double.isFinite(v) ? JsonNull.INSTANCE : JsonNumber.of(v));
            }
            o.put("features", f.build());
        }
        if (preset != null && !preset.isBlank()) {
            o.put("preset", preset);
        }
        o.put("live", true);
        return o.build();
    }

    public byte[] body() {
        return WRITER.writeUtf8(json());
    }
}
