// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.sharedbuffer;

import italy.mlsac.net.config.core.SharedBufferSettings;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class RedisBufferStore implements BufferStore {

    static final String KEY_ROOT = "mlsac:buffer:";

    private final SharedBufferSettings settings;
    private final String keyPrefix;
    private RespConnection connection;

    public RedisBufferStore(SharedBufferSettings settings, String family) {
        this.settings = settings;
        this.keyPrefix = KEY_ROOT + "{" + family + "}:";
    }

    @Override
    public Map<UUID, Optional<SharedEntry>> fetch(String scope, List<UUID> players) throws IOException {
        Map<UUID, Optional<SharedEntry>> found = new LinkedHashMap<>();
        if (players.isEmpty()) {
            return found;
        }
        List<String> command = new ArrayList<>(players.size() + 1);
        command.add("MGET");
        players.forEach(player -> command.add(key(scope, player)));
        Object reply = run(List.of(command)).get(0);
        if (reply instanceof RespConnection.RespError error) {
            throw new IOException("Redis refused a read: " + error.message());
        }
        if (!(reply instanceof List<?> values) || values.size() != players.size()) {
            throw new IOException("unexpected MGET reply from Redis");
        }
        for (int i = 0; i < players.size(); i++) {
            Object value = values.get(i);
            found.put(players.get(i), value instanceof String text ? SharedEntry.decode(text) : Optional.empty());
        }
        return found;
    }

    @Override
    public void write(String scope, Map<UUID, SharedEntry> entries) throws IOException {
        if (entries.isEmpty()) {
            return;
        }
        String keep = Long.toString(settings.keepMillis());
        List<List<String>> commands = new ArrayList<>(entries.size());
        entries.forEach((player, entry) ->
                commands.add(List.of("SET", key(scope, player), entry.encode(), "PX", keep)));
        for (Object reply : run(commands)) {
            if (reply instanceof RespConnection.RespError error) {
                throw new IOException("Redis refused a write: " + error.message());
            }
        }
    }

    @Override
    public void close() {
        drop();
    }

    String key(String scope, UUID player) {
        return scope.isEmpty() ? keyPrefix + player : keyPrefix + scope + ":" + player;
    }

    private List<Object> run(List<List<String>> commands) throws IOException {
        if (connection == null) {
            connection = RespConnection.open(settings);
        }
        try {
            List<Object> replies = connection.pipeline(commands);
            for (Object reply : replies) {
                if (reply instanceof RespConnection.RespError error && error.message().startsWith("NOAUTH")) {
                    throw new IOException("Redis asks for a password: " + error.message());
                }
            }
            return replies;
        } catch (IOException failure) {
            drop();
            throw failure;
        }
    }

    private void drop() {
        if (connection == null) {
            return;
        }
        try {
            connection.close();
        } catch (IOException ignored) {
        } finally {
            connection = null;
        }
    }
}
