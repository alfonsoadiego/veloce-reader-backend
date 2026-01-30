package com.veloce.reader.service;

import com.veloce.reader.domain.entity.Book;
import com.veloce.reader.domain.model.Chapter;
import com.veloce.reader.domain.model.EpubMetadata;
import com.veloce.reader.domain.model.ParsedEpub;
import com.veloce.reader.dto.response.BookContentResponse;
import com.veloce.reader.dto.response.BookResponse;
import com.veloce.reader.exception.BookDuplicateException;
import com.veloce.reader.exception.BookNotFoundException;
import com.veloce.reader.repository.BookRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Unit tests for LibraryService.
 * Tests book management operations including listing, retrieval, upload, and deletion.
 */
@ExtendWith(MockitoExtension.class)
class LibraryServiceTest {

    private static final String TEST_USER = "test-user";

    @Mock
    private BookRepository bookRepository;

    @Mock
    private EpubParserService epubParserService;

    @Mock
    private EpubValidationService epubValidationService;

    @Mock
    private StorageService storageService;

    @Mock
    private TextProcessorService textProcessorService;

    @InjectMocks
    private LibraryService libraryService;

    // Test data
    private Book testBook;
    private ParsedEpub testParsedEpub;
    private EpubMetadata testMetadata;
    private List<Chapter> testChapters;

    @BeforeEach
    void setUp() {
        // Create test metadata
        testMetadata = new EpubMetadata(
                "Test Book Title",
                List.of("John Author", "Jane Writer"),
                "en",
                "Test Publisher",
                "A great test book about testing.",
                "978-1234567890"
        );

        // Create test chapters
        testChapters = List.of(
                new Chapter("chapter-1", "Chapter 1", 0, "<p>Content 1</p>", "Content 1", 2),
                new Chapter("chapter-2", "Chapter 2", 1, "<p>Content 2</p>", "Content 2", 2)
        );

        // Create test parsed EPUB
        testParsedEpub = new ParsedEpub(
                testMetadata,
                testChapters,
                4,
                "sha256:abcdef1234567890abcdef1234567890abcdef1234567890abcdef1234567890",
                null,  // coverData
                null   // coverMediaType
        );

        // Create test book entity
        testBook = Book.builder()
                .id("book-uuid-123")
                .title("Test Book Title")
                .authors(new ArrayList<>(List.of("John Author", "Jane Writer")))
                .language("en")
                .publisher("Test Publisher")
                .description("A great test book about testing.")
                .isbn("978-1234567890")
                .fileHash("sha256:abcdef1234567890abcdef1234567890abcdef1234567890abcdef1234567890")
                .totalWords(4)
                .coverUrl("/api/books/book-uuid-123/cover")
                .userId(TEST_USER)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
    }

    // ============================================================================
    // getAllBooks Tests
    // ============================================================================

    @Nested
    @DisplayName("getAllBooks()")
    class GetAllBooks {

        @Test
        @DisplayName("given empty library when getAllBooks then returns empty list")
        void givenEmptyLibrary_whenGetAllBooks_thenReturnsEmptyList() {
            // Given
            when(bookRepository.findByUserId(TEST_USER)).thenReturn(Collections.emptyList());

            // When
            List<BookResponse> result = libraryService.getAllBooks(TEST_USER);

            // Then
            assertThat(result).isEmpty();
            verify(bookRepository).findByUserId(TEST_USER);
        }

        @Test
        @DisplayName("given library with books when getAllBooks then returns list of books")
        void givenLibraryWithBooks_whenGetAllBooks_thenReturnsListOfBooks() {
            // Given
            Book book1 = createTestBook("book-1", "First Book");
            Book book2 = createTestBook("book-2", "Second Book");
            when(bookRepository.findByUserId(TEST_USER)).thenReturn(List.of(book1, book2));

            // When
            List<BookResponse> result = libraryService.getAllBooks(TEST_USER);

            // Then
            assertThat(result).hasSize(2);
            assertThat(result.get(0).getTitle()).isEqualTo("First Book");
            assertThat(result.get(1).getTitle()).isEqualTo("Second Book");
        }

