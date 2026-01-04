package com.veloce.reader.exception;

import com.veloce.reader.controller.BookController;
import com.veloce.reader.controller.OPDSController;
import com.veloce.reader.controller.ReaderController;
import com.veloce.reader.service.LibraryService;
import com.veloce.reader.service.OPDSClientService;
import com.veloce.reader.service.ReadingProgressService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Centralized tests for GlobalExceptionHandler.
 * Tests all exception types and their HTTP responses.
 */
@WebMvcTest({BookController.class, ReaderController.class, OPDSController.class})
@Import(GlobalExceptionHandler.class)
@DisplayName("GlobalExceptionHandler")
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private LibraryService libraryService;

    @MockBean
    private ReadingProgressService readingProgressService;

    @MockBean
    private OPDSClientService opdsClientService;

    // ============ Book Exceptions ============

    @Nested
    @DisplayName("BookNotFoundException")
    class BookNotFoundExceptionTests {

        @Test
        @DisplayName("given book not found when getting book then returns 404 with BOOK_NOT_FOUND code")
        void givenBookNotFound_whenGettingBook_thenReturns404() throws Exception {
            // Given
            when(libraryService.getBook("nonexistent"))
                    .thenThrow(new BookNotFoundException("nonexistent"));

            // When & Then
            mockMvc.perform(get("/api/books/nonexistent"))
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.code").value("BOOK_NOT_FOUND"))
                    .andExpect(jsonPath("$.message").value("Book not found: nonexistent"))
                    .andExpect(jsonPath("$.timestamp").exists());
        }

        @Test
        @DisplayName("given book not found when deleting then returns 404")
        void givenBookNotFound_whenDeleting_thenReturns404() throws Exception {
            // Given
            doThrow(new BookNotFoundException("deleted"))
                    .when(libraryService).deleteBook("deleted");

            // When & Then
            mockMvc.perform(delete("/api/books/deleted"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("BOOK_NOT_FOUND"));
        }

        @Test
        @DisplayName("given book not found when getting cover then returns 404")
        void givenBookNotFound_whenGettingCover_thenReturns404() throws Exception {
            // Given
            when(libraryService.getBookCover("missing"))
                    .thenThrow(new BookNotFoundException("missing"));

            // When & Then
            mockMvc.perform(get("/api/books/missing/cover"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("BOOK_NOT_FOUND"));
        }

        @Test
        @DisplayName("given book not found when getting content then returns 404")
        void givenBookNotFound_whenGettingContent_thenReturns404() throws Exception {
            // Given
            when(libraryService.getBookContent("missing"))
                    .thenThrow(new BookNotFoundException("missing"));

            // When & Then
            mockMvc.perform(get("/api/books/missing/content"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("BOOK_NOT_FOUND"));
        }
    }

    @Nested
    @DisplayName("BookDuplicateException")
    class BookDuplicateExceptionTests {

        @Test
        @DisplayName("given duplicate book when uploading then returns 409 with BOOK_DUPLICATE code")
        void givenDuplicateBook_whenUploading_thenReturns409() throws Exception {
            // Given
            when(libraryService.uploadBook(any()))
                    .thenThrow(new BookDuplicateException("sha256:abc123"));

            // When & Then
            mockMvc.perform(multipart("/api/books/upload")
                            .file("file", "test content".getBytes()))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("BOOK_DUPLICATE"))
                    .andExpect(jsonPath("$.message").value("Book already exists"));
        }
    }

    @Nested
    @DisplayName("InvalidEpubException")
    class InvalidEpubExceptionTests {

        @Test
        @DisplayName("given invalid epub when uploading then returns 400 with INVALID_EPUB code")
        void givenInvalidEpub_whenUploading_thenReturns400() throws Exception {
            // Given
            when(libraryService.uploadBook(any()))
                    .thenThrow(new InvalidEpubException("Invalid file format: expected EPUB"));

            // When & Then
            mockMvc.perform(multipart("/api/books/upload")
                            .file("file", "not an epub".getBytes()))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_EPUB"))
                    .andExpect(jsonPath("$.message").value("Invalid file format: expected EPUB"));
        }

        @Test
        @DisplayName("given corrupt epub when uploading then returns 400")
        void givenCorruptEpub_whenUploading_thenReturns400() throws Exception {
            // Given
            when(libraryService.uploadBook(any()))
                    .thenThrow(new InvalidEpubException("Failed to parse EPUB: corrupted container"));

            // When & Then
            mockMvc.perform(multipart("/api/books/upload")
                            .file("file", "corrupt data".getBytes()))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_EPUB"));
        }
    }

    // ============ Reading Progress Exceptions ============

    @Nested
    @DisplayName("ProgressNotFoundException")
    class ProgressNotFoundExceptionTests {

        @Test
        @DisplayName("given progress not found when deleting then returns 404 with PROGRESS_NOT_FOUND code")
        void givenProgressNotFound_whenDeleting_thenReturns404() throws Exception {
            // Given
            doThrow(new ProgressNotFoundException("book-123"))
                    .when(readingProgressService).deleteProgress("book-123");

            // When & Then
            mockMvc.perform(delete("/api/reader/book-123/progress"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("PROGRESS_NOT_FOUND"))
                    .andExpect(jsonPath("$.message").value("Reading progress not found"));
        }
    }

    // ============ OPDS Exceptions ============

    @Nested
    @DisplayName("OPDSNotConfiguredException")
    class OPDSNotConfiguredExceptionTests {

        @Test
        @DisplayName("given not configured when getting catalog then returns 400 with OPDS_NOT_CONFIGURED code")
        void givenNotConfigured_whenGettingCatalog_thenReturns400() throws Exception {
            // Given
            when(opdsClientService.getCatalog(any()))
                    .thenThrow(new OPDSNotConfiguredException());

            // When & Then
            mockMvc.perform(get("/api/opds/catalog"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("OPDS_NOT_CONFIGURED"));
        }
    }

    @Nested
    @DisplayName("OPDSConnectionException")
    class OPDSConnectionExceptionTests {

        @Test
        @DisplayName("given connection error when getting catalog then returns 502 with OPDS_CONNECTION_ERROR code")
        void givenConnectionError_whenGettingCatalog_thenReturns502() throws Exception {
            // Given
            when(opdsClientService.getCatalog(any()))
                    .thenThrow(new OPDSConnectionException("Connection refused", "https://example.com/opds"));

            // When & Then
            mockMvc.perform(get("/api/opds/catalog"))
                    .andExpect(status().isBadGateway())
                    .andExpect(jsonPath("$.code").value("OPDS_CONNECTION_ERROR"));
        }

        @Test
        @DisplayName("given 401 error when getting catalog then returns 401")
        void given401Error_whenGettingCatalog_thenReturns401() throws Exception {
            // Given
            when(opdsClientService.getCatalog(any()))
                    .thenThrow(new OPDSConnectionException("Unauthorized", "https://example.com/opds", 401));

            // When & Then
            mockMvc.perform(get("/api/opds/catalog"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("OPDS_CONNECTION_ERROR"));
        }
    }

    @Nested
    @DisplayName("OPDSParseException")
    class OPDSParseExceptionTests {

        @Test
        @DisplayName("given parse error when getting catalog then returns 502 with OPDS_PARSE_ERROR code")
        void givenParseError_whenGettingCatalog_thenReturns502() throws Exception {
            // Given
            when(opdsClientService.getCatalog(any()))
                    .thenThrow(new OPDSParseException("Invalid XML", "https://example.com/opds"));

            // When & Then
            mockMvc.perform(get("/api/opds/catalog"))
                    .andExpect(status().isBadGateway())
                    .andExpect(jsonPath("$.code").value("OPDS_PARSE_ERROR"))
                    .andExpect(jsonPath("$.message").value("Failed to parse OPDS feed: Invalid XML"));
        }
    }

    @Nested
    @DisplayName("OPDSEntryNotFoundException")
    class OPDSEntryNotFoundExceptionTests {

        @Test
        @DisplayName("given entry not found when getting entry then returns 404 with OPDS_ENTRY_NOT_FOUND code")
        void givenEntryNotFound_whenGettingEntry_thenReturns404() throws Exception {
            // Given
            when(opdsClientService.getEntry("nonexistent"))
                    .thenThrow(new OPDSEntryNotFoundException("nonexistent"));

            // When & Then
            mockMvc.perform(get("/api/opds/entry/nonexistent"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("OPDS_ENTRY_NOT_FOUND"));
        }

        @Test
        @DisplayName("given entry not found when importing then returns 404")
        void givenEntryNotFound_whenImporting_thenReturns404() throws Exception {
            // Given
            when(opdsClientService.importBook("nonexistent"))
                    .thenThrow(new OPDSEntryNotFoundException("nonexistent"));

            // When & Then
            mockMvc.perform(post("/api/opds/import/nonexistent"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("OPDS_ENTRY_NOT_FOUND"));
        }
    }

    // ============ Generic Exceptions ============

    @Nested
    @DisplayName("Generic Exception")
    class GenericExceptionTests {

        @Test
        @DisplayName("given unexpected error when getting books then returns 500 with INTERNAL_ERROR code")
        void givenUnexpectedError_whenGettingBooks_thenReturns500() throws Exception {
            // Given
            when(libraryService.getAllBooks())
                    .thenThrow(new RuntimeException("Database connection failed"));

            // When & Then
            mockMvc.perform(get("/api/books"))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                    .andExpect(jsonPath("$.message").value("An unexpected error occurred"));
        }

        @Test
        @DisplayName("given service error when deleting book then returns 500")
        void givenServiceError_whenDeletingBook_thenReturns500() throws Exception {
            // Given
            doThrow(new RuntimeException("Storage error"))
                    .when(libraryService).deleteBook("123");

            // When & Then
            mockMvc.perform(delete("/api/books/123"))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"));
        }
    }

    // ============ Error Response Format ============

    @Nested
    @DisplayName("Error Response Format")
    class ErrorResponseFormatTests {

        @Test
        @DisplayName("given any error then response contains message code and timestamp")
        void givenAnyError_thenResponseContainsMessageCodeAndTimestamp() throws Exception {
            // Given
            when(libraryService.getBook("test"))
                    .thenThrow(new BookNotFoundException("test"));

            // When & Then
            mockMvc.perform(get("/api/books/test"))
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.message").isString())
                    .andExpect(jsonPath("$.code").isString())
                    .andExpect(jsonPath("$.timestamp").exists());
        }
    }
}
