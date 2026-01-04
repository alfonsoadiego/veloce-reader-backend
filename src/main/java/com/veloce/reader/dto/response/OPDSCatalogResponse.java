package com.veloce.reader.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Response DTO for OPDS catalog (list of entries).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OPDSCatalogResponse {

    /**
     * Feed title from OPDS server
     */
    private String title;

    /**
     * Feed ID/URI
     */
    private String id;

    /**
     * Server name (from configuration)
     */
    private String serverName;

    /**
     * Total number of entries in the catalog
     */
    private int totalEntries;

    /**
     * List of catalog entries
     */
    private List<OPDSEntryResponse> entries;

    /**
     * Navigation links for pagination
     */
    private OPDSNavigationLinks navigation;

    /**
     * Sub-catalogs (for navigation feeds)
     */
    private List<OPDSSubCatalog> subCatalogs;

    /**
     * Navigation links for OPDS feed pagination
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OPDSNavigationLinks {
        private String self;
        private String next;
        private String previous;
        private String first;
        private String last;
        private String search;
    }

    /**
     * Sub-catalog (for navigation feeds like "By Author", "By Category")
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OPDSSubCatalog {
        private String id;
        private String title;
        private String href;
        private String type;
        private int count;
    }
}
