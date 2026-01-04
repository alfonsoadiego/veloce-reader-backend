package com.veloce.reader.domain.model;

import java.util.List;

/**
 * Represents the metadata extracted from an EPUB file.
 * Contains bibliographic information about the book.
 *
 * @param title       The title of the book
 * @param authors     List of author names
 * @param language    The language code (e.g., "en", "es")
 * @param publisher   The publisher name
 * @param description A brief description or synopsis of the book
 * @param isbn        The ISBN identifier if available
 */
public record EpubMetadata(
    String title,
    List<String> authors,
    String language,
    String publisher,
    String description,
    String isbn
) {
    /**
     * Creates an EpubMetadata with default empty values for null fields.
     */
    public EpubMetadata {
        if (authors == null) {
            authors = List.of();
        }
    }
}
