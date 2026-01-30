package com.veloce.reader.service;

import com.veloce.reader.exception.EpubSecurityException;
import com.veloce.reader.exception.InvalidEpubException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for EpubValidationService.
 * Tests deep EPUB validation including structure checks, security scanning,
 * and content sanitization.
 */
@DisplayName("EpubValidationService")
class EpubValidationServiceTest {

    private final EpubValidationService epubValidationService = new EpubValidationService();

    // ========================================================================
    // Valid EPUB Tests
    // ========================================================================

    @Nested
    @DisplayName("Valid EPUBs")
    class ValidEpubs {

        @Test
        @DisplayName("given valid epub bytes when validate then no exception")
        void givenValidEpubBytes_whenValidate_thenNoException() throws Exception {
            byte[] epub = createMinimalEpub();

            assertThatCode(() -> epubValidationService.validate(epub, "test.epub"))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("given valid epub stream when validateAndRead then returns bytes")
        void givenValidEpubStream_whenValidateAndRead_thenReturnsBytes() throws Exception {
            byte[] epub = createMinimalEpub();

            byte[] result = epubValidationService.validateAndRead(
                    new ByteArrayInputStream(epub), "test.epub");

            assertThat(result).isEqualTo(epub);
        }

        @Test
        @DisplayName("given epub with allowed file types when validate then no exception")
        void givenEpubWithAllowedFileTypes_whenValidate_thenNoException() throws Exception {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            try (ZipOutputStream zos = new ZipOutputStream(baos)) {
                addMimetypeEntry(zos);
                addContainerXml(zos);
                addEntry(zos, "content.opf", "<package/>");
                addEntry(zos, "toc.ncx", "<ncx/>");
                addEntry(zos, "style.css", "body { color: black; }");
                addEntry(zos, "chapter1.xhtml", "<html><body><p>Hello</p></body></html>");
                addEntry(zos, "images/cover.jpg", "fake-jpg-data");
                addEntry(zos, "fonts/book.ttf", "fake-font-data");
                addEntry(zos, "media/overlay.smil", "<smil/>");
                addEntry(zos, "notes.txt", "Some notes");
            }

            assertThatCode(() -> epubValidationService.validate(baos.toByteArray(), "test.epub"))
                    .doesNotThrowAnyException();
        }
    }

    // ========================================================================
    // Magic Bytes / Format Tests
    // ========================================================================

    @Nested
    @DisplayName("Magic Bytes & Format")
    class MagicBytesAndFormat {

        @Test
        @DisplayName("given non-zip file when validate then throws InvalidEpubException")
        void givenNonZipFile_whenValidate_thenThrowsInvalidEpub() {
            byte[] notZip = "This is definitely not a ZIP file at all".getBytes();

            assertThatThrownBy(() -> epubValidationService.validate(notZip, "test.epub"))
                    .isInstanceOf(InvalidEpubException.class)
                    .hasMessageContaining("magic bytes");
        }

        @Test
        @DisplayName("given empty file when validate then throws InvalidEpubException")
        void givenEmptyFile_whenValidate_thenThrowsInvalidEpub() {
            byte[] empty = new byte[0];

            assertThatThrownBy(() -> epubValidationService.validate(empty, "test.epub"))
                    .isInstanceOf(InvalidEpubException.class)
                    .hasMessageContaining("empty or too small");
        }

        @Test
        @DisplayName("given null data when validate then throws InvalidEpubException")
        void givenNullData_whenValidate_thenThrowsInvalidEpub() {
            assertThatThrownBy(() -> epubValidationService.validate(null, "test.epub"))
                    .isInstanceOf(InvalidEpubException.class)
                    .hasMessageContaining("empty or too small");
        }
    }

    // ========================================================================
    // EPUB Structure Tests
    // ========================================================================

    @Nested
    @DisplayName("EPUB Structure")
    class EpubStructure {

        @Test
        @DisplayName("given zip without mimetype when validate then throws InvalidEpubException")
        void givenZipWithoutMimetype_whenValidate_thenThrowsInvalidEpub() throws Exception {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            try (ZipOutputStream zos = new ZipOutputStream(baos)) {
                addEntry(zos, "META-INF/container.xml", "<container/>");
                addEntry(zos, "chapter1.xhtml", "<html><body>Hello</body></html>");
            }

            assertThatThrownBy(() -> epubValidationService.validate(baos.toByteArray(), "test.epub"))
                    .isInstanceOf(InvalidEpubException.class)
                    .hasMessageContaining("mimetype");
        }

