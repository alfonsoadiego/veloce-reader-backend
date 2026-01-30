package com.veloce.reader.repository;

import com.veloce.reader.domain.entity.Note;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository for Note entity operations.
 */
@Repository
public interface NoteRepository extends JpaRepository<Note, String> {

    /**
     * Finds all notes for a specific book.
     *
     * @param bookId The book ID
     * @return List of notes for the book
     */
    List<Note> findByBookIdOrderByCreatedAtDesc(String bookId);

    /**
     * Finds all notes for a specific chapter.
     *
     * @param bookId The book ID
     * @param chapterId The chapter ID
     * @return List of notes for the chapter
     */
    List<Note> findByBookIdAndChapterIdOrderByCreatedAtDesc(String bookId, String chapterId);

    /**
     * Deletes all notes for a specific book.
     *
     * @param bookId The book ID
     */
    void deleteByBookId(String bookId);

    // ============ User-scoped methods ============

    List<Note> findByBookIdAndUserIdOrderByCreatedAtDesc(String bookId, String userId);

    List<Note> findByBookIdAndChapterIdAndUserIdOrderByCreatedAtDesc(String bookId, String chapterId, String userId);

    void deleteByBookIdAndUserId(String bookId, String userId);
}
