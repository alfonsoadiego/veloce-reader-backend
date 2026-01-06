package com.veloce.reader.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO for configuring OPDS server connection.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OPDSConfigRequest {

    /**
     * OPDS server base URL (e.g., "https://calibre.example.com/opds")
     */
    @NotBlank(message = "OPDS URL is required")
    @Pattern(regexp = "^https?://.*", message = "URL must start with http:// or https://")
    private String url;

    /**
     * Username for OPDS authentication (optional)
     */
    private String username;

    /**
     * Password for OPDS authentication (optional)
     */
    private String password;

    /**
     * Display name for the OPDS server.
     * Accepts both "name" (frontend) and "serverName" (legacy) field names.
     */
    @JsonAlias("name")
    private String serverName;
}
