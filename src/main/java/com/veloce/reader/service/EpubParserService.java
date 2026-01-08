package com.veloce.reader.service;

import com.veloce.reader.domain.model.Chapter;
import com.veloce.reader.domain.model.EpubMetadata;
import com.veloce.reader.domain.model.ParsedEpub;
import com.veloce.reader.exception.InvalidEpubException;
import nl.siegmann.epublib.domain.Book;
import nl.siegmann.epublib.domain.Metadata;
import nl.siegmann.epublib.domain.Resource;
import nl.siegmann.epublib.domain.SpineReference;
import nl.siegmann.epublib.epub.EpubReader;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.safety.Safelist;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Service for parsing EPUB files using epublib and Jsoup for HTML cleaning.
 */
@Service
public class EpubParserService {

    private static final Logger log = LoggerFactory.getLogger(EpubParserService.class);
    private static final String SHA256_PREFIX = "sha256:";

    private final EpubReader epubReader;

    public EpubParserService() {
        this.epubReader = new EpubReader();
    }

    public ParsedEpub parse(Path filePath) throws InvalidEpubException {
        if (filePath == null) {
            throw new InvalidEpubException("File path cannot be null");
        }

        if (!Files.exists(filePath)) {
            throw InvalidEpubException.fileNotFound(filePath.toString());
        }

        if (!Files.isReadable(filePath)) {
            throw new InvalidEpubException("Cannot read file: " + filePath);
        }

        try {
            byte[] fileData = Files.readAllBytes(filePath);
            String fileName = filePath.getFileName().toString();
            return parseInternal(fileData, fileName);
        } catch (IOException e) {
            throw InvalidEpubException.parsingError(filePath.toString(), e);
        }
    }

    public ParsedEpub parse(InputStream inputStream, String fileName) throws InvalidEpubException {
        if (inputStream == null) {
            throw new InvalidEpubException("Input stream cannot be null");
        }

        if (fileName == null || fileName.isBlank()) {
            fileName = "unknown.epub";
        }

        try {
            byte[] fileData = inputStream.readAllBytes();
            return parseInternal(fileData, fileName);
        } catch (IOException e) {
            throw InvalidEpubException.parsingError(fileName, e);
        }
    }

    public ParsedEpub parse(byte[] epubData, String fileName) throws InvalidEpubException {
        if (epubData == null || epubData.length == 0) {
            throw new InvalidEpubException("EPUB data cannot be null or empty");
        }

        if (fileName == null || fileName.isBlank()) {
            fileName = "unknown.epub";
        }

        return parseInternal(epubData, fileName);
    }

    /**
     * Internal method that performs the actual parsing.
     */
    private ParsedEpub parseInternal(byte[] epubData, String fileName) throws InvalidEpubException {
        log.debug("Parsing EPUB file: {}", fileName);

        // Pre-validate EPUB structure before calling epublib (which can hang on invalid input)
        validateEpubStructure(epubData, fileName);

        // Calculate file hash
        String fileHash = calculateSha256Hash(epubData);

        // Parse the EPUB
        Book book;
        try (ByteArrayInputStream bais = new ByteArrayInputStream(epubData)) {
            book = epubReader.readEpub(bais);
        } catch (IOException e) {
            throw InvalidEpubException.parsingError(fileName, e);
        }

        if (book == null) {
            throw InvalidEpubException.invalidFormat(fileName, "Failed to read EPUB structure");
        }

        // Extract metadata
        EpubMetadata metadata = extractMetadata(book.getMetadata(), fileName);

        // Extract chapters following spine order
        List<Chapter> chapters = extractChapters(book, fileName);

        // Calculate total words
        int totalWords = chapters.stream()
                .mapToInt(Chapter::wordCount)
                .sum();

        // Extract cover image
        byte[] coverData = null;
        String coverMediaType = null;
        Resource coverImage = book.getCoverImage();
        if (coverImage != null) {
            try {
                coverData = coverImage.getData();
                coverMediaType = coverImage.getMediaType() != null
                        ? coverImage.getMediaType().getName()
                        : "image/jpeg";
                log.debug("Extracted cover image: {} bytes, type: {}", coverData.length, coverMediaType);
            } catch (IOException e) {
                log.warn("Failed to extract cover image from EPUB: {}", e.getMessage());
            }
        } else {
            log.debug("No cover image found in EPUB: {}", fileName);
        }

        log.info("Successfully parsed EPUB '{}': {} chapters, {} total words, cover: {}",
                metadata.title(), chapters.size(), totalWords, coverData != null);

        return new ParsedEpub(metadata, chapters, totalWords, fileHash, coverData, coverMediaType);
    }

