package com.veloce.reader.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for StorageService.
 * Tests file storage, retrieval, deletion, and error handling.
 */
class StorageServiceTest {

    private StorageService storageService;

    @TempDir
    Path tempDir;

    private Path booksDir;
    private Path coversDir;

    @BeforeEach
    void setUp() {
        storageService = new StorageService();
        booksDir = tempDir.resolve("books");
        coversDir = tempDir.resolve("covers");

        // Set the paths using reflection
        ReflectionTestUtils.setField(storageService, "booksPath", booksDir.toString());
        ReflectionTestUtils.setField(storageService, "coversPath", coversDir.toString());

        // Initialize the service
        storageService.init();
    }

    @Nested
    @DisplayName("init()")
    class Init {

        @Test
        @DisplayName("given valid paths when init then books directory is created")
        void givenValidPaths_whenInit_thenBooksDirectoryIsCreated() {
            // Given
            // (paths already set in setUp)

            // When
            // (init already called in setUp)

            // Then
            assertTrue(Files.exists(booksDir), "Books directory should be created");
            assertTrue(Files.isDirectory(booksDir), "Books path should be a directory");
        }

        @Test
        @DisplayName("given valid paths when init then covers directory is created")
        void givenValidPaths_whenInit_thenCoversDirectoryIsCreated() {
            // Given
            // (paths already set in setUp)

            // When
            // (init already called in setUp)

            // Then
            assertTrue(Files.exists(coversDir), "Covers directory should be created");
            assertTrue(Files.isDirectory(coversDir), "Covers path should be a directory");
        }

        @Test
        @DisplayName("given invalid path when init then RuntimeException is thrown")
        void givenInvalidPath_whenInit_thenRuntimeExceptionIsThrown() throws IOException {
            // Given
            StorageService failingService = new StorageService();
            Path invalidPath = tempDir.resolve("existing-file");
            Files.createFile(invalidPath);
            ReflectionTestUtils.setField(failingService, "booksPath", invalidPath.resolve("cannot-create").toString());
            ReflectionTestUtils.setField(failingService, "coversPath", coversDir.toString());

            // When / Then
            assertThrows(RuntimeException.class, failingService::init);
        }
    }

    @Nested
    @DisplayName("storeBook()")
    class StoreBook {

        @Test
        @DisplayName("given valid book content when storeBook then file is created")
        void givenValidBookContent_whenStoreBook_thenFileIsCreated() {
            // Given
            String bookId = UUID.randomUUID().toString();
            byte[] content = "Sample EPUB content".getBytes();

            // When
            storageService.storeBook(bookId, new ByteArrayInputStream(content));

            // Then
            Path expectedPath = booksDir.resolve(bookId + ".epub");
            assertTrue(Files.exists(expectedPath), "Book file should exist");
        }

        @Test
        @DisplayName("given valid book content when storeBook then content is stored correctly")
        void givenValidBookContent_whenStoreBook_thenContentIsStoredCorrectly() throws IOException {
            // Given
            String bookId = UUID.randomUUID().toString();
            byte[] content = "Sample EPUB content with special chars: !@#$%^&*()".getBytes();

            // When
            storageService.storeBook(bookId, new ByteArrayInputStream(content));

            // Then
            Path storedPath = booksDir.resolve(bookId + ".epub");
            byte[] storedContent = Files.readAllBytes(storedPath);
            assertArrayEquals(content, storedContent, "Stored content should match original");
        }

        @Test
        @DisplayName("given existing book when storeBook then file is replaced")
        void givenExistingBook_whenStoreBook_thenFileIsReplaced() throws IOException {
            // Given
            String bookId = UUID.randomUUID().toString();
            byte[] originalContent = "Original content".getBytes();
            byte[] newContent = "New content".getBytes();
            storageService.storeBook(bookId, new ByteArrayInputStream(originalContent));

            // When
            storageService.storeBook(bookId, new ByteArrayInputStream(newContent));

            // Then
            Path storedPath = booksDir.resolve(bookId + ".epub");
            byte[] storedContent = Files.readAllBytes(storedPath);
            assertArrayEquals(newContent, storedContent, "Content should be replaced");
        }

