package com.veloce.reader.controller;

import com.veloce.reader.dto.request.RSVPSettingsRequest;
import com.veloce.reader.dto.response.RSVPSettingsResponse;
import com.veloce.reader.service.SettingsService;
import com.veloce.reader.util.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for managing application settings.
 * Provides endpoints for RSVP configuration (delays, animations, reading speed).
 */
@RestController
@RequestMapping("/api/settings")
@RequiredArgsConstructor
@Slf4j
public class SettingsController {

    private final SettingsService settingsService;

    /**
     * Get current RSVP settings.
     * Returns all RSVP-related settings including delay multipliers,
     * animation preferences, and base delay values for frontend reference.
     *
     * @return current RSVP settings
     */
    @GetMapping("/rsvp")
    public ResponseEntity<RSVPSettingsResponse> getRSVPSettings() {
        log.debug("GET /api/settings/rsvp");
        String userId = SecurityUtils.getCurrentUserId();
        RSVPSettingsResponse settings = settingsService.getRSVPSettings(userId);
        return ResponseEntity.ok(settings);
    }

    /**
     * Update RSVP settings.
     * Only provided fields will be updated; null fields are ignored.
     * All delay values are validated to be between 0 and 300 (percentage).
     *
     * @param request the settings to update
     * @return updated RSVP settings
     */
    @PutMapping("/rsvp")
    public ResponseEntity<RSVPSettingsResponse> updateRSVPSettings(
            @Valid @RequestBody RSVPSettingsRequest request) {
        log.debug("PUT /api/settings/rsvp: {}", request);
        String userId = SecurityUtils.getCurrentUserId();
        RSVPSettingsResponse settings = settingsService.updateRSVPSettings(request, userId);
        return ResponseEntity.ok(settings);
    }
}
