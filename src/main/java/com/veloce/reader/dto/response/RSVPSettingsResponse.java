package com.veloce.reader.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Response DTO for RSVP settings.
 * Includes current settings and base delay values for frontend reference.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RSVPSettingsResponse {

    // =====================
    // Delay Multipliers (percentage, 100 = default)
    // =====================

    /**
     * Delay multiplier for long words (> 8 chars).
     */
    private Integer delayLongWord;

    /**
     * Delay multiplier for very long words (> 12 chars).
     */
    private Integer delayVeryLongWord;

    /**
     * Delay multiplier for commas.
     */
    private Integer delayComma;

    /**
     * Delay multiplier for semicolons and colons.
     */
    private Integer delaySemicolonColon;

    /**
     * Delay multiplier for sentence endings (. ! ?).
     */
    private Integer delaySentenceEnd;

    /**
     * Delay multiplier for paragraph endings.
     */
    private Integer delayParagraphEnd;

    // =====================
    // Animation Settings
    // =====================

    /**
     * Whether fade animation is enabled.
     */
    private Boolean fadeAnimationEnabled;

    /**
     * Duration of fade animation in milliseconds.
     */
    private Integer fadeDurationMs;

    // =====================
    // Reading Settings
    // =====================

    /**
     * Default reading speed in words per minute.
     */
    private Integer defaultWpm;

    // =====================
    // Chapter End Settings
    // =====================

    /**
     * Whether to show the modal at the end of each chapter.
     */
    private Boolean chapterEndModalEnabled;

    /**
     * Whether to automatically continue to the next chapter.
     */
    private Boolean chapterEndAutoContinue;

    /**
     * Timeout in seconds before auto-continuing to next chapter.
     */
    private Integer chapterEndTimeoutSeconds;

    // =====================
    // Base Delay Values (for frontend reference)
    // =====================

    /**
     * Base delay values in milliseconds.
     * Frontend uses these with multipliers to calculate effective delays.
     */
    private BaseDelays baseDelays;

    /**
     * Base delay values in milliseconds for each delay type.
     * These are the values that get multiplied by the percentage settings.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BaseDelays {
        /**
         * Base delay for long words (> 8 chars): 50ms
         */
        @Builder.Default
        private Integer longWordMs = 50;

        /**
         * Base delay for very long words (> 12 chars): 100ms
         */
        @Builder.Default
        private Integer veryLongWordMs = 100;

        /**
         * Base delay for commas: 80ms
         */
        @Builder.Default
        private Integer commaMs = 80;

        /**
         * Base delay for semicolons and colons: 100ms
         */
        @Builder.Default
        private Integer semicolonColonMs = 100;

        /**
         * Base delay for sentence endings (. ! ?): 150ms
         */
        @Builder.Default
        private Integer sentenceEndMs = 150;

        /**
         * Base delay for paragraph endings: 200ms
         */
        @Builder.Default
        private Integer paragraphEndMs = 200;
    }

    /**
     * Creates a default BaseDelays instance with standard values.
     */
    public static BaseDelays defaultBaseDelays() {
        return BaseDelays.builder().build();
    }
}