        @Test
        @DisplayName("given book with all fields when getAllBooks then maps all fields correctly")
        void givenBookWithAllFields_whenGetAllBooks_thenMapsAllFieldsCorrectly() {
            // Given
            when(bookRepository.findByUserId(TEST_USER)).thenReturn(List.of(testBook));

            // When
            List<BookResponse> result = libraryService.getAllBooks(TEST_USER);

            // Then
            assertThat(result).hasSize(1);
            BookResponse response = result.get(0);
            assertThat(response.getId()).isEqualTo(testBook.getId());
            assertThat(response.getTitle()).isEqualTo(testBook.getTitle());
            assertThat(response.getAuthors()).isEqualTo(testBook.getAuthors());
            assertThat(response.getLanguage()).isEqualTo(testBook.getLanguage());
            assertThat(response.getPublisher()).isEqualTo(testBook.getPublisher());
            assertThat(response.getDescription()).isEqualTo(testBook.getDescription());
            assertThat(response.getIsbn()).isEqualTo(testBook.getIsbn());
            assertThat(response.getCoverUrl()).isEqualTo(testBook.getCoverUrl());
            assertThat(response.getFileHash()).isEqualTo(testBook.getFileHash());
            assertThat(response.getTotalWords()).isEqualTo(testBook.getTotalWords());
            assertThat(response.getCreatedAt()).isEqualTo(testBook.getCreatedAt());
            assertThat(response.getUpdatedAt()).isEqualTo(testBook.getUpdatedAt());
        }

        @Test
        @DisplayName("given library with one book when getAllBooks then returns single book")
        void givenLibraryWithOneBook_whenGetAllBooks_thenReturnsSingleBook() {
            // Given
            when(bookRepository.findByUserId(TEST_USER)).thenReturn(List.of(testBook));

            // When
            List<BookResponse> result = libraryService.getAllBooks(TEST_USER);

            // Then
            assertThat(result).hasSize(1);
            assertThat(result.get(0).getId()).isEqualTo(testBook.getId());
        }
    }

    // ============================================================================
    // getBook Tests
    // ============================================================================

    @Nested
    @DisplayName("getBook()")
    class GetBook {

        @Test
        @DisplayName("given existing book when getBook then returns book")
        void givenExistingBook_whenGetBook_thenReturnsBook() {
            // Given
            when(bookRepository.findByIdAndUserId("book-uuid-123", TEST_USER)).thenReturn(Optional.of(testBook));

            // When
            BookResponse result = libraryService.getBook("book-uuid-123", TEST_USER);

            // Then
            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo("book-uuid-123");
            assertThat(result.getTitle()).isEqualTo("Test Book Title");
        }

        @Test
        @DisplayName("given non-existent book when getBook then throws BookNotFoundException")
        void givenNonExistentBook_whenGetBook_thenThrowsBookNotFoundException() {
            // Given
            when(bookRepository.findByIdAndUserId("non-existent-id", TEST_USER)).thenReturn(Optional.empty());

            // When & Then
            assertThatThrownBy(() -> libraryService.getBook("non-existent-id", TEST_USER))
                    .isInstanceOf(BookNotFoundException.class)
                    .hasMessageContaining("non-existent-id");
        }

        @Test
        @DisplayName("given existing book with all fields when getBook then maps all fields correctly")
        void givenExistingBookWithAllFields_whenGetBook_thenMapsAllFieldsCorrectly() {
            // Given
            when(bookRepository.findByIdAndUserId("book-uuid-123", TEST_USER)).thenReturn(Optional.of(testBook));

            // When
            BookResponse result = libraryService.getBook("book-uuid-123", TEST_USER);

            // Then
            assertThat(result.getId()).isEqualTo(testBook.getId());
            assertThat(result.getTitle()).isEqualTo(testBook.getTitle());
            assertThat(result.getAuthors()).containsExactlyElementsOf(testBook.getAuthors());
            assertThat(result.getLanguage()).isEqualTo(testBook.getLanguage());
            assertThat(result.getPublisher()).isEqualTo(testBook.getPublisher());
            assertThat(result.getDescription()).isEqualTo(testBook.getDescription());
            assertThat(result.getIsbn()).isEqualTo(testBook.getIsbn());
            assertThat(result.getTotalWords()).isEqualTo(testBook.getTotalWords());
        }

