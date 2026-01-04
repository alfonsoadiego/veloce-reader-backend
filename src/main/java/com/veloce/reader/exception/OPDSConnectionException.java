package com.veloce.reader.exception;

/**
 * Exception thrown when connection to OPDS server fails.
 */
public class OPDSConnectionException extends OPDSException {

    private final String serverUrl;
    private final Integer statusCode;

    public OPDSConnectionException(String message, String serverUrl) {
        super(message);
        this.serverUrl = serverUrl;
        this.statusCode = null;
    }

    public OPDSConnectionException(String message, String serverUrl, Throwable cause) {
        super(message, cause);
        this.serverUrl = serverUrl;
        this.statusCode = null;
    }

    public OPDSConnectionException(String message, String serverUrl, int statusCode) {
        super(message);
        this.serverUrl = serverUrl;
        this.statusCode = statusCode;
    }

    public String getServerUrl() {
        return serverUrl;
    }

    public Integer getStatusCode() {
        return statusCode;
    }
}
