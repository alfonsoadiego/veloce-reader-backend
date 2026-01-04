package com.veloce.reader.controller;

import com.veloce.reader.dto.response.BookContentResponse;
import com.veloce.reader.dto.response.BookResponse;
import com.veloce.reader.service.LibraryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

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
        return ResponseEntity.ok(libraryService.getAllBooks());
    }

    /**
     * Retrieves a specific book by ID.
     *
     * @param id Book ID
     * @return Book details
     */
    @GetMapping("/{id}")
    public ResponseEntity<BookResponse> getBook(@PathVariable String id) {
        return ResponseEntity.ok(libraryService.getBook(id));
    }

    /**
     * Retrieves the tokenized content of a book for RSVP reading.
     *
     * @param id Book ID
     * @return Tokenized book content
     */
    @GetMapping("/{id}/content")
    public ResponseEntity<BookContentResponse> getBookContent(@PathVariable String id) {
        return ResponseEntity.ok(libraryService.getBookContent(id));
    }

    /**
     * Uploads a new EPUB file to the library.
     *
     * @param file The EPUB file
     * @return Created book details
     */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<BookResponse> uploadBook(@RequestParam("file") MultipartFile file) {
        BookResponse book = libraryService.uploadBook(file);
        return ResponseEntity.status(HttpStatus.CREATED).body(book);
    }

    /**
     * Deletes a book from the library.
     *
     * @param id Book ID
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteBook(@PathVariable String id) {
        libraryService.deleteBook(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * Retrieves the cover image for a book.
     *
     * @param id Book ID
     * @return Cover image bytes
     */
    @GetMapping(value = "/{id}/cover", produces = MediaType.IMAGE_JPEG_VALUE)
    public ResponseEntity<byte[]> getBookCover(@PathVariable String id) {
        byte[] cover = libraryService.getBookCover(id);
        return ResponseEntity.ok(cover);
    }
}