        @Test
        @DisplayName("given specific book ID when getBook then calls repository with correct ID")
        void givenSpecificBookId_whenGetBook_thenCallsRepositoryWithCorrectId() {
            // Given
            when(bookRepository.findByIdAndUserId("specific-book-id", TEST_USER)).thenReturn(Optional.of(testBook));

            // When
            libraryService.getBook("specific-book-id", TEST_USER);

            // Then
            verify(bookRepository).findByIdAndUserId("specific-book-id", TEST_USER);
        }
    }

    // ============================================================================
    // uploadBook Tests
    // ============================================================================

    @Nested
    @DisplayName("uploadBook()")
    class UploadBook {

        @Test
        @DisplayName("given valid EPUB file when uploadBook then uploads successfully")
        void givenValidEpubFile_whenUploadBook_thenUploadsSuccessfully() throws IOException {
            // Given
            MockMultipartFile file = createMockEpubFile();
            when(epubParserService.parse(any(InputStream.class), anyString())).thenReturn(testParsedEpub);
            when(bookRepository.existsByFileHashAndUserId(anyString(), eq(TEST_USER))).thenReturn(false);
            when(bookRepository.save(any(Book.class))).thenAnswer(invocation -> {
                Book book = invocation.getArgument(0);
                book.setId("new-book-id");
                book.setCreatedAt(Instant.now());
                book.setUpdatedAt(Instant.now());
                return book;
            });

            // When
            BookResponse result = libraryService.uploadBook(file, TEST_USER);

            // Then
            assertThat(result).isNotNull();
            assertThat(result.getTitle()).isEqualTo("Test Book Title");
            assertThat(result.getAuthors()).containsExactly("John Author", "Jane Writer");
            verify(storageService).storeBook(anyString(), any(InputStream.class));
        }

        @Test
        @DisplayName("given duplicate book when uploadBook then throws BookDuplicateException")
        void givenDuplicateBook_whenUploadBook_thenThrowsBookDuplicateException() throws IOException {
            // Given
            MockMultipartFile file = createMockEpubFile();
            when(epubParserService.parse(any(InputStream.class), anyString())).thenReturn(testParsedEpub);
            when(bookRepository.existsByFileHashAndUserId(testParsedEpub.fileHash(), TEST_USER)).thenReturn(true);

            // When & Then
            assertThatThrownBy(() -> libraryService.uploadBook(file, TEST_USER))
                    .isInstanceOf(BookDuplicateException.class)
                    .hasMessageContaining(testParsedEpub.fileHash());
        }

        @Test
        @DisplayName("given EPUB file when uploadBook then parses file correctly")
        void givenEpubFile_whenUploadBook_thenParsesFileCorrectly() throws IOException {
            // Given
            MockMultipartFile file = createMockEpubFile();
            when(epubParserService.parse(any(InputStream.class), anyString())).thenReturn(testParsedEpub);
            when(bookRepository.existsByFileHashAndUserId(anyString(), eq(TEST_USER))).thenReturn(false);
            when(bookRepository.save(any(Book.class))).thenAnswer(invocation -> {
                Book book = invocation.getArgument(0);
                book.setId("new-book-id");
                return book;
            });

            // When
            libraryService.uploadBook(file, TEST_USER);

            // Then
            verify(epubParserService).parse(any(InputStream.class), anyString());
        }

