package com.veloce.reader.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

/**
 * Response DTO for a single OPDS entry (book).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OPDSEntryResponse {

    /**
     * Unique ID of the entry (from OPDS feed)
     */
    private String id;

    /**
     * Book title
     */
    private String title;

    /**
     * List of authors
     */
    private List<String> authors;

    /**
     * Book summary/description
     */
    private String summary;

    /**
     * Language code (e.g., "en", "es")
     */
    private String language;

    /**
     * Publisher name
     */
    private String publisher;

    /**
     * Publication date
     */
    private Instant published;

    /**
     * Last updated date
     */
    private Instant updated;

    /**
     * ISBN if available
     */
    private String isbn;

    /**
     * Cover image URL (if available)
     */
    private String coverUrl;

    /**
     * Thumbnail URL (if available, smaller version)
     */
    private String thumbnailUrl;

    /**
     * Categories/tags
     */
    private List<String> categories;

    /**
     * Available download links
     */
    private List<OPDSLink> downloadLinks;

    /**
     * Whether this book is already in the local library
     */
    private boolean inLibrary;

    /**
     * Local book ID if already imported
     */
    private String localBookId;

    /**
     * Represents a download link for an OPDS entry
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OPDSLink {
        /**
         * Link URL
         */
        private String href;

        /**
         * MIME type (e.g., "application/epub+zip")
         */
        private String type;

        /**
         * Link relation (e.g., "http://opds-spec.org/acquisition")
         */
        private String rel;

        /**
         * Link title/label
         */
        private String title;

        /**
         * File size in bytes (if available)
         */
        private Long size;
    }
}
