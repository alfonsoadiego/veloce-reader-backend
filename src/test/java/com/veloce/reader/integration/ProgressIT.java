package com.veloce.reader.integration;

import com.veloce.reader.dto.request.UpdateProgressRequest;
import com.veloce.reader.dto.response.BookResponse;
import com.veloce.reader.dto.response.ReadingProgressResponse;
import com.veloce.reader.repository.BookRepository;
import com.veloce.reader.repository.ReadingProgressRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for reading progress functionality.
 */
@DisplayName("Progress Integration Tests")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ProgressIT extends BaseIntegrationTest {

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private ReadingProgressRepository progressRepository;

    private String uploadedBookId;

    @BeforeEach
    void setUp() throws IOException {
        progressRepository.deleteAll();
        bookRepository.deleteAll();
        uploadedBookId = uploadTestBook();
    }

    @Nested
    @DisplayName("Save Progress")
    class SaveProgress {

        @Test
        @DisplayName("given uploaded book when save progress then progress is persisted")
        void givenUploadedBook_whenSaveProgress_thenProgressIsPersisted() {
            // Given
            UpdateProgressRequest request = UpdateProgressRequest.builder()
                    .position(50)
                    .chapterId("chapter-1")
                    .wpm(300)
                    .build();
            HttpEntity<UpdateProgressRequest> httpRequest = new HttpEntity<>(request, getJsonHeaders());

            // When
            ResponseEntity<ReadingProgressResponse> response = restTemplate.exchange(
                    url("/api/reader/" + uploadedBookId + "/progress"),
                    HttpMethod.PUT,
                    httpRequest,
                    ReadingProgressResponse.class
            );

            // Then
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            ReadingProgressResponse progress = response.getBody();
            assertThat(progress.getBookId()).isEqualTo(uploadedBookId);
            assertThat(progress.getPosition()).isEqualTo(50);
            assertThat(progress.getChapterId()).isEqualTo("chapter-1");
            assertThat(progress.getWpm()).isEqualTo(300);
            assertThat(progress.getLastReadAt()).isNotNull();
        }

        @Test
        @DisplayName("given non-existent book when save progress then returns not found")
        void givenNonExistentBook_whenSaveProgress_thenReturnsNotFound() {
            // Given
            String nonExistentBookId = "non-existent-book-id";
            UpdateProgressRequest request = UpdateProgressRequest.builder()
                    .position(50)
                    .chapterId("chapter-1")
                    .wpm(300)
                    .build();
            HttpEntity<UpdateProgressRequest> httpRequest = new HttpEntity<>(request, getJsonHeaders());

            // When
            ResponseEntity<Object> response = restTemplate.exchange(
                    url("/api/reader/" + nonExistentBookId + "/progress"),
                    HttpMethod.PUT,
                    httpRequest,
                    Object.class
            );

            // Then
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        }
    }

    @Nested
    @DisplayName("Retrieve Progress")
    class RetrieveProgress {

        @Test
        @DisplayName("given saved progress when retrieve then returns correct progress")
        void givenSavedProgress_whenRetrieve_thenReturnsCorrectProgress() {
            // Given - Save progress first
            UpdateProgressRequest saveRequest = UpdateProgressRequest.builder()
                    .position(100)
                    .chapterId("chapter-2")
                    .wpm(350)
                    .build();
            HttpEntity<UpdateProgressRequest> saveHttpRequest = new HttpEntity<>(saveRequest, getJsonHeaders());
            restTemplate.exchange(
                    url("/api/reader/" + uploadedBookId + "/progress"),
                    HttpMethod.PUT,
                    saveHttpRequest,
                    ReadingProgressResponse.class
            );

            // When
            ResponseEntity<ReadingProgressResponse> response = restTemplate.getForEntity(
                    url("/api/reader/" + uploadedBookId + "/progress"),
                    ReadingProgressResponse.class
            );

            // Then
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            ReadingProgressResponse progress = response.getBody();
            assertThat(progress.getBookId()).isEqualTo(uploadedBookId);
            assertThat(progress.getPosition()).isEqualTo(100);
            assertThat(progress.getChapterId()).isEqualTo("chapter-2");
            assertThat(progress.getWpm()).isEqualTo(350);
            assertThat(progress.getPercentage()).isPositive();
        }

        @Test
        @DisplayName("given no progress when retrieve then returns zero progress")
        void givenNoProgress_whenRetrieve_thenReturnsZeroProgress() {
            // Given - No progress saved for the book

            // When
            ResponseEntity<ReadingProgressResponse> response = restTemplate.getForEntity(
                    url("/api/reader/" + uploadedBookId + "/progress"),
                    ReadingProgressResponse.class
            );

            // Then
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            ReadingProgressResponse progress = response.getBody();
            assertThat(progress.getBookId()).isEqualTo(uploadedBookId);
            assertThat(progress.getPosition()).isZero();
            assertThat(progress.getPercentage()).isZero();
        }
    }

    @Nested
    @DisplayName("Update Progress")
    class UpdateProgress {

        @Test
        @DisplayName("given saved progress when update then progress is updated")
        void givenSavedProgress_whenUpdate_thenProgressIsUpdated() {
            // Given - Save initial progress
            UpdateProgressRequest initialRequest = UpdateProgressRequest.builder()
                    .position(50)
                    .chapterId("chapter-1")
                    .wpm(300)
                    .build();
            HttpEntity<UpdateProgressRequest> initialHttpRequest = new HttpEntity<>(initialRequest, getJsonHeaders());
            restTemplate.exchange(
                    url("/api/reader/" + uploadedBookId + "/progress"),
                    HttpMethod.PUT,
                    initialHttpRequest,
                    ReadingProgressResponse.class
            );

            // When - Update progress
            UpdateProgressRequest updateRequest = UpdateProgressRequest.builder()
                    .position(150)
                    .chapterId("chapter-2")
                    .wpm(400)
                    .build();
            HttpEntity<UpdateProgressRequest> updateHttpRequest = new HttpEntity<>(updateRequest, getJsonHeaders());
            ResponseEntity<ReadingProgressResponse> updateResponse = restTemplate.exchange(
                    url("/api/reader/" + uploadedBookId + "/progress"),
                    HttpMethod.PUT,
                    updateHttpRequest,
                    ReadingProgressResponse.class
            );

            // Then
            assertThat(updateResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(updateResponse.getBody()).isNotNull();
            ReadingProgressResponse progress = updateResponse.getBody();
            assertThat(progress.getPosition()).isEqualTo(150);
            assertThat(progress.getChapterId()).isEqualTo("chapter-2");
            assertThat(progress.getWpm()).isEqualTo(400);

            // Verify by retrieving again
            ResponseEntity<ReadingProgressResponse> getResponse = restTemplate.getForEntity(
                    url("/api/reader/" + uploadedBookId + "/progress"),
                    ReadingProgressResponse.class
            );
            assertThat(getResponse.getBody().getPosition()).isEqualTo(150);
        }
    }

    @Nested
    @DisplayName("Delete Progress")
    class DeleteProgress {

        @Test
        @DisplayName("given saved progress when delete then progress is removed")
        void givenSavedProgress_whenDelete_thenProgressIsRemoved() {
            // Given - Save progress first
            UpdateProgressRequest saveRequest = UpdateProgressRequest.builder()
                    .position(100)
                    .chapterId("chapter-1")
                    .wpm(300)
                    .build();
            HttpEntity<UpdateProgressRequest> saveHttpRequest = new HttpEntity<>(saveRequest, getJsonHeaders());
            restTemplate.exchange(
                    url("/api/reader/" + uploadedBookId + "/progress"),
                    HttpMethod.PUT,
                    saveHttpRequest,
                    ReadingProgressResponse.class
            );

            // Verify progress exists
            ResponseEntity<ReadingProgressResponse> beforeDelete = restTemplate.getForEntity(
                    url("/api/reader/" + uploadedBookId + "/progress"),
                    ReadingProgressResponse.class
            );
            assertThat(beforeDelete.getBody().getPosition()).isEqualTo(100);

            // When
            ResponseEntity<Void> deleteResponse = restTemplate.exchange(
                    url("/api/reader/" + uploadedBookId + "/progress"),
                    HttpMethod.DELETE,
                    null,
                    Void.class
            );

            // Then
            assertThat(deleteResponse.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

            // Verify progress is reset
            ResponseEntity<ReadingProgressResponse> afterDelete = restTemplate.getForEntity(
                    url("/api/reader/" + uploadedBookId + "/progress"),
                    ReadingProgressResponse.class
            );
            assertThat(afterDelete.getBody().getPosition()).isZero();
        }

        @Test
        @DisplayName("given no progress when delete then returns no content")
        void givenNoProgress_whenDelete_thenReturnsNoContent() {
            // Given - No progress saved

            // When
            ResponseEntity<Void> response = restTemplate.exchange(
                    url("/api/reader/" + uploadedBookId + "/progress"),
                    HttpMethod.DELETE,
                    null,
                    Void.class
            );

            // Then - Should still return no content (idempotent)
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        }
    }

    @Nested
    @DisplayName("Progress Calculations")
    class ProgressCalculations {

        @Test
        @DisplayName("given progress saved when retrieve then percentage is calculated correctly")
        void givenProgressSaved_whenRetrieve_thenPercentageIsCalculatedCorrectly() {
            // Given - Save progress at a specific position
            UpdateProgressRequest request = UpdateProgressRequest.builder()
                    .position(50)
                    .chapterId("chapter-1")
                    .wpm(300)
                    .build();
            HttpEntity<UpdateProgressRequest> httpRequest = new HttpEntity<>(request, getJsonHeaders());
            restTemplate.exchange(
                    url("/api/reader/" + uploadedBookId + "/progress"),
                    HttpMethod.PUT,
                    httpRequest,
                    ReadingProgressResponse.class
            );

            // When
            ResponseEntity<ReadingProgressResponse> response = restTemplate.getForEntity(
                    url("/api/reader/" + uploadedBookId + "/progress"),
                    ReadingProgressResponse.class
            );

            // Then
            assertThat(response.getBody()).isNotNull();
            ReadingProgressResponse progress = response.getBody();
            // Percentage should be position / totalWords * 100
            assertThat(progress.getPercentage()).isPositive();
            assertThat(progress.getPercentage()).isLessThanOrEqualTo(100.0);
            // Estimated minutes should be (totalTokens - position) / wpm
            assertThat(progress.getEstimatedMinutesRemaining()).isNotNegative();
        }
    }

    // ============ Helper Methods ============

    private HttpHeaders getJsonHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    private String uploadTestBook() throws IOException {
        byte[] epubData = createTestEpubBytes("Progress Test Book", "Progress Author");
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ByteArrayResource(epubData) {
            @Override
            public String getFilename() {
                return "progress-test.epub";
            }
        });

        HttpEntity<MultiValueMap<String, Object>> request = new HttpEntity<>(body, headers);
        ResponseEntity<BookResponse> response = restTemplate.exchange(
                url("/api/books/upload"),
                HttpMethod.POST,
                request,
                BookResponse.class
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response.getBody().getId();
    }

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
                        <dc:identifier id="bookid">urn:uuid:progress-test-1234-1234-123456789012</dc:identifier>
                        <dc:publisher>Progress Test Publisher</dc:publisher>
                        <dc:description>A test book for progress integration testing.</dc:description>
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
                        <meta name="dtb:uid" content="urn:uuid:progress-test-1234-1234-123456789012"/>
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
                    <h1>Chapter 1: Progress Testing</h1>
                    <p>This is the first paragraph of chapter one. It contains several words
                    that we can use for progress tracking tests.</p>
                    <p>Here is another paragraph with more content. Testing progress tracking
                    requires having enough content to calculate meaningful percentages.</p>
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
                    <h1>Chapter 2: More Progress Testing</h1>
                    <p>This is chapter two of our progress test book. Multiple chapters
                    allow us to test chapter-based progress tracking.</p>
                    <p>Lorem ipsum dolor sit amet, consectetur adipiscing elit. Sed do
                    eiusmod tempor incididunt ut labore et dolore magna aliqua.</p>
                </body>
                </html>
                """;
    }
}
