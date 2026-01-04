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
