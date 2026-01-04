package com.veloce.reader.service;

import com.veloce.reader.domain.model.Chapter;
import com.veloce.reader.domain.model.EpubMetadata;
import com.veloce.reader.domain.model.ParsedEpub;
import com.veloce.reader.exception.InvalidEpubException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for EpubParserService.
 * Tests EPUB parsing, metadata extraction, chapter extraction, and error handling.
 */
class EpubParserServiceTest {

    private EpubParserService epubParserService;

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() {
        epubParserService = new EpubParserService();
    }

    @Nested
    @DisplayName("Parse from Path")
    class ParseFromPath {

        @Test
        @DisplayName("given null path when parsing then throws InvalidEpubException")
        void givenNullPath_whenParsing_thenThrowsInvalidEpubException() {
            // Given
            Path nullPath = null;

            // When / Then
            assertThrows(InvalidEpubException.class, () -> {
                epubParserService.parse(nullPath);
            });
        }

        @Test
        @DisplayName("given non-existent file path when parsing then throws InvalidEpubException with not found message")
        void givenNonExistentFilePath_whenParsing_thenThrowsInvalidEpubExceptionWithNotFoundMessage() {
            // Given
            Path nonExistentPath = tempDir.resolve("nonexistent.epub");

            // When
            InvalidEpubException exception = assertThrows(InvalidEpubException.class, () -> {
                epubParserService.parse(nonExistentPath);
            });

            // Then
            assertTrue(exception.getMessage().contains("not found"));
        }

        @Test
        @DisplayName("given valid EPUB file path when parsing then returns ParsedEpub with all required fields")
        void givenValidEpubFilePath_whenParsing_thenReturnsParsedEpubWithAllRequiredFields() throws IOException {
            // Given
            Path epubPath = createTestEpub("test-book.epub");

            // When
            ParsedEpub result = epubParserService.parse(epubPath);

            // Then
            assertNotNull(result);
            assertNotNull(result.metadata());
            assertNotNull(result.chapters());
            assertFalse(result.chapters().isEmpty());
            assertTrue(result.totalWords() > 0);
            assertTrue(result.fileHash().startsWith("sha256:"));
        }
    }

    @Nested
    @DisplayName("Parse from InputStream")
    class ParseFromInputStream {

        @Test
        @DisplayName("given null input stream when parsing then throws InvalidEpubException")
        void givenNullInputStream_whenParsing_thenThrowsInvalidEpubException() {
            // Given
            InputStream nullInputStream = null;

            // When / Then
            assertThrows(InvalidEpubException.class, () -> {
                epubParserService.parse(nullInputStream, "test.epub");
            });
        }

        @Test
        @DisplayName("given valid EPUB input stream when parsing then returns ParsedEpub successfully")
        void givenValidEpubInputStream_whenParsing_thenReturnsParsedEpubSuccessfully() throws IOException {
            // Given
            byte[] epubData = createTestEpubBytes();
            InputStream inputStream = new ByteArrayInputStream(epubData);

            // When
            ParsedEpub result;
            try (inputStream) {
                result = epubParserService.parse(inputStream, "test-book.epub");
            }

            // Then
            assertNotNull(result);
            assertNotNull(result.metadata());
            assertFalse(result.chapters().isEmpty());
        }

        @Test
        @DisplayName("given null filename when parsing from input stream then uses default filename successfully")
        void givenNullFilename_whenParsingFromInputStream_thenUsesDefaultFilenameSuccessfully() throws IOException {
            // Given
            byte[] epubData = createTestEpubBytes();
            InputStream inputStream = new ByteArrayInputStream(epubData);

            // When
            ParsedEpub result;
            try (inputStream) {
                result = epubParserService.parse(inputStream, null);
            }

            // Then
            assertNotNull(result);
        }
    }

    @Nested
    @DisplayName("Parse from byte array")
    class ParseFromByteArray {

        @Test
        @DisplayName("given null byte array when parsing then throws InvalidEpubException")
        void givenNullByteArray_whenParsing_thenThrowsInvalidEpubException() {
            // Given
            byte[] nullData = null;

            // When / Then
            assertThrows(InvalidEpubException.class, () -> {
                epubParserService.parse(nullData, "test.epub");
            });
        }