    /**
     * Extracts metadata from the EPUB.
     */
    private EpubMetadata extractMetadata(Metadata metadata, String fileName) {
        if (metadata == null) {
            log.warn("No metadata found in EPUB: {}", fileName);
            return new EpubMetadata(
                    extractTitleFromFileName(fileName),
                    List.of(),
                    null,
                    null,
                    null,
                    null
            );
        }

        // Extract title
        String title = getFirstOrDefault(metadata.getTitles(), extractTitleFromFileName(fileName));

        // Extract authors
        List<String> authors = metadata.getAuthors().stream()
                .map(author -> {
                    String firstname = author.getFirstname();
                    String lastname = author.getLastname();
                    if (firstname != null && lastname != null) {
                        return firstname.trim() + " " + lastname.trim();
                    } else if (lastname != null) {
                        return lastname.trim();
                    } else if (firstname != null) {
                        return firstname.trim();
                    }
                    return "Unknown Author";
                })
                .toList();

        // Extract language
        String language = getFirstOrDefault(Collections.singletonList(metadata.getLanguage()), null);

        // Extract publisher
        String publisher = getFirstOrDefault(metadata.getPublishers(), null);

        // Extract description
        String description = getFirstOrDefault(metadata.getDescriptions(), null);
        if (description != null) {
            // Clean HTML from description
            description = Jsoup.clean(description, Safelist.none());
        }

        // Extract ISBN
        String isbn = extractIsbn(metadata);

        return new EpubMetadata(title, authors, language, publisher, description, isbn);
    }

    /**
     * Extracts chapters from the EPUB following spine order.
     */
    private List<Chapter> extractChapters(Book book, String fileName) throws InvalidEpubException {
        List<Chapter> chapters = new ArrayList<>();
        List<SpineReference> spineReferences = book.getSpine().getSpineReferences();

        if (spineReferences.isEmpty()) {
            log.warn("No spine references found in EPUB: {}", fileName);
            throw InvalidEpubException.invalidFormat(fileName, "No content found in EPUB spine");
        }

        int order = 0;
        for (SpineReference spineRef : spineReferences) {
            Resource resource = spineRef.getResource();
            if (resource == null) {
                log.warn("Null resource in spine at position {}", order);
                continue;
            }

            try {
                Chapter chapter = extractChapter(resource, order);
                if (chapter != null && chapter.wordCount() > 0) {
                    chapters.add(chapter);
                    order++;
                }
            } catch (IOException e) {
                log.warn("Failed to extract chapter from resource {}: {}",
                        resource.getId(), e.getMessage());
            }
        }

        if (chapters.isEmpty()) {
            throw InvalidEpubException.invalidFormat(fileName, "No readable chapters found");
        }

        return chapters;
    }

    /**
     * Extracts a single chapter from an EPUB resource.
     */
    private Chapter extractChapter(Resource resource, int order) throws IOException {
        String id = resource.getId();
        if (id == null || id.isBlank()) {
            id = "chapter-" + order;
        }

        // Get the HTML content
        byte[] data = resource.getData();
        if (data == null || data.length == 0) {
            return null;
        }

        String htmlContent = new String(data, StandardCharsets.UTF_8);

        // Parse HTML with Jsoup
        Document doc = Jsoup.parse(htmlContent);

        // Remove unwanted elements
        doc.select("script, style, nav, header, footer, aside").remove();

        // Extract title from the document
        String title = extractChapterTitle(doc, resource.getTitle(), order);

        // Get cleaned HTML (body content only)
        String cleanedHtml = doc.body() != null ? doc.body().html() : "";

        // Get plain text
        String plainText = extractPlainText(doc);

        // Count words
        int wordCount = countWords(plainText);

        return new Chapter(id, title, order, cleanedHtml, plainText, wordCount);
    }

    /**
     * Extracts the chapter title from the document.
     */
    private String extractChapterTitle(Document doc, String resourceTitle, int order) {
        // Try to get title from resource
        if (resourceTitle != null && !resourceTitle.isBlank()) {
            return resourceTitle.trim();
        }

        // Try to get from h1, h2, or title element
        var h1 = doc.selectFirst("h1");
        if (h1 != null && !h1.text().isBlank()) {
            return h1.text().trim();
        }

        var h2 = doc.selectFirst("h2");
        if (h2 != null && !h2.text().isBlank()) {
            return h2.text().trim();
        }

        var titleElement = doc.selectFirst("title");
        if (titleElement != null && !titleElement.text().isBlank()) {
            return titleElement.text().trim();
        }

        // Default title
        return "Chapter " + (order + 1);
    }