        @Test
        @DisplayName("given zip with wrong mimetype when validate then throws InvalidEpubException")
        void givenZipWithWrongMimetype_whenValidate_thenThrowsInvalidEpub() throws Exception {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            try (ZipOutputStream zos = new ZipOutputStream(baos)) {
                addStoredEntry(zos, "mimetype", "application/pdf");
                addContainerXml(zos);
            }

            assertThatThrownBy(() -> epubValidationService.validate(baos.toByteArray(), "test.epub"))
                    .isInstanceOf(InvalidEpubException.class)
                    .hasMessageContaining("Invalid mimetype")
                    .hasMessageContaining("application/pdf");
        }

        @Test
        @DisplayName("given zip without container.xml when validate then throws InvalidEpubException")
        void givenZipWithoutContainerXml_whenValidate_thenThrowsInvalidEpub() throws Exception {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            try (ZipOutputStream zos = new ZipOutputStream(baos)) {
                addMimetypeEntry(zos);
                addEntry(zos, "chapter1.xhtml", "<html><body>Hello</body></html>");
            }

            assertThatThrownBy(() -> epubValidationService.validate(baos.toByteArray(), "test.epub"))
                    .isInstanceOf(InvalidEpubException.class)
                    .hasMessageContaining("container.xml");
        }
    }

    // ========================================================================
    // Dangerous File Type Tests
    // ========================================================================

    @Nested
    @DisplayName("Dangerous File Types")
    class DangerousFileTypes {

        @Test
        @DisplayName("given epub with JavaScript file when validate then throws EpubSecurityException")
        void givenEpubWithJavaScript_whenValidate_thenThrowsEpubSecurity() throws Exception {
            byte[] epub = createEpubWithEntry("scripts/app.js", "alert('hello')");

            assertThatThrownBy(() -> epubValidationService.validate(epub, "test.epub"))
                    .isInstanceOf(EpubSecurityException.class)
                    .hasMessageContaining("Forbidden file type")
                    .hasMessageContaining("app.js");
        }

        @Test
        @DisplayName("given epub with executable when validate then throws EpubSecurityException")
        void givenEpubWithExecutable_whenValidate_thenThrowsEpubSecurity() throws Exception {
            byte[] epub = createEpubWithEntry("payload.exe", "MZ fake exe");

            assertThatThrownBy(() -> epubValidationService.validate(epub, "test.epub"))
                    .isInstanceOf(EpubSecurityException.class)
                    .hasMessageContaining("Forbidden file type")
                    .hasMessageContaining("payload.exe");
        }

        @Test
        @DisplayName("given epub with shell script when validate then throws EpubSecurityException")
        void givenEpubWithShellScript_whenValidate_thenThrowsEpubSecurity() throws Exception {
            byte[] epub = createEpubWithEntry("hack.sh", "#!/bin/bash\nrm -rf /");

            assertThatThrownBy(() -> epubValidationService.validate(epub, "test.epub"))
                    .isInstanceOf(EpubSecurityException.class)
                    .hasMessageContaining("Forbidden file type");
        }

        @Test
        @DisplayName("given epub with Java class when validate then throws EpubSecurityException")
        void givenEpubWithJavaClass_whenValidate_thenThrowsEpubSecurity() throws Exception {
            byte[] epub = createEpubWithEntry("Evil.class", "cafebabe");

            assertThatThrownBy(() -> epubValidationService.validate(epub, "test.epub"))
                    .isInstanceOf(EpubSecurityException.class)
                    .hasMessageContaining("Forbidden file type");
        }
    }

    // ========================================================================
    // HTML/XHTML Content Sanitization Tests
    // ========================================================================

    @Nested
    @DisplayName("HTML Content Sanitization")
    class HtmlContentSanitization {

        @Test
        @DisplayName("given epub with script tag when validate then throws EpubSecurityException")
        void givenEpubWithScriptTag_whenValidate_thenThrowsEpubSecurity() throws Exception {
            byte[] epub = createEpubWithEntry("chapter1.xhtml",
                    "<html><body><script>alert('xss')</script></body></html>");

            assertThatThrownBy(() -> epubValidationService.validate(epub, "test.epub"))
                    .isInstanceOf(EpubSecurityException.class)
                    .hasMessageContaining("Script tag");
        }

