package com.veloce.reader.service;

import com.veloce.reader.domain.entity.Note;
import com.veloce.reader.dto.request.CreateNoteRequest;
import com.veloce.reader.dto.request.UpdateNoteRequest;
import com.veloce.reader.dto.response.NoteResponse;
import com.veloce.reader.exception.BookNotFoundException;
import com.veloce.reader.exception.NoteNotFoundException;
import com.veloce.reader.repository.BookRepository;
import com.veloce.reader.repository.NoteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Service for note management.
 */
@Service
@RequiredArgsConstructor
public class NoteService {

    private final NoteRepository noteRepository;
    private final BookRepository bookRepository;

    /**
     * Gets all notes for a book.
     *
     * @param bookId The book ID
     * @param userId The user ID
     * @return List of notes for the book
     */
    public List<NoteResponse> getNotesByBook(String bookId, String userId) {
        if (!bookRepository.existsByIdAndUserId(bookId, userId)) {
            throw new BookNotFoundException(bookId);
        }

        return noteRepository.findByBookIdAndUserIdOrderByCreatedAtDesc(bookId, userId)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Gets all notes for a specific chapter.
     *
     * @param bookId The book ID
     * @param chapterId The chapter ID
     * @param userId The user ID
     * @return List of notes for the chapter
     */
    public List<NoteResponse> getNotesByChapter(String bookId, String chapterId, String userId) {
        if (!bookRepository.existsByIdAndUserId(bookId, userId)) {
            throw new BookNotFoundException(bookId);
        }

        return noteRepository.findByBookIdAndChapterIdAndUserIdOrderByCreatedAtDesc(bookId, chapterId, userId)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Creates a new note.
     *
     * @param bookId The book ID
     * @param request The create note request
     * @param userId The user ID
     * @return The created note
     */
    @Transactional
    public NoteResponse createNote(String bookId, CreateNoteRequest request, String userId) {
        if (!bookRepository.existsByIdAndUserId(bookId, userId)) {
            throw new BookNotFoundException(bookId);
        }

        Note note = Note.builder()
                .bookId(bookId)
                .chapterId(request.getChapterId())
                .content(request.getContent())
                .userId(userId)
                .build();

        note = noteRepository.save(note);
        return mapToResponse(note);
    }

    /**
     * Updates an existing note.
     *
     * @param bookId The book ID
     * @param noteId The note ID
     * @param request The update note request
     * @param userId The user ID
     * @return The updated note
     */
    @Transactional
    public NoteResponse updateNote(String bookId, String noteId, UpdateNoteRequest request, String userId) {
        if (!bookRepository.existsByIdAndUserId(bookId, userId)) {
            throw new BookNotFoundException(bookId);
        }

        Note note = noteRepository.findById(noteId)
                .orElseThrow(() -> new NoteNotFoundException(noteId));

        // Verify note belongs to the book and user
        if (!note.getBookId().equals(bookId) || !note.getUserId().equals(userId)) {
            throw new NoteNotFoundException(noteId);
        }

        note.setContent(request.getContent());
        note = noteRepository.save(note);
        return mapToResponse(note);
    }

    /**
     * Deletes a note.
     *
     * @param bookId The book ID
     * @param noteId The note ID
     * @param userId The user ID
     */
    @Transactional
    public void deleteNote(String bookId, String noteId, String userId) {
        if (!bookRepository.existsByIdAndUserId(bookId, userId)) {
            throw new BookNotFoundException(bookId);
        }

        Note note = noteRepository.findById(noteId)
                .orElseThrow(() -> new NoteNotFoundException(noteId));

        // Verify note belongs to the book and user
        if (!note.getBookId().equals(bookId) || !note.getUserId().equals(userId)) {
            throw new NoteNotFoundException(noteId);
        }

        noteRepository.delete(note);
    }

    /**
     * Deletes all notes for a book.
     *
     * @param bookId The book ID
     * @param userId The user ID
     */
    @Transactional
    public void deleteNotesByBook(String bookId, String userId) {
        noteRepository.deleteByBookIdAndUserId(bookId, userId);
    }

    private NoteResponse mapToResponse(Note note) {
        return NoteResponse.builder()
                .id(note.getId())
                .bookId(note.getBookId())
                .chapterId(note.getChapterId())
                .content(note.getContent())
                .createdAt(note.getCreatedAt())
                .updatedAt(note.getUpdatedAt())
                .build();
    }
}