        @Test
        @DisplayName("given empty byte array when parsing then throws InvalidEpubException")
        void givenEmptyByteArray_whenParsing_thenThrowsInvalidEpubException() {
            // Given
            byte[] emptyData = new byte[0];

            // When / Then
            assertThrows(InvalidEpubException.class, () -> {
                epubParserService.parse(emptyData, "test.epub");
            });
        }

        @Test
        @DisplayName("given valid EPUB byte array when parsing then returns ParsedEpub successfully")
        void givenValidEpubByteArray_whenParsing_thenReturnsParsedEpubSuccessfully() throws IOException {
            // Given
            byte[] epubData = createTestEpubBytes();

            // When
            ParsedEpub result = epubParserService.parse(epubData, "test-book.epub");

            // Then
            assertNotNull(result);
            assertNotNull(result.metadata());
            assertFalse(result.chapters().isEmpty());
        }
    }

    @Nested
    @DisplayName("Metadata Extraction")
    class MetadataExtraction {

        @Test
        @DisplayName("given valid EPUB when parsing then extracts non-blank book title")
        void givenValidEpub_whenParsing_thenExtractsNonBlankBookTitle() throws IOException {
            // Given
            byte[] epubData = createTestEpubBytes();

            // When
            ParsedEpub result = epubParserService.parse(epubData, "test.epub");

            // Then
            assertNotNull(result.metadata().title());
            assertFalse(result.metadata().title().isBlank());
        }

        @Test
        @DisplayName("given valid EPUB when parsing then extracts authors list")
        void givenValidEpub_whenParsing_thenExtractsAuthorsList() throws IOException {
            // Given
            byte[] epubData = createTestEpubBytes();

            // When
            ParsedEpub result = epubParserService.parse(epubData, "test.epub");

            // Then
            List<String> authors = result.metadata().authors();
            assertNotNull(authors);
        }

        @Test
        @DisplayName("given valid EPUB when parsing then metadata record is fully accessible")
        void givenValidEpub_whenParsing_thenMetadataRecordIsFullyAccessible() throws IOException {
            // Given
            byte[] epubData = createTestEpubBytes();

            // When
            ParsedEpub result = epubParserService.parse(epubData, "test.epub");
            EpubMetadata metadata = result.metadata();

            // Then
            assertNotNull(metadata);
            assertDoesNotThrow(metadata::title);
            assertDoesNotThrow(metadata::authors);
            assertDoesNotThrow(metadata::language);
            assertDoesNotThrow(metadata::publisher);
            assertDoesNotThrow(metadata::description);
            assertDoesNotThrow(metadata::isbn);
        }
    }

    @Nested
    @DisplayName("Chapter Extraction")
    class ChapterExtraction {

        @Test
        @DisplayName("given valid EPUB when parsing then extracts chapters in sequential spine order")
        void givenValidEpub_whenParsing_thenExtractsChaptersInSequentialSpineOrder() throws IOException {
            // Given
            byte[] epubData = createTestEpubBytes();

            // When
            ParsedEpub result = epubParserService.parse(epubData, "test.epub");

            // Then
            List<Chapter> chapters = result.chapters();
            assertNotNull(chapters);
            assertFalse(chapters.isEmpty());

            for (int i = 0; i < chapters.size(); i++) {
                assertEquals(i, chapters.get(i).order(),
                        "Chapter order should be sequential starting from 0");
            }
        }

        @Test
        @DisplayName("given valid EPUB when parsing then all chapter IDs are unique")
        void givenValidEpub_whenParsing_thenAllChapterIdsAreUnique() throws IOException {
            // Given
            byte[] epubData = createTestEpubBytes();

            // When
            ParsedEpub result = epubParserService.parse(epubData, "test.epub");

            // Then
            List<Chapter> chapters = result.chapters();
            long uniqueIds = chapters.stream()
                    .map(Chapter::id)
                    .distinct()
                    .count();

            assertEquals(chapters.size(), uniqueIds, "All chapter IDs should be unique");
        }

