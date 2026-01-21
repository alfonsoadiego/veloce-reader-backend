package com.veloce.reader.service;

import com.veloce.reader.domain.entity.UserSettings;
import com.veloce.reader.dto.request.RSVPSettingsRequest;
import com.veloce.reader.dto.response.RSVPSettingsResponse;
import com.veloce.reader.repository.UserSettingsRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service for managing user settings, particularly RSVP configuration.
 * Uses singleton pattern - only one settings row exists in the database.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SettingsService {

    private final UserSettingsRepository userSettingsRepository;

    /**
     * Retrieves current RSVP settings.
     * Creates default settings if none exist.
     *
     * @return current RSVP settings with base delay values
     */
    @Transactional(readOnly = true)
    public RSVPSettingsResponse getRSVPSettings() {
        UserSettings settings = userSettingsRepository.getOrCreateSettings();
        log.debug("Retrieved RSVP settings: fadeEnabled={}, defaultWpm={}",
                settings.getFadeAnimationEnabled(), settings.getDefaultWpm());
        return mapToResponse(settings);
    }

    /**
     * Updates RSVP settings with the provided values.
     * Only non-null fields in the request will be updated.
     *
     * @param request the settings to update
     * @return updated RSVP settings
     */
    @Transactional
    public RSVPSettingsResponse updateRSVPSettings(RSVPSettingsRequest request) {
        UserSettings settings = userSettingsRepository.getOrCreateSettings();

        // Update delay multipliers (only if provided)
        if (request.getDelayLongWord() != null) {
            settings.setDelayLongWord(request.getDelayLongWord());
        }
        if (request.getDelayVeryLongWord() != null) {
            settings.setDelayVeryLongWord(request.getDelayVeryLongWord());
        }
        if (request.getDelayComma() != null) {
            settings.setDelayComma(request.getDelayComma());
        }
        if (request.getDelaySemicolonColon() != null) {
            settings.setDelaySemicolonColon(request.getDelaySemicolonColon());
        }
        if (request.getDelaySentenceEnd() != null) {
            settings.setDelaySentenceEnd(request.getDelaySentenceEnd());
        }
        if (request.getDelayParagraphEnd() != null) {
            settings.setDelayParagraphEnd(request.getDelayParagraphEnd());
        }

        // Update animation settings (only if provided)
        if (request.getFadeAnimationEnabled() != null) {
            settings.setFadeAnimationEnabled(request.getFadeAnimationEnabled());
        }
        if (request.getFadeDurationMs() != null) {
            settings.setFadeDurationMs(request.getFadeDurationMs());
        }

        // Update reading settings (only if provided)
        if (request.getDefaultWpm() != null) {
            settings.setDefaultWpm(request.getDefaultWpm());
        }

        // Update chapter end settings (only if provided)
        if (request.getChapterEndModalEnabled() != null) {
            settings.setChapterEndModalEnabled(request.getChapterEndModalEnabled());
        }
        if (request.getChapterEndAutoContinue() != null) {
            settings.setChapterEndAutoContinue(request.getChapterEndAutoContinue());
        }
        if (request.getChapterEndTimeoutSeconds() != null) {
            settings.setChapterEndTimeoutSeconds(request.getChapterEndTimeoutSeconds());
        }

        UserSettings savedSettings = userSettingsRepository.save(settings);
        log.info("Updated RSVP settings: fadeEnabled={}, defaultWpm={}",
                savedSettings.getFadeAnimationEnabled(), savedSettings.getDefaultWpm());

        return mapToResponse(savedSettings);
    }

    /**
     * Maps UserSettings entity to RSVPSettingsResponse DTO.
     *
     * @param settings the entity to map
     * @return the response DTO
     */
    private RSVPSettingsResponse mapToResponse(UserSettings settings) {
        return RSVPSettingsResponse.builder()
                // Delay multipliers
                .delayLongWord(settings.getDelayLongWord())
                .delayVeryLongWord(settings.getDelayVeryLongWord())
                .delayComma(settings.getDelayComma())
                .delaySemicolonColon(settings.getDelaySemicolonColon())
                .delaySentenceEnd(settings.getDelaySentenceEnd())
                .delayParagraphEnd(settings.getDelayParagraphEnd())
                // Animation
                .fadeAnimationEnabled(settings.getFadeAnimationEnabled())
                .fadeDurationMs(settings.getFadeDurationMs())
                // Reading
                .defaultWpm(settings.getDefaultWpm())
                // Chapter end settings (with null handling for existing DB rows)
                .chapterEndModalEnabled(settings.getChapterEndModalEnabled() != null ? settings.getChapterEndModalEnabled() : true)
                .chapterEndAutoContinue(settings.getChapterEndAutoContinue() != null ? settings.getChapterEndAutoContinue() : false)
                .chapterEndTimeoutSeconds(settings.getChapterEndTimeoutSeconds() != null ? settings.getChapterEndTimeoutSeconds() : 3)
                // Base delays for frontend reference
                .baseDelays(RSVPSettingsResponse.defaultBaseDelays())
                .build();
    }
}