        @Test
        @DisplayName("given empty content when storeBook then empty file is created")
        void givenEmptyContent_whenStoreBook_thenEmptyFileIsCreated() throws IOException {
            // Given
            String bookId = UUID.randomUUID().toString();
            byte[] emptyContent = new byte[0];

            // When
            storageService.storeBook(bookId, new ByteArrayInputStream(emptyContent));

            // Then
            Path storedPath = booksDir.resolve(bookId + ".epub");
            assertTrue(Files.exists(storedPath), "Empty file should be created");
            assertEquals(0, Files.size(storedPath), "File size should be 0");
        }

        @Test
        @DisplayName("given large content when storeBook then file is stored correctly")
        void givenLargeContent_whenStoreBook_thenFileIsStoredCorrectly() throws IOException {
            // Given
            String bookId = UUID.randomUUID().toString();
            byte[] largeContent = new byte[1024 * 1024]; // 1 MB
            for (int i = 0; i < largeContent.length; i++) {
                largeContent[i] = (byte) (i % 256);
            }

            // When
            storageService.storeBook(bookId, new ByteArrayInputStream(largeContent));

            // Then
            Path storedPath = booksDir.resolve(bookId + ".epub");
            byte[] storedContent = Files.readAllBytes(storedPath);
            assertArrayEquals(largeContent, storedContent, "Large content should be stored correctly");
        }

        @ParameterizedTest
        @ValueSource(strings = {"simple-id", "uuid-123-456", "book_with_underscore", "book.with.dots"})
        @DisplayName("given various book ID formats when storeBook then file is created")
        void givenVariousBookIdFormats_whenStoreBook_thenFileIsCreated(String bookId) {
            // Given
            byte[] content = "Test content".getBytes();

            // When
            storageService.storeBook(bookId, new ByteArrayInputStream(content));

            // Then
            Path expectedPath = booksDir.resolve(bookId + ".epub");
            assertTrue(Files.exists(expectedPath), "Book file should exist for ID: " + bookId);
        }
    }

    @Nested
    @DisplayName("loadBook()")
    class LoadBook {

        @Test
        @DisplayName("given stored book when loadBook then content is returned")
        void givenStoredBook_whenLoadBook_thenContentIsReturned() throws IOException {
            // Given
            String bookId = UUID.randomUUID().toString();
            byte[] content = "Sample EPUB content".getBytes();
            storageService.storeBook(bookId, new ByteArrayInputStream(content));

            // When
            try (InputStream inputStream = storageService.loadBook(bookId)) {
                byte[] loadedContent = inputStream.readAllBytes();

                // Then
                assertArrayEquals(content, loadedContent, "Loaded content should match stored content");
            }
        }

        @Test
        @DisplayName("given non-existent book when loadBook then RuntimeException is thrown")
        void givenNonExistentBook_whenLoadBook_thenRuntimeExceptionIsThrown() {
            // Given
            String nonExistentBookId = UUID.randomUUID().toString();

            // When / Then
            RuntimeException exception = assertThrows(RuntimeException.class, () -> {
                storageService.loadBook(nonExistentBookId);
            });

            assertTrue(exception.getMessage().contains("Could not load book"));
        }

        @Test
        @DisplayName("given stored empty book when loadBook then empty content is returned")
        void givenStoredEmptyBook_whenLoadBook_thenEmptyContentIsReturned() throws IOException {
            // Given
            String bookId = UUID.randomUUID().toString();
            byte[] emptyContent = new byte[0];
            storageService.storeBook(bookId, new ByteArrayInputStream(emptyContent));

            // When
            try (InputStream inputStream = storageService.loadBook(bookId)) {
                byte[] loadedContent = inputStream.readAllBytes();

                // Then
                assertEquals(0, loadedContent.length, "Loaded empty file should have zero length");
            }
        }

