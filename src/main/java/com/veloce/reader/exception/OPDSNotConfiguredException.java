package com.veloce.reader.exception;

/**
 * Exception thrown when OPDS is not configured but operations require it.
 */
public class OPDSNotConfiguredException extends OPDSException {

    public OPDSNotConfiguredException() {
        super("OPDS server is not configured. Please configure an OPDS server first.");
    }

    public OPDSNotConfiguredException(String message) {
        super(message);
    }
}
