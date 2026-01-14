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
     * @return List of notes for the book
     */
    public List<NoteResponse> getNotesByBook(String bookId) {
        if (!bookRepository.existsById(bookId)) {
            throw new BookNotFoundException(bookId);
        }

        return noteRepository.findByBookIdOrderByCreatedAtDesc(bookId)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Gets all notes for a specific chapter.
     *
     * @param bookId The book ID
     * @param chapterId The chapter ID
     * @return List of notes for the chapter
     */
    public List<NoteResponse> getNotesByChapter(String bookId, String chapterId) {
        if (!bookRepository.existsById(bookId)) {
            throw new BookNotFoundException(bookId);
        }

        return noteRepository.findByBookIdAndChapterIdOrderByCreatedAtDesc(bookId, chapterId)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Creates a new note.
     *
     * @param bookId The book ID
     * @param request The create note request
     * @return The created note
     */
    @Transactional
    public NoteResponse createNote(String bookId, CreateNoteRequest request) {
        if (!bookRepository.existsById(bookId)) {
            throw new BookNotFoundException(bookId);
        }

        Note note = Note.builder()
                .bookId(bookId)
                .chapterId(request.getChapterId())
                .content(request.getContent())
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
     * @return The updated note
     */
    @Transactional
    public NoteResponse updateNote(String bookId, String noteId, UpdateNoteRequest request) {
        if (!bookRepository.existsById(bookId)) {
            throw new BookNotFoundException(bookId);
        }

        Note note = noteRepository.findById(noteId)
                .orElseThrow(() -> new NoteNotFoundException(noteId));

        // Verify note belongs to the book
        if (!note.getBookId().equals(bookId)) {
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
     */
    @Transactional
    public void deleteNote(String bookId, String noteId) {
        if (!bookRepository.existsById(bookId)) {
            throw new BookNotFoundException(bookId);
        }

        Note note = noteRepository.findById(noteId)
                .orElseThrow(() -> new NoteNotFoundException(noteId));

        // Verify note belongs to the book
        if (!note.getBookId().equals(bookId)) {
            throw new NoteNotFoundException(noteId);
        }

        noteRepository.delete(note);
    }

    /**
     * Deletes all notes for a book.
     *
     * @param bookId The book ID
     */
    @Transactional
    public void deleteNotesByBook(String bookId) {
        noteRepository.deleteByBookId(bookId);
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