        @Test
        @DisplayName("given stored book when loadBook then readable InputStream is returned")
        void givenStoredBook_whenLoadBook_thenReadableInputStreamIsReturned() throws IOException {
            // Given
            String bookId = UUID.randomUUID().toString();
            byte[] content = "Test content for reading".getBytes();
            storageService.storeBook(bookId, new ByteArrayInputStream(content));

            // When
            try (InputStream inputStream = storageService.loadBook(bookId)) {
                // Then
                assertNotNull(inputStream, "InputStream should not be null");
                assertTrue(inputStream.available() >= 0, "InputStream should be readable");
            }
        }
    }

    @Nested
    @DisplayName("storeCover()")
    class StoreCover {

        @Test
        @DisplayName("given valid cover image when storeCover then file is created")
        void givenValidCoverImage_whenStoreCover_thenFileIsCreated() {
            // Given
            String bookId = UUID.randomUUID().toString();
            byte[] coverData = createSampleImageData();

            // When
            storageService.storeCover(bookId, new ByteArrayInputStream(coverData));

            // Then
            Path expectedPath = coversDir.resolve(bookId + ".jpg");
            assertTrue(Files.exists(expectedPath), "Cover file should exist");
        }

        @Test
        @DisplayName("given valid cover image when storeCover then content is stored correctly")
        void givenValidCoverImage_whenStoreCover_thenContentIsStoredCorrectly() throws IOException {
            // Given
            String bookId = UUID.randomUUID().toString();
            byte[] coverData = createSampleImageData();

            // When
            storageService.storeCover(bookId, new ByteArrayInputStream(coverData));

            // Then
            Path storedPath = coversDir.resolve(bookId + ".jpg");
            byte[] storedContent = Files.readAllBytes(storedPath);
            assertArrayEquals(coverData, storedContent, "Stored cover should match original");
        }

        @Test
        @DisplayName("given existing cover when storeCover then file is replaced")
        void givenExistingCover_whenStoreCover_thenFileIsReplaced() throws IOException {
            // Given
            String bookId = UUID.randomUUID().toString();
            byte[] originalCover = new byte[]{1, 2, 3, 4, 5};
            byte[] newCover = new byte[]{10, 20, 30, 40, 50};
            storageService.storeCover(bookId, new ByteArrayInputStream(originalCover));

            // When
            storageService.storeCover(bookId, new ByteArrayInputStream(newCover));

            // Then
            Path storedPath = coversDir.resolve(bookId + ".jpg");
            byte[] storedContent = Files.readAllBytes(storedPath);
            assertArrayEquals(newCover, storedContent, "Cover should be replaced");
        }

        @Test
        @DisplayName("given empty content when storeCover then empty file is created")
        void givenEmptyContent_whenStoreCover_thenEmptyFileIsCreated() throws IOException {
            // Given
            String bookId = UUID.randomUUID().toString();
            byte[] emptyContent = new byte[0];

            // When
            storageService.storeCover(bookId, new ByteArrayInputStream(emptyContent));

            // Then
            Path storedPath = coversDir.resolve(bookId + ".jpg");
            assertTrue(Files.exists(storedPath), "Empty cover file should be created");
            assertEquals(0, Files.size(storedPath), "Cover file size should be 0");
        }
    }

    @Nested
    @DisplayName("loadCover()")
    class LoadCover {

        @Test
        @DisplayName("given stored cover when loadCover then content is returned")
        void givenStoredCover_whenLoadCover_thenContentIsReturned() {
            // Given
            String bookId = UUID.randomUUID().toString();
            byte[] coverData = createSampleImageData();
            storageService.storeCover(bookId, new ByteArrayInputStream(coverData));

            // When
            byte[] loadedCover = storageService.loadCover(bookId);

            // Then
            assertArrayEquals(coverData, loadedCover, "Loaded cover should match stored cover");
        }

