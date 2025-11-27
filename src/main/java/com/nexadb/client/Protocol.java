package com.nexadb.client;

/**
 * NexaDB Binary Protocol Constants.
 *
 * Defines message types and protocol configuration for the binary protocol communication.
 */
public final class Protocol {

    // Protocol header constants
    public static final int MAGIC = 0x4E455841;  // "NEXA"
    public static final byte VERSION = 0x01;
    public static final int HEADER_SIZE = 12;

    // Client → Server message types
    public static final byte MSG_CONNECT = 0x01;
    public static final byte MSG_CREATE = 0x02;
    public static final byte MSG_READ = 0x03;
    public static final byte MSG_UPDATE = 0x04;
    public static final byte MSG_DELETE = 0x05;
    public static final byte MSG_QUERY = 0x06;
    public static final byte MSG_VECTOR_SEARCH = 0x07;
    public static final byte MSG_BATCH_WRITE = 0x08;
    public static final byte MSG_PING = 0x09;
    public static final byte MSG_DISCONNECT = 0x0A;
    public static final byte MSG_QUERY_TOON = 0x0B;
    public static final byte MSG_EXPORT_TOON = 0x0C;
    public static final byte MSG_IMPORT_TOON = 0x0D;
    public static final byte MSG_CREATE_USER = 0x0E;
    public static final byte MSG_DELETE_USER = 0x0F;
    public static final byte MSG_LIST_USERS = 0x10;
    public static final byte MSG_CHANGE_PASSWORD = 0x11;

    // Extended operations
    public static final byte MSG_LIST_COLLECTIONS = 0x20;
    public static final byte MSG_DROP_COLLECTION = 0x21;
    public static final byte MSG_COLLECTION_STATS = 0x22;
    public static final byte MSG_GET_VECTORS = 0x23;
    public static final byte MSG_COUNT = 0x24;

    // Change stream operations
    public static final byte MSG_SUBSCRIBE_CHANGES = 0x30;
    public static final byte MSG_UNSUBSCRIBE_CHANGES = 0x31;

    // Server → Client response types
    public static final byte MSG_SUCCESS = (byte) 0x81;
    public static final byte MSG_ERROR = (byte) 0x82;
    public static final byte MSG_NOT_FOUND = (byte) 0x83;
    public static final byte MSG_DUPLICATE = (byte) 0x84;
    public static final byte MSG_PONG = (byte) 0x88;
    public static final byte MSG_CHANGE_EVENT = (byte) 0x90;

    private Protocol() {
        // Utility class, prevent instantiation
    }
}
