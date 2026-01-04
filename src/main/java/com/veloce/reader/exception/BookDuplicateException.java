package com.veloce.reader.exception;

/**
 * Exception thrown when attempting to add a duplicate book.
 */
public class BookDuplicateException extends RuntimeException {

    public BookDuplicateException(String fileHash) {
        super("Book already exists with hash: " + fileHash);
    }

    public BookDuplicateException(String message, Throwable cause) {
        super(message, cause);
    }
}
