package com.nexadb.client;

/**
 * Base exception for all NexaDB errors.
 */
public class NexaDBException extends RuntimeException {

    public NexaDBException(String message) {
        super(message);
    }

    public NexaDBException(String message, Throwable cause) {
        super(message, cause);
    }
}
