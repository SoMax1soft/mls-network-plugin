// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.sharedbuffer;

import italy.mlsac.net.config.core.SharedBufferSettings;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

final class RespConnection implements Closeable {

    static final int TIMEOUT_MILLIS = 3000;
    private static final int MAX_BULK_BYTES = 64 * 1024;
    private static final int MAX_ARRAY_LENGTH = 4096;
    private static final int MAX_LINE_BYTES = 4096;

    private final Socket socket;
    private final InputStream in;
    private final OutputStream out;
    private final ByteArrayOutputStream lineBuffer = new ByteArrayOutputStream(64);

    private RespConnection(Socket socket) throws IOException {
        this.socket = socket;
        this.in = new BufferedInputStream(socket.getInputStream());
        this.out = new BufferedOutputStream(socket.getOutputStream());
    }

    static RespConnection open(SharedBufferSettings settings) throws IOException {
        Socket socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(settings.host(), settings.port()), TIMEOUT_MILLIS);
            socket.setSoTimeout(TIMEOUT_MILLIS);
            socket.setTcpNoDelay(true);
            if (settings.ssl()) {
                socket = secure(socket, settings.host(), settings.port());
            }
            RespConnection connection = new RespConnection(socket);
            connection.handshake(settings);
            return connection;
        } catch (IOException | RuntimeException failure) {
            socket.close();
            throw failure;
        }
    }

    List<Object> pipeline(List<List<String>> commands) throws IOException {
        for (List<String> command : commands) {
            write(command);
        }
        out.flush();
        List<Object> replies = new ArrayList<>(commands.size());
        for (int i = 0; i < commands.size(); i++) {
            replies.add(read());
        }
        return replies;
    }

    Object call(List<String> command) throws IOException {
        return pipeline(List.of(command)).get(0);
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }

    private static Socket secure(Socket plain, String host, int port) throws IOException {
        SSLSocket secured = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault())
                .createSocket(plain, host, port, true);
        SSLParameters parameters = secured.getSSLParameters();
        parameters.setEndpointIdentificationAlgorithm("HTTPS");
        secured.setSSLParameters(parameters);
        secured.startHandshake();
        return secured;
    }

    private void handshake(SharedBufferSettings settings) throws IOException {
        if (!settings.password().isEmpty()) {
            expectOk(call(settings.username().isEmpty() ? List.of("AUTH", settings.password())
                    : List.of("AUTH", settings.username(), settings.password())), "AUTH");
        }
        if (settings.database() != 0) {
            expectOk(call(List.of("SELECT", Integer.toString(settings.database()))), "SELECT");
        }
        Object pong = call(List.of("PING"));
        if (!"PONG".equals(pong)) {
            throw new IOException("Redis did not answer PING: " + pong);
        }
    }

    private static void expectOk(Object reply, String command) throws IOException {
        if (reply instanceof RespError error) {
            throw new IOException(command + " refused: " + error.message());
        }
    }

    private void write(List<String> command) throws IOException {
        header('*', command.size());
        for (String argument : command) {
            byte[] bytes = argument.getBytes(StandardCharsets.UTF_8);
            header('$', bytes.length);
            out.write(bytes);
            out.write('\r');
            out.write('\n');
        }
    }

    private void header(char type, int length) throws IOException {
        out.write(type);
        String digits = Integer.toString(length);
        for (int i = 0; i < digits.length(); i++) {
            out.write(digits.charAt(i));
        }
        out.write('\r');
        out.write('\n');
    }

    private Object read() throws IOException {
        int type = in.read();
        if (type < 0) {
            throw new EOFException("Redis closed the connection");
        }
        String line = line();
        return switch (type) {
            case '+' -> line;
            case '-' -> new RespError(line);
            case ':' -> parseLong(line);
            case '$' -> bulk(parseLong(line));
            case '*' -> array(parseLong(line));
            default -> throw new IOException("unexpected Redis reply type '" + (char) type + "'");
        };
    }

    private String bulk(long length) throws IOException {
        if (length < 0) {
            return null;
        }
        if (length > MAX_BULK_BYTES) {
            throw new IOException("Redis reply of " + length + " bytes is over the limit");
        }
        byte[] bytes = in.readNBytes((int) length);
        if (bytes.length != length || in.read() != '\r' || in.read() != '\n') {
            throw new EOFException("Redis reply was cut short");
        }
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private List<Object> array(long length) throws IOException {
        if (length < 0) {
            return null;
        }
        if (length > MAX_ARRAY_LENGTH) {
            throw new IOException("Redis array of " + length + " entries is over the limit");
        }
        List<Object> items = new ArrayList<>((int) length);
        for (int i = 0; i < length; i++) {
            items.add(read());
        }
        return items;
    }

    private String line() throws IOException {
        ByteArrayOutputStream bytes = lineBuffer;
        bytes.reset();
        while (true) {
            int next = in.read();
            if (next < 0) {
                throw new EOFException("Redis closed the connection");
            }
            if (next == '\r') {
                if (in.read() != '\n') {
                    throw new IOException("malformed Redis reply line");
                }
                return bytes.toString(StandardCharsets.UTF_8);
            }
            if (bytes.size() >= MAX_LINE_BYTES) {
                throw new IOException("Redis reply line is over the limit");
            }
            bytes.write(next);
        }
    }

    private static long parseLong(String text) throws IOException {
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException invalid) {
            throw new IOException("malformed Redis number '" + text + "'", invalid);
        }
    }

    record RespError(String message) {
    }
}
