package com.veloce.reader.domain.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/**
 * Entity for storing user settings including OPDS server configuration.
 * This is a singleton entity (only one row expected) for application-wide settings.
 */
@Entity
@Table(name = "user_settings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserSettings {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * User identifier from Keycloak JWT subject claim.
     */
    @Column(nullable = false, unique = true)
    private String userId;

    /**
     * OPDS server base URL (e.g., "https://calibre.example.com/opds")
     */
    @Column(name = "opds_url")
    private String opdsUrl;

    /**
     * Username for OPDS authentication (optional, for servers requiring auth)
     */
    @Column(name = "opds_username")
    private String opdsUsername;

    /**
     * Password for OPDS authentication (optional, for servers requiring auth)
     */
    @Column(name = "opds_password")
    private String opdsPassword;

    /**
     * Whether OPDS is enabled/configured
     */
    @Column(name = "opds_enabled")
    @Builder.Default
    private Boolean opdsEnabled = false;

    /**
     * OPDS server display name for UI
     */
    @Column(name = "opds_server_name")
    private String opdsServerName;

    /**
     * Timestamp of last successful OPDS sync
     */
    @Column(name = "opds_last_sync")
    private Instant opdsLastSync;

    /**
     * Default reading WPM (words per minute)
     */
    @Column(name = "default_wpm")
    @Builder.Default
    private Integer defaultWpm = 300;

    // =====================
    // RSVP Delay Multipliers (percentage, 100 = default/no change)
    // =====================

    /**
     * Delay multiplier for long words (> 8 chars). Base: 50ms.
     * Value is percentage: 100 = 50ms, 200 = 100ms, 0 = disabled
     */
    @Column(name = "delay_long_word")
    @Builder.Default
    private Integer delayLongWord = 100;

    /**
     * Delay multiplier for very long words (> 12 chars). Base: 100ms.
     * Value is percentage: 100 = 100ms, 200 = 200ms, 0 = disabled
     */
    @Column(name = "delay_very_long_word")
    @Builder.Default
    private Integer delayVeryLongWord = 100;

    /**
     * Delay multiplier for commas. Base: 80ms.
     * Value is percentage: 100 = 80ms, 200 = 160ms, 0 = disabled
     */
    @Column(name = "delay_comma")
    @Builder.Default
    private Integer delayComma = 100;

    /**
     * Delay multiplier for semicolons and colons. Base: 100ms.
     * Value is percentage: 100 = 100ms, 200 = 200ms, 0 = disabled
     */
    @Column(name = "delay_semicolon_colon")
    @Builder.Default
    private Integer delaySemicolonColon = 100;

    /**
     * Delay multiplier for sentence endings (. ! ?). Base: 150ms.
     * Value is percentage: 100 = 150ms, 200 = 300ms, 0 = disabled
     */
    @Column(name = "delay_sentence_end")
    @Builder.Default
    private Integer delaySentenceEnd = 100;

    /**
     * Delay multiplier for paragraph endings. Base: 200ms.
     * Value is percentage: 100 = 200ms, 200 = 400ms, 0 = disabled
     */
    @Column(name = "delay_paragraph_end")
    @Builder.Default
    private Integer delayParagraphEnd = 100;

    // =====================
    // RSVP Animation Settings
    // =====================

    /**
     * Whether fade animation is enabled for word transitions
     */
    @Column(name = "fade_animation_enabled")
    @Builder.Default
    private Boolean fadeAnimationEnabled = true;

    /**
     * Duration of fade animation in milliseconds (10-100ms recommended)
     */
    @Column(name = "fade_duration_ms")
    @Builder.Default
    private Integer fadeDurationMs = 30;

    // =====================
    // Chapter End Settings
    // =====================

    /**
     * Whether to show the modal at the end of each chapter
     */
    @Column(name = "chapter_end_modal_enabled", columnDefinition = "boolean default true")
    @Builder.Default
    private Boolean chapterEndModalEnabled = true;

    /**
     * Whether to automatically continue to the next chapter
     */
    @Column(name = "chapter_end_auto_continue", columnDefinition = "boolean default false")
    @Builder.Default
    private Boolean chapterEndAutoContinue = false;

    /**
     * Timeout in seconds before auto-continuing to next chapter (1-10)
     */
    @Column(name = "chapter_end_timeout_seconds", columnDefinition = "integer default 3")
    @Builder.Default
    private Integer chapterEndTimeoutSeconds = 3;

    /**
     * Created timestamp
     */
    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    /**
     * Updated timestamp
     */
    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = Instant.now();
    }

    @PrePersist
    public void prePersist() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
        if (this.updatedAt == null) {
            this.updatedAt = Instant.now();
        }
    }
}