        @Test
        @DisplayName("given valid EPUB when parsing then plain text contains no HTML tags")
        void givenValidEpub_whenParsing_thenPlainTextContainsNoHtmlTags() throws IOException {
            // Given
            byte[] epubData = createTestEpubBytes();

            // When
            ParsedEpub result = epubParserService.parse(epubData, "test.epub");

            // Then
            for (Chapter chapter : result.chapters()) {
                String plainText = chapter.plainText();
                assertNotNull(plainText);
                assertFalse(plainText.contains("<p>"), "Plain text should not contain <p> tags");
                assertFalse(plainText.contains("</p>"), "Plain text should not contain </p> tags");
                assertFalse(plainText.contains("<div>"), "Plain text should not contain <div> tags");
                assertFalse(plainText.contains("<span>"), "Plain text should not contain <span> tags");
                assertFalse(plainText.contains("<script"), "Plain text should not contain script tags");
                assertFalse(plainText.contains("<style"), "Plain text should not contain style tags");
            }
        }

        @Test
        @DisplayName("given valid EPUB with content when parsing then non-empty chapters have positive word count")
        void givenValidEpubWithContent_whenParsing_thenNonEmptyChaptersHavePositiveWordCount() throws IOException {
            // Given
            byte[] epubData = createTestEpubBytes();

            // When
            ParsedEpub result = epubParserService.parse(epubData, "test.epub");

            // Then
            for (Chapter chapter : result.chapters()) {
                if (!chapter.plainText().isBlank()) {
                    assertTrue(chapter.wordCount() > 0,
                            "Non-empty chapter should have positive word count");
                }
            }
        }

        @Test
        @DisplayName("given valid EPUB when parsing then total words equals sum of chapter word counts")
        void givenValidEpub_whenParsing_thenTotalWordsEqualsSumOfChapterWordCounts() throws IOException {
            // Given
            byte[] epubData = createTestEpubBytes();

            // When
            ParsedEpub result = epubParserService.parse(epubData, "test.epub");

            // Then
            int expectedTotal = result.chapters().stream()
                    .mapToInt(Chapter::wordCount)
                    .sum();

            assertEquals(expectedTotal, result.totalWords(),
                    "Total words should equal sum of all chapter word counts");
        }
    }

    @Nested
    @DisplayName("File Hash Generation")
    class FileHashGeneration {

        @Test
        @DisplayName("given valid EPUB when parsing then generates hash with sha256 prefix")
        void givenValidEpub_whenParsing_thenGeneratesHashWithSha256Prefix() throws IOException {
            // Given
            byte[] epubData = createTestEpubBytes();

            // When
            ParsedEpub result = epubParserService.parse(epubData, "test.epub");

            // Then
            assertNotNull(result.fileHash());
            assertTrue(result.fileHash().startsWith("sha256:"),
                    "Hash should start with 'sha256:' prefix");
        }

        @Test
        @DisplayName("given same EPUB content when parsing twice then generates identical hashes")
        void givenSameEpubContent_whenParsingTwice_thenGeneratesIdenticalHashes() throws IOException {
            // Given
            byte[] epubData = createTestEpubBytes();

            // When
            ParsedEpub result1 = epubParserService.parse(epubData, "test1.epub");
            ParsedEpub result2 = epubParserService.parse(epubData, "test2.epub");

            // Then
            assertEquals(result1.fileHash(), result2.fileHash(),
                    "Same content should produce same hash");
        }

        @Test
        @DisplayName("given valid EPUB when parsing then hash value is valid 64-character lowercase hexadecimal")
        void givenValidEpub_whenParsing_thenHashValueIsValid64CharacterLowercaseHexadecimal() throws IOException {
            // Given
            byte[] epubData = createTestEpubBytes();

            // When
            ParsedEpub result = epubParserService.parse(epubData, "test.epub");

            // Then
            String hashValue = result.fileHash().substring("sha256:".length());
            assertTrue(hashValue.matches("^[0-9a-f]+$"),
                    "Hash should be lowercase hexadecimal");
            assertEquals(64, hashValue.length(),
                    "SHA-256 hash should be 64 hex characters");
        }
    }

    @Nested
    @DisplayName("Invalid EPUB Handling")
    class InvalidEpubHandling {

        @Test
        @DisplayName("given invalid non-EPUB data when parsing then throws InvalidEpubException")
        void givenInvalidNonEpubData_whenParsing_thenThrowsInvalidEpubException() {
            // Given
            byte[] invalidData = "This is not an EPUB file".getBytes();

            // When
            InvalidEpubException exception = assertThrows(InvalidEpubException.class, () -> {
                epubParserService.parse(invalidData, "invalid.epub");
            });

            // Then
            assertTrue(exception.getMessage().contains("invalid magic bytes") ||
                       exception.getMessage().contains("Not a valid ZIP"));
        }

