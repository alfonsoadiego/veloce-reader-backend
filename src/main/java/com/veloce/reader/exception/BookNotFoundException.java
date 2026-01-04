package com.veloce.reader.exception;

/**
 * Exception thrown when a book is not found.
 */
public class BookNotFoundException extends RuntimeException {

    public BookNotFoundException(String bookId) {
        super("Book not found: " + bookId);
    }

    public BookNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
