package com.veloce.reader.repository;

import com.veloce.reader.domain.entity.Book;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for Book entity operations.
 */
@Repository
public interface BookRepository extends JpaRepository<Book, String> {

    /**
     * Finds a book by its file hash.
     *
     * @param fileHash The SHA-256 hash of the book file
     * @return Optional containing the book if found
     */
    Optional<Book> findByFileHash(String fileHash);

    /**
     * Checks if a book with the given file hash exists.
     *
     * @param fileHash The SHA-256 hash of the book file
     * @return true if a book with this hash exists
     */
    boolean existsByFileHash(String fileHash);

    /**
     * Finds a book by its OPDS entry ID.
     *
     * @param opdsEntryId The OPDS entry ID
     * @return Optional containing the book if found
     */
    Optional<Book> findByOpdsEntryId(String opdsEntryId);

    /**
     * Checks if a book with the given OPDS entry ID exists.
     *
     * @param opdsEntryId The OPDS entry ID
     * @return true if a book imported from this OPDS entry exists
     */
    boolean existsByOpdsEntryId(String opdsEntryId);

    // ============ User-scoped methods ============

    List<Book> findByUserId(String userId);

    Optional<Book> findByIdAndUserId(String id, String userId);

    Optional<Book> findByFileHashAndUserId(String fileHash, String userId);

    boolean existsByFileHashAndUserId(String fileHash, String userId);

    boolean existsByIdAndUserId(String id, String userId);

    Optional<Book> findByOpdsEntryIdAndUserId(String opdsEntryId, String userId);

    boolean existsByOpdsEntryIdAndUserId(String opdsEntryId, String userId);
}
