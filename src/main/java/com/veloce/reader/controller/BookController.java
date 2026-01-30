package com.veloce.reader.controller;

import com.veloce.reader.dto.response.BookContentResponse;
import com.veloce.reader.dto.response.BookResponse;
import com.veloce.reader.service.LibraryService;
import com.veloce.reader.util.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * REST controller for book management operations.
 */
@RestController
@RequestMapping("/api/books")
@RequiredArgsConstructor
public class BookController {

    private final LibraryService libraryService;

    /**
     * Retrieves all books in the library.
     *
     * @return List of books
     */
    @GetMapping
    public ResponseEntity<List<BookResponse>> getAllBooks() {
        String userId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.ok(libraryService.getAllBooks(userId));
    }

    /**
     * Retrieves a specific book by ID.
     *
     * @param id Book ID
     * @return Book details
     */
    @GetMapping("/{id}")
    public ResponseEntity<BookResponse> getBook(@PathVariable String id) {
        String userId = SecurityUtils.getCurrentUserId();
        return ResponseEntity.ok(libraryService.getBook(id, userId));
    }

    /**
     * Retrieves the tokenized content of a book for RSVP reading.
     * Supports ETag-based caching to avoid re-downloading large content.
     *
     * @param id Book ID
     * @param request WebRequest for ETag checking
     * @return Tokenized book content or 304 Not Modified
     */
    @GetMapping("/{id}/content")
    public ResponseEntity<BookContentResponse> getBookContent(
            @PathVariable String id,
            WebRequest request) {
        String userId = SecurityUtils.getCurrentUserId();

        // Get the book's file hash to use as ETag
        String eTag = libraryService.getBookFileHash(id, userId);

        // Check if client has cached version (If-None-Match header)
        if (request.checkNotModified(eTag)) {
            // Return 304 Not Modified - browser will use cached version
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED).build();
        }

        // Content changed or not cached - return full response with cache headers
        // No must-revalidate: browser uses cache directly for 7 days without server contact
        BookContentResponse content = libraryService.getBookContent(id, userId);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(7, TimeUnit.DAYS))
                .eTag(eTag)
                .body(content);
    }

    /**
     * Uploads a new EPUB file to the library.
     *
     * @param file The EPUB file
     * @return Created book details
     */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<BookResponse> uploadBook(@RequestParam("file") MultipartFile file) {
        String userId = SecurityUtils.getCurrentUserId();
        BookResponse book = libraryService.uploadBook(file, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(book);
    }

    /**
     * Deletes a book from the library.
     *
     * @param id Book ID
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteBook(@PathVariable String id) {
        String userId = SecurityUtils.getCurrentUserId();
        libraryService.deleteBook(id, userId);
        return ResponseEntity.noContent().build();
    }

    /**
     * Retrieves the cover image for a book.
     * Supports ETag-based caching.
     *
     * @param id Book ID
     * @param request WebRequest for ETag checking
     * @return Cover image bytes or 304 Not Modified
     */
    @GetMapping(value = "/{id}/cover", produces = MediaType.IMAGE_JPEG_VALUE)
    public ResponseEntity<byte[]> getBookCover(
            @PathVariable String id,
            WebRequest request) {
        String userId = SecurityUtils.getCurrentUserId();

        // Use file hash as ETag for cover as well
        String eTag = libraryService.getBookFileHash(id, userId);

        if (request.checkNotModified(eTag)) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED).build();
        }

        byte[] cover = libraryService.getBookCover(id, userId);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(30, TimeUnit.DAYS))
                .eTag(eTag)
                .body(cover);
    }
}
