package com.veloce.reader.domain.model;

/**
 * Represents a single chapter extracted from an EPUB file.
 * Contains both the original HTML content and cleaned plain text.
 *
 * @param id          Unique identifier for the chapter
 * @param title       The chapter title
 * @param order       The order of the chapter in the book (0-indexed)
 * @param htmlContent The original HTML content of the chapter
 * @param plainText   The cleaned plain text content (no HTML tags)
 * @param wordCount   The number of words in this chapter
 */
public record Chapter(
    String id,
    String title,
    int order,
    String htmlContent,
    String plainText,
    int wordCount
) {
    /**
     * Creates a Chapter with validation.
     */
    public Chapter {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Chapter id cannot be null or blank");
        }
        if (order < 0) {
            throw new IllegalArgumentException("Chapter order cannot be negative");
        }
        if (wordCount < 0) {
            throw new IllegalArgumentException("Word count cannot be negative");
        }
    }
}