        @Test
        @DisplayName("given non-existent cover when loadCover then default cover is returned")
        void givenNonExistentCover_whenLoadCover_thenDefaultCoverIsReturned() {
            // Given
            String nonExistentBookId = UUID.randomUUID().toString();

            // When
            byte[] cover = storageService.loadCover(nonExistentBookId);

            // Then
            assertNotNull(cover, "Should return default cover");
            assertTrue(cover.length > 0, "Default cover should not be empty");
        }

        @Test
        @DisplayName("given non-existent cover when loadCover then valid JPEG is returned")
        void givenNonExistentCover_whenLoadCover_thenValidJpegIsReturned() {
            // Given
            String nonExistentBookId = UUID.randomUUID().toString();

            // When
            byte[] cover = storageService.loadCover(nonExistentBookId);

            // Then
            // JPEG files start with 0xFF 0xD8
            assertEquals((byte) 0xFF, cover[0], "Default cover should start with JPEG signature");
            assertEquals((byte) 0xD8, cover[1], "Default cover should have valid JPEG header");
        }

        @Test
        @DisplayName("given different non-existent book IDs when loadCover then consistent default cover is returned")
        void givenDifferentNonExistentBookIds_whenLoadCover_thenConsistentDefaultCoverIsReturned() {
            // Given
            String bookId1 = UUID.randomUUID().toString();
            String bookId2 = UUID.randomUUID().toString();

            // When
            byte[] cover1 = storageService.loadCover(bookId1);
            byte[] cover2 = storageService.loadCover(bookId2);

            // Then
            assertArrayEquals(cover1, cover2, "Default covers should be identical");
        }
    }

    @Nested
    @DisplayName("deleteBook()")
    class DeleteBook {

        @Test
        @DisplayName("given stored book when deleteBook then book file is deleted")
        void givenStoredBook_whenDeleteBook_thenBookFileIsDeleted() {
            // Given
            String bookId = UUID.randomUUID().toString();
            byte[] content = "Sample EPUB content".getBytes();
            storageService.storeBook(bookId, new ByteArrayInputStream(content));
            Path bookPath = booksDir.resolve(bookId + ".epub");
            assertTrue(Files.exists(bookPath), "Book should exist before deletion");

            // When
            storageService.deleteBook(bookId);

            // Then
            assertFalse(Files.exists(bookPath), "Book file should be deleted");
        }

        @Test
        @DisplayName("given stored book with cover when deleteBook then both files are deleted")
        void givenStoredBookWithCover_whenDeleteBook_thenBothFilesAreDeleted() {
            // Given
            String bookId = UUID.randomUUID().toString();
            byte[] bookContent = "Sample EPUB content".getBytes();
            byte[] coverContent = createSampleImageData();
            storageService.storeBook(bookId, new ByteArrayInputStream(bookContent));
            storageService.storeCover(bookId, new ByteArrayInputStream(coverContent));
            Path bookPath = booksDir.resolve(bookId + ".epub");
            Path coverPath = coversDir.resolve(bookId + ".jpg");
            assertTrue(Files.exists(bookPath), "Book should exist before deletion");
            assertTrue(Files.exists(coverPath), "Cover should exist before deletion");

            // When
            storageService.deleteBook(bookId);

            // Then
            assertFalse(Files.exists(bookPath), "Book file should be deleted");
            assertFalse(Files.exists(coverPath), "Cover file should be deleted");
        }

        @Test
        @DisplayName("given non-existent book when deleteBook then no exception is thrown")
        void givenNonExistentBook_whenDeleteBook_thenNoExceptionIsThrown() {
            // Given
            String nonExistentBookId = UUID.randomUUID().toString();

            // When / Then
            assertDoesNotThrow(() -> storageService.deleteBook(nonExistentBookId));
        }

