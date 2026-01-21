package com.veloce.reader.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO for updating RSVP settings.
 * All fields are optional - only non-null fields will be updated.
 * Delay values are percentages (0-300), where 100 = default behavior.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RSVPSettingsRequest {

    /**
     * Delay multiplier for long words (> 8 chars).
     * 0 = disabled, 100 = default (50ms), 200 = double delay
     */
    @Min(value = 0, message = "Delay multiplier must be at least 0")
    @Max(value = 300, message = "Delay multiplier must be at most 300")
    private Integer delayLongWord;

    /**
     * Delay multiplier for very long words (> 12 chars).
     * 0 = disabled, 100 = default (100ms), 200 = double delay
     */
    @Min(value = 0, message = "Delay multiplier must be at least 0")
    @Max(value = 300, message = "Delay multiplier must be at most 300")
    private Integer delayVeryLongWord;

    /**
     * Delay multiplier for commas.
     * 0 = disabled, 100 = default (80ms), 200 = double delay
     */
    @Min(value = 0, message = "Delay multiplier must be at least 0")
    @Max(value = 300, message = "Delay multiplier must be at most 300")
    private Integer delayComma;

    /**
     * Delay multiplier for semicolons and colons.
     * 0 = disabled, 100 = default (100ms), 200 = double delay
     */
    @Min(value = 0, message = "Delay multiplier must be at least 0")
    @Max(value = 300, message = "Delay multiplier must be at most 300")
    private Integer delaySemicolonColon;

    /**
     * Delay multiplier for sentence endings (. ! ?).
     * 0 = disabled, 100 = default (150ms), 200 = double delay
     */
    @Min(value = 0, message = "Delay multiplier must be at least 0")
    @Max(value = 300, message = "Delay multiplier must be at most 300")
    private Integer delaySentenceEnd;

    /**
     * Delay multiplier for paragraph endings.
     * 0 = disabled, 100 = default (200ms), 200 = double delay
     */
    @Min(value = 0, message = "Delay multiplier must be at least 0")
    @Max(value = 300, message = "Delay multiplier must be at most 300")
    private Integer delayParagraphEnd;

    /**
     * Whether fade animation is enabled for word transitions.
     */
    private Boolean fadeAnimationEnabled;

    /**
     * Duration of fade animation in milliseconds.
     */
    @Min(value = 10, message = "Fade duration must be at least 10ms")
    @Max(value = 100, message = "Fade duration must be at most 100ms")
    private Integer fadeDurationMs;

    /**
     * Default reading speed in words per minute.
     */
    @Min(value = 50, message = "WPM must be at least 50")
    @Max(value = 1000, message = "WPM must be at most 1000")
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
    @Min(value = 1, message = "Timeout must be at least 1 second")
    @Max(value = 10, message = "Timeout must be at most 10 seconds")
    private Integer chapterEndTimeoutSeconds;
}
