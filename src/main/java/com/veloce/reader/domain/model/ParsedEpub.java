package com.veloce.reader.domain.model;

import java.util.List;

/**
 * Represents a fully parsed EPUB file with all its content and metadata.
 * This is the main output of the EPUB parsing process.
 *
 * @param metadata   The bibliographic metadata of the book
 * @param chapters   List of chapters in reading order (spine order)
 * @param totalWords Total word count across all chapters
 * @param fileHash   SHA-256 hash of the file in format "sha256:abc123..."
 */
public record ParsedEpub(
    EpubMetadata metadata,
    List<Chapter> chapters,
    int totalWords,
    String fileHash
) {
    /**
     * Creates a ParsedEpub with validation.
     */
    public ParsedEpub {
        if (metadata == null) {
            throw new IllegalArgumentException("Metadata cannot be null");
        }
        if (chapters == null) {
            chapters = List.of();
        }
        if (totalWords < 0) {
            throw new IllegalArgumentException("Total words cannot be negative");
        }
        if (fileHash == null || !fileHash.startsWith("sha256:")) {
            throw new IllegalArgumentException("File hash must be in format 'sha256:...'");
        }
    }
}