        @Test
        @DisplayName("given empty ZIP file when parsing then throws InvalidEpubException")
        void givenEmptyZipFile_whenParsing_thenThrowsInvalidEpubException() throws IOException {
            // Given
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            try (ZipOutputStream zos = new ZipOutputStream(baos)) {
                // Create empty ZIP
            }
            byte[] emptyZip = baos.toByteArray();

            // When
            InvalidEpubException exception = assertThrows(InvalidEpubException.class, () -> {
                epubParserService.parse(emptyZip, "empty.epub");
            });

            // Then
            assertTrue(exception.getMessage().contains("Missing required EPUB entries") ||
                       exception.getMessage().contains("invalid magic bytes"));
        }

        @Test
        @DisplayName("given ZIP without EPUB structure when parsing then throws InvalidEpubException")
        void givenZipWithoutEpubStructure_whenParsing_thenThrowsInvalidEpubException() throws IOException {
            // Given
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            try (ZipOutputStream zos = new ZipOutputStream(baos)) {
                // Create ZIP with random file but no EPUB structure
                zos.putNextEntry(new ZipEntry("random.txt"));
                zos.write("This is just a random text file".getBytes());
                zos.closeEntry();
            }
            byte[] nonEpubZip = baos.toByteArray();

            // When
            InvalidEpubException exception = assertThrows(InvalidEpubException.class, () -> {
                epubParserService.parse(nonEpubZip, "not-epub.epub");
            });

            // Then
            assertTrue(exception.getMessage().contains("Missing required EPUB entries"));
        }
    }

    // Helper methods

    /**
     * Creates a minimal valid EPUB file for testing.
     */
    private Path createTestEpub(String filename) throws IOException {
        byte[] epubData = createTestEpubBytes();
        Path epubPath = tempDir.resolve(filename);
        Files.write(epubPath, epubData);
        return epubPath;
    }

    /**
     * Creates a minimal valid EPUB as a byte array.
     * This creates a proper EPUB structure with:
     * - mimetype file
     * - META-INF/container.xml
     * - content.opf
     * - chapter1.xhtml
     */
    private byte[] createTestEpubBytes() throws IOException {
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
            zos.write(getContentOpf().getBytes());
            zos.closeEntry();

            // 4. OEBPS/toc.ncx
            zos.putNextEntry(new ZipEntry("OEBPS/toc.ncx"));
            zos.write(getTocNcx().getBytes());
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
        java.util.zip.CRC32 crc = new java.util.zip.CRC32();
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

    private String getContentOpf() {
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="bookid">
                    <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                        <dc:title>Test Book Title</dc:title>
                        <dc:creator>Test Author</dc:creator>
                        <dc:language>en</dc:language>
                        <dc:identifier id="bookid">urn:uuid:12345678-1234-1234-1234-123456789012</dc:identifier>
                        <dc:publisher>Test Publisher</dc:publisher>
                        <dc:description>This is a test book description for unit testing purposes.</dc:description>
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
                """;
    }

    private String getTocNcx() {
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <ncx xmlns="http://www.daisy.org/z3986/2005/ncx/" version="2005-1">
                    <head>
                        <meta name="dtb:uid" content="urn:uuid:12345678-1234-1234-1234-123456789012"/>
                    </head>
                    <docTitle>
                        <text>Test Book Title</text>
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
                """;
    }

    private String getChapter1() {
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE html>
                <html xmlns="http://www.w3.org/1999/xhtml">
                <head>
                    <title>Chapter 1</title>
                    <style>body { font-family: serif; }</style>
                </head>
                <body>
                    <h1>Chapter 1: The Beginning</h1>
                    <p>This is the first paragraph of chapter one. It contains several words
                    that we can count and verify in our tests.</p>
                    <p>Here is another paragraph with more content. The quick brown fox jumps
                    over the lazy dog. This sentence contains all letters of the alphabet.</p>
                    <script>alert('This should be removed');</script>
                    <nav>Navigation content that should be removed</nav>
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
