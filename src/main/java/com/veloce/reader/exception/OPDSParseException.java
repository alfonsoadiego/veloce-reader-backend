package com.veloce.reader.exception;

/**
 * Exception thrown when parsing OPDS feed fails.
 */
public class OPDSParseException extends OPDSException {

    private final String feedUrl;

    public OPDSParseException(String message, String feedUrl) {
        super(message);
        this.feedUrl = feedUrl;
    }

    public OPDSParseException(String message, String feedUrl, Throwable cause) {
        super(message, cause);
        this.feedUrl = feedUrl;
    }

    public String getFeedUrl() {
        return feedUrl;
    }
}
