package com.veloce.reader.controller;

import com.veloce.reader.dto.request.CreateNoteRequest;
import com.veloce.reader.dto.request.UpdateNoteRequest;
import com.veloce.reader.dto.response.NoteResponse;
import com.veloce.reader.service.NoteService;
import com.veloce.reader.util.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for note operations.
 */
@RestController
@RequestMapping("/api/books")
@RequiredArgsConstructor
public class NoteController {

    private final NoteService noteService;

    /**
     * Retrieves all notes for a specific book.
     *
     * @param bookId Book ID
     * @return List of notes
     */
    @GetMapping("/{bookId}/notes")
    public ResponseEntity<List<NoteResponse>> getNotesByBook(@PathVariable String bookId) {
        String userId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.ok(noteService.getNotesByBook(bookId, userId));
    }

    /**
     * Retrieves all notes for a specific chapter.
     *
     * @param bookId Book ID
     * @param chapterId Chapter ID
     * @return List of notes for the chapter
     */
    @GetMapping("/{bookId}/chapters/{chapterId}/notes")
    public ResponseEntity<List<NoteResponse>> getNotesByChapter(
            @PathVariable String bookId,
            @PathVariable String chapterId) {
        String userId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.ok(noteService.getNotesByChapter(bookId, chapterId, userId));
    }

    /**
     * Creates a new note for a book.
     *
     * @param bookId Book ID
     * @param request Create note request
     * @return Created note
     */
    @PostMapping("/{bookId}/notes")
    public ResponseEntity<NoteResponse> createNote(
            @PathVariable String bookId,
            @Valid @RequestBody CreateNoteRequest request) {
        String userId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(noteService.createNote(bookId, request, userId));
    }

    /**
     * Updates an existing note.
     *
     * @param bookId Book ID
     * @param noteId Note ID
     * @param request Update note request
     * @return Updated note
     */
    @PutMapping("/{bookId}/notes/{noteId}")
    public ResponseEntity<NoteResponse> updateNote(
            @PathVariable String bookId,
            @PathVariable String noteId,
            @Valid @RequestBody UpdateNoteRequest request) {
        String userId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.ok(noteService.updateNote(bookId, noteId, request, userId));
    }

    /**
     * Deletes a note.
     *
     * @param bookId Book ID
     * @param noteId Note ID
     */
    @DeleteMapping("/{bookId}/notes/{noteId}")
    public ResponseEntity<Void> deleteNote(
            @PathVariable String bookId,
            @PathVariable String noteId) {
        String userId = SecurityUtils.getCurrentUserId();
        noteService.deleteNote(bookId, noteId, userId);
        return ResponseEntity.noContent().build();
    }
}