        @Test
        @DisplayName("given valid EPUB when uploadBook then saves book to repository with correct data")
        void givenValidEpub_whenUploadBook_thenSavesBookToRepositoryWithCorrectData() throws IOException {
            // Given
            MockMultipartFile file = createMockEpubFile();
            when(epubParserService.parse(any(InputStream.class), anyString())).thenReturn(testParsedEpub);
            when(bookRepository.existsByFileHashAndUserId(anyString(), eq(TEST_USER))).thenReturn(false);
            when(bookRepository.save(any(Book.class))).thenAnswer(invocation -> {
                Book book = invocation.getArgument(0);
                book.setId("new-book-id");
                return book;
            });

            // When
            libraryService.uploadBook(file, TEST_USER);

            // Then
            ArgumentCaptor<Book> bookCaptor = ArgumentCaptor.forClass(Book.class);
            verify(bookRepository, times(2)).save(bookCaptor.capture());

            Book savedBook = bookCaptor.getAllValues().get(0);
            assertThat(savedBook.getTitle()).isEqualTo(testMetadata.title());
            assertThat(savedBook.getAuthors()).containsExactlyElementsOf(testMetadata.authors());
            assertThat(savedBook.getLanguage()).isEqualTo(testMetadata.language());
            assertThat(savedBook.getPublisher()).isEqualTo(testMetadata.publisher());
            assertThat(savedBook.getDescription()).isEqualTo(testMetadata.description());
            assertThat(savedBook.getIsbn()).isEqualTo(testMetadata.isbn());
            assertThat(savedBook.getFileHash()).isEqualTo(testParsedEpub.fileHash());
            assertThat(savedBook.getTotalWords()).isEqualTo(testParsedEpub.totalWords());
            assertThat(savedBook.getUserId()).isEqualTo(TEST_USER);
        }

        @Test
        @DisplayName("given valid EPUB when uploadBook then stores book file after saving to database")
        void givenValidEpub_whenUploadBook_thenStoresBookFileAfterSavingToDatabase() throws IOException {
            // Given
            MockMultipartFile file = createMockEpubFile();
            when(epubParserService.parse(any(InputStream.class), anyString())).thenReturn(testParsedEpub);
            when(bookRepository.existsByFileHashAndUserId(anyString(), eq(TEST_USER))).thenReturn(false);
            when(bookRepository.save(any(Book.class))).thenAnswer(invocation -> {
                Book book = invocation.getArgument(0);
                book.setId("new-book-id");
                return book;
            });

            // When
            libraryService.uploadBook(file, TEST_USER);

            // Then
            verify(storageService).storeBook(eq("new-book-id"), any(InputStream.class));
        }

        @Test
        @DisplayName("given valid EPUB when uploadBook then sets cover URL after storing book")
        void givenValidEpub_whenUploadBook_thenSetsCoverUrlAfterStoringBook() throws IOException {
            // Given
            MockMultipartFile file = createMockEpubFile();
            when(epubParserService.parse(any(InputStream.class), anyString())).thenReturn(testParsedEpub);
            when(bookRepository.existsByFileHashAndUserId(anyString(), eq(TEST_USER))).thenReturn(false);
            when(bookRepository.save(any(Book.class))).thenAnswer(invocation -> {
                Book book = invocation.getArgument(0);
                if (book.getId() == null) {
                    book.setId("new-book-id");
                }
                return book;
            });

            // When
            BookResponse result = libraryService.uploadBook(file, TEST_USER);

            // Then
            assertThat(result.getCoverUrl()).isEqualTo("/api/books/new-book-id/cover");
        }

        @Test
        @DisplayName("given IOException during upload when uploadBook then throws RuntimeException")
        void givenIOExceptionDuringUpload_whenUploadBook_thenThrowsRuntimeException() throws IOException {
            // Given
            MultipartFile file = mock(MultipartFile.class);
            when(file.getInputStream()).thenThrow(new IOException("File read error"));

            // When & Then
            assertThatThrownBy(() -> libraryService.uploadBook(file, TEST_USER))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Error uploading book");
        }

        @Test
        @DisplayName("given book with empty authors list when uploadBook then handles correctly")
        void givenBookWithEmptyAuthorsList_whenUploadBook_thenHandlesCorrectly() throws IOException {
            // Given
            MockMultipartFile file = createMockEpubFile();
            EpubMetadata metadataNoAuthors = new EpubMetadata(
                    "Book Without Authors",
                    List.of(),
                    "en",
                    null,
                    null,
                    null
            );
            ParsedEpub parsedEpubNoAuthors = new ParsedEpub(
                    metadataNoAuthors,
                    testChapters,
                    4,
                    "sha256:bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",
                    null,  // coverData
                    null   // coverMediaType
            );

            when(epubParserService.parse(any(InputStream.class), anyString())).thenReturn(parsedEpubNoAuthors);
            when(bookRepository.existsByFileHashAndUserId(anyString(), eq(TEST_USER))).thenReturn(false);
            when(bookRepository.save(any(Book.class))).thenAnswer(invocation -> {
                Book book = invocation.getArgument(0);
                book.setId("new-book-id");
                return book;
            });

            // When
            BookResponse result = libraryService.uploadBook(file, TEST_USER);

            // Then
            assertThat(result.getAuthors()).isEmpty();
        }
    }

