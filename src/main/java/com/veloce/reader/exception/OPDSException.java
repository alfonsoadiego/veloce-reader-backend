package com.veloce.reader.exception;

/**
 * Base exception for OPDS-related errors.
 */
public class OPDSException extends RuntimeException {

    public OPDSException(String message) {
        super(message);
    }

    public OPDSException(String message, Throwable cause) {
        super(message, cause);
    }
}