    /**
     * Extracts plain text from the HTML document.
     * Removes all HTML tags while preserving paragraph structure.
     */
    private String extractPlainText(Document doc) {
        if (doc.body() == null) {
            return "";
        }

        // Configure output settings to preserve whitespace
        doc.outputSettings().prettyPrint(false);

        // Get text content, normalizing whitespace
        String text = doc.body().text();

        // Normalize whitespace while preserving single spaces
        text = text.replaceAll("\\s+", " ").trim();

        return text;
    }

    /**
     * Counts the number of words in a text.
     */
    private int countWords(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }

        // Split by whitespace and count non-empty tokens
        String[] words = text.trim().split("\\s+");
        return words.length;
    }

    /**
     * Calculates SHA-256 hash of the given data.
     */
    private String calculateSha256Hash(byte[] data) throws InvalidEpubException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(data);
            String hexHash = HexFormat.of().formatHex(hashBytes);
            return SHA256_PREFIX + hexHash;
        } catch (NoSuchAlgorithmException e) {
            throw new InvalidEpubException("SHA-256 algorithm not available", e);
        }
    }

    /**
     * Extracts ISBN from metadata identifiers.
     */
    private String extractIsbn(Metadata metadata) {
        if (metadata.getIdentifiers() == null) {
            return null;
        }

        return metadata.getIdentifiers().stream()
                .filter(id -> id.getScheme() != null &&
                             id.getScheme().toLowerCase().contains("isbn"))
                .map(nl.siegmann.epublib.domain.Identifier::getValue)
                .findFirst()
                .orElse(null);
    }

    /**
     * Gets the first element from a list or returns the default value.
     */
    private String getFirstOrDefault(List<String> list, String defaultValue) {
        if (list == null || list.isEmpty()) {
            return defaultValue;
        }
        String first = list.get(0);
        return (first != null && !first.isBlank()) ? first.trim() : defaultValue;
    }

    /**
     * Extracts a readable title from the filename.
     */
    private String extractTitleFromFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return "Untitled";
        }

        // Remove .epub extension
        String name = fileName;
        if (name.toLowerCase().endsWith(".epub")) {
            name = name.substring(0, name.length() - 5);
        }

        // Replace underscores and hyphens with spaces
        name = name.replace('_', ' ').replace('-', ' ');

        return name.trim().isEmpty() ? "Untitled" : name.trim();
    }

    /**
     * Validates that the data is a valid EPUB structure before passing to epublib.
     * This prevents epublib from hanging on invalid input.
     *
     * <p>Checks performed:</p>
     * <ul>
     *   <li>Data starts with ZIP magic bytes (PK\x03\x04)</li>
     *   <li>ZIP contains either 'mimetype' or 'META-INF/container.xml'</li>
     * </ul>
     */
    private void validateEpubStructure(byte[] data, String fileName) throws InvalidEpubException {
        // Check ZIP magic bytes: PK\x03\x04
        if (data.length < 4 ||
            data[0] != 0x50 || // 'P'
            data[1] != 0x4B || // 'K'
            data[2] != 0x03 ||
            data[3] != 0x04) {
            throw InvalidEpubException.invalidFormat(fileName, "Not a valid ZIP/EPUB file (invalid magic bytes)");
        }

        // Check for required EPUB entries
        boolean hasMimetype = false;
        boolean hasContainer = false;

        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(data))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String entryName = entry.getName();
                if ("mimetype".equals(entryName)) {
                    hasMimetype = true;
                } else if ("META-INF/container.xml".equals(entryName)) {
                    hasContainer = true;
                }

                if (hasMimetype || hasContainer) {
                    break; // Found at least one required entry
                }
            }
        } catch (IOException e) {
            throw InvalidEpubException.invalidFormat(fileName, "Cannot read ZIP structure: " + e.getMessage());
        }

        if (!hasMimetype && !hasContainer) {
            throw InvalidEpubException.invalidFormat(fileName, "Missing required EPUB entries (mimetype or META-INF/container.xml)");
        }
    }
}