    // ============================================================================
    // deleteBook Tests
    // ============================================================================

    @Nested
    @DisplayName("deleteBook()")
    class DeleteBook {

        @Test
        @DisplayName("given existing book when deleteBook then deletes book")
        void givenExistingBook_whenDeleteBook_thenDeletesBook() {
            // Given
            when(bookRepository.existsByIdAndUserId("book-uuid-123", TEST_USER)).thenReturn(true);

            // When
            libraryService.deleteBook("book-uuid-123", TEST_USER);

            // Then
            verify(storageService).deleteBook("book-uuid-123");
            verify(bookRepository).deleteById("book-uuid-123");
        }

        @Test
        @DisplayName("given non-existent book when deleteBook then throws BookNotFoundException")
        void givenNonExistentBook_whenDeleteBook_thenThrowsBookNotFoundException() {
            // Given
            when(bookRepository.existsByIdAndUserId("non-existent-id", TEST_USER)).thenReturn(false);

            // When & Then
            assertThatThrownBy(() -> libraryService.deleteBook("non-existent-id", TEST_USER))
                    .isInstanceOf(BookNotFoundException.class)
                    .hasMessageContaining("non-existent-id");
        }

        @Test
        @DisplayName("given existing book when deleteBook then deletes from storage before repository")
        void givenExistingBook_whenDeleteBook_thenDeletesFromStorageBeforeRepository() {
            // Given
            when(bookRepository.existsByIdAndUserId("book-uuid-123", TEST_USER)).thenReturn(true);

            // When
            libraryService.deleteBook("book-uuid-123", TEST_USER);

            // Then
            var inOrder = inOrder(storageService, bookRepository);
            inOrder.verify(storageService).deleteBook("book-uuid-123");
            inOrder.verify(bookRepository).deleteById("book-uuid-123");
        }

        @Test
        @DisplayName("given non-existent book when deleteBook then does not call storage delete")
        void givenNonExistentBook_whenDeleteBook_thenDoesNotCallStorageDelete() {
            // Given
            when(bookRepository.existsByIdAndUserId("non-existent-id", TEST_USER)).thenReturn(false);

            // When & Then
            assertThrows(BookNotFoundException.class,
                    () -> libraryService.deleteBook("non-existent-id", TEST_USER));

            verify(storageService, never()).deleteBook(anyString());
        }

        @Test
        @DisplayName("given book ID when deleteBook then verifies book existence before deletion")
        void givenBookId_whenDeleteBook_thenVerifiesBookExistenceBeforeDeletion() {
            // Given
            when(bookRepository.existsByIdAndUserId("book-uuid-123", TEST_USER)).thenReturn(true);

            // When
            libraryService.deleteBook("book-uuid-123", TEST_USER);

            // Then
            verify(bookRepository).existsByIdAndUserId("book-uuid-123", TEST_USER);
        }
    }

    // ============================================================================
    // getBookContent Tests
    // ============================================================================

    @Nested
    @DisplayName("getBookContent()")
    class GetBookContent {

        @Test
        @DisplayName("given existing book when getBookContent then returns tokenized content")
        void givenExistingBook_whenGetBookContent_thenReturnsTokenizedContent() throws IOException {
            // Given
            BookContentResponse mockContent = createMockBookContentResponse();
            InputStream mockStream = new ByteArrayInputStream(new byte[0]);

            when(bookRepository.findByIdAndUserId("book-uuid-123", TEST_USER)).thenReturn(Optional.of(testBook));
            when(storageService.loadBook("book-uuid-123")).thenReturn(mockStream);
            when(epubParserService.parse(any(InputStream.class), anyString())).thenReturn(testParsedEpub);
            when(textProcessorService.tokenize(testParsedEpub)).thenReturn(mockContent);

            // When
            BookContentResponse result = libraryService.getBookContent("book-uuid-123", TEST_USER);

            // Then
            assertThat(result).isNotNull();
            assertThat(result.getBookHash()).isEqualTo(testParsedEpub.fileHash());
        }

