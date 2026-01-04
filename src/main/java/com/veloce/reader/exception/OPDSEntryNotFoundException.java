package com.veloce.reader.exception;

/**
 * Exception thrown when an OPDS entry is not found.
 */
public class OPDSEntryNotFoundException extends OPDSException {

    private final String entryId;

    public OPDSEntryNotFoundException(String entryId) {
        super("OPDS entry not found: " + entryId);
        this.entryId = entryId;
    }

    public OPDSEntryNotFoundException(String message, String entryId) {
        super(message);
        this.entryId = entryId;
    }

    public String getEntryId() {
        return entryId;
    }
}
