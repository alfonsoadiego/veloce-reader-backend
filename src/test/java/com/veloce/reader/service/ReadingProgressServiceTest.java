package com.veloce.reader.service;

import com.veloce.reader.domain.entity.Book;
import com.veloce.reader.domain.entity.ReadingProgress;
import com.veloce.reader.dto.request.UpdateProgressRequest;
import com.veloce.reader.dto.response.ReadingProgressResponse;
import com.veloce.reader.exception.BookNotFoundException;
import com.veloce.reader.exception.ProgressNotFoundException;
import com.veloce.reader.repository.BookRepository;
import com.veloce.reader.repository.ReadingProgressRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Comprehensive tests for ReadingProgressService.
 * Tests cover progress retrieval, updates, deletions, and calculations.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ReadingProgressService Tests")
class ReadingProgressServiceTest {

    private static final String TEST_USER = "test-user";

    @Mock
    private ReadingProgressRepository progressRepository;

    @Mock
    private BookRepository bookRepository;

    @InjectMocks
    private ReadingProgressService progressService;

    @Captor
    private ArgumentCaptor<ReadingProgress> progressCaptor;

    private static final String BOOK_ID = "book-123";
    private static final String CHAPTER_ID = "chapter-1";
    private static final int DEFAULT_WPM = 300;
    private static final int TOTAL_WORDS = 10000;

    private Book testBook;
    private ReadingProgress testProgress;
    private UpdateProgressRequest testRequest;

    @BeforeEach
    void setUp() {
        testBook = Book.builder()
                .id(BOOK_ID)
                .title("Test Book")
                .authors(List.of("Test Author"))
                .language("en")
                .fileHash("sha256:abc123")
                .totalWords(TOTAL_WORDS)
                .userId(TEST_USER)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        testProgress = ReadingProgress.builder()
                .id("progress-123")
                .bookId(BOOK_ID)
                .userId(TEST_USER)
                .position(1000)
                .chapterId(CHAPTER_ID)
                .percentage(10.0)
                .wpm(DEFAULT_WPM)
                .estimatedMinutesRemaining(30)
                .lastReadAt(Instant.now())
                .build();

        testRequest = UpdateProgressRequest.builder()
                .position(2000)
                .chapterId(CHAPTER_ID)
                .wpm(DEFAULT_WPM)
                .build();
    }

    // ==================== GET PROGRESS TESTS ====================

    @Nested
    @DisplayName("getProgress Tests")
    class GetProgressTests {

