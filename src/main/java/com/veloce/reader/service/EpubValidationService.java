package com.veloce.reader.service;

import com.veloce.reader.exception.EpubSecurityException;
import com.veloce.reader.exception.InvalidEpubException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Service for deep validation and sanitization of EPUB files.
 * <p>
 * Performs comprehensive security checks beyond basic format validation:
 * <ul>
 *   <li>ZIP magic bytes verification</li>
 *   <li>EPUB structure validation (mimetype entry, container.xml)</li>
 *   <li>Zip bomb protection (entry count, total and per-entry size limits)</li>
 *   <li>Path traversal prevention</li>
 *   <li>Dangerous file type detection</li>
 *   <li>HTML/XHTML content sanitization (script tags, event handlers, iframes, etc.)</li>
 *   <li>SVG content sanitization</li>
 * </ul>
 * <p>
 * This service should be called <b>before</b> parsing with {@link EpubParserService}.
 */
@Service
@Slf4j
public class EpubValidationService {

    /** Maximum total uncompressed size of all entries (500MB) — zip bomb protection. */
    private static final long MAX_TOTAL_UNCOMPRESSED_SIZE = 500L * 1024 * 1024;

    /** Maximum uncompressed size of a single entry (100MB). */
    private static final long MAX_ENTRY_SIZE = 100L * 1024 * 1024;

    /** Maximum number of entries allowed in the ZIP archive — zip bomb protection. */
    private static final int MAX_ENTRIES = 10_000;

    /** File extensions that indicate dangerous/executable content — always rejected. */
    private static final Set<String> DANGEROUS_EXTENSIONS = Set.of(
            ".js", ".exe", ".bat", ".sh", ".php", ".py", ".rb", ".pl",
            ".class", ".jar", ".war"
    );