        @Test
        @DisplayName("given non-existent book when getBookContent then throws BookNotFoundException")
        void givenNonExistentBook_whenGetBookContent_thenThrowsBookNotFoundException() {
            // Given
            when(bookRepository.findByIdAndUserId("non-existent-id", TEST_USER)).thenReturn(Optional.empty());

            // When & Then
            assertThatThrownBy(() -> libraryService.getBookContent("non-existent-id", TEST_USER))
                    .isInstanceOf(BookNotFoundException.class)
                    .hasMessageContaining("non-existent-id");
        }

        @Test
        @DisplayName("given existing book when getBookContent then loads book from storage")
        void givenExistingBook_whenGetBookContent_thenLoadsBookFromStorage() throws IOException {
            // Given
            BookContentResponse mockContent = createMockBookContentResponse();
            InputStream mockStream = new ByteArrayInputStream(new byte[0]);

            when(bookRepository.findByIdAndUserId("book-uuid-123", TEST_USER)).thenReturn(Optional.of(testBook));
            when(storageService.loadBook("book-uuid-123")).thenReturn(mockStream);
            when(epubParserService.parse(any(InputStream.class), anyString())).thenReturn(testParsedEpub);
            when(textProcessorService.tokenize(testParsedEpub)).thenReturn(mockContent);

            // When
            libraryService.getBookContent("book-uuid-123", TEST_USER);

            // Then
            verify(storageService).loadBook("book-uuid-123");
        }

        @Test
        @DisplayName("given existing book when getBookContent then parses loaded EPUB content")
        void givenExistingBook_whenGetBookContent_thenParsesLoadedEpubContent() throws IOException {
            // Given
            BookContentResponse mockContent = createMockBookContentResponse();
            InputStream mockStream = new ByteArrayInputStream(new byte[0]);

            when(bookRepository.findByIdAndUserId("book-uuid-123", TEST_USER)).thenReturn(Optional.of(testBook));
            when(storageService.loadBook("book-uuid-123")).thenReturn(mockStream);
            when(epubParserService.parse(any(InputStream.class), anyString())).thenReturn(testParsedEpub);
            when(textProcessorService.tokenize(testParsedEpub)).thenReturn(mockContent);

            // When
            libraryService.getBookContent("book-uuid-123", TEST_USER);

            // Then
            verify(epubParserService).parse(any(InputStream.class), anyString());
        }

        @Test
        @DisplayName("given existing book when getBookContent then tokenizes parsed EPUB")
        void givenExistingBook_whenGetBookContent_thenTokenizesParsedEpub() throws IOException {
            // Given
            BookContentResponse mockContent = createMockBookContentResponse();
            InputStream mockStream = new ByteArrayInputStream(new byte[0]);

            when(bookRepository.findByIdAndUserId("book-uuid-123", TEST_USER)).thenReturn(Optional.of(testBook));
            when(storageService.loadBook("book-uuid-123")).thenReturn(mockStream);
            when(epubParserService.parse(any(InputStream.class), anyString())).thenReturn(testParsedEpub);
            when(textProcessorService.tokenize(testParsedEpub)).thenReturn(mockContent);

            // When
            libraryService.getBookContent("book-uuid-123", TEST_USER);

            // Then
            verify(textProcessorService).tokenize(testParsedEpub);
        }

        @Test
        @DisplayName("given storage failure when getBookContent then throws RuntimeException")
        void givenStorageFailure_whenGetBookContent_thenThrowsRuntimeException() {
            // Given
            when(bookRepository.findByIdAndUserId("book-uuid-123", TEST_USER)).thenReturn(Optional.of(testBook));
            when(storageService.loadBook("book-uuid-123"))
                    .thenThrow(new RuntimeException("Could not load book"));

            // When & Then
            assertThatThrownBy(() -> libraryService.getBookContent("book-uuid-123", TEST_USER))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("Could not load book");
        }
    }

    // ============================================================================
    // getBookCover Tests
    // ============================================================================

    @Nested
    @DisplayName("getBookCover()")
    class GetBookCover {

