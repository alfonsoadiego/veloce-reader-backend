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
 * Each user has their own settings row identified by userId.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SettingsService {

    private final UserSettingsRepository userSettingsRepository;

    /**
     * Retrieves current RSVP settings for the given user.
     * Creates default settings if none exist.
     *
     * @param userId The user's identifier
     * @return current RSVP settings with base delay values
     */
    @Transactional(readOnly = true)
    public RSVPSettingsResponse getRSVPSettings(String userId) {
        UserSettings settings = userSettingsRepository.getOrCreateSettings(userId);
        log.debug("Retrieved RSVP settings for user {}: fadeEnabled={}, defaultWpm={}",
                userId, settings.getFadeAnimationEnabled(), settings.getDefaultWpm());
        return mapToResponse(settings);
    }

    /**
     * Updates RSVP settings with the provided values for the given user.
     * Only non-null fields in the request will be updated.
     *
     * @param request the settings to update
     * @param userId The user's identifier
     * @return updated RSVP settings
     */
    @Transactional
    public RSVPSettingsResponse updateRSVPSettings(RSVPSettingsRequest request, String userId) {
        UserSettings settings = userSettingsRepository.getOrCreateSettings(userId);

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
        log.info("Updated RSVP settings for user {}: fadeEnabled={}, defaultWpm={}",
                userId, savedSettings.getFadeAnimationEnabled(), savedSettings.getDefaultWpm());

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