        @Test
        @DisplayName("given epub with uppercase script tag when validate then throws EpubSecurityException")
        void givenEpubWithUppercaseScriptTag_whenValidate_thenThrowsEpubSecurity() throws Exception {
            byte[] epub = createEpubWithEntry("chapter1.xhtml",
                    "<html><body><SCRIPT>alert('xss')</SCRIPT></body></html>");

            assertThatThrownBy(() -> epubValidationService.validate(epub, "test.epub"))
                    .isInstanceOf(EpubSecurityException.class)
                    .hasMessageContaining("Script tag");
        }

        @Test
        @DisplayName("given epub with event handler when validate then throws EpubSecurityException")
        void givenEpubWithEventHandler_whenValidate_thenThrowsEpubSecurity() throws Exception {
            byte[] epub = createEpubWithEntry("chapter1.xhtml",
                    "<html><body><div onclick=\"alert('xss')\">Click me</div></body></html>");

            assertThatThrownBy(() -> epubValidationService.validate(epub, "test.epub"))
                    .isInstanceOf(EpubSecurityException.class)
                    .hasMessageContaining("Event handler");
        }

        @Test
        @DisplayName("given epub with onload handler when validate then throws EpubSecurityException")
        void givenEpubWithOnloadHandler_whenValidate_thenThrowsEpubSecurity() throws Exception {
            byte[] epub = createEpubWithEntry("chapter1.xhtml",
                    "<html><body onload=\"init()\"><p>Content</p></body></html>");

            assertThatThrownBy(() -> epubValidationService.validate(epub, "test.epub"))
                    .isInstanceOf(EpubSecurityException.class)
                    .hasMessageContaining("Event handler");
        }

        @Test
        @DisplayName("given epub with javascript protocol when validate then throws EpubSecurityException")
        void givenEpubWithJavascriptProtocol_whenValidate_thenThrowsEpubSecurity() throws Exception {
            byte[] epub = createEpubWithEntry("chapter1.xhtml",
                    "<html><body><a href=\"javascript:alert('xss')\">Click</a></body></html>");

            assertThatThrownBy(() -> epubValidationService.validate(epub, "test.epub"))
                    .isInstanceOf(EpubSecurityException.class)
                    .hasMessageContaining("JavaScript protocol");
        }

        @Test
        @DisplayName("given epub with iframe when validate then throws EpubSecurityException")
        void givenEpubWithIframe_whenValidate_thenThrowsEpubSecurity() throws Exception {
            byte[] epub = createEpubWithEntry("chapter1.xhtml",
                    "<html><body><iframe src=\"https://evil.com\"></iframe></body></html>");

            assertThatThrownBy(() -> epubValidationService.validate(epub, "test.epub"))
                    .isInstanceOf(EpubSecurityException.class)
                    .hasMessageContaining("Dangerous HTML tag");
        }

        @Test
        @DisplayName("given epub with embed tag when validate then throws EpubSecurityException")
        void givenEpubWithEmbedTag_whenValidate_thenThrowsEpubSecurity() throws Exception {
            byte[] epub = createEpubWithEntry("chapter1.xhtml",
                    "<html><body><embed src=\"plugin.swf\" /></body></html>");

            assertThatThrownBy(() -> epubValidationService.validate(epub, "test.epub"))
                    .isInstanceOf(EpubSecurityException.class)
                    .hasMessageContaining("Dangerous HTML tag");
        }

        @Test
        @DisplayName("given epub with object tag when validate then throws EpubSecurityException")
        void givenEpubWithObjectTag_whenValidate_thenThrowsEpubSecurity() throws Exception {
            byte[] epub = createEpubWithEntry("chapter1.xhtml",
                    "<html><body><object data=\"evil.swf\"></object></body></html>");

            assertThatThrownBy(() -> epubValidationService.validate(epub, "test.epub"))
                    .isInstanceOf(EpubSecurityException.class)
                    .hasMessageContaining("Dangerous HTML tag");
        }

        @Test
        @DisplayName("given epub with external form action when validate then throws EpubSecurityException")
        void givenEpubWithExternalFormAction_whenValidate_thenThrowsEpubSecurity() throws Exception {
            byte[] epub = createEpubWithEntry("chapter1.xhtml",
                    "<html><body><form action=\"https://evil.com/steal\"><input/></form></body></html>");

            assertThatThrownBy(() -> epubValidationService.validate(epub, "test.epub"))
                    .isInstanceOf(EpubSecurityException.class)
                    .hasMessageContaining("Form with external action");
        }