        @Test
        @DisplayName("given existing book when getBookCover then returns cover bytes")
        void givenExistingBook_whenGetBookCover_thenReturnsCoverBytes() {
            // Given
            byte[] coverBytes = "fake image data".getBytes();
            when(bookRepository.existsByIdAndUserId("book-uuid-123", TEST_USER)).thenReturn(true);
            when(storageService.loadCover("book-uuid-123")).thenReturn(coverBytes);

            // When
            byte[] result = libraryService.getBookCover("book-uuid-123", TEST_USER);

            // Then
            assertThat(result).isEqualTo(coverBytes);
        }

        @Test
        @DisplayName("given non-existent book when getBookCover then throws BookNotFoundException")
        void givenNonExistentBook_whenGetBookCover_thenThrowsBookNotFoundException() {
            // Given
            when(bookRepository.existsByIdAndUserId("non-existent-id", TEST_USER)).thenReturn(false);

            // When & Then
            assertThatThrownBy(() -> libraryService.getBookCover("non-existent-id", TEST_USER))
                    .isInstanceOf(BookNotFoundException.class)
                    .hasMessageContaining("non-existent-id");
        }

        @Test
        @DisplayName("given existing book when getBookCover then loads cover from storage service")
        void givenExistingBook_whenGetBookCover_thenLoadsCoverFromStorageService() {
            // Given
            when(bookRepository.existsByIdAndUserId("book-uuid-123", TEST_USER)).thenReturn(true);
            when(storageService.loadCover("book-uuid-123")).thenReturn(new byte[0]);

            // When
            libraryService.getBookCover("book-uuid-123", TEST_USER);

            // Then
            verify(storageService).loadCover("book-uuid-123");
        }

        @Test
        @DisplayName("given non-existent book when getBookCover then does not call storage")
        void givenNonExistentBook_whenGetBookCover_thenDoesNotCallStorage() {
            // Given
            when(bookRepository.existsByIdAndUserId("non-existent-id", TEST_USER)).thenReturn(false);

            // When & Then
            assertThrows(BookNotFoundException.class,
                    () -> libraryService.getBookCover("non-existent-id", TEST_USER));

            verify(storageService, never()).loadCover(anyString());
        }
    }

    // ============================================================================
    // Edge Cases and Integration Scenarios
    // ============================================================================

    @Nested
    @DisplayName("Edge Cases")
    class EdgeCases {

        @Test
        @DisplayName("given book with null optional fields when getBook then handles correctly")
        void givenBookWithNullOptionalFields_whenGetBook_thenHandlesCorrectly() {
            // Given
            Book bookWithNulls = Book.builder()
                    .id("book-nulls")
                    .title("Minimal Book")
                    .authors(new ArrayList<>())
                    .language("en")
                    .publisher(null)
                    .description(null)
                    .isbn(null)
                    .fileHash("sha256:minimal")
                    .totalWords(100)
                    .coverUrl(null)
                    .userId(TEST_USER)
                    .createdAt(Instant.now())
                    .updatedAt(Instant.now())
                    .build();

            when(bookRepository.findByIdAndUserId("book-nulls", TEST_USER)).thenReturn(Optional.of(bookWithNulls));

            // When
            BookResponse result = libraryService.getBook("book-nulls", TEST_USER);

            // Then
            assertThat(result.getPublisher()).isNull();
            assertThat(result.getDescription()).isNull();
            assertThat(result.getIsbn()).isNull();
            assertThat(result.getCoverUrl()).isNull();
        }

        @Test
        @DisplayName("given large number of books when getAllBooks then handles correctly")
        void givenLargeNumberOfBooks_whenGetAllBooks_thenHandlesCorrectly() {
            // Given
            List<Book> manyBooks = new ArrayList<>();
            for (int i = 0; i < 1000; i++) {
                manyBooks.add(createTestBook("book-" + i, "Book " + i));
            }
            when(bookRepository.findByUserId(TEST_USER)).thenReturn(manyBooks);

            // When
            List<BookResponse> result = libraryService.getAllBooks(TEST_USER);

            // Then
            assertThat(result).hasSize(1000);
        }

