package com.nexadb.client;

import org.msgpack.core.MessagePack;
import org.msgpack.core.MessagePacker;
import org.msgpack.core.MessageUnpacker;
import org.msgpack.value.Value;
import org.msgpack.value.ValueFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Low-level connection to NexaDB binary protocol server.
 *
 * Thread-safe, automatically reconnects on failure.
 * Designed with MySQL-style connection management philosophy.
 */
public class NexaConnection implements AutoCloseable {

    private static final Logger logger = LoggerFactory.getLogger(NexaConnection.class);

    private final String host;
    private final int port;
    private final String username;
    private final String password;
    private final int timeout;
    private final int maxRetries;

    private Socket socket;
    private InputStream inputStream;
    private OutputStream outputStream;
    private volatile boolean connected = false;
    private final ReentrantLock lock = new ReentrantLock();

    // Statistics
    private final Map<String, Long> stats = new HashMap<>();

    /**
     * Create a new connection to NexaDB.
     *
     * @param host       Server host
     * @param port       Server port
     * @param username   Username for authentication
     * @param password   Password for authentication
     * @param timeout    Socket timeout in milliseconds
     * @param maxRetries Maximum reconnection attempts
     */
    public NexaConnection(String host, int port, String username, String password, int timeout, int maxRetries) {
        this.host = host;
        this.port = port;
        this.username = username;
        this.password = password;
        this.timeout = timeout;
        this.maxRetries = maxRetries;

        initStats();
    }

    private void initStats() {
        stats.put("connections_made", 0L);
        stats.put("queries_executed", 0L);
        stats.put("errors_encountered", 0L);
        stats.put("reconnections", 0L);
    }

    /**
     * Establish connection to server.
     *
     * @throws ConnectionException      If connection fails after retries
     * @throws AuthenticationException  If authentication fails
     */
    public void connect() throws ConnectionException, AuthenticationException {
        lock.lock();
        try {
            if (connected) {
                return;
            }

            Exception lastError = null;
            for (int attempt = 0; attempt < maxRetries; attempt++) {
                try {
                    // Create socket
                    socket = new Socket(host, port);
                    socket.setSoTimeout(timeout);
                    inputStream = socket.getInputStream();
                    outputStream = socket.getOutputStream();

                    // Authenticate
                    sendConnect();

                    connected = true;
                    stats.put("connections_made", stats.get("connections_made") + 1);

                    if (attempt > 0) {
                        stats.put("reconnections", stats.get("reconnections") + 1);
                        logger.info("Successfully reconnected after {} attempts", attempt);
                    }

                    return;

                } catch (Exception e) {
                    lastError = e;
                    closeSocket();

                    if (attempt < maxRetries - 1) {
                        // Exponential backoff: 100ms, 200ms, 400ms, ...
                        long sleepTime = (long) (100 * Math.pow(2, attempt));
                        try {
                            Thread.sleep(sleepTime);
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                            throw new ConnectionException("Interrupted during reconnection", ie);
                        }
                    }
                }
            }

            // All retries failed
            stats.put("errors_encountered", stats.get("errors_encountered") + 1);
            throw new ConnectionException(
                String.format("Failed to connect to NexaDB at %s:%d after %d attempts", host, port, maxRetries),
                lastError
            );

        } finally {
            lock.unlock();
        }
    }

    /**
     * Close connection gracefully.
     */
    public void disconnect() {
        lock.lock();
        try {
            closeSocket();
            connected = false;
        } finally {
            lock.unlock();
        }
    }

