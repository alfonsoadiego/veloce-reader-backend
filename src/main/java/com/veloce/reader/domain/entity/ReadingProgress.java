package com.veloce.reader.domain.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Entity representing a user's reading progress for a specific book.
 */
@Entity
@Table(name = "reading_progress")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReadingProgress {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false)
    private String userId;

    @Column(nullable = false)
    private String bookId;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private String chapterId;

    @Column(nullable = false)
    private double percentage;

    @Column(nullable = false)
    private int wpm;

    @Column(nullable = false)
    private int estimatedMinutesRemaining;

    @Column(nullable = false)
    private Instant lastReadAt;

    @PrePersist
    protected void onCreate() {
        lastReadAt = Instant.now();
    }

    @PreUpdate
    protected void onUpdate() {
        lastReadAt = Instant.now();
    }
}
