package com.veloce.reader.domain.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Entity representing a book in the library.
 */
@Entity
@Table(name = "books", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"userId", "fileHash"}),
    @UniqueConstraint(columnNames = {"userId", "opdsEntryId"})
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Book {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false)
    private String userId;

    @Column(nullable = false)
    private String title;

    @ElementCollection
    @CollectionTable(name = "book_authors", joinColumns = @JoinColumn(name = "book_id"))
    @Column(name = "author")
    @Builder.Default
    private List<String> authors = new ArrayList<>();

    @Column(nullable = false)
    private String language;

    private String publisher;

    @Column(columnDefinition = "TEXT")
    private String description;

    private String isbn;

    private String coverUrl;

    @Column(nullable = false)
    private String fileHash;

    @Column(nullable = false)
    private int totalWords;

    /**
     * OPDS entry ID if this book was imported from OPDS.
     * Used to track which books have already been imported.
     */
    private String opdsEntryId;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
        updatedAt = Instant.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }
}
