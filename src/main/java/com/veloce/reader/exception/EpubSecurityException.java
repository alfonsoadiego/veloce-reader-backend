package com.veloce.reader.exception;

/**
 * Exception thrown when an EPUB file contains content that violates security policies.
 * This includes cases where:
 * <ul>
 *   <li>Dangerous file types are found (JavaScript, executables, etc.)</li>
 *   <li>HTML/XHTML content contains script tags or event handlers</li>
 *   <li>SVG files contain embedded scripts</li>
 *   <li>Path traversal attempts are detected</li>
 * </ul>
 */
public class EpubSecurityException extends InvalidEpubException {

    /**
     * Creates a new EpubSecurityException with the specified message.
     * The message is automatically prefixed with "Security violation: " for clarity.
     *
     * @param message Description of the security violation
     */
    public EpubSecurityException(String message) {
        super("Security violation: " + message);
    }
}
