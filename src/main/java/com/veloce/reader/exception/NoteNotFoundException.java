package com.veloce.reader.exception;

/**
 * Exception thrown when a note is not found.
 */
public class NoteNotFoundException extends RuntimeException {

    public NoteNotFoundException(String noteId) {
        super("Note not found: " + noteId);
    }

    public NoteNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
