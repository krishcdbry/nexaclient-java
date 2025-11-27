package com.nexadb.client;

/**
 * Exception thrown for operation failures.
 */
public class OperationException extends NexaDBException {

    public OperationException(String message) {
        super(message);
    }

    public OperationException(String message, Throwable cause) {
        super(message, cause);
    }
}