        @Test
        @DisplayName("given epub with .html extension containing script when validate then throws EpubSecurityException")
        void givenEpubWithHtmlExtensionContainingScript_whenValidate_thenThrowsEpubSecurity() throws Exception {
            byte[] epub = createEpubWithEntry("chapter1.html",
                    "<html><body><script>alert(1)</script></body></html>");

            assertThatThrownBy(() -> epubValidationService.validate(epub, "test.epub"))
                    .isInstanceOf(EpubSecurityException.class)
                    .hasMessageContaining("Script tag");
        }

        @Test
        @DisplayName("given epub with .htm extension containing script when validate then throws EpubSecurityException")
        void givenEpubWithHtmExtensionContainingScript_whenValidate_thenThrowsEpubSecurity() throws Exception {
            byte[] epub = createEpubWithEntry("chapter1.htm",
                    "<html><body><script>alert(1)</script></body></html>");

            assertThatThrownBy(() -> epubValidationService.validate(epub, "test.epub"))
                    .isInstanceOf(EpubSecurityException.class)
                    .hasMessageContaining("Script tag");
        }
    }

    // ========================================================================
    // SVG Content Sanitization Tests
    // ========================================================================

    @Nested
    @DisplayName("SVG Content Sanitization")
    class SvgContentSanitization {

        @Test
        @DisplayName("given epub with script in svg when validate then throws EpubSecurityException")
        void givenEpubWithScriptInSvg_whenValidate_thenThrowsEpubSecurity() throws Exception {
            byte[] epub = createEpubWithEntry("image.svg",
                    "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert('xss')</script></svg>");

            assertThatThrownBy(() -> epubValidationService.validate(epub, "test.epub"))
                    .isInstanceOf(EpubSecurityException.class)
                    .hasMessageContaining("Script tag")
                    .hasMessageContaining("SVG");
        }

        @Test
        @DisplayName("given epub with event handler in svg when validate then throws EpubSecurityException")
        void givenEpubWithEventHandlerInSvg_whenValidate_thenThrowsEpubSecurity() throws Exception {
            byte[] epub = createEpubWithEntry("image.svg",
                    "<svg xmlns=\"http://www.w3.org/2000/svg\"><rect onclick=\"alert(1)\"/></svg>");

            assertThatThrownBy(() -> epubValidationService.validate(epub, "test.epub"))
                    .isInstanceOf(EpubSecurityException.class)
                    .hasMessageContaining("Event handler")
                    .hasMessageContaining("SVG");
        }

        @Test
        @DisplayName("given epub with safe svg when validate then no exception")
        void givenEpubWithSafeSvg_whenValidate_thenNoException() throws Exception {
            byte[] epub = createEpubWithEntry("image.svg",
                    "<svg xmlns=\"http://www.w3.org/2000/svg\"><rect width=\"100\" height=\"100\"/></svg>");

            assertThatCode(() -> epubValidationService.validate(epub, "test.epub"))
                    .doesNotThrowAnyException();
        }
    }

    // ========================================================================
    // Path Traversal Tests
    // ========================================================================

    @Nested
    @DisplayName("Path Traversal Prevention")
    class PathTraversalPrevention {

        @Test
        @DisplayName("given epub with path traversal when validate then throws EpubSecurityException")
        void givenEpubWithPathTraversal_whenValidate_thenThrowsEpubSecurity() throws Exception {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            try (ZipOutputStream zos = new ZipOutputStream(baos)) {
                addMimetypeEntry(zos);
                addContainerXml(zos);
                addEntry(zos, "../../../etc/passwd", "root:x:0:0");
            }

            assertThatThrownBy(() -> epubValidationService.validate(baos.toByteArray(), "test.epub"))
                    .isInstanceOf(EpubSecurityException.class)
                    .hasMessageContaining("Path traversal");
        }

        @Test
        @DisplayName("given epub with absolute path when validate then throws EpubSecurityException")
        void givenEpubWithAbsolutePath_whenValidate_thenThrowsEpubSecurity() throws Exception {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            try (ZipOutputStream zos = new ZipOutputStream(baos)) {
                addMimetypeEntry(zos);
                addContainerXml(zos);
                addEntry(zos, "/etc/shadow", "sensitive data");
            }

            assertThatThrownBy(() -> epubValidationService.validate(baos.toByteArray(), "test.epub"))
                    .isInstanceOf(EpubSecurityException.class)
                    .hasMessageContaining("Absolute path");
        }