    private void closeSocket() {
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException e) {
                logger.debug("Error closing socket", e);
            } finally {
                socket = null;
                inputStream = null;
                outputStream = null;
            }
        }
    }

    /**
     * Ensure connection is active, reconnect if needed.
     */
    private void ensureConnected() {
        if (!connected) {
            connect();
        }
    }

    /**
     * Send authentication handshake.
     */
    private void sendConnect() throws AuthenticationException {
        Map<String, Object> data = new HashMap<>();
        data.put("username", username);
        data.put("password", password);

        Map<String, Object> response = sendMessageInternal(Protocol.MSG_CONNECT, data);

        Object authenticated = response.get("authenticated");
        if (authenticated == null || !((Boolean) authenticated)) {
            throw new AuthenticationException("Authentication failed for user '" + username + "'");
        }
    }

    /**
     * Send binary message and receive response (internal, assumes lock is held).
     *
     * @param msgType Message type code
     * @param data    Message data
     * @return Response data
     * @throws ConnectionException If not connected or communication fails
     * @throws OperationException  If server returns error
     */
    private Map<String, Object> sendMessageInternal(byte msgType, Map<String, Object> data) {
        if (socket == null || !connected) {
            throw new ConnectionException("Not connected");
        }

        try {
            // Encode payload with MessagePack
            ByteArrayOutputStream payloadStream = new ByteArrayOutputStream();
            MessagePacker packer = MessagePack.newDefaultPacker(payloadStream);

            packMap(packer, data);
            packer.close();

            byte[] payload = payloadStream.toByteArray();

            // Build header (12 bytes)
            ByteBuffer header = ByteBuffer.allocate(Protocol.HEADER_SIZE);
            header.putInt(Protocol.MAGIC);           // Magic (4 bytes)
            header.put(Protocol.VERSION);            // Version (1 byte)
            header.put(msgType);                      // Message type (1 byte)
            header.putShort((short) 0);              // Flags (2 bytes)
            header.putInt(payload.length);           // Payload length (4 bytes)

            // Send header + payload
            outputStream.write(header.array());
            outputStream.write(payload);
            outputStream.flush();

            // Read response
            return readResponse();

        } catch (IOException e) {
            throw new ConnectionException("Failed to send message", e);
        }
    }

    /**
     * Send binary message with automatic reconnection.
     *
     * @param msgType Message type code
     * @param data    Message data
     * @return Response data
     * @throws ConnectionException If connection fails
     * @throws OperationException  If operation fails
     */
    public Map<String, Object> sendMessage(byte msgType, Map<String, Object> data) {
        lock.lock();
        try {
            ensureConnected();

            // Try sending with automatic reconnection
            for (int attempt = 0; attempt < maxRetries; attempt++) {
                try {
                    Map<String, Object> result = sendMessageInternal(msgType, data);
                    stats.put("queries_executed", stats.get("queries_executed") + 1);
                    return result;

                } catch (ConnectionException e) {
                    // Connection lost, try to reconnect
                    connected = false;
                    if (attempt < maxRetries - 1) {
                        logger.warn("Connection lost, attempting reconnect ({}/{})", attempt + 1, maxRetries);
                        try {
                            connect();
                        } catch (Exception reconnectError) {
                            logger.debug("Reconnection failed", reconnectError);
                        }
                    } else {
                        stats.put("errors_encountered", stats.get("errors_encountered") + 1);
                        throw new ConnectionException(
                            String.format("Operation failed after %d attempts", maxRetries), e
                        );
                    }
                }
            }

            stats.put("errors_encountered", stats.get("errors_encountered") + 1);
            throw new ConnectionException("Failed to send message after all retries");

        } finally {
            lock.unlock();
        }
    }

    /**
     * Read binary response from server.
     *
     * @return Response data
     * @throws ConnectionException If connection closed
     * @throws OperationException  If server returns error
     */
    private Map<String, Object> readResponse() throws IOException {
        // Read header (12 bytes)
        byte[] headerBytes = readExact(Protocol.HEADER_SIZE);
        ByteBuffer header = ByteBuffer.wrap(headerBytes);

        int magic = header.getInt();
        byte version = header.get();
        byte msgType = header.get();
        short flags = header.getShort();
        int payloadLen = header.getInt();

        // Verify magic
        if (magic != Protocol.MAGIC) {
            throw new RuntimeException(String.format("Invalid protocol magic: 0x%08X", magic));
        }

        // Read payload
        byte[] payload = readExact(payloadLen);

        // Decode MessagePack
        MessageUnpacker unpacker = MessagePack.newDefaultUnpacker(payload);
        Map<String, Object> responseData = unpackMap(unpacker);
        unpacker.close();

        // Handle response type
        if (msgType == Protocol.MSG_SUCCESS || msgType == Protocol.MSG_PONG || msgType == Protocol.MSG_CHANGE_EVENT) {
            return responseData;
        } else if (msgType == Protocol.MSG_ERROR) {
            Object error = responseData.get("error");
            throw new OperationException(error != null ? error.toString() : "Unknown error");
        } else if (msgType == Protocol.MSG_NOT_FOUND) {
            throw new OperationException("Not found");
        } else {
            throw new RuntimeException(String.format("Unknown response type: 0x%02X", msgType));
        }
    }

    /**
     * Read exactly n bytes from socket.
     *
     * @param n Number of bytes to read
     * @return Bytes read
     * @throws IOException If connection closed or read fails
     */
    private byte[] readExact(int n) throws IOException {
        byte[] data = new byte[n];
        int totalRead = 0;

        while (totalRead < n) {
            int read = inputStream.read(data, totalRead, n - totalRead);
            if (read == -1) {
                throw new ConnectionException("Connection closed by server");
            }
            totalRead += read;
        }

        return data;
    }

    /**
     * Pack a Map into MessagePack format.
     */
    private void packMap(MessagePacker packer, Map<String, Object> map) throws IOException {
        packer.packMapHeader(map.size());
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            packer.packString(entry.getKey());
            packValue(packer, entry.getValue());
        }
    }

    /**
     * Pack a value into MessagePack format.
     */
    @SuppressWarnings("unchecked")
    private void packValue(MessagePacker packer, Object value) throws IOException {
        if (value == null) {
            packer.packNil();
        } else if (value instanceof String) {
            packer.packString((String) value);
        } else if (value instanceof Integer) {
            packer.packInt((Integer) value);
        } else if (value instanceof Long) {
            packer.packLong((Long) value);
        } else if (value instanceof Float) {
            packer.packFloat((Float) value);
        } else if (value instanceof Double) {
            packer.packDouble((Double) value);
        } else if (value instanceof Boolean) {
            packer.packBoolean((Boolean) value);
        } else if (value instanceof Map) {
            packMap(packer, (Map<String, Object>) value);
        } else if (value instanceof Iterable) {
            Iterable<?> list = (Iterable<?>) value;
            int size = 0;
            for (Object ignored : list) size++;
            packer.packArrayHeader(size);
            for (Object item : list) {
                packValue(packer, item);
            }
        } else if (value instanceof double[]) {
            double[] arr = (double[]) value;
            packer.packArrayHeader(arr.length);
            for (double d : arr) {
                packer.packDouble(d);
            }
        } else {
            throw new IllegalArgumentException("Unsupported type: " + value.getClass());
        }
    }

    /**
     * Unpack a Map from MessagePack format.
     */
    private Map<String, Object> unpackMap(MessageUnpacker unpacker) throws IOException {
        int size = unpacker.unpackMapHeader();
        Map<String, Object> map = new HashMap<>();

        for (int i = 0; i < size; i++) {
            String key = unpacker.unpackString();
            Object value = unpackValue(unpacker);
            map.put(key, value);
        }

        return map;
    }

    /**
     * Unpack a value from MessagePack format.
     */
    private Object unpackValue(MessageUnpacker unpacker) throws IOException {
        Value value = unpacker.unpackValue();

        if (value.isNilValue()) {
            return null;
        } else if (value.isBooleanValue()) {
            return value.asBooleanValue().getBoolean();
        } else if (value.isIntegerValue()) {
            return value.asIntegerValue().asLong();
        } else if (value.isFloatValue()) {
            return value.asFloatValue().toDouble();
        } else if (value.isStringValue()) {
            return value.asStringValue().asString();
        } else if (value.isArrayValue()) {
            return value.asArrayValue().list();
        } else if (value.isMapValue()) {
            return value.asMapValue().map();
        } else {
            return value.toString();
        }
    }

    /**
     * Get connection statistics.
     *
     * @return Statistics map
     */
    public Map<String, Long> getStats() {
        return new HashMap<>(stats);
    }

    /**
     * Check if connected.
     *
     * @return true if connected
     */
    public boolean isConnected() {
        return connected;
    }

    @Override
    public void close() {
        disconnect();
    }
}