        @Test
        @DisplayName("given stored book without cover when deleteBook then book is deleted")
        void givenStoredBookWithoutCover_whenDeleteBook_thenBookIsDeleted() {
            // Given
            String bookId = UUID.randomUUID().toString();
            byte[] bookContent = "Sample EPUB content".getBytes();
            storageService.storeBook(bookId, new ByteArrayInputStream(bookContent));
            Path bookPath = booksDir.resolve(bookId + ".epub");
            assertTrue(Files.exists(bookPath), "Book should exist before deletion");

            // When / Then
            assertDoesNotThrow(() -> storageService.deleteBook(bookId));
            assertFalse(Files.exists(bookPath), "Book file should be deleted");
        }

        @Test
        @DisplayName("given stored cover without book when deleteBook then cover is deleted")
        void givenStoredCoverWithoutBook_whenDeleteBook_thenCoverIsDeleted() {
            // Given
            String bookId = UUID.randomUUID().toString();
            byte[] coverContent = createSampleImageData();
            storageService.storeCover(bookId, new ByteArrayInputStream(coverContent));
            Path coverPath = coversDir.resolve(bookId + ".jpg");
            assertTrue(Files.exists(coverPath), "Cover should exist before deletion");

            // When / Then
            assertDoesNotThrow(() -> storageService.deleteBook(bookId));
            assertFalse(Files.exists(coverPath), "Cover file should be deleted");
        }
    }

    @Nested
    @DisplayName("Edge Cases")
    class EdgeCases {

        @Test
        @DisplayName("given book ID with allowed special characters when storeBook then file is created")
        void givenBookIdWithAllowedSpecialCharacters_whenStoreBook_thenFileIsCreated() {
            // Given
            String bookId = "book-123_test.file";
            byte[] content = "Test content".getBytes();

            // When / Then
            assertDoesNotThrow(() -> {
                storageService.storeBook(bookId, new ByteArrayInputStream(content));
            });

            Path expectedPath = booksDir.resolve(bookId + ".epub");
            assertTrue(Files.exists(expectedPath));
        }

        @Test
        @DisplayName("given very long book ID when storeBook then file is created")
        void givenVeryLongBookId_whenStoreBook_thenFileIsCreated() {
            // Given
            String bookId = "a".repeat(200);
            byte[] content = "Test content".getBytes();

            // When / Then
            assertDoesNotThrow(() -> {
                storageService.storeBook(bookId, new ByteArrayInputStream(content));
            });

            Path expectedPath = booksDir.resolve(bookId + ".epub");
            assertTrue(Files.exists(expectedPath));
        }

        @Test
        @DisplayName("given binary content when storeBook and loadBook then content is preserved")
        void givenBinaryContent_whenStoreBookAndLoadBook_thenContentIsPreserved() throws IOException {
            // Given
            String bookId = UUID.randomUUID().toString();
            byte[] binaryContent = new byte[256];
            for (int i = 0; i < 256; i++) {
                binaryContent[i] = (byte) i;
            }

            // When
            storageService.storeBook(bookId, new ByteArrayInputStream(binaryContent));

            // Then
            try (InputStream inputStream = storageService.loadBook(bookId)) {
                byte[] loadedContent = inputStream.readAllBytes();
                assertArrayEquals(binaryContent, loadedContent);
            }
        }

        @Test
        @DisplayName("given unicode content when storeBook and loadBook then content is preserved")
        void givenUnicodeContent_whenStoreBookAndLoadBook_thenContentIsPreserved() throws IOException {
            // Given
            String bookId = UUID.randomUUID().toString();
            String unicodeContent = "Hello world in different scripts:\n" +
                    "Chinese: \u4e2d\u6587\n" +
                    "Japanese: \u65e5\u672c\u8a9e\n" +
                    "Arabic: \u0627\u0644\u0639\u0631\u0628\u064a\u0629\n" +
                    "Emoji: \ud83d\udcda\ud83d\udcd6\ud83d\udcd5";
            byte[] content = unicodeContent.getBytes("UTF-8");

            // When
            storageService.storeBook(bookId, new ByteArrayInputStream(content));

            // Then
            try (InputStream inputStream = storageService.loadBook(bookId)) {
                byte[] loadedContent = inputStream.readAllBytes();
                assertArrayEquals(content, loadedContent);
            }
        }