        @Test
        @DisplayName("given book with multiple authors when getBook then handles correctly")
        void givenBookWithMultipleAuthors_whenGetBook_thenHandlesCorrectly() {
            // Given
            Book multiAuthorBook = Book.builder()
                    .id("multi-author")
                    .title("Collaborative Work")
                    .authors(new ArrayList<>(List.of("Author 1", "Author 2", "Author 3", "Author 4")))
                    .language("en")
                    .fileHash("sha256:multi")
                    .totalWords(500)
                    .userId(TEST_USER)
                    .createdAt(Instant.now())
                    .updatedAt(Instant.now())
                    .build();

            when(bookRepository.findByIdAndUserId("multi-author", TEST_USER)).thenReturn(Optional.of(multiAuthorBook));

            // When
            BookResponse result = libraryService.getBook("multi-author", TEST_USER);

            // Then
            assertThat(result.getAuthors()).hasSize(4);
            assertThat(result.getAuthors()).containsExactly("Author 1", "Author 2", "Author 3", "Author 4");
        }

        @Test
        @DisplayName("given book with very long description when getBook then handles correctly")
        void givenBookWithVeryLongDescription_whenGetBook_thenHandlesCorrectly() {
            // Given
            String longDescription = "A".repeat(10000);
            Book bookWithLongDesc = Book.builder()
                    .id("long-desc")
                    .title("Book with Long Description")
                    .authors(new ArrayList<>(List.of("Author")))
                    .language("en")
                    .description(longDescription)
                    .fileHash("sha256:longdesc")
                    .totalWords(100)
                    .userId(TEST_USER)
                    .createdAt(Instant.now())
                    .updatedAt(Instant.now())
                    .build();

            when(bookRepository.findByIdAndUserId("long-desc", TEST_USER)).thenReturn(Optional.of(bookWithLongDesc));

            // When
            BookResponse result = libraryService.getBook("long-desc", TEST_USER);

            // Then
            assertThat(result.getDescription()).hasSize(10000);
        }

        @Test
        @DisplayName("given book with special characters in title when getBook then handles correctly")
        void givenBookWithSpecialCharactersInTitle_whenGetBook_thenHandlesCorrectly() {
            // Given
            Book specialCharBook = Book.builder()
                    .id("special-char")
                    .title("Book: A Tale of \"Quotes\" & <Special> Characters!")
                    .authors(new ArrayList<>(List.of("Author")))
                    .language("en")
                    .fileHash("sha256:special")
                    .totalWords(100)
                    .userId(TEST_USER)
                    .createdAt(Instant.now())
                    .updatedAt(Instant.now())
                    .build();

            when(bookRepository.findByIdAndUserId("special-char", TEST_USER)).thenReturn(Optional.of(specialCharBook));

            // When
            BookResponse result = libraryService.getBook("special-char", TEST_USER);

            // Then
            assertThat(result.getTitle()).isEqualTo("Book: A Tale of \"Quotes\" & <Special> Characters!");
        }
    }

    // ============================================================================
    // Helper Methods
    // ============================================================================

    private Book createTestBook(String id, String title) {
        return Book.builder()
                .id(id)
                .title(title)
                .authors(new ArrayList<>(List.of("Test Author")))
                .language("en")
                .fileHash("sha256:" + id)
                .totalWords(100)
                .userId(TEST_USER)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
    }

    private MockMultipartFile createMockEpubFile() {
        return new MockMultipartFile(
                "file",
                "test-book.epub",
                "application/epub+zip",
                "fake epub content".getBytes()
        );
    }

    private BookContentResponse createMockBookContentResponse() {
        BookContentResponse.RSVPTokenResponse token = BookContentResponse.RSVPTokenResponse.builder()
                .word("Test")
                .orpIndex(1)
                .delayMs(0)
                .isParagraphEnd(false)
                .isSentenceEnd(false)
                .position(0)
                .chapterId("chapter-1")
                .build();

        BookContentResponse.TokenizedChapterResponse chapter = BookContentResponse.TokenizedChapterResponse.builder()
                .chapterId("chapter-1")
                .title("Chapter 1")
                .order(0)
                .tokens(List.of(token))
                .build();

        return BookContentResponse.builder()
                .bookHash(testParsedEpub.fileHash())
                .chapters(List.of(chapter))
                .totalTokens(1)
                .build();
    }
}
