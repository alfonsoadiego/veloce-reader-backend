package com.veloce.reader.integration;

import com.veloce.reader.dto.response.BookContentResponse;
import com.veloce.reader.dto.response.BookResponse;
import com.veloce.reader.repository.BookRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for the complete book upload and retrieval flow.
 */
@DisplayName("Book Flow Integration Tests")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class BookFlowIT extends BaseIntegrationTest {

    @Autowired
    private BookRepository bookRepository;

    @BeforeEach
    void setUp() {
        bookRepository.deleteAll();
    }

    @Nested
    @DisplayName("Upload and Retrieve Book")
    class UploadAndRetrieve {

        @Test
        @DisplayName("given valid EPUB when upload and retrieve then book is stored correctly")
        void givenValidEpub_whenUploadAndRetrieve_thenBookIsStoredCorrectly() throws IOException {
            // Given
            byte[] epubData = createTestEpubBytes("Test Book Title", "Test Author");
            HttpEntity<MultiValueMap<String, Object>> request = createUploadRequest(epubData, "test-book.epub");

            // When - Upload
            ResponseEntity<BookResponse> uploadResponse = restTemplate.exchange(
                    url("/api/books/upload"),
                    HttpMethod.POST,
                    request,
                    BookResponse.class
            );

            // Then - Verify upload response
            assertThat(uploadResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            assertThat(uploadResponse.getBody()).isNotNull();
            BookResponse uploadedBook = uploadResponse.getBody();
            assertThat(uploadedBook.getId()).isNotNull();
            assertThat(uploadedBook.getTitle()).isEqualTo("Test Book Title");
            assertThat(uploadedBook.getAuthors()).contains("Test Author");
            assertThat(uploadedBook.getFileHash()).startsWith("sha256:");
            assertThat(uploadedBook.getTotalWords()).isPositive();

            // When - Retrieve by ID
            ResponseEntity<BookResponse> getResponse = restTemplate.getForEntity(
                    url("/api/books/" + uploadedBook.getId()),
                    BookResponse.class
            );

            // Then - Verify retrieval
            assertThat(getResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(getResponse.getBody()).isNotNull();
            BookResponse retrievedBook = getResponse.getBody();
            assertThat(retrievedBook.getId()).isEqualTo(uploadedBook.getId());
            assertThat(retrievedBook.getTitle()).isEqualTo("Test Book Title");
            assertThat(retrievedBook.getFileHash()).isEqualTo(uploadedBook.getFileHash());
        }

        @Test
        @DisplayName("given valid EPUB when get all books then returns list with uploaded book")
        void givenValidEpub_whenGetAllBooks_thenReturnsListWithUploadedBook() throws IOException {
            // Given
            byte[] epubData = createTestEpubBytes("Library Book", "Library Author");
            HttpEntity<MultiValueMap<String, Object>> request = createUploadRequest(epubData, "library-book.epub");
            ResponseEntity<BookResponse> uploadResponse = restTemplate.exchange(
                    url("/api/books/upload"),
                    HttpMethod.POST,
                    request,
                    BookResponse.class
            );
            assertThat(uploadResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);

            // When
            ResponseEntity<BookResponse[]> listResponse = restTemplate.getForEntity(
                    url("/api/books"),
                    BookResponse[].class
            );

            // Then
            assertThat(listResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(listResponse.getBody()).isNotNull();
            List<BookResponse> books = List.of(listResponse.getBody());
            assertThat(books).hasSize(1);
            assertThat(books.get(0).getTitle()).isEqualTo("Library Book");
        }
    }

    @Nested
    @DisplayName("Book Content")
    class BookContent {

        @Test
        @DisplayName("given uploaded book when get content then returns tokenized chapters")
        void givenUploadedBook_whenGetContent_thenReturnsTokenizedChapters() throws IOException {
            // Given
            byte[] epubData = createTestEpubBytes("Content Book", "Content Author");
            HttpEntity<MultiValueMap<String, Object>> request = createUploadRequest(epubData, "content-book.epub");
            ResponseEntity<BookResponse> uploadResponse = restTemplate.exchange(
                    url("/api/books/upload"),
                    HttpMethod.POST,
                    request,
                    BookResponse.class
            );
            assertThat(uploadResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            String bookId = uploadResponse.getBody().getId();

            // When
            ResponseEntity<BookContentResponse> contentResponse = restTemplate.getForEntity(
                    url("/api/books/" + bookId + "/content"),
                    BookContentResponse.class
            );

            // Then
            assertThat(contentResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(contentResponse.getBody()).isNotNull();
            BookContentResponse content = contentResponse.getBody();
            assertThat(content.getBookHash()).isNotNull();
            assertThat(content.getChapters()).isNotEmpty();
            assertThat(content.getTotalTokens()).isPositive();

            // Verify chapters have tokens
            content.getChapters().forEach(chapter -> {
                assertThat(chapter.getChapterId()).isNotNull();
                assertThat(chapter.getTokens()).isNotEmpty();
            });
        }
    }

    @Nested
    @DisplayName("Delete Book")
    class DeleteBook {

        @Test
        @DisplayName("given uploaded book when delete then book is removed")
        void givenUploadedBook_whenDelete_thenBookIsRemoved() throws IOException {
            // Given
            byte[] epubData = createTestEpubBytes("Delete Me Book", "Delete Author");
            HttpEntity<MultiValueMap<String, Object>> request = createUploadRequest(epubData, "delete-book.epub");
            ResponseEntity<BookResponse> uploadResponse = restTemplate.exchange(
                    url("/api/books/upload"),
                    HttpMethod.POST,
                    request,
                    BookResponse.class
            );
            assertThat(uploadResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            String bookId = uploadResponse.getBody().getId();

            // Verify book exists
            ResponseEntity<BookResponse> existsResponse = restTemplate.getForEntity(
                    url("/api/books/" + bookId),
                    BookResponse.class
            );
            assertThat(existsResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

            // When
            ResponseEntity<Void> deleteResponse = restTemplate.exchange(
                    url("/api/books/" + bookId),
                    HttpMethod.DELETE,
                    null,
                    Void.class
            );

            // Then
            assertThat(deleteResponse.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

            // Verify book no longer exists
            ResponseEntity<BookResponse> notFoundResponse = restTemplate.getForEntity(
                    url("/api/books/" + bookId),
                    BookResponse.class
            );
            assertThat(notFoundResponse.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        }

        @Test
        @DisplayName("given non-existent book when delete then returns not found")
        void givenNonExistentBook_whenDelete_thenReturnsNotFound() {
            // Given
            String nonExistentId = "non-existent-book-id";

            // When
            ResponseEntity<Void> response = restTemplate.exchange(
                    url("/api/books/" + nonExistentId),
                    HttpMethod.DELETE,
                    null,
                    Void.class
            );

            // Then
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        }
    }

    @Nested
    @DisplayName("Duplicate Detection")
    class DuplicateDetection {

        @Test
        @DisplayName("given duplicate EPUB when upload then returns conflict")
        void givenDuplicateEpub_whenUpload_thenReturnsConflict() throws IOException {
            // Given - Upload first book
            byte[] epubData = createTestEpubBytes("Duplicate Book", "Duplicate Author");
            HttpEntity<MultiValueMap<String, Object>> request1 = createUploadRequest(epubData, "original.epub");
            ResponseEntity<BookResponse> firstUpload = restTemplate.exchange(
                    url("/api/books/upload"),
                    HttpMethod.POST,
                    request1,
                    BookResponse.class
            );
            assertThat(firstUpload.getStatusCode()).isEqualTo(HttpStatus.CREATED);

            // When - Try to upload same book again
            HttpEntity<MultiValueMap<String, Object>> request2 = createUploadRequest(epubData, "duplicate.epub");
            ResponseEntity<Object> secondUpload = restTemplate.exchange(
                    url("/api/books/upload"),
                    HttpMethod.POST,
                    request2,
                    Object.class
            );

            // Then
            assertThat(secondUpload.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        }
    }

    @Nested
    @DisplayName("Error Handling")
    class ErrorHandling {

        @Test
        @DisplayName("given non-existent book ID when get book then returns not found")
        void givenNonExistentBookId_whenGetBook_thenReturnsNotFound() {
            // Given
            String nonExistentId = "non-existent-id";

            // When
            ResponseEntity<BookResponse> response = restTemplate.getForEntity(
                    url("/api/books/" + nonExistentId),
                    BookResponse.class
            );

            // Then
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        }

        @Test
        @DisplayName("given non-existent book ID when get content then returns not found")
        void givenNonExistentBookId_whenGetContent_thenReturnsNotFound() {
            // Given
            String nonExistentId = "non-existent-id";

            // When
            ResponseEntity<BookContentResponse> response = restTemplate.getForEntity(
                    url("/api/books/" + nonExistentId + "/content"),
                    BookContentResponse.class
            );

            // Then
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        }
    }

    // ============ Helper Methods ============

    private HttpEntity<MultiValueMap<String, Object>> createUploadRequest(byte[] fileData, String filename) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ByteArrayResource(fileData) {
            @Override
            public String getFilename() {
                return filename;
            }
        });

        return new HttpEntity<>(body, headers);
    }

    /**
     * Creates a minimal valid EPUB as a byte array for testing.
     */
    private byte[] createTestEpubBytes(String title, String author) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();

        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            // 1. mimetype file (must be first, uncompressed)
            ZipEntry mimetypeEntry = new ZipEntry("mimetype");
            mimetypeEntry.setMethod(ZipEntry.STORED);
            byte[] mimetypeContent = "application/epub+zip".getBytes();
            mimetypeEntry.setSize(mimetypeContent.length);
            mimetypeEntry.setCompressedSize(mimetypeContent.length);
            mimetypeEntry.setCrc(getCrc32(mimetypeContent));
            zos.putNextEntry(mimetypeEntry);
            zos.write(mimetypeContent);
            zos.closeEntry();

            // 2. META-INF/container.xml
            zos.putNextEntry(new ZipEntry("META-INF/container.xml"));
            zos.write(getContainerXml().getBytes());
            zos.closeEntry();

            // 3. OEBPS/content.opf
            zos.putNextEntry(new ZipEntry("OEBPS/content.opf"));
            zos.write(getContentOpf(title, author).getBytes());
            zos.closeEntry();

            // 4. OEBPS/toc.ncx
            zos.putNextEntry(new ZipEntry("OEBPS/toc.ncx"));
            zos.write(getTocNcx(title).getBytes());
            zos.closeEntry();

            // 5. OEBPS/chapter1.xhtml
            zos.putNextEntry(new ZipEntry("OEBPS/chapter1.xhtml"));
            zos.write(getChapter1().getBytes());
            zos.closeEntry();

            // 6. OEBPS/chapter2.xhtml
            zos.putNextEntry(new ZipEntry("OEBPS/chapter2.xhtml"));
            zos.write(getChapter2().getBytes());
            zos.closeEntry();
        }

        return baos.toByteArray();
    }

    private long getCrc32(byte[] data) {
        CRC32 crc = new CRC32();
        crc.update(data);
        return crc.getValue();
    }

    private String getContainerXml() {
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                    <rootfiles>
                        <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
                    </rootfiles>
                </container>
                """;
    }

    private String getContentOpf(String title, String author) {
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="bookid">
                    <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                        <dc:title>%s</dc:title>
                        <dc:creator>%s</dc:creator>
                        <dc:language>en</dc:language>
                        <dc:identifier id="bookid">urn:uuid:12345678-1234-1234-1234-123456789012</dc:identifier>
                        <dc:publisher>Integration Test Publisher</dc:publisher>
                        <dc:description>A test book for integration testing.</dc:description>
                    </metadata>
                    <manifest>
                        <item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/>
                        <item id="chapter1" href="chapter1.xhtml" media-type="application/xhtml+xml"/>
                        <item id="chapter2" href="chapter2.xhtml" media-type="application/xhtml+xml"/>
                    </manifest>
                    <spine toc="ncx">
                        <itemref idref="chapter1"/>
                        <itemref idref="chapter2"/>
                    </spine>
                </package>
                """.formatted(title, author);
    }

    private String getTocNcx(String title) {
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <ncx xmlns="http://www.daisy.org/z3986/2005/ncx/" version="2005-1">
                    <head>
                        <meta name="dtb:uid" content="urn:uuid:12345678-1234-1234-1234-123456789012"/>
                    </head>
                    <docTitle>
                        <text>%s</text>
                    </docTitle>
                    <navMap>
                        <navPoint id="navpoint1" playOrder="1">
                            <navLabel><text>Chapter 1</text></navLabel>
                            <content src="chapter1.xhtml"/>
                        </navPoint>
                        <navPoint id="navpoint2" playOrder="2">
                            <navLabel><text>Chapter 2</text></navLabel>
                            <content src="chapter2.xhtml"/>
                        </navPoint>
                    </navMap>
                </ncx>
                """.formatted(title);
    }

    private String getChapter1() {
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE html>
                <html xmlns="http://www.w3.org/1999/xhtml">
                <head>
                    <title>Chapter 1</title>
                </head>
                <body>
                    <h1>Chapter 1: The Beginning</h1>
                    <p>This is the first paragraph of chapter one. It contains several words
                    that we can count and verify in our integration tests.</p>
                    <p>Here is another paragraph with more content. The quick brown fox jumps
                    over the lazy dog. This sentence contains all letters of the alphabet.</p>
                </body>
                </html>
                """;
    }

    private String getChapter2() {
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE html>
                <html xmlns="http://www.w3.org/1999/xhtml">
                <head>
                    <title>Chapter 2</title>
                </head>
                <body>
                    <h1>Chapter 2: The Continuation</h1>
                    <p>This is chapter two of our test book. It demonstrates that we can
                    properly parse multiple chapters and maintain their order.</p>
                    <p>Lorem ipsum dolor sit amet, consectetur adipiscing elit. Sed do
                    eiusmod tempor incididunt ut labore et dolore magna aliqua.</p>
                </body>
                </html>
                """;
    }
}
