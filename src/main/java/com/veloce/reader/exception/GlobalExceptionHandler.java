package com.veloce.reader.exception;

import com.veloce.reader.dto.response.ErrorResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.stream.Collectors;

/**
 * Global exception handler for REST API.
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(BookNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleBookNotFound(BookNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ErrorResponse.of(ex.getMessage(), "BOOK_NOT_FOUND"));
    }

    @ExceptionHandler(BookDuplicateException.class)
    public ResponseEntity<ErrorResponse> handleBookDuplicate(BookDuplicateException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ErrorResponse.of("Book already exists", "BOOK_DUPLICATE"));
    }

    @ExceptionHandler(ProgressNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleProgressNotFound(ProgressNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ErrorResponse.of("Reading progress not found", "PROGRESS_NOT_FOUND"));
    }

    @ExceptionHandler(NoteNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoteNotFound(NoteNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ErrorResponse.of(ex.getMessage(), "NOTE_NOT_FOUND"));
    }

    @ExceptionHandler(EpubSecurityException.class)
    public ResponseEntity<ErrorResponse> handleEpubSecurity(EpubSecurityException ex) {
        log.warn("EPUB security violation: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ErrorResponse.of(ex.getMessage(), "EPUB_SECURITY_VIOLATION"));
    }

    @ExceptionHandler(InvalidEpubException.class)
    public ResponseEntity<ErrorResponse> handleInvalidEpub(InvalidEpubException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ErrorResponse.of(ex.getMessage(), "INVALID_EPUB"));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationErrors(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ErrorResponse.of(message, "VALIDATION_ERROR"));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleMaxUploadSize(MaxUploadSizeExceededException ex) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(ErrorResponse.of("File size exceeds maximum limit", "FILE_TOO_LARGE"));
    }

    // ============ Security Exception Handlers ============

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex) {
        log.warn("Access denied: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ErrorResponse.of("Access denied", "ACCESS_DENIED"));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponse> handleIllegalState(IllegalStateException ex) {
        if (ex.getMessage() != null && ex.getMessage().contains("security context")) {
            log.warn("Unauthorized access attempt: {}", ex.getMessage());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ErrorResponse.of("Authentication required", "UNAUTHORIZED"));
        }
        log.error("Illegal state: {}", ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ErrorResponse.of("An unexpected error occurred", "INTERNAL_ERROR"));
    }

    // ============ OPDS Exception Handlers ============

    @ExceptionHandler(OPDSNotConfiguredException.class)
    public ResponseEntity<ErrorResponse> handleOPDSNotConfigured(OPDSNotConfiguredException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ErrorResponse.of(ex.getMessage(), "OPDS_NOT_CONFIGURED"));
    }

    @ExceptionHandler(OPDSConnectionException.class)
    public ResponseEntity<ErrorResponse> handleOPDSConnection(OPDSConnectionException ex) {
        log.warn("OPDS connection error to {}: {}", ex.getServerUrl(), ex.getMessage());
        HttpStatus status = ex.getStatusCode() != null && ex.getStatusCode() == 401
                ? HttpStatus.UNAUTHORIZED
                : HttpStatus.BAD_GATEWAY;
        return ResponseEntity.status(status)
                .body(ErrorResponse.of(ex.getMessage(), "OPDS_CONNECTION_ERROR"));
    }

    @ExceptionHandler(OPDSParseException.class)
    public ResponseEntity<ErrorResponse> handleOPDSParse(OPDSParseException ex) {
        log.error("OPDS parse error for {}: {}", ex.getFeedUrl(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(ErrorResponse.of("Failed to parse OPDS feed: " + ex.getMessage(), "OPDS_PARSE_ERROR"));
    }

    @ExceptionHandler(OPDSEntryNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleOPDSEntryNotFound(OPDSEntryNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ErrorResponse.of(ex.getMessage(), "OPDS_ENTRY_NOT_FOUND"));
    }

    @ExceptionHandler(OPDSException.class)
    public ResponseEntity<ErrorResponse> handleOPDSGeneric(OPDSException ex) {
        log.error("OPDS error: {}", ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ErrorResponse.of(ex.getMessage(), "OPDS_ERROR"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGenericException(Exception ex) {
        log.error("Unexpected error: {}", ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ErrorResponse.of("An unexpected error occurred", "INTERNAL_ERROR"));
    }
}
