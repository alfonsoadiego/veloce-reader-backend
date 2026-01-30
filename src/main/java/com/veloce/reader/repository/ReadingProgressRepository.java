package com.veloce.reader.repository;

import com.veloce.reader.domain.entity.ReadingProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository for ReadingProgress entity operations.
 */
@Repository
public interface ReadingProgressRepository extends JpaRepository<ReadingProgress, String> {

    /**
     * Finds reading progress for a specific book.
     *
     * @param bookId The book's unique identifier
     * @return Optional containing the reading progress if found
     */
    Optional<ReadingProgress> findByBookId(String bookId);

    /**
     * Deletes reading progress for a specific book.
     *
     * @param bookId The book's unique identifier
     */
    void deleteByBookId(String bookId);

    /**
     * Checks if reading progress exists for a book.
     *
     * @param bookId The book's unique identifier
     * @return true if progress exists
     */
    boolean existsByBookId(String bookId);

    // ============ User-scoped methods ============

    Optional<ReadingProgress> findByBookIdAndUserId(String bookId, String userId);

    void deleteByBookIdAndUserId(String bookId, String userId);

    boolean existsByBookIdAndUserId(String bookId, String userId);
}