        @Test
        @DisplayName("given epub with nested path traversal when validate then throws EpubSecurityException")
        void givenEpubWithNestedPathTraversal_whenValidate_thenThrowsEpubSecurity() throws Exception {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            try (ZipOutputStream zos = new ZipOutputStream(baos)) {
                addMimetypeEntry(zos);
                addContainerXml(zos);
                addEntry(zos, "OEBPS/content/../../hack.txt", "pwned");
            }

            assertThatThrownBy(() -> epubValidationService.validate(baos.toByteArray(), "test.epub"))
                    .isInstanceOf(EpubSecurityException.class)
                    .hasMessageContaining("Path traversal");
        }
    }

    // ========================================================================
    // Zip Bomb Protection Tests
    // ========================================================================

    @Nested
    @DisplayName("Zip Bomb Protection")
    class ZipBombProtection {

        @Test
        @DisplayName("given epub with too many entries when validate then throws InvalidEpubException")
        void givenEpubWithTooManyEntries_whenValidate_thenThrowsInvalidEpub() throws Exception {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            try (ZipOutputStream zos = new ZipOutputStream(baos)) {
                addMimetypeEntry(zos);
                addContainerXml(zos);
                // Add enough entries to exceed the 10,000 limit
                // mimetype + container.xml = 2, so we need 9,999 more to hit 10,001
                for (int i = 0; i < 9_999; i++) {
                    zos.putNextEntry(new ZipEntry("file_" + i + ".txt"));
                    zos.closeEntry();
                }
            }

            assertThatThrownBy(() -> epubValidationService.validate(baos.toByteArray(), "test.epub"))
                    .isInstanceOf(InvalidEpubException.class)
                    .hasMessageContaining("too many entries");
        }
    }

    // ========================================================================
    // Helper Methods
    // ========================================================================

    /**
     * Creates a minimal valid EPUB with mimetype, container.xml, and one chapter.
     */
    private byte[] createMinimalEpub() throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            addMimetypeEntry(zos);
            addContainerXml(zos);
            addEntry(zos, "chapter1.xhtml",
                    "<html><body><p>Hello world</p></body></html>");
        }
        return baos.toByteArray();
    }

    /**
     * Creates a valid EPUB with a single custom entry added after the required structure.
     */
    private byte[] createEpubWithEntry(String entryName, String content) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            addMimetypeEntry(zos);
            addContainerXml(zos);
            addEntry(zos, entryName, content);
        }
        return baos.toByteArray();
    }

    /**
     * Adds the required "mimetype" entry as the first entry in the ZIP,
     * stored uncompressed per EPUB spec.
     */
    private void addMimetypeEntry(ZipOutputStream zos) throws IOException {
        ZipEntry mimetype = new ZipEntry("mimetype");
        mimetype.setMethod(ZipEntry.STORED);
        byte[] mimeBytes = "application/epub+zip".getBytes(StandardCharsets.UTF_8);
        mimetype.setSize(mimeBytes.length);
        mimetype.setCompressedSize(mimeBytes.length);
        CRC32 crc = new CRC32();
        crc.update(mimeBytes);
        mimetype.setCrc(crc.getValue());
        zos.putNextEntry(mimetype);
        zos.write(mimeBytes);
        zos.closeEntry();
    }

    /**
     * Adds a minimal META-INF/container.xml entry.
     */
    private void addContainerXml(ZipOutputStream zos) throws IOException {
        addEntry(zos, "META-INF/container.xml", """
                <?xml version="1.0"?>
                <container xmlns="urn:oasis:names:tc:opendocument:xmlns:container" version="1.0">
                    <rootfiles>
                        <rootfile full-path="content.opf" media-type="application/oebps-package+xml"/>
                    </rootfiles>
                </container>
                """);
    }

    /**
     * Adds a compressed entry with string content to the ZIP.
     */
    private void addEntry(ZipOutputStream zos, String name, String content) throws IOException {
        zos.putNextEntry(new ZipEntry(name));
        zos.write(content.getBytes(StandardCharsets.UTF_8));
        zos.closeEntry();
    }

    /**
     * Adds a STORED (uncompressed) entry with string content to the ZIP.
     */
    private void addStoredEntry(ZipOutputStream zos, String name, String content) throws IOException {
        ZipEntry entry = new ZipEntry(name);
        entry.setMethod(ZipEntry.STORED);
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        entry.setSize(bytes.length);
        entry.setCompressedSize(bytes.length);
        CRC32 crc = new CRC32();
        crc.update(bytes);
        entry.setCrc(crc.getValue());
        zos.putNextEntry(entry);
        zos.write(bytes);
        zos.closeEntry();
    }
}
