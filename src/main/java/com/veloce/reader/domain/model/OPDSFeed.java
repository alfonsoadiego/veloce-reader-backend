package com.veloce.reader.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Model representing a parsed OPDS Atom feed.
 * OPDS (Open Publication Distribution System) uses Atom feeds to distribute catalogs.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OPDSFeed {

    /**
     * Feed ID (typically a URI)
     */
    private String id;

    /**
     * Feed title
     */
    private String title;

    /**
     * Feed subtitle (optional)
     */
    private String subtitle;

    /**
     * Feed last updated time
     */
    private Instant updated;

    /**
     * Feed author
     */
    private String author;

    /**
     * Feed icon URL
     */
    private String icon;

    /**
     * List of entries (books or navigation items)
     */
    @Builder.Default
    private List<OPDSEntry> entries = new ArrayList<>();

    /**
     * List of feed-level links
     */
    @Builder.Default
    private List<OPDSLink> links = new ArrayList<>();

    /**
     * Total results (for paginated feeds)
     */
    private Integer totalResults;

    /**
     * Items per page
     */
    private Integer itemsPerPage;

    /**
     * Start index for pagination
     */
    private Integer startIndex;

    /**
     * Represents a link in an OPDS feed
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
         * Link relation type
         */
        private String rel;

        /**
         * MIME type
         */
        private String type;

        /**
         * Link title
         */
        private String title;

        /**
         * Facet group (for faceted navigation)
         */
        private String facetGroup;

        /**
         * Whether this is the active facet
         */
        private Boolean activeFacet;

        /**
         * Count of items (for navigation links)
         */
        private Integer count;
    }

    /**
     * Represents an entry in an OPDS feed (can be a book or navigation item)
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OPDSEntry {
        /**
         * Entry ID
         */
        private String id;

        /**
         * Entry title
         */
        private String title;

        /**
         * Entry updated time
         */
        private Instant updated;

        /**
         * Entry published time
         */
        private Instant published;

        /**
         * Authors
         */
        @Builder.Default
        private List<String> authors = new ArrayList<>();

        /**
         * Summary/description (may contain HTML)
         */
        private String summary;

        /**
         * Content (longer description, may contain HTML)
         */
        private String content;

        /**
         * Language code
         */
        private String language;

        /**
         * Publisher
         */
        private String publisher;

        /**
         * Rights/copyright
         */
        private String rights;

        /**
         * Categories/tags
         */
        @Builder.Default
        private List<String> categories = new ArrayList<>();

        /**
         * Links (acquisition, cover, navigation, etc.)
         */
        @Builder.Default
        private List<OPDSLink> links = new ArrayList<>();

        /**
         * Whether this is a navigation entry (points to another feed)
         */
        private boolean isNavigation;
    }
}
