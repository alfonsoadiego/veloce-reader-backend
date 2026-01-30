package com.veloce.reader.controller;

import com.veloce.reader.dto.request.OPDSConfigRequest;
import com.veloce.reader.dto.response.OPDSCatalogResponse;
import com.veloce.reader.dto.response.OPDSConfigResponse;
import com.veloce.reader.dto.response.OPDSEntryResponse;
import com.veloce.reader.service.OPDSClientService;
import com.veloce.reader.util.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST Controller for OPDS (Open Publication Distribution System) operations.
 * Provides endpoints for configuring, browsing, and importing from OPDS servers.
 *
 * <p>Endpoints:
 * <ul>
 *   <li>POST /api/opds/configure - Configure OPDS server connection</li>
 *   <li>GET /api/opds/configuration - Get current configuration</li>
 *   <li>DELETE /api/opds/configuration - Clear OPDS configuration</li>
 *   <li>GET /api/opds/catalog - Get OPDS catalog</li>
 *   <li>GET /api/opds/search - Search OPDS catalog</li>
 *   <li>GET /api/opds/entry/{id} - Get specific entry details</li>
 *   <li>POST /api/opds/import/{id} - Import book from OPDS</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/opds")
@RequiredArgsConstructor
@Slf4j
public class OPDSController {

    private final OPDSClientService opdsClientService;

    /**
     * Configure the OPDS server connection.
     * Tests the connection and saves the configuration.
     *
     * @param request OPDS configuration containing server URL and optional credentials
     * @return Configuration status including connection test result
     */
    @PostMapping("/configure")
    public ResponseEntity<OPDSConfigResponse> configure(@Valid @RequestBody OPDSConfigRequest request) {
        log.info("Received OPDS configuration request for URL: {}", request.getUrl());
        String userId = SecurityUtils.getCurrentUserId();
        OPDSConfigResponse response = opdsClientService.configure(request, userId);
        return ResponseEntity.ok(response);
    }

    /**
     * Get the current OPDS configuration status.
     *
     * @return Current configuration status
     */
    @GetMapping("/configuration")
    public ResponseEntity<OPDSConfigResponse> getConfiguration() {
        String userId = SecurityUtils.getCurrentUserId();
        OPDSConfigResponse response = opdsClientService.getConfiguration(userId);
        return ResponseEntity.ok(response);
    }

    /**
     * Clear the OPDS configuration.
     *
     * @return Empty response on success
     */
    @DeleteMapping("/configuration")
    public ResponseEntity<Void> clearConfiguration() {
        log.info("Clearing OPDS configuration");
        String userId = SecurityUtils.getCurrentUserId();
        opdsClientService.clearConfiguration(userId);
        return ResponseEntity.noContent().build();
    }

    /**
     * Get the OPDS catalog.
     *
     * @param path Optional path within the catalog (for navigation)
     * @return Catalog response with entries
     */
    @GetMapping("/catalog")
    public ResponseEntity<OPDSCatalogResponse> getCatalog(
            @RequestParam(required = false) String path) {
        log.debug("Fetching OPDS catalog, path: {}", path);
        String userId = SecurityUtils.getCurrentUserId();
        OPDSCatalogResponse response = opdsClientService.getCatalog(path, userId);
        return ResponseEntity.ok(response);
    }

    /**
     * Search the OPDS catalog.
     *
     * @param q Search query string
     * @return Catalog response with matching entries
     */
    @GetMapping("/search")
    public ResponseEntity<OPDSCatalogResponse> search(@RequestParam String q) {
        log.debug("Searching OPDS catalog with query: {}", q);
        String userId = SecurityUtils.getCurrentUserId();
        OPDSCatalogResponse response = opdsClientService.search(q, userId);
        return ResponseEntity.ok(response);
    }

    /**
     * Get details for a specific OPDS entry.
     *
     * @param id The ID of the OPDS entry
     * @return Entry details
     */
    @GetMapping("/entry/{id}")
    public ResponseEntity<OPDSEntryResponse> getEntry(@PathVariable String id) {
        log.debug("Fetching OPDS entry: {}", id);
        String userId = SecurityUtils.getCurrentUserId();
        OPDSEntryResponse response = opdsClientService.getEntry(id, userId);
        return ResponseEntity.ok(response);
    }

    /**
     * Import a book from the OPDS server to the local library.
     *
     * @param id The ID of the OPDS entry to import
     * @return Response containing the local book ID
     */
    @PostMapping("/import/{id}")
    public ResponseEntity<Map<String, String>> importBook(@PathVariable String id) {
        log.info("Importing book from OPDS: {}", id);
        String userId = SecurityUtils.getCurrentUserId();
        String bookId = opdsClientService.importBook(id, userId);
        return ResponseEntity.ok(Map.of("bookId", bookId));
    }

    /**
     * Test connection to an OPDS server without saving configuration.
     * Note: testConnection does not need userId as it's a stateless operation.
     *
     * @param request OPDS configuration to test
     * @return Response indicating whether connection was successful
     */
    @PostMapping("/test-connection")
    public ResponseEntity<Map<String, Object>> testConnection(@Valid @RequestBody OPDSConfigRequest request) {
        log.debug("Testing OPDS connection to: {}", request.getUrl());
        try {
            boolean success = opdsClientService.testConnection(
                    request.getUrl(),
                    request.getUsername(),
                    request.getPassword()
            );
            return ResponseEntity.ok(Map.of(
                    "success", success,
                    "message", success ? "Connection successful" : "Connection failed"
            ));
        } catch (Exception e) {
            return ResponseEntity.ok(Map.of(
                    "success", false,
                    "message", e.getMessage()
            ));
        }
    }

    /**
     * Proxy endpoint for fetching cover images from OPDS server.
     * This is necessary because OPDS cover URLs may require authentication
     * and may be blocked by CORS.
     *
     * @param url The cover URL (relative or absolute) to fetch
     * @return The cover image bytes with appropriate content type
     */
    @GetMapping("/cover")
    public ResponseEntity<byte[]> getCover(@RequestParam String url) {
        log.debug("Proxying OPDS cover: {}", url);
        String userId = SecurityUtils.getCurrentUserId();
        try {
            byte[] coverData = opdsClientService.fetchCover(url, userId);

            // Determine media type from URL
            MediaType mediaType = MediaType.IMAGE_JPEG;
            if (url.toLowerCase().endsWith(".png")) {
                mediaType = MediaType.IMAGE_PNG;
            } else if (url.toLowerCase().endsWith(".gif")) {
                mediaType = MediaType.IMAGE_GIF;
            } else if (url.toLowerCase().endsWith(".webp")) {
                mediaType = MediaType.parseMediaType("image/webp");
            }

            return ResponseEntity.ok()
                    .contentType(mediaType)
                    .header(HttpHeaders.CACHE_CONTROL, "public, max-age=86400") // Cache for 24h
                    .body(coverData);
        } catch (Exception e) {
            log.warn("Failed to fetch OPDS cover {}: {}", url, e.getMessage());
            return ResponseEntity.notFound().build();
        }
    }
}