        @Test
        @DisplayName("given existing progress when getProgress then returns progress response")
        void givenExistingProgress_whenGetProgress_thenReturnsProgressResponse() {
            // Given
            when(bookRepository.existsByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(true);
            when(progressRepository.findByBookIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(testProgress));

            // When
            ReadingProgressResponse response = progressService.getProgress(BOOK_ID, TEST_USER);

            // Then
            assertThat(response).isNotNull();
            assertThat(response.getBookId()).isEqualTo(BOOK_ID);
            assertThat(response.getPosition()).isEqualTo(1000);
            assertThat(response.getChapterId()).isEqualTo(CHAPTER_ID);
            assertThat(response.getPercentage()).isEqualTo(10.0);
            assertThat(response.getWpm()).isEqualTo(DEFAULT_WPM);
            assertThat(response.getEstimatedMinutesRemaining()).isEqualTo(30);
            verify(progressRepository).findByBookIdAndUserId(BOOK_ID, TEST_USER);
        }

        @Test
        @DisplayName("given no existing progress when getProgress then returns default zero progress")
        void givenNoExistingProgress_whenGetProgress_thenReturnsDefaultZeroProgress() {
            // Given
            when(bookRepository.existsByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(true);
            when(progressRepository.findByBookIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.empty());

            // When
            ReadingProgressResponse response = progressService.getProgress(BOOK_ID, TEST_USER);

            // Then
            assertThat(response).isNotNull();
            assertThat(response.getBookId()).isEqualTo(BOOK_ID);
            assertThat(response.getPosition()).isZero();
            assertThat(response.getPercentage()).isZero();
            assertThat(response.getWpm()).isEqualTo(300); // Default WPM
            verify(progressRepository).findByBookIdAndUserId(BOOK_ID, TEST_USER);
        }

        @Test
        @DisplayName("given non-existent book when getProgress then throws BookNotFoundException")
        void givenNonExistentBook_whenGetProgress_thenThrowsBookNotFoundException() {
            // Given
            when(bookRepository.existsByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(false);

            // When/Then
            assertThatThrownBy(() -> progressService.getProgress(BOOK_ID, TEST_USER))
                    .isInstanceOf(BookNotFoundException.class)
                    .hasMessageContaining(BOOK_ID);
            verify(progressRepository, never()).findByBookIdAndUserId(anyString(), anyString());
        }

        @Test
        @DisplayName("given detailed progress entity when getProgress then maps all fields correctly")
        void givenDetailedProgressEntity_whenGetProgress_thenMapsAllFieldsCorrectly() {
            // Given
            Instant lastReadAt = Instant.parse("2024-01-15T10:30:00Z");
            ReadingProgress detailedProgress = ReadingProgress.builder()
                    .id("progress-456")
                    .bookId("book-456")
                    .userId(TEST_USER)
                    .position(5000)
                    .chapterId("chapter-5")
                    .percentage(50.0)
                    .wpm(400)
                    .estimatedMinutesRemaining(15)
                    .lastReadAt(lastReadAt)
                    .build();
            when(bookRepository.existsByIdAndUserId("book-456", TEST_USER)).thenReturn(true);
            when(progressRepository.findByBookIdAndUserId("book-456", TEST_USER)).thenReturn(Optional.of(detailedProgress));

            // When
            ReadingProgressResponse response = progressService.getProgress("book-456", TEST_USER);

            // Then
            assertThat(response.getBookId()).isEqualTo("book-456");
            assertThat(response.getPosition()).isEqualTo(5000);
            assertThat(response.getChapterId()).isEqualTo("chapter-5");
            assertThat(response.getPercentage()).isEqualTo(50.0);
            assertThat(response.getWpm()).isEqualTo(400);
            assertThat(response.getEstimatedMinutesRemaining()).isEqualTo(15);
            assertThat(response.getLastReadAt()).isEqualTo(lastReadAt);
        }

        @Test
        @DisplayName("given multiple books with progress when getProgress then returns correct progress for each book")
        void givenMultipleBooksWithProgress_whenGetProgress_thenReturnsCorrectProgressForEachBook() {
            // Given
            String bookId1 = "book-aaa";
            String bookId2 = "book-bbb";

            ReadingProgress progress1 = ReadingProgress.builder()
                    .bookId(bookId1)
                    .userId(TEST_USER)
                    .position(100)
                    .chapterId("ch-1")
                    .percentage(10.0)
                    .wpm(200)
                    .estimatedMinutesRemaining(45)
                    .lastReadAt(Instant.now())
                    .build();

            ReadingProgress progress2 = ReadingProgress.builder()
                    .bookId(bookId2)
                    .userId(TEST_USER)
                    .position(500)
                    .chapterId("ch-5")
                    .percentage(50.0)
                    .wpm(350)
                    .estimatedMinutesRemaining(10)
                    .lastReadAt(Instant.now())
                    .build();

            when(bookRepository.existsByIdAndUserId(bookId1, TEST_USER)).thenReturn(true);
            when(bookRepository.existsByIdAndUserId(bookId2, TEST_USER)).thenReturn(true);
            when(progressRepository.findByBookIdAndUserId(bookId1, TEST_USER)).thenReturn(Optional.of(progress1));
            when(progressRepository.findByBookIdAndUserId(bookId2, TEST_USER)).thenReturn(Optional.of(progress2));

            // When
            ReadingProgressResponse response1 = progressService.getProgress(bookId1, TEST_USER);
            ReadingProgressResponse response2 = progressService.getProgress(bookId2, TEST_USER);

            // Then
            assertThat(response1.getBookId()).isEqualTo(bookId1);
            assertThat(response1.getPosition()).isEqualTo(100);
            assertThat(response2.getBookId()).isEqualTo(bookId2);
            assertThat(response2.getPosition()).isEqualTo(500);
        }
    }

    // ==================== UPDATE PROGRESS TESTS ====================

    @Nested
    @DisplayName("updateProgress Tests")
    class UpdateProgressTests {

        @Test
        @DisplayName("given existing progress when updateProgress then updates progress successfully")
        void givenExistingProgress_whenUpdateProgress_thenUpdatesProgressSuccessfully() {
            // Given
            when(bookRepository.findByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(testBook));
            when(progressRepository.findByBookIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(testProgress));
            when(progressRepository.save(any(ReadingProgress.class))).thenAnswer(i -> i.getArgument(0));

            // When
            ReadingProgressResponse response = progressService.updateProgress(BOOK_ID, testRequest, TEST_USER);

            // Then
            assertThat(response).isNotNull();
            assertThat(response.getPosition()).isEqualTo(2000);
            verify(progressRepository).save(progressCaptor.capture());
            ReadingProgress savedProgress = progressCaptor.getValue();
            assertThat(savedProgress.getPosition()).isEqualTo(2000);
        }

        @Test
        @DisplayName("given no existing progress when updateProgress then creates new progress")
        void givenNoExistingProgress_whenUpdateProgress_thenCreatesNewProgress() {
            // Given
            when(bookRepository.findByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(testBook));
            when(progressRepository.findByBookIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.empty());
            when(progressRepository.save(any(ReadingProgress.class))).thenAnswer(i -> i.getArgument(0));

            // When
            ReadingProgressResponse response = progressService.updateProgress(BOOK_ID, testRequest, TEST_USER);

            // Then
            assertThat(response).isNotNull();
            assertThat(response.getBookId()).isEqualTo(BOOK_ID);
            verify(progressRepository).save(progressCaptor.capture());
            ReadingProgress savedProgress = progressCaptor.getValue();
            assertThat(savedProgress.getBookId()).isEqualTo(BOOK_ID);
            assertThat(savedProgress.getPosition()).isEqualTo(2000);
        }

        @Test
        @DisplayName("given non-existent book when updateProgress then throws BookNotFoundException")
        void givenNonExistentBook_whenUpdateProgress_thenThrowsBookNotFoundException() {
            // Given
            when(bookRepository.findByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.empty());

            // When/Then
            assertThatThrownBy(() -> progressService.updateProgress(BOOK_ID, testRequest, TEST_USER))
                    .isInstanceOf(BookNotFoundException.class)
                    .hasMessageContaining(BOOK_ID);
            verify(progressRepository, never()).save(any());
        }

        @Test
        @DisplayName("given new WPM value when updateProgress then updates WPM correctly")
        void givenNewWpmValue_whenUpdateProgress_thenUpdatesWpmCorrectly() {
            // Given
            UpdateProgressRequest request = UpdateProgressRequest.builder()
                    .position(1000)
                    .chapterId(CHAPTER_ID)
                    .wpm(450)
                    .build();
            when(bookRepository.findByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(testBook));
            when(progressRepository.findByBookIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(testProgress));
            when(progressRepository.save(any(ReadingProgress.class))).thenAnswer(i -> i.getArgument(0));

            // When
            ReadingProgressResponse response = progressService.updateProgress(BOOK_ID, request, TEST_USER);

            // Then
            assertThat(response.getWpm()).isEqualTo(450);
            verify(progressRepository).save(progressCaptor.capture());
            assertThat(progressCaptor.getValue().getWpm()).isEqualTo(450);
        }

        @Test
        @DisplayName("given new chapter ID when updateProgress then updates chapter ID correctly")
        void givenNewChapterId_whenUpdateProgress_thenUpdatesChapterIdCorrectly() {
            // Given
            UpdateProgressRequest request = UpdateProgressRequest.builder()
                    .position(5000)
                    .chapterId("chapter-10")
                    .wpm(DEFAULT_WPM)
                    .build();
            when(bookRepository.findByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(testBook));
            when(progressRepository.findByBookIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(testProgress));
            when(progressRepository.save(any(ReadingProgress.class))).thenAnswer(i -> i.getArgument(0));

            // When
            ReadingProgressResponse response = progressService.updateProgress(BOOK_ID, request, TEST_USER);

            // Then
            assertThat(response.getChapterId()).isEqualTo("chapter-10");
            verify(progressRepository).save(progressCaptor.capture());
            assertThat(progressCaptor.getValue().getChapterId()).isEqualTo("chapter-10");
        }

        @Test
        @DisplayName("given valid request when updateProgress then sets lastReadAt timestamp")
        void givenValidRequest_whenUpdateProgress_thenSetsLastReadAtTimestamp() {
            // Given
            Instant beforeUpdate = Instant.now();
            when(bookRepository.findByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(testBook));
            when(progressRepository.findByBookIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(testProgress));
            when(progressRepository.save(any(ReadingProgress.class))).thenAnswer(i -> i.getArgument(0));

            // When
            progressService.updateProgress(BOOK_ID, testRequest, TEST_USER);

            // Then
            verify(progressRepository).save(progressCaptor.capture());
            ReadingProgress savedProgress = progressCaptor.getValue();
            assertThat(savedProgress.getLastReadAt()).isNotNull();
            assertThat(savedProgress.getLastReadAt()).isAfterOrEqualTo(beforeUpdate);
        }
    }

    // ==================== PERCENTAGE CALCULATION TESTS ====================

    @Nested
    @DisplayName("Percentage Calculation Tests")
    class PercentageCalculationTests {

        @ParameterizedTest
        @DisplayName("given various positions when updateProgress then calculates percentage correctly")
        @CsvSource({
                "0, 10000, 0.0",
                "1000, 10000, 10.0",
                "2500, 10000, 25.0",
                "5000, 10000, 50.0",
                "7500, 10000, 75.0",
                "10000, 10000, 100.0"
        })
        void givenVariousPositions_whenUpdateProgress_thenCalculatesPercentageCorrectly(int position, int totalWords, double expectedPercentage) {
            // Given
            Book book = Book.builder()
                    .id(BOOK_ID)
                    .title("Test")
                    .totalWords(totalWords)
                    .language("en")
                    .fileHash("hash")
                    .userId(TEST_USER)
                    .createdAt(Instant.now())
                    .updatedAt(Instant.now())
                    .build();
            UpdateProgressRequest request = UpdateProgressRequest.builder()
                    .position(position)
                    .chapterId(CHAPTER_ID)
                    .wpm(DEFAULT_WPM)
                    .build();
            when(bookRepository.findByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(book));
            when(progressRepository.findByBookIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.empty());
            when(progressRepository.save(any(ReadingProgress.class))).thenAnswer(i -> i.getArgument(0));

            // When
            ReadingProgressResponse response = progressService.updateProgress(BOOK_ID, request, TEST_USER);

            // Then
            assertThat(response.getPercentage()).isEqualTo(expectedPercentage);
        }

        @Test
        @DisplayName("given book with zero total words when updateProgress then returns zero percentage")
        void givenBookWithZeroTotalWords_whenUpdateProgress_thenReturnsZeroPercentage() {
            // Given
            Book emptyBook = Book.builder()
                    .id(BOOK_ID)
                    .title("Empty Book")
                    .totalWords(0)
                    .language("en")
                    .fileHash("hash")
                    .userId(TEST_USER)
                    .createdAt(Instant.now())
                    .updatedAt(Instant.now())
                    .build();
            when(bookRepository.findByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(emptyBook));
            when(progressRepository.findByBookIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.empty());
            when(progressRepository.save(any(ReadingProgress.class))).thenAnswer(i -> i.getArgument(0));

            // When
            ReadingProgressResponse response = progressService.updateProgress(BOOK_ID, testRequest, TEST_USER);

            // Then
            assertThat(response.getPercentage()).isEqualTo(0.0);
        }

        @Test
        @DisplayName("given position resulting in fractional percentage when updateProgress then calculates correctly")
        void givenPositionResultingInFractionalPercentage_whenUpdateProgress_thenCalculatesCorrectly() {
            // Given
            Book book = Book.builder()
                    .id(BOOK_ID)
                    .title("Test")
                    .totalWords(3000)
                    .language("en")
                    .fileHash("hash")
                    .userId(TEST_USER)
                    .createdAt(Instant.now())
                    .updatedAt(Instant.now())
                    .build();
            UpdateProgressRequest request = UpdateProgressRequest.builder()
                    .position(1000)
                    .chapterId(CHAPTER_ID)
                    .wpm(DEFAULT_WPM)
                    .build();
            when(bookRepository.findByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(book));
            when(progressRepository.findByBookIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.empty());
            when(progressRepository.save(any(ReadingProgress.class))).thenAnswer(i -> i.getArgument(0));

            // When
            ReadingProgressResponse response = progressService.updateProgress(BOOK_ID, request, TEST_USER);

            // Then
            assertThat(response.getPercentage()).isCloseTo(33.33, within(0.01));
        }
    }

    // ==================== ESTIMATED TIME CALCULATION TESTS ====================

    @Nested
    @DisplayName("Estimated Time Calculation Tests")
    class EstimatedTimeCalculationTests {

        @ParameterizedTest
        @DisplayName("given various positions and WPM when updateProgress then calculates estimated minutes correctly")
        @CsvSource({
                "0, 10000, 300, 33",    // 10000 / 300 = 33.33 -> 33
                "5000, 10000, 300, 16", // 5000 / 300 = 16.67 -> 16
                "9000, 10000, 300, 3",  // 1000 / 300 = 3.33 -> 3
                "10000, 10000, 300, 0", // 0 / 300 = 0
                "0, 10000, 500, 20",    // 10000 / 500 = 20
                "0, 10000, 200, 50"     // 10000 / 200 = 50
        })
        void givenVariousPositionsAndWpm_whenUpdateProgress_thenCalculatesEstimatedMinutesCorrectly(
                int position, int totalWords, int wpm, int expectedMinutes) {
            // Given
            Book book = Book.builder()
                    .id(BOOK_ID)
                    .title("Test")
                    .totalWords(totalWords)
                    .language("en")
                    .fileHash("hash")
                    .userId(TEST_USER)
                    .createdAt(Instant.now())
                    .updatedAt(Instant.now())
                    .build();
            UpdateProgressRequest request = UpdateProgressRequest.builder()
                    .position(position)
                    .chapterId(CHAPTER_ID)
                    .wpm(wpm)
                    .build();
            when(bookRepository.findByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(book));
            when(progressRepository.findByBookIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.empty());
            when(progressRepository.save(any(ReadingProgress.class))).thenAnswer(i -> i.getArgument(0));

            // When
            ReadingProgressResponse response = progressService.updateProgress(BOOK_ID, request, TEST_USER);

            // Then
            assertThat(response.getEstimatedMinutesRemaining()).isEqualTo(expectedMinutes);
        }

        @Test
        @DisplayName("given zero WPM when updateProgress then returns zero estimated time")
        void givenZeroWpm_whenUpdateProgress_thenReturnsZeroEstimatedTime() {
            // Given - Note: This tests edge case handling, though validation should prevent WPM = 0
            Book book = testBook;
            UpdateProgressRequest request = UpdateProgressRequest.builder()
                    .position(1000)
                    .chapterId(CHAPTER_ID)
                    .wpm(0) // Edge case
                    .build();
            when(bookRepository.findByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(book));
            when(progressRepository.findByBookIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.empty());
            when(progressRepository.save(any(ReadingProgress.class))).thenAnswer(i -> i.getArgument(0));

            // When
            ReadingProgressResponse response = progressService.updateProgress(BOOK_ID, request, TEST_USER);

            // Then
            assertThat(response.getEstimatedMinutesRemaining()).isEqualTo(0);
        }

        @Test
        @DisplayName("given position at end of book when updateProgress then returns zero estimated time")
        void givenPositionAtEndOfBook_whenUpdateProgress_thenReturnsZeroEstimatedTime() {
            // Given
            UpdateProgressRequest request = UpdateProgressRequest.builder()
                    .position(TOTAL_WORDS)
                    .chapterId("last-chapter")
                    .wpm(DEFAULT_WPM)
                    .build();
            when(bookRepository.findByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(testBook));
            when(progressRepository.findByBookIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.empty());
            when(progressRepository.save(any(ReadingProgress.class))).thenAnswer(i -> i.getArgument(0));

            // When
            ReadingProgressResponse response = progressService.updateProgress(BOOK_ID, request, TEST_USER);

            // Then
            assertThat(response.getEstimatedMinutesRemaining()).isEqualTo(0);
            assertThat(response.getPercentage()).isEqualTo(100.0);
        }

        @Test
        @DisplayName("given high WPM reader when updateProgress then calculates time correctly")
        void givenHighWpmReader_whenUpdateProgress_thenCalculatesTimeCorrectly() {
            // Given
            UpdateProgressRequest request = UpdateProgressRequest.builder()
                    .position(0)
                    .chapterId(CHAPTER_ID)
                    .wpm(1000) // Very fast reader
                    .build();
            when(bookRepository.findByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(testBook));
            when(progressRepository.findByBookIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.empty());
            when(progressRepository.save(any(ReadingProgress.class))).thenAnswer(i -> i.getArgument(0));

            // When
            ReadingProgressResponse response = progressService.updateProgress(BOOK_ID, request, TEST_USER);

            // Then
            // 10000 words / 1000 wpm = 10 minutes
            assertThat(response.getEstimatedMinutesRemaining()).isEqualTo(10);
        }
    }

    // ==================== DELETE PROGRESS TESTS ====================

    @Nested
    @DisplayName("deleteProgress Tests")
    class DeleteProgressTests {

        @Test
        @DisplayName("given existing progress when deleteProgress then deletes progress successfully")
        void givenExistingProgress_whenDeleteProgress_thenDeletesProgressSuccessfully() {
            // Given
            when(bookRepository.existsByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(true);

            // When
            progressService.deleteProgress(BOOK_ID, TEST_USER);

            // Then
            verify(progressRepository).deleteByBookIdAndUserId(BOOK_ID, TEST_USER);
        }

        @Test
        @DisplayName("given no existing progress when deleteProgress then still succeeds (idempotent)")
        void givenNoExistingProgress_whenDeleteProgress_thenSucceedsIdempotent() {
            // Given
            when(bookRepository.existsByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(true);

            // When - should not throw
            progressService.deleteProgress(BOOK_ID, TEST_USER);

            // Then
            verify(progressRepository).deleteByBookIdAndUserId(BOOK_ID, TEST_USER);
        }

        @Test
        @DisplayName("given non-existent book when deleteProgress then throws BookNotFoundException")
        void givenNonExistentBook_whenDeleteProgress_thenThrowsBookNotFoundException() {
            // Given
            when(bookRepository.existsByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(false);

            // When/Then
            assertThatThrownBy(() -> progressService.deleteProgress(BOOK_ID, TEST_USER))
                    .isInstanceOf(BookNotFoundException.class)
                    .hasMessageContaining(BOOK_ID);
            verify(progressRepository, never()).deleteByBookIdAndUserId(anyString(), anyString());
        }

        @Test
        @DisplayName("given multiple books when deleteProgress then only deletes specified book progress")
        void givenMultipleBooks_whenDeleteProgress_thenOnlyDeletesSpecifiedBookProgress() {
            // Given
            String bookId1 = "book-1";
            String bookId2 = "book-2";
            when(bookRepository.existsByIdAndUserId(bookId1, TEST_USER)).thenReturn(true);

            // When
            progressService.deleteProgress(bookId1, TEST_USER);

            // Then
            verify(progressRepository).deleteByBookIdAndUserId(bookId1, TEST_USER);
            verify(progressRepository, never()).deleteByBookIdAndUserId(eq(bookId2), anyString());
        }
    }

    // ==================== MULTIPLE BOOKS TESTS ====================

    @Nested
    @DisplayName("Multiple Books Tests")
    class MultipleBooksTests {

        @Test
        @DisplayName("given multiple books when updateProgress then handles each book independently")
        void givenMultipleBooks_whenUpdateProgress_thenHandlesEachBookIndependently() {
            // Given
            String bookId1 = "book-1";
            String bookId2 = "book-2";

            Book book1 = Book.builder()
                    .id(bookId1)
                    .title("Book 1")
                    .totalWords(5000)
                    .language("en")
                    .fileHash("hash1")
                    .userId(TEST_USER)
                    .createdAt(Instant.now())
                    .updatedAt(Instant.now())
                    .build();

            Book book2 = Book.builder()
                    .id(bookId2)
                    .title("Book 2")
                    .totalWords(20000)
                    .language("en")
                    .fileHash("hash2")
                    .userId(TEST_USER)
                    .createdAt(Instant.now())
                    .updatedAt(Instant.now())
                    .build();

            UpdateProgressRequest request1 = UpdateProgressRequest.builder()
                    .position(2500)
                    .chapterId("ch-1")
                    .wpm(250)
                    .build();

            UpdateProgressRequest request2 = UpdateProgressRequest.builder()
                    .position(10000)
                    .chapterId("ch-10")
                    .wpm(400)
                    .build();

            when(bookRepository.findByIdAndUserId(bookId1, TEST_USER)).thenReturn(Optional.of(book1));
            when(bookRepository.findByIdAndUserId(bookId2, TEST_USER)).thenReturn(Optional.of(book2));
            when(progressRepository.findByBookIdAndUserId(anyString(), eq(TEST_USER))).thenReturn(Optional.empty());
            when(progressRepository.save(any(ReadingProgress.class))).thenAnswer(i -> i.getArgument(0));

            // When
            ReadingProgressResponse response1 = progressService.updateProgress(bookId1, request1, TEST_USER);
            ReadingProgressResponse response2 = progressService.updateProgress(bookId2, request2, TEST_USER);

            // Then
            assertThat(response1.getBookId()).isEqualTo(bookId1);
            assertThat(response1.getPosition()).isEqualTo(2500);
            assertThat(response1.getPercentage()).isEqualTo(50.0);
            assertThat(response1.getEstimatedMinutesRemaining()).isEqualTo(10); // 2500 / 250

            assertThat(response2.getBookId()).isEqualTo(bookId2);
            assertThat(response2.getPosition()).isEqualTo(10000);
            assertThat(response2.getPercentage()).isEqualTo(50.0);
            assertThat(response2.getEstimatedMinutesRemaining()).isEqualTo(25); // 10000 / 400
        }

        @Test
        @DisplayName("given multiple books with progress when getProgress then retrieves correct progress for each")
        void givenMultipleBooksWithProgress_whenGetProgress_thenRetrievesCorrectProgressForEach() {
            // Given
            String bookId1 = "book-alpha";
            String bookId2 = "book-beta";

            ReadingProgress progress1 = ReadingProgress.builder()
                    .bookId(bookId1)
                    .userId(TEST_USER)
                    .position(100)
                    .chapterId("ch-1")
                    .percentage(10.0)
                    .wpm(300)
                    .estimatedMinutesRemaining(30)
                    .lastReadAt(Instant.now())
                    .build();

            ReadingProgress progress2 = ReadingProgress.builder()
                    .bookId(bookId2)
                    .userId(TEST_USER)
                    .position(900)
                    .chapterId("ch-9")
                    .percentage(90.0)
                    .wpm(400)
                    .estimatedMinutesRemaining(3)
                    .lastReadAt(Instant.now())
                    .build();

            when(bookRepository.existsByIdAndUserId(bookId1, TEST_USER)).thenReturn(true);
            when(bookRepository.existsByIdAndUserId(bookId2, TEST_USER)).thenReturn(true);
            when(progressRepository.findByBookIdAndUserId(bookId1, TEST_USER)).thenReturn(Optional.of(progress1));
            when(progressRepository.findByBookIdAndUserId(bookId2, TEST_USER)).thenReturn(Optional.of(progress2));

            // When
            ReadingProgressResponse response1 = progressService.getProgress(bookId1, TEST_USER);
            ReadingProgressResponse response2 = progressService.getProgress(bookId2, TEST_USER);

            // Then
            assertThat(response1.getBookId()).isEqualTo(bookId1);
            assertThat(response1.getPercentage()).isEqualTo(10.0);

            assertThat(response2.getBookId()).isEqualTo(bookId2);
            assertThat(response2.getPercentage()).isEqualTo(90.0);
        }
    }

    // ==================== EDGE CASES AND BOUNDARY TESTS ====================

    @Nested
    @DisplayName("Edge Cases and Boundary Tests")
    class EdgeCasesTests {

        @Test
        @DisplayName("given position at beginning of book when updateProgress then handles correctly")
        void givenPositionAtBeginningOfBook_whenUpdateProgress_thenHandlesCorrectly() {
            // Given
            UpdateProgressRequest request = UpdateProgressRequest.builder()
                    .position(0)
                    .chapterId("chapter-1")
                    .wpm(DEFAULT_WPM)
                    .build();
            when(bookRepository.findByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(testBook));
            when(progressRepository.findByBookIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.empty());
            when(progressRepository.save(any(ReadingProgress.class))).thenAnswer(i -> i.getArgument(0));

            // When
            ReadingProgressResponse response = progressService.updateProgress(BOOK_ID, request, TEST_USER);

            // Then
            assertThat(response.getPosition()).isEqualTo(0);
            assertThat(response.getPercentage()).isEqualTo(0.0);
            assertThat(response.getEstimatedMinutesRemaining()).isEqualTo(33); // 10000 / 300
        }

        @Test
        @DisplayName("given large book with many words when updateProgress then handles correctly")
        void givenLargeBookWithManyWords_whenUpdateProgress_thenHandlesCorrectly() {
            // Given
            int largeWordCount = 500000; // Large novel
            Book largeBook = Book.builder()
                    .id(BOOK_ID)
                    .title("Large Book")
                    .totalWords(largeWordCount)
                    .language("en")
                    .fileHash("hash")
                    .userId(TEST_USER)
                    .createdAt(Instant.now())
                    .updatedAt(Instant.now())
                    .build();
            UpdateProgressRequest request = UpdateProgressRequest.builder()
                    .position(250000)
                    .chapterId("chapter-50")
                    .wpm(300)
                    .build();
            when(bookRepository.findByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(largeBook));
            when(progressRepository.findByBookIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.empty());
            when(progressRepository.save(any(ReadingProgress.class))).thenAnswer(i -> i.getArgument(0));

            // When
            ReadingProgressResponse response = progressService.updateProgress(BOOK_ID, request, TEST_USER);

            // Then
            assertThat(response.getPercentage()).isEqualTo(50.0);
            assertThat(response.getEstimatedMinutesRemaining()).isEqualTo(833); // 250000 / 300
        }

        @Test
        @DisplayName("given position exactly at total words when updateProgress then handles correctly")
        void givenPositionExactlyAtTotalWords_whenUpdateProgress_thenHandlesCorrectly() {
            // Given
            UpdateProgressRequest request = UpdateProgressRequest.builder()
                    .position(TOTAL_WORDS) // Exactly at end
                    .chapterId("last-chapter")
                    .wpm(DEFAULT_WPM)
                    .build();
            when(bookRepository.findByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(testBook));
            when(progressRepository.findByBookIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.empty());
            when(progressRepository.save(any(ReadingProgress.class))).thenAnswer(i -> i.getArgument(0));

            // When
            ReadingProgressResponse response = progressService.updateProgress(BOOK_ID, request, TEST_USER);

            // Then
            assertThat(response.getPercentage()).isEqualTo(100.0);
            assertThat(response.getEstimatedMinutesRemaining()).isEqualTo(0);
        }

        @Test
        @DisplayName("given position beyond total words when updateProgress then calculates over hundred percent")
        void givenPositionBeyondTotalWords_whenUpdateProgress_thenCalculatesOverHundredPercent() {
            // Given
            UpdateProgressRequest request = UpdateProgressRequest.builder()
                    .position(TOTAL_WORDS + 1000) // Beyond end
                    .chapterId("extra-chapter")
                    .wpm(DEFAULT_WPM)
                    .build();
            when(bookRepository.findByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(testBook));
            when(progressRepository.findByBookIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.empty());
            when(progressRepository.save(any(ReadingProgress.class))).thenAnswer(i -> i.getArgument(0));

            // When
            ReadingProgressResponse response = progressService.updateProgress(BOOK_ID, request, TEST_USER);

            // Then
            // Percentage can exceed 100% in this edge case
            assertThat(response.getPercentage()).isGreaterThan(100.0);
        }

        @Test
        @DisplayName("given minimum valid WPM when updateProgress then handles correctly")
        void givenMinimumValidWpm_whenUpdateProgress_thenHandlesCorrectly() {
            // Given
            UpdateProgressRequest request = UpdateProgressRequest.builder()
                    .position(5000)
                    .chapterId(CHAPTER_ID)
                    .wpm(50) // Minimum valid WPM according to validation
                    .build();
            when(bookRepository.findByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(testBook));
            when(progressRepository.findByBookIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.empty());
            when(progressRepository.save(any(ReadingProgress.class))).thenAnswer(i -> i.getArgument(0));

            // When
            ReadingProgressResponse response = progressService.updateProgress(BOOK_ID, request, TEST_USER);

            // Then
            assertThat(response.getWpm()).isEqualTo(50);
            assertThat(response.getEstimatedMinutesRemaining()).isEqualTo(100); // 5000 / 50
        }

        @Test
        @DisplayName("given existing progress when updateProgress then preserves existing ID")
        void givenExistingProgress_whenUpdateProgress_thenPreservesExistingId() {
            // Given
            String existingId = "existing-progress-id";
            ReadingProgress existingProgress = ReadingProgress.builder()
                    .id(existingId)
                    .bookId(BOOK_ID)
                    .userId(TEST_USER)
                    .position(500)
                    .chapterId("old-chapter")
                    .percentage(5.0)
                    .wpm(200)
                    .estimatedMinutesRemaining(40)
                    .lastReadAt(Instant.now().minusSeconds(3600))
                    .build();
            when(bookRepository.findByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(testBook));
            when(progressRepository.findByBookIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(existingProgress));
            when(progressRepository.save(any(ReadingProgress.class))).thenAnswer(i -> i.getArgument(0));

            // When
            progressService.updateProgress(BOOK_ID, testRequest, TEST_USER);

            // Then
            verify(progressRepository).save(progressCaptor.capture());
            ReadingProgress savedProgress = progressCaptor.getValue();
            assertThat(savedProgress.getId()).isEqualTo(existingId);
        }

        @ParameterizedTest
        @DisplayName("given various valid WPM values when updateProgress then handles correctly")
        @ValueSource(ints = {50, 100, 200, 300, 400, 500, 750, 1000})
        void givenVariousValidWpmValues_whenUpdateProgress_thenHandlesCorrectly(int wpm) {
            // Given
            UpdateProgressRequest request = UpdateProgressRequest.builder()
                    .position(5000)
                    .chapterId(CHAPTER_ID)
                    .wpm(wpm)
                    .build();
            when(bookRepository.findByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(testBook));
            when(progressRepository.findByBookIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.empty());
            when(progressRepository.save(any(ReadingProgress.class))).thenAnswer(i -> i.getArgument(0));

            // When
            ReadingProgressResponse response = progressService.updateProgress(BOOK_ID, request, TEST_USER);

            // Then
            assertThat(response.getWpm()).isEqualTo(wpm);
            int expectedMinutes = 5000 / wpm; // Remaining words / wpm
            assertThat(response.getEstimatedMinutesRemaining()).isEqualTo(expectedMinutes);
        }
    }

    // ==================== REPOSITORY INTERACTION VERIFICATION TESTS ====================

    @Nested
    @DisplayName("Repository Interaction Tests")
    class RepositoryInteractionTests {

        @Test
        @DisplayName("given valid update request when updateProgress then calls save exactly once")
        void givenValidUpdateRequest_whenUpdateProgress_thenCallsSaveExactlyOnce() {
            // Given
            when(bookRepository.findByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(testBook));
            when(progressRepository.findByBookIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.empty());
            when(progressRepository.save(any(ReadingProgress.class))).thenAnswer(i -> i.getArgument(0));

            // When
            progressService.updateProgress(BOOK_ID, testRequest, TEST_USER);

            // Then
            verify(progressRepository, times(1)).save(any(ReadingProgress.class));
        }

        @Test
        @DisplayName("given valid update request when updateProgress then verifies book exists first")
        void givenValidUpdateRequest_whenUpdateProgress_thenVerifiesBookExistsFirst() {
            // Given
            when(bookRepository.findByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.of(testBook));
            when(progressRepository.findByBookIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(Optional.empty());
            when(progressRepository.save(any(ReadingProgress.class))).thenAnswer(i -> i.getArgument(0));

            // When
            progressService.updateProgress(BOOK_ID, testRequest, TEST_USER);

            // Then
            verify(bookRepository).findByIdAndUserId(BOOK_ID, TEST_USER);
        }

        @Test
        @DisplayName("given existing book when deleteProgress then verifies book exists and deletes")
        void givenExistingBook_whenDeleteProgress_thenVerifiesBookExistsAndDeletes() {
            // Given
            when(bookRepository.existsByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(true);

            // When
            progressService.deleteProgress(BOOK_ID, TEST_USER);

            // Then
            verify(bookRepository).existsByIdAndUserId(BOOK_ID, TEST_USER);
            verify(progressRepository).deleteByBookIdAndUserId(BOOK_ID, TEST_USER);
        }

        @Test
        @DisplayName("given non-existent book when deleteProgress then does not call deleteByBookId")
        void givenNonExistentBook_whenDeleteProgress_thenDoesNotCallDeleteByBookId() {
            // Given
            when(bookRepository.existsByIdAndUserId(BOOK_ID, TEST_USER)).thenReturn(false);

            // When/Then
            assertThatThrownBy(() -> progressService.deleteProgress(BOOK_ID, TEST_USER))
                    .isInstanceOf(BookNotFoundException.class);
            verify(progressRepository, never()).deleteByBookIdAndUserId(anyString(), anyString());
        }
    }
}
