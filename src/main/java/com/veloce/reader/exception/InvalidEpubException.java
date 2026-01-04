package com.veloce.reader.exception;

/**
 * Exception thrown when an EPUB file cannot be parsed or is invalid.
 * This includes cases where:
 * - The file is not a valid EPUB format
 * - The file is corrupted or incomplete
 * - Required EPUB components are missing
 * - The file cannot be read or accessed
 */
public class InvalidEpubException extends RuntimeException {

    /**
     * Creates a new InvalidEpubException with the specified message.
     *
     * @param message Description of why the EPUB is invalid
     */
    public InvalidEpubException(String message) {
        super(message);
    }

    /**
     * Creates a new InvalidEpubException with the specified message and cause.
     *
     * @param message Description of why the EPUB is invalid
     * @param cause   The underlying cause of the exception
     */
    public InvalidEpubException(String message, Throwable cause) {
        super(message, cause);
    }

    /**
     * Creates an exception for a file that could not be found or accessed.
     *
     * @param fileName Name of the file
     * @return InvalidEpubException with appropriate message
     */
    public static InvalidEpubException fileNotFound(String fileName) {
        return new InvalidEpubException("EPUB file not found: " + fileName);
    }

    /**
     * Creates an exception for a file that is not a valid EPUB format.
     *
     * @param fileName Name of the file
     * @param reason   Reason why it's not valid
     * @return InvalidEpubException with appropriate message
     */
    public static InvalidEpubException invalidFormat(String fileName, String reason) {
        return new InvalidEpubException("Invalid EPUB format for file '" + fileName + "': " + reason);
    }

    /**
     * Creates an exception for a parsing error.
     *
     * @param fileName Name of the file
     * @param cause    The underlying cause
     * @return InvalidEpubException with appropriate message
     */
    public static InvalidEpubException parsingError(String fileName, Throwable cause) {
        return new InvalidEpubException("Failed to parse EPUB file: " + fileName, cause);
    }
}
