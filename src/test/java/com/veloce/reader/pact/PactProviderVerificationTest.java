package com.veloce.reader.pact;

import au.com.dius.pact.provider.junit5.HttpTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import com.veloce.reader.domain.entity.Book;
import com.veloce.reader.domain.entity.ReadingProgress;
import com.veloce.reader.repository.BookRepository;
import com.veloce.reader.repository.ReadingProgressRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Pact Provider Verification Test.
 *
 * This test verifies that the backend (provider) adheres to the contracts
 * defined by the frontend (consumer) in the Pact files.
 */
@ExtendWith(SpringExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Provider("VeloceReaderBackend")
@PactFolder("../pacts")
@Disabled("No pact files generated yet - enable when frontend creates contracts")
public class PactProviderVerificationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private ReadingProgressRepository progressRepository;

    @BeforeEach
    void setUp(PactVerificationContext context) {
        context.setTarget(new HttpTestTarget("localhost", port));
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void pactVerificationTestTemplate(PactVerificationContext context) {
        context.verifyInteraction();
    }

    // ============ Book States ============

    @State("has books")
    public void hasBooks() {
        clearRepositories();
        createSampleBook("550e8400-e29b-41d4-a716-446655440000");
    }

    @State("empty")
    public void emptyLibrary() {
        clearRepositories();
    }

    @State("exists")
    public void bookExists(Map<String, Object> params) {
        clearRepositories();
        String bookId = getBookId(params);
        createSampleBook(bookId);
    }

    @State("not found")
    public void bookNotFound(Map<String, Object> params) {
        clearRepositories();
        // No book created - it won't be found
    }

    @State("ready")
    public void readyForUpload() {
        clearRepositories();
        // Clean state ready for upload
    }

    @State("duplicate")
    public void duplicateBook() {
        clearRepositories();
        // Create a book with a known hash that will match the upload
        Book book = Book.builder()
                .title("Existing Book")
                .authors(List.of("Existing Author"))
                .language("en")
                .fileHash("sha256:duplicate-hash")
                .totalWords(10000)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
        bookRepository.save(book);
    }

    // ============ Reader Progress States ============

    @State("has progress")
    public void hasProgress(Map<String, Object> params) {
        clearRepositories();
        String bookId = getBookId(params);

        // Create book first
        Book book = createSampleBook(bookId);

        // Create progress
        ReadingProgress progress = ReadingProgress.builder()
                .bookId(bookId)
                .position(1500)
                .chapterId("chapter-3")
                .percentage(35.5)
                .wpm(300)
                .estimatedMinutesRemaining(45)
                .lastReadAt(Instant.parse("2024-01-15T14:30:00.000Z"))
                .build();
        progressRepository.save(progress);
    }

    @State("no progress")
    public void noProgress(Map<String, Object> params) {
        clearRepositories();
        // Create book but no progress
        String bookId = getBookId(params);
        createSampleBook(bookId);
    }

    @State("book exists")
    public void bookExistsForProgress(Map<String, Object> params) {
        clearRepositories();
        String bookId = getBookId(params);
        createSampleBook(bookId);
    }

    @State("book not found")
    public void bookNotFoundForProgress(Map<String, Object> params) {
        clearRepositories();
        // No book created
    }

    // ============ Helper Methods ============

    private void clearRepositories() {
        progressRepository.deleteAll();
        bookRepository.deleteAll();
    }

    private String getBookId(Map<String, Object> params) {
        Object bookIdObj = params.get("bookId");
        if (bookIdObj != null) {
            return bookIdObj.toString();
        }
        return "550e8400-e29b-41d4-a716-446655440000";
    }

    private Book createSampleBook(String bookId) {
        Book book = Book.builder()
                .id(bookId)
                .title("Sample Book Title")
                .authors(List.of("Author Name"))
                .language("en")
                .publisher("Sample Publisher")
                .description("A sample book description")
                .isbn("978-3-16-148410-0")
                .coverUrl("/api/books/" + bookId + "/cover")
                .fileHash("sha256:abc123def456")
                .totalWords(50000)
                .createdAt(Instant.parse("2024-01-01T12:00:00.000Z"))
                .updatedAt(Instant.parse("2024-01-01T12:00:00.000Z"))
                .build();
        return bookRepository.save(book);
    }
}