    /** File extensions known to be safe in EPUB archives. */
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            ".xhtml", ".html", ".htm", ".css", ".xml", ".ncx", ".opf",
            ".jpg", ".jpeg", ".png", ".gif", ".svg", ".webp",
            ".ttf", ".otf", ".woff", ".woff2",
            ".smil", ".txt", ".pls", ".mp3", ".mp4", ".ogg", ".m4a",
            ""  // no extension (e.g., the mimetype file)
    );

    /** File extensions containing HTML/XHTML content that requires sanitization checks. */
    private static final Set<String> HTML_EXTENSIONS = Set.of(".xhtml", ".html", ".htm");

    // Compiled content-scanning patterns
    private static final Pattern SCRIPT_TAG_PATTERN =
            Pattern.compile("(?i)<\\s*script\\b");
    private static final Pattern JAVASCRIPT_PROTOCOL_PATTERN =
            Pattern.compile("(?i)javascript\\s*:");
    private static final Pattern EVENT_HANDLER_PATTERN =
            Pattern.compile("(?i)\\s+on[a-z]+\\s*=");
    private static final Pattern DANGEROUS_TAGS_PATTERN =
            Pattern.compile("(?i)<\\s*(iframe|embed|object|applet)\\b");
    private static final Pattern EXTERNAL_FORM_ACTION_PATTERN =
            Pattern.compile("(?i)<form[^>]*\\baction\\s*=\\s*[\"']?\\s*https?://");

    /**
     * Validates an EPUB file from raw bytes.
     * Performs deep inspection of the ZIP structure, file types, and content.
     *
     * @param epubData The EPUB file content as bytes
     * @param filename Original filename (used in error messages)
     * @throws InvalidEpubException  if the file is not a valid EPUB
     * @throws EpubSecurityException if the file contains dangerous content
     */
    public void validate(byte[] epubData, String filename) throws InvalidEpubException {
        log.debug("Validating EPUB: {}", filename);

        validateMagicBytes(epubData, filename);
        validateZipContents(epubData, filename);

        log.debug("EPUB validation passed: {}", filename);
    }

    /**
     * Reads an EPUB from an InputStream, validates it, and returns the raw bytes.
     * Useful when the caller needs the byte array for further processing after validation.
     *
     * @param inputStream The input stream containing the EPUB data
     * @param filename    Original filename (used in error messages)
     * @return The validated EPUB data as bytes
     * @throws InvalidEpubException  if the data is not a valid EPUB
     * @throws EpubSecurityException if the data contains dangerous content
     */
    public byte[] validateAndRead(InputStream inputStream, String filename) throws InvalidEpubException {
        try {
            byte[] data = inputStream.readAllBytes();
            validate(data, filename);
            return data;
        } catch (IOException e) {
            throw new InvalidEpubException("Failed to read EPUB data: " + e.getMessage(), e);
        }
    }

    // ========================================================================
    // Magic Bytes Validation
    // ========================================================================

    private void validateMagicBytes(byte[] data, String filename) {
        if (data == null || data.length < 4) {
            throw InvalidEpubException.invalidFormat(filename, "File is empty or too small");
        }
        // ZIP magic number: PK (0x50 0x4B)
        if (data[0] != 0x50 || data[1] != 0x4B) {
            throw InvalidEpubException.invalidFormat(filename,
                    "Not a valid ZIP/EPUB file (invalid magic bytes)");
        }
    }

    // ========================================================================
    // ZIP Structure & Content Validation
    // ========================================================================

    private void validateZipContents(byte[] data, String filename) {
        boolean foundMimetype = false;
        boolean foundContainerXml = false;
        boolean isFirstEntry = true;
        int entryCount = 0;
        long totalUncompressedSize = 0;

        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(data))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                entryCount++;
                if (entryCount > MAX_ENTRIES) {
                    throw new InvalidEpubException(
                            "EPUB contains too many entries (>" + MAX_ENTRIES + "), possible zip bomb");
                }

                String entryName = entry.getName();

                // Path traversal checks apply to all entries
                validateEntryPath(entryName);

                // Skip directory entries for content checks
                if (entry.isDirectory()) {
                    isFirstEntry = false;
                    zis.closeEntry();
                    continue;
                }

                // Read entry content with per-entry size limit
                byte[] entryContent = readEntryWithLimit(zis, entryName);
                long entrySize = entryContent.length;

                // Track total uncompressed size (zip bomb protection)
                totalUncompressedSize += entrySize;
                if (totalUncompressedSize > MAX_TOTAL_UNCOMPRESSED_SIZE) {
                    throw new InvalidEpubException(
                            "EPUB total uncompressed size exceeds " +
                                    (MAX_TOTAL_UNCOMPRESSED_SIZE / (1024 * 1024)) + "MB limit, possible zip bomb");
                }

                // First file entry must be "mimetype" with correct content
                if (isFirstEntry) {
                    isFirstEntry = false;
                    if (!"mimetype".equals(entryName)) {
                        throw InvalidEpubException.invalidFormat(filename,
                                "First entry must be 'mimetype', found '" + entryName + "'");
                    }
                    foundMimetype = true;
                    String mimeContent = new String(entryContent, StandardCharsets.UTF_8).trim();
                    if (!"application/epub+zip".equals(mimeContent)) {
                        throw InvalidEpubException.invalidFormat(filename,
                                "Invalid mimetype: expected 'application/epub+zip', got '" + mimeContent + "'");
                    }
                    zis.closeEntry();
                    continue;
                }
                isFirstEntry = false;

                // Track container.xml presence
                if ("META-INF/container.xml".equals(entryName)) {
                    foundContainerXml = true;
                }

                // File extension checks (dangerous types, unknown types)
                validateFileExtension(entryName);

                // Content validation for HTML/XHTML files
                String ext = getExtension(entryName);
                if (HTML_EXTENSIONS.contains(ext)) {
                    String content = new String(entryContent, StandardCharsets.UTF_8);
                    validateHtmlContent(entryName, content);
                }

                // Content validation for SVG files
                if (".svg".equals(ext)) {
                    String content = new String(entryContent, StandardCharsets.UTF_8);
                    validateSvgContent(entryName, content);
                }

                zis.closeEntry();
            }
        } catch (InvalidEpubException e) {
            // Also covers EpubSecurityException (subclass)
            throw e;
        } catch (IOException e) {
            throw InvalidEpubException.invalidFormat(filename,
                    "Failed to read ZIP structure: " + e.getMessage());
        }

        // Verify required entries were found
        if (!foundMimetype) {
            throw InvalidEpubException.invalidFormat(filename, "Missing required 'mimetype' entry");
        }
        if (!foundContainerXml) {
            throw InvalidEpubException.invalidFormat(filename, "Missing required 'META-INF/container.xml'");
        }
    }

    // ========================================================================
    // Entry-Level Validation
    // ========================================================================

    private void validateEntryPath(String entryName) {
        if (entryName.contains("..")) {
            throw new EpubSecurityException(
                    "Path traversal detected in entry: '" + entryName + "'");
        }
        if (entryName.startsWith("/")) {
            throw new EpubSecurityException(
                    "Absolute path detected in entry: '" + entryName + "'");
        }
    }

    private void validateFileExtension(String entryName) {
        String ext = getExtension(entryName);
        if (DANGEROUS_EXTENSIONS.contains(ext)) {
            throw new EpubSecurityException(
                    "Forbidden file type found: '" + entryName + "'");
        }
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            log.warn("Unknown file extension in EPUB entry: '{}'", entryName);
        }
    }

    // ========================================================================
    // HTML/XHTML Content Validation
    // ========================================================================

    private void validateHtmlContent(String entryName, String content) {
        if (SCRIPT_TAG_PATTERN.matcher(content).find()) {
            throw new EpubSecurityException(
                    "Script tag found in '" + entryName + "'");
        }
        if (JAVASCRIPT_PROTOCOL_PATTERN.matcher(content).find()) {
            throw new EpubSecurityException(
                    "JavaScript protocol found in '" + entryName + "'");
        }
        if (EVENT_HANDLER_PATTERN.matcher(content).find()) {
            throw new EpubSecurityException(
                    "Event handler attribute found in '" + entryName + "'");
        }
        if (DANGEROUS_TAGS_PATTERN.matcher(content).find()) {
            throw new EpubSecurityException(
                    "Dangerous HTML tag found in '" + entryName + "'");
        }
        if (EXTERNAL_FORM_ACTION_PATTERN.matcher(content).find()) {
            throw new EpubSecurityException(
                    "Form with external action URL found in '" + entryName + "'");
        }
    }

    // ========================================================================
    // SVG Content Validation
    // ========================================================================

    private void validateSvgContent(String entryName, String content) {
        if (SCRIPT_TAG_PATTERN.matcher(content).find()) {
            throw new EpubSecurityException(
                    "Script tag found in SVG file '" + entryName + "'");
        }
        if (EVENT_HANDLER_PATTERN.matcher(content).find()) {
            throw new EpubSecurityException(
                    "Event handler found in SVG file '" + entryName + "'");
        }
    }

    // ========================================================================
    // Utility Methods
    // ========================================================================

    /**
     * Reads the current ZIP entry content with a per-entry size limit.
     * Prevents memory exhaustion from decompression bombs.
     */
    private byte[] readEntryWithLimit(ZipInputStream zis, String entryName) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        long totalRead = 0;
        int bytesRead;
        while ((bytesRead = zis.read(buffer)) != -1) {
            totalRead += bytesRead;
            if (totalRead > MAX_ENTRY_SIZE) {
                throw new InvalidEpubException(
                        "EPUB entry '" + entryName + "' exceeds maximum size of " +
                                (MAX_ENTRY_SIZE / (1024 * 1024)) + "MB");
            }
            baos.write(buffer, 0, bytesRead);
        }
        return baos.toByteArray();
    }

    /**
     * Extracts the lowercase file extension from a path (e.g., ".xhtml").
     * Returns empty string if no extension is found.
     */
    private String getExtension(String path) {
        if (path == null || path.isEmpty()) {
            return "";
        }
        String fileName = path.contains("/") ? path.substring(path.lastIndexOf('/') + 1) : path;
        int lastDot = fileName.lastIndexOf('.');
        if (lastDot < 0 || lastDot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(lastDot).toLowerCase();
    }
}
