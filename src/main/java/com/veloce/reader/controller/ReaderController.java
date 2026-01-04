package com.veloce.reader.controller;

import com.veloce.reader.dto.request.UpdateProgressRequest;
import com.veloce.reader.dto.response.ReadingProgressResponse;
import com.veloce.reader.service.ReadingProgressService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for reading progress operations.
 */
@RestController
@RequestMapping("/api/reader")
@RequiredArgsConstructor
public class ReaderController {

    private final ReadingProgressService readingProgressService;

    /**
     * Retrieves the reading progress for a specific book.
     *
     * @param bookId Book ID
     * @return Reading progress
     */
    @GetMapping("/{bookId}/progress")
    public ResponseEntity<ReadingProgressResponse> getProgress(@PathVariable String bookId) {
        return ResponseEntity.ok(readingProgressService.getProgress(bookId));
    }

    /**
     * Updates the reading progress for a specific book.
     * Creates new progress if none exists.
     *
     * @param bookId  Book ID
     * @param request Progress update data
     * @return Updated reading progress
     */
    @PutMapping("/{bookId}/progress")
    public ResponseEntity<ReadingProgressResponse> updateProgress(
            @PathVariable String bookId,
            @Valid @RequestBody UpdateProgressRequest request) {
        return ResponseEntity.ok(readingProgressService.updateProgress(bookId, request));
    }

    /**
     * Deletes the reading progress for a specific book.
     *
     * @param bookId Book ID
     */
    @DeleteMapping("/{bookId}/progress")
    public ResponseEntity<Void> deleteProgress(@PathVariable String bookId) {
        readingProgressService.deleteProgress(bookId);
        return ResponseEntity.noContent().build();
    }
}
