// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.sharedbuffer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import italy.mlsac.net.config.core.SharedBufferSettings;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class RedisBufferStoreTest {

    private final UUID player = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();
    private FakeRedis redis;

    @AfterEach
    void stopRedis() throws IOException {
        if (redis != null) {
            redis.close();
        }
    }

    @Test
    void entriesAreWrittenWithTheKeepTimeAndReadBack() throws Exception {
        redis = new FakeRedis("secret");
        try (RedisBufferStore store = new RedisBufferStore(settings("", "secret", 2), "network")) {
            store.write("", Map.of(player, new SharedEntry(4.25, 3)));
            Map<UUID, Optional<SharedEntry>> found = store.fetch("", List.of(player, other));
            assertEquals(Optional.of(new SharedEntry(4.25, 3)), found.get(player));
            assertEquals(Optional.empty(), found.get(other));
            store.write("", Map.of(player, SharedEntry.EMPTY));
            assertEquals(Optional.of(SharedEntry.EMPTY), store.fetch("", List.of(player)).get(player));
        }
        assertTrue(redis.commands.contains(List.of("AUTH", "secret")));
        assertTrue(redis.commands.contains(List.of("SELECT", "2")));
        assertTrue(redis.commands.contains(List.of("SET", "mlsac:buffer:{network}:" + player,
                "3;4.25;3;0.0;0;FALLING;;", "PX", Long.toString(Duration.ofMinutes(15).toMillis()))));
        assertTrue(redis.commands.stream().noneMatch(command -> command.get(0).equals("DEL")));
    }

    @Test
    void scopesKeepTheirOwnKeys() throws Exception {
        redis = new FakeRedis("");
        try (RedisBufferStore store = new RedisBufferStore(settings("", "", 0), "network")) {
            store.write("crystal", Map.of(player, new SharedEntry(2.0, 1)));
            assertEquals(Optional.empty(), store.fetch("", List.of(player)).get(player));
            assertEquals(Optional.of(new SharedEntry(2.0, 1)), store.fetch("crystal", List.of(player)).get(player));
        }
        assertTrue(redis.values.containsKey("mlsac:buffer:{network}:crystal:" + player));
    }

    @Test
    void aclUsersSendTheirName() throws Exception {
        redis = new FakeRedis("pw");
        try (RedisBufferStore store = new RedisBufferStore(settings("mlsac", "pw", 0), "default")) {
            store.fetch("", List.of(player));
        }
        assertTrue(redis.commands.contains(List.of("AUTH", "mlsac", "pw")));
        assertTrue(redis.commands.stream().noneMatch(command -> command.get(0).equals("SELECT")));
    }

    @Test
    void aWrongPasswordIsAnError() throws Exception {
        redis = new FakeRedis("right");
        try (RedisBufferStore store = new RedisBufferStore(settings("", "wrong", 0), "default")) {
            IOException failure = assertThrows(IOException.class, () -> store.fetch("", List.of(player)));
            assertTrue(failure.getMessage().contains("AUTH refused"));
        }
    }

    @Test
    void theStoreReconnectsAfterRedisDropsTheConnection() throws Exception {
        redis = new FakeRedis("");
        try (RedisBufferStore store = new RedisBufferStore(settings("", "", 0), "default")) {
            store.write("", Map.of(player, new SharedEntry(1.0, 0)));
            redis.dropClients();
            assertThrows(IOException.class, () -> store.fetch("", List.of(player)));
            assertEquals(Optional.of(new SharedEntry(1.0, 0)), store.fetch("", List.of(player)).get(player));
        }
    }

    @Test
    void aClosedPortIsAnError() throws Exception {
        int port;
        try (ServerSocket probe = new ServerSocket(0)) {
            port = probe.getLocalPort();
        }
        SharedBufferSettings closed = new SharedBufferSettings(true, 15, "127.0.0.1", port, "", "", 0, false);
        try (RedisBufferStore store = new RedisBufferStore(closed, "default")) {
            assertThrows(IOException.class, () -> store.fetch("", List.of(player)));
        }
    }

    private SharedBufferSettings settings(String username, String password, int database) {
        return new SharedBufferSettings(true, 15, "127.0.0.1", redis.port(), username, password, database, false);
    }

    private static final class FakeRedis implements AutoCloseable {

        private final ServerSocket server = new ServerSocket(0);
        private final String password;
        private final Map<String, String> values = new ConcurrentHashMap<>();
        private final List<List<String>> commands = new CopyOnWriteArrayList<>();
        private final List<Socket> clients = new CopyOnWriteArrayList<>();
        private final Thread acceptor;

        private FakeRedis(String password) throws IOException {
            this.password = password;
            this.acceptor = new Thread(this::accept, "fake-redis");
            acceptor.setDaemon(true);
            acceptor.start();
        }

        private int port() {
            return server.getLocalPort();
        }

        private void dropClients() throws IOException {
            for (Socket client : clients) {
                client.close();
            }
            clients.clear();
        }

        @Override
        public void close() throws IOException {
            server.close();
            dropClients();
        }

        private void accept() {
            while (!server.isClosed()) {
                try {
                    Socket client = server.accept();
                    clients.add(client);
                    Thread serving = new Thread(() -> serve(client), "fake-redis-client");
                    serving.setDaemon(true);
                    serving.start();
                } catch (IOException closed) {
                    return;
                }
            }
        }

        private void serve(Socket client) {
            boolean authed = password.isEmpty();
            try (client) {
                InputStream in = new BufferedInputStream(client.getInputStream());
                OutputStream out = client.getOutputStream();
                while (true) {
                    List<String> command = command(in);
                    if (command == null) {
                        return;
                    }
                    commands.add(command);
                    String name = command.get(0);
                    if (name.equals("AUTH")) {
                        authed = command.get(command.size() - 1).equals(password);
                        out.write(ascii(authed ? "+OK\r\n" : "-WRONGPASS invalid username-password pair\r\n"));
                    } else if (!authed) {
                        out.write(ascii("-NOAUTH Authentication required.\r\n"));
                    } else {
                        out.write(answer(command));
                    }
                    out.flush();
                }
            } catch (IOException closed) {
            }
        }

        private byte[] answer(List<String> command) {
            switch (command.get(0)) {
                case "PING":
                    return ascii("+PONG\r\n");
                case "SELECT":
                    return ascii("+OK\r\n");
                case "SET":
                    values.put(command.get(1), command.get(2));
                    return ascii("+OK\r\n");
                case "MGET":
                    StringBuilder reply = new StringBuilder("*" + (command.size() - 1) + "\r\n");
                    for (String key : command.subList(1, command.size())) {
                        String value = values.get(key);
                        reply.append(value == null ? "$-1\r\n" : "$" + value.length() + "\r\n" + value + "\r\n");
                    }
                    return ascii(reply.toString());
                default:
                    return ascii("-ERR unknown command\r\n");
            }
        }

        private static List<String> command(InputStream in) throws IOException {
            int type = in.read();
            if (type < 0) {
                return null;
            }
            int count = Integer.parseInt(line(in));
            List<String> parts = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                in.read();
                int length = Integer.parseInt(line(in));
                parts.add(new String(in.readNBytes(length), StandardCharsets.UTF_8));
                in.readNBytes(2);
            }
            return parts;
        }

        private static String line(InputStream in) throws IOException {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            int next;
            while ((next = in.read()) != '\r') {
                if (next < 0) {
                    throw new IOException("closed");
                }
                bytes.write(next);
            }
            in.read();
            return bytes.toString(StandardCharsets.UTF_8);
        }

        private static byte[] ascii(String text) {
            return text.getBytes(StandardCharsets.US_ASCII);
        }
    }
}