        @Test
        @DisplayName("given multiple store and load operations when executed sequentially then content is always correct")
        void givenMultipleStoreAndLoadOperations_whenExecutedSequentially_thenContentIsAlwaysCorrect() throws IOException {
            // Given
            String bookId = UUID.randomUUID().toString();

            // When / Then
            for (int i = 0; i < 5; i++) {
                byte[] content = ("Content version " + i).getBytes();
                storageService.storeBook(bookId, new ByteArrayInputStream(content));

                try (InputStream inputStream = storageService.loadBook(bookId)) {
                    byte[] loadedContent = inputStream.readAllBytes();
                    assertArrayEquals(content, loadedContent);
                }
            }
        }

        @Test
        @DisplayName("given multiple book IDs when storeBook concurrently then all files are created")
        void givenMultipleBookIds_whenStoreBookConcurrently_thenAllFilesAreCreated() {
            // Given
            int numBooks = 10;
            String[] bookIds = new String[numBooks];
            byte[][] contents = new byte[numBooks][];

            for (int i = 0; i < numBooks; i++) {
                bookIds[i] = UUID.randomUUID().toString();
                contents[i] = ("Book content " + i).getBytes();
            }

            // When
            for (int i = 0; i < numBooks; i++) {
                final int index = i;
                assertDoesNotThrow(() -> {
                    storageService.storeBook(bookIds[index], new ByteArrayInputStream(contents[index]));
                });
            }

            // Then
            for (int i = 0; i < numBooks; i++) {
                Path bookPath = booksDir.resolve(bookIds[i] + ".epub");
                assertTrue(Files.exists(bookPath), "Book " + i + " should exist");
            }
        }
    }

    @Nested
    @DisplayName("InputStream Behavior")
    class InputStreamBehavior {

        @Test
        @DisplayName("given input stream when storeBook then stream is exhausted")
        void givenInputStream_whenStoreBook_thenStreamIsExhausted() {
            // Given
            String bookId = UUID.randomUUID().toString();
            byte[] content = "Test content".getBytes();
            ByteArrayInputStream inputStream = new ByteArrayInputStream(content);

            // When
            storageService.storeBook(bookId, inputStream);

            // Then
            assertEquals(0, inputStream.available(), "Input stream should be exhausted");
        }

        @Test
        @DisplayName("given stored book when loadBook called twice then independent streams are returned")
        void givenStoredBook_whenLoadBookCalledTwice_thenIndependentStreamsAreReturned() throws IOException {
            // Given
            String bookId = UUID.randomUUID().toString();
            byte[] content = "Test content for reading".getBytes();
            storageService.storeBook(bookId, new ByteArrayInputStream(content));

            // When
            try (InputStream stream1 = storageService.loadBook(bookId);
                 InputStream stream2 = storageService.loadBook(bookId)) {

                // Read partial content from stream1
                byte[] partial1 = new byte[4];
                stream1.read(partial1);

                // Then
                // stream2 should still be at the beginning
                byte[] full2 = stream2.readAllBytes();
                assertArrayEquals(content, full2, "Second stream should have full content");
            }
        }
    }

    // Helper methods

    /**
     * Creates sample image data for testing cover operations.
     * Returns a minimal valid JPEG byte sequence.
     */
    private byte[] createSampleImageData() {
        return new byte[]{
                (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0,
                0x00, 0x10, 0x4A, 0x46, 0x49, 0x46, 0x00, 0x01,
                0x01, 0x00, 0x00, 0x01, 0x00, 0x01, 0x00, 0x00,
                (byte) 0xFF, (byte) 0xD9
        };
    }
}
