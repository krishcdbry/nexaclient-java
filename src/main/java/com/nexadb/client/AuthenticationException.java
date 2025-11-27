package com.nexadb.client;

/**
 * Exception thrown for authentication failures.
 */
public class AuthenticationException extends NexaDBException {

    public AuthenticationException(String message) {
        super(message);
    }

    public AuthenticationException(String message, Throwable cause) {
        super(message, cause);
    }
}
