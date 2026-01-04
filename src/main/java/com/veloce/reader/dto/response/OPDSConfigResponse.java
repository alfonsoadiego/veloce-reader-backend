package com.veloce.reader.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Response DTO for OPDS configuration status.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OPDSConfigResponse {

    /**
     * Whether OPDS is configured and enabled
     */
    private boolean configured;

    /**
     * OPDS server URL (masked password if auth configured)
     */
    private String url;

    /**
     * Display name for the OPDS server
     */
    private String serverName;

    /**
     * Whether authentication is configured
     */
    private boolean authConfigured;

    /**
     * Username (if configured, password is never returned)
     */
    private String username;

    /**
     * Timestamp of last successful sync
     */
    private Instant lastSync;

    /**
     * Whether connection test was successful (only populated after configure)
     */
    private Boolean connectionSuccessful;

    /**
     * Error message if connection test failed
     */
    private String connectionError;
}
