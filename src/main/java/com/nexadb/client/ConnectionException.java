package com.nexadb.client;

/**
 * Exception thrown for connection-related errors.
 */
public class ConnectionException extends NexaDBException {

    public ConnectionException(String message) {
        super(message);
    }

    public ConnectionException(String message, Throwable cause) {
        super(message, cause);
    }
}
