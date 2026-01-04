package com.veloce.reader.exception;

/**
 * Exception thrown when reading progress is not found.
 */
public class ProgressNotFoundException extends RuntimeException {

    public ProgressNotFoundException(String bookId) {
        super("Reading progress not found for book: " + bookId);
    }

    public ProgressNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
