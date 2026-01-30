package com.veloce.reader.controller;

import com.veloce.reader.dto.response.BookContentResponse;
import com.veloce.reader.dto.response.BookContentResponse.RSVPTokenResponse;
import com.veloce.reader.dto.response.BookContentResponse.TokenizedChapterResponse;
import com.veloce.reader.dto.response.BookResponse;
import com.veloce.reader.exception.GlobalExceptionHandler;
import com.veloce.reader.service.LibraryService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Collections;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Unit tests for BookController - Happy Path scenarios.
 * Error handling is tested in GlobalExceptionHandlerTest.
 */
@WebMvcTest(BookController.class)
@Import(GlobalExceptionHandler.class)
@DisplayName("BookController")
class BookControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private LibraryService libraryService;

    private static final String TEST_USER_ID = "test-user-id";

    // ============ Test Data Builders ============

    private BookResponse createBookResponse(String id, String title, List<String> authors) {
        return BookResponse.builder()
                .id(id)
                .title(title)
                .authors(authors)
                .language("en")
                .publisher("Test Publisher")
                .description("A sample book for testing")
                .isbn("978-0-123456-78-9")
                .coverUrl("/api/books/" + id + "/cover")
                .fileHash("sha256:abc123def456")
                .totalWords(50000)
                .createdAt(Instant.parse("2024-01-15T10:30:00Z"))
                .updatedAt(Instant.parse("2024-01-15T10:30:00Z"))
                .build();
    }

    private BookContentResponse createBookContentResponse() {
        RSVPTokenResponse token1 = RSVPTokenResponse.builder()
                .word("Hello")
                .orpIndex(1)
                .delayMs(0)
                .isParagraphEnd(false)
                .isSentenceEnd(false)
                .position(0)
                .chapterId("chapter-1")
                .build();

        RSVPTokenResponse token2 = RSVPTokenResponse.builder()
                .word("world.")
                .orpIndex(2)
                .delayMs(150)
                .isParagraphEnd(true)
                .isSentenceEnd(true)
                .position(1)
                .chapterId("chapter-1")
                .build();

        TokenizedChapterResponse chapter = TokenizedChapterResponse.builder()
                .chapterId("chapter-1")
                .title("Introduction")
                .order(1)
                .tokens(List.of(token1, token2))
                .build();

        return BookContentResponse.builder()
                .bookHash("sha256:abc123def456")
                .chapters(List.of(chapter))
                .totalTokens(2)
                .build();
    }

    // ============ GET /api/books ============

    @Nested
    @DisplayName("GET /api/books")
    class ListBooks {

        @Test
        @DisplayName("given empty library when listing books then returns empty array")
        void givenEmptyLibrary_whenListingBooks_thenReturnsEmptyArray() throws Exception {
            // Given
            when(libraryService.getAllBooks(TEST_USER_ID)).thenReturn(Collections.emptyList());

            // When & Then
            mockMvc.perform(get("/api/books").with(jwt().jwt(j -> j.subject(TEST_USER_ID))))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$", hasSize(0)));

            verify(libraryService).getAllBooks(TEST_USER_ID);
        }

        @Test
        @DisplayName("given library with books when listing then returns all books")
        void givenLibraryWithBooks_whenListing_thenReturnsAllBooks() throws Exception {
            // Given
            BookResponse book1 = createBookResponse("1", "First Book", List.of("Author One"));
            BookResponse book2 = createBookResponse("2", "Second Book", List.of("Author Two"));
            when(libraryService.getAllBooks(TEST_USER_ID)).thenReturn(List.of(book1, book2));

            // When & Then
            mockMvc.perform(get("/api/books").with(jwt().jwt(j -> j.subject(TEST_USER_ID))))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].id").value("1"))
                    .andExpect(jsonPath("$[0].title").value("First Book"))
                    .andExpect(jsonPath("$[1].id").value("2"))
                    .andExpect(jsonPath("$[1].title").value("Second Book"));

            verify(libraryService).getAllBooks(TEST_USER_ID);
        }

        @Test
        @DisplayName("given book with multiple authors when listing then returns all authors")
        void givenBookWithMultipleAuthors_whenListing_thenReturnsAllAuthors() throws Exception {
            // Given
            BookResponse book = createBookResponse("1", "Collaborative Work",
                    List.of("Author A", "Author B", "Author C"));
            when(libraryService.getAllBooks(TEST_USER_ID)).thenReturn(List.of(book));

            // When & Then
            mockMvc.perform(get("/api/books").with(jwt().jwt(j -> j.subject(TEST_USER_ID))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].authors", hasSize(3)))
                    .andExpect(jsonPath("$[0].authors[0]").value("Author A"))
                    .andExpect(jsonPath("$[0].authors[1]").value("Author B"))
                    .andExpect(jsonPath("$[0].authors[2]").value("Author C"));
        }

        @Test
        @DisplayName("given book when listing then returns all metadata fields")
        void givenBook_whenListing_thenReturnsAllMetadataFields() throws Exception {
            // Given
            BookResponse book = createBookResponse("1", "Complete Book", List.of("Author"));
            when(libraryService.getAllBooks(TEST_USER_ID)).thenReturn(List.of(book));

            // When & Then
            mockMvc.perform(get("/api/books").with(jwt().jwt(j -> j.subject(TEST_USER_ID))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].id").value("1"))
                    .andExpect(jsonPath("$[0].title").value("Complete Book"))
                    .andExpect(jsonPath("$[0].language").value("en"))
                    .andExpect(jsonPath("$[0].publisher").value("Test Publisher"))
                    .andExpect(jsonPath("$[0].description").value("A sample book for testing"))
                    .andExpect(jsonPath("$[0].isbn").value("978-0-123456-78-9"))
                    .andExpect(jsonPath("$[0].coverUrl").value("/api/books/1/cover"))
                    .andExpect(jsonPath("$[0].fileHash").value("sha256:abc123def456"))
                    .andExpect(jsonPath("$[0].totalWords").value(50000))
                    .andExpect(jsonPath("$[0].createdAt").exists())
                    .andExpect(jsonPath("$[0].updatedAt").exists());
        }
    }

    // ============ POST /api/books/upload ============

    @Nested
    @DisplayName("POST /api/books/upload")
    class UploadBook {

        @Test
        @DisplayName("given valid epub file when uploading then returns created book")
        void givenValidEpubFile_whenUploading_thenReturnsCreatedBook() throws Exception {
            // Given
            MockMultipartFile file = new MockMultipartFile(
                    "file",
                    "test-book.epub",
                    "application/epub+zip",
                    "mock epub content".getBytes()
            );
            BookResponse createdBook = createBookResponse("1", "Uploaded Book", List.of("Author"));
            when(libraryService.uploadBook(any(), eq(TEST_USER_ID))).thenReturn(createdBook);

            // When & Then
            mockMvc.perform(multipart("/api/books/upload").file(file)
                            .with(jwt().jwt(j -> j.subject(TEST_USER_ID))))
                    .andExpect(status().isCreated())
                    .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.id").value("1"))
                    .andExpect(jsonPath("$.title").value("Uploaded Book"));

            verify(libraryService).uploadBook(any(), eq(TEST_USER_ID));
        }

        @Test
        @DisplayName("given epub with metadata when uploading then extracts all metadata")
        void givenEpubWithMetadata_whenUploading_thenExtractsAllMetadata() throws Exception {
            // Given
            MockMultipartFile file = new MockMultipartFile(
                    "file",
                    "metadata-book.epub",
                    "application/epub+zip",
                    "epub with metadata".getBytes()
            );
            BookResponse book = BookResponse.builder()
                    .id("42")
                    .title("Don Quixote")
                    .authors(List.of("Miguel de Cervantes"))
                    .language("es")
                    .publisher("Classic Books")
                    .description("The adventures of Don Quixote")
                    .isbn("978-84-123456-78-9")
                    .coverUrl("/api/books/42/cover")
                    .fileHash("sha256:unique123")
                    .totalWords(120000)
                    .createdAt(Instant.now())
                    .updatedAt(Instant.now())
                    .build();
            when(libraryService.uploadBook(any(), eq(TEST_USER_ID))).thenReturn(book);

            // When & Then
            mockMvc.perform(multipart("/api/books/upload").file(file)
                            .with(jwt().jwt(j -> j.subject(TEST_USER_ID))))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.title").value("Don Quixote"))
                    .andExpect(jsonPath("$.authors[0]").value("Miguel de Cervantes"))
                    .andExpect(jsonPath("$.language").value("es"))
                    .andExpect(jsonPath("$.publisher").value("Classic Books"))
                    .andExpect(jsonPath("$.totalWords").value(120000));
        }
    }

    // ============ GET /api/books/{id} ============

    @Nested
    @DisplayName("GET /api/books/{id}")
    class GetBook {

        @Test
        @DisplayName("given existing book when getting by id then returns book")
        void givenExistingBook_whenGettingById_thenReturnsBook() throws Exception {
            // Given
            BookResponse book = createBookResponse("123", "Existing Book", List.of("Author"));
            when(libraryService.getBook("123", TEST_USER_ID)).thenReturn(book);

            // When & Then
            mockMvc.perform(get("/api/books/123").with(jwt().jwt(j -> j.subject(TEST_USER_ID))))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.id").value("123"))
                    .andExpect(jsonPath("$.title").value("Existing Book"));

            verify(libraryService).getBook("123", TEST_USER_ID);
        }

        @Test
        @DisplayName("given book with multiple authors when getting then returns all authors")
        void givenBookWithMultipleAuthors_whenGetting_thenReturnsAllAuthors() throws Exception {
            // Given
            BookResponse book = createBookResponse("1", "Collaborative Work",
                    List.of("Author A", "Author B", "Author C"));
            when(libraryService.getBook("1", TEST_USER_ID)).thenReturn(book);

            // When & Then
            mockMvc.perform(get("/api/books/1").with(jwt().jwt(j -> j.subject(TEST_USER_ID))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.authors", hasSize(3)))
                    .andExpect(jsonPath("$.authors[0]").value("Author A"))
                    .andExpect(jsonPath("$.authors[1]").value("Author B"))
                    .andExpect(jsonPath("$.authors[2]").value("Author C"));
        }

        @Test
        @DisplayName("given uuid format id when getting then returns book")
        void givenUuidFormatId_whenGetting_thenReturnsBook() throws Exception {
            // Given
            String uuid = "550e8400-e29b-41d4-a716-446655440000";
            BookResponse book = createBookResponse(uuid, "UUID Book", List.of("Author"));
            when(libraryService.getBook(uuid, TEST_USER_ID)).thenReturn(book);

            // When & Then
            mockMvc.perform(get("/api/books/" + uuid).with(jwt().jwt(j -> j.subject(TEST_USER_ID))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(uuid));

            verify(libraryService).getBook(uuid, TEST_USER_ID);
        }
    }

    // ============ DELETE /api/books/{id} ============

    @Nested
    @DisplayName("DELETE /api/books/{id}")
    class DeleteBook {

        @Test
        @DisplayName("given existing book when deleting then returns no content")
        void givenExistingBook_whenDeleting_thenReturnsNoContent() throws Exception {
            // Given
            doNothing().when(libraryService).deleteBook("123", TEST_USER_ID);

            // When & Then
            mockMvc.perform(delete("/api/books/123").with(jwt().jwt(j -> j.subject(TEST_USER_ID))))
                    .andExpect(status().isNoContent());

            verify(libraryService).deleteBook("123", TEST_USER_ID);
        }
    }

    // ============ GET /api/books/{id}/cover ============

    @Nested
    @DisplayName("GET /api/books/{id}/cover")
    class GetBookCover {

        @Test
        @DisplayName("given book with cover when getting cover then returns image")
        void givenBookWithCover_whenGettingCover_thenReturnsImage() throws Exception {
            // Given
            byte[] coverData = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0};
            when(libraryService.getBookCover("123", TEST_USER_ID)).thenReturn(coverData);

            // When & Then
            mockMvc.perform(get("/api/books/123/cover").with(jwt().jwt(j -> j.subject(TEST_USER_ID))))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.IMAGE_JPEG))
                    .andExpect(content().bytes(coverData));

            verify(libraryService).getBookCover("123", TEST_USER_ID);
        }
    }

    // ============ GET /api/books/{id}/content ============

    @Nested
    @DisplayName("GET /api/books/{id}/content")
    class GetBookContent {

        @Test
        @DisplayName("given existing book when getting content then returns tokenized content")
        void givenExistingBook_whenGettingContent_thenReturnsTokenizedContent() throws Exception {
            // Given
            BookContentResponse content = createBookContentResponse();
            when(libraryService.getBookContent("123", TEST_USER_ID)).thenReturn(content);

            // When & Then
            mockMvc.perform(get("/api/books/123/content").with(jwt().jwt(j -> j.subject(TEST_USER_ID))))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.bookHash").value("sha256:abc123def456"))
                    .andExpect(jsonPath("$.totalTokens").value(2))
                    .andExpect(jsonPath("$.chapters", hasSize(1)));

            verify(libraryService).getBookContent("123", TEST_USER_ID);
        }

        @Test
        @DisplayName("given book content when getting then returns complete token structure")
        void givenBookContent_whenGetting_thenReturnsCompleteTokenStructure() throws Exception {
            // Given
            BookContentResponse content = createBookContentResponse();
            when(libraryService.getBookContent("123", TEST_USER_ID)).thenReturn(content);

            // When & Then
            mockMvc.perform(get("/api/books/123/content").with(jwt().jwt(j -> j.subject(TEST_USER_ID))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.chapters[0].chapterId").value("chapter-1"))
                    .andExpect(jsonPath("$.chapters[0].title").value("Introduction"))
                    .andExpect(jsonPath("$.chapters[0].order").value(1))
                    .andExpect(jsonPath("$.chapters[0].tokens", hasSize(2)))
                    .andExpect(jsonPath("$.chapters[0].tokens[0].word").value("Hello"))
                    .andExpect(jsonPath("$.chapters[0].tokens[0].orpIndex").value(1))
                    .andExpect(jsonPath("$.chapters[0].tokens[0].position").value(0))
                    .andExpect(jsonPath("$.chapters[0].tokens[1].word").value("world."))
                    .andExpect(jsonPath("$.chapters[0].tokens[1].sentenceEnd").value(true))
                    .andExpect(jsonPath("$.chapters[0].tokens[1].paragraphEnd").value(true));
        }

        @Test
        @DisplayName("given book with multiple chapters when getting content then returns all chapters")
        void givenBookWithMultipleChapters_whenGettingContent_thenReturnsAllChapters() throws Exception {
            // Given
            TokenizedChapterResponse chapter1 = TokenizedChapterResponse.builder()
                    .chapterId("ch-1")
                    .title("Chapter One")
                    .order(1)
                    .tokens(List.of(RSVPTokenResponse.builder()
                            .word("First").orpIndex(1).position(0).build()))
                    .build();

            TokenizedChapterResponse chapter2 = TokenizedChapterResponse.builder()
                    .chapterId("ch-2")
                    .title("Chapter Two")
                    .order(2)
                    .tokens(List.of(RSVPTokenResponse.builder()
                            .word("Second").orpIndex(2).position(1).build()))
                    .build();

            BookContentResponse content = BookContentResponse.builder()
                    .bookHash("sha256:multi")
                    .chapters(List.of(chapter1, chapter2))
                    .totalTokens(2)
                    .build();
            when(libraryService.getBookContent("123", TEST_USER_ID)).thenReturn(content);

            // When & Then
            mockMvc.perform(get("/api/books/123/content").with(jwt().jwt(j -> j.subject(TEST_USER_ID))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.chapters", hasSize(2)))
                    .andExpect(jsonPath("$.chapters[0].title").value("Chapter One"))
                    .andExpect(jsonPath("$.chapters[1].title").value("Chapter Two"));
        }

        @Test
        @DisplayName("given tokens with delays when getting content then returns delay values")
        void givenTokensWithDelays_whenGettingContent_thenReturnsDelayValues() throws Exception {
            // Given
            RSVPTokenResponse shortWord = RSVPTokenResponse.builder()
                    .word("a").orpIndex(0).delayMs(0).position(0).build();
            RSVPTokenResponse longWord = RSVPTokenResponse.builder()
                    .word("extraordinario").orpIndex(4).delayMs(100).position(1).build();
            RSVPTokenResponse punctuatedWord = RSVPTokenResponse.builder()
                    .word("Hello,").orpIndex(1).delayMs(80).position(2).build();

            TokenizedChapterResponse chapter = TokenizedChapterResponse.builder()
                    .chapterId("ch-1")
                    .title("Test")
                    .order(1)
                    .tokens(List.of(shortWord, longWord, punctuatedWord))
                    .build();

            BookContentResponse content = BookContentResponse.builder()
                    .bookHash("sha256:delays")
                    .chapters(List.of(chapter))
                    .totalTokens(3)
                    .build();
            when(libraryService.getBookContent("123", TEST_USER_ID)).thenReturn(content);

            // When & Then
            mockMvc.perform(get("/api/books/123/content").with(jwt().jwt(j -> j.subject(TEST_USER_ID))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.chapters[0].tokens[0].delayMs").value(0))
                    .andExpect(jsonPath("$.chapters[0].tokens[1].delayMs").value(100))
                    .andExpect(jsonPath("$.chapters[0].tokens[2].delayMs").value(80));
        }
    }
}
