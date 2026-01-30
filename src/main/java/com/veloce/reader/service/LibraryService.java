package com.veloce.reader.service;

import com.veloce.reader.domain.entity.Book;
import com.veloce.reader.domain.model.ParsedEpub;
import com.veloce.reader.dto.response.BookContentResponse;
import com.veloce.reader.dto.response.BookResponse;
import com.veloce.reader.exception.BookDuplicateException;
import com.veloce.reader.exception.BookNotFoundException;
import com.veloce.reader.repository.BookRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Service for book management operations.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class LibraryService {

    private final BookRepository bookRepository;
    private final EpubParserService epubParserService;
    private final EpubValidationService epubValidationService;
    private final StorageService storageService;
    private final TextProcessorService textProcessorService;

    public List<BookResponse> getAllBooks(String userId) {
        return bookRepository.findByUserId(userId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public BookResponse getBook(String id, String userId) {
        Book book = bookRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BookNotFoundException(id));
        return mapToResponse(book);
    }

    /**
     * Gets the file hash of a book for ETag caching.
     *
     * @param id Book ID
     * @param userId User ID
     * @return File hash string
     */
    public String getBookFileHash(String id, String userId) {
        Book book = bookRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BookNotFoundException(id));
        return book.getFileHash();
    }

    public BookContentResponse getBookContent(String id, String userId) {
        Book book = bookRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BookNotFoundException(id));

        // Load and tokenize the book content
        try (InputStream epubStream = storageService.loadBook(id)) {
            ParsedEpub parsedEpub = epubParserService.parse(epubStream, book.getTitle() + ".epub");
            return textProcessorService.tokenize(parsedEpub);
        } catch (IOException e) {
            log.error("Error loading book content for id: {}", id, e);
            throw new BookNotFoundException("Error loading book content: " + id);
        }
    }

    @Transactional
    public BookResponse uploadBook(MultipartFile file, String userId) {
        try {
            // Read file bytes once for validation and parsing
            byte[] fileBytes = file.getBytes();

            // Validate the EPUB structure and content before parsing
            epubValidationService.validate(fileBytes, file.getOriginalFilename());

            // Parse the EPUB from validated bytes
            ParsedEpub parsedEpub = epubParserService.parse(
                    new java.io.ByteArrayInputStream(fileBytes), file.getOriginalFilename());

            // Check for duplicates per user
            if (bookRepository.existsByFileHashAndUserId(parsedEpub.fileHash(), userId)) {
                throw new BookDuplicateException(parsedEpub.fileHash());
            }

            // Create book entity
            Book book = Book.builder()
                    .title(parsedEpub.metadata().title())
                    .authors(new ArrayList<>(parsedEpub.metadata().authors()))
                    .language(parsedEpub.metadata().language())
                    .publisher(parsedEpub.metadata().publisher())
                    .description(parsedEpub.metadata().description())
                    .isbn(parsedEpub.metadata().isbn())
                    .fileHash(parsedEpub.fileHash())
                    .totalWords(parsedEpub.totalWords())
                    .userId(userId)
                    .build();

            // Save to database
            book = bookRepository.save(book);

            // Store the file from validated bytes
            storageService.storeBook(book.getId(), new java.io.ByteArrayInputStream(fileBytes));

            // Store cover if available
            if (parsedEpub.hasCover()) {
                storageService.storeCover(book.getId(),
                    new java.io.ByteArrayInputStream(parsedEpub.coverData()));
                log.debug("Stored cover for book: {}", book.getId());
            }

            // Set cover URL
            book.setCoverUrl("/api/books/" + book.getId() + "/cover");
            book = bookRepository.save(book);

            return mapToResponse(book);
        } catch (IOException e) {
            log.error("Error uploading book", e);
            throw new RuntimeException("Error uploading book", e);
        }
    }

    /**
     * Import a book from raw EPUB bytes (used by OPDS import).
     *
     * @param epubData The EPUB file content as bytes
     * @param filename Original filename for the EPUB
     * @param userId User ID
     * @return The created book response
     */
    @Transactional
    public BookResponse importBook(byte[] epubData, String filename, String userId) {
        return importBook(epubData, filename, null, null, userId);
    }

    /**
     * Import a book from raw EPUB bytes with optional external cover.
     *
     * @param epubData The EPUB file content as bytes
     * @param filename Original filename for the EPUB
     * @param coverData Optional cover image data (from OPDS)
     * @param userId User ID
     * @return The created book response
     */
    @Transactional
    public BookResponse importBook(byte[] epubData, String filename, byte[] coverData, String userId) {
        return importBook(epubData, filename, coverData, null, userId);
    }

    /**
     * Import a book from raw EPUB bytes with optional external cover and OPDS entry ID.
     *
     * @param epubData The EPUB file content as bytes
     * @param filename Original filename for the EPUB
     * @param coverData Optional cover image data (from OPDS)
     * @param opdsEntryId Optional OPDS entry ID for tracking imports
     * @param userId User ID
     * @return The created book response
     */
    @Transactional
    public BookResponse importBook(byte[] epubData, String filename, byte[] coverData, String opdsEntryId, String userId) {
        // Validate the EPUB structure and content before parsing
        epubValidationService.validate(epubData, filename);

        try (InputStream epubStream = new java.io.ByteArrayInputStream(epubData)) {
            // Parse the EPUB
            ParsedEpub parsedEpub = epubParserService.parse(epubStream, filename);

            // Check for duplicates per user
            if (bookRepository.existsByFileHashAndUserId(parsedEpub.fileHash(), userId)) {
                throw new BookDuplicateException(parsedEpub.fileHash());
            }

            // Create book entity
            Book book = Book.builder()
                    .title(parsedEpub.metadata().title())
                    .authors(new ArrayList<>(parsedEpub.metadata().authors()))
                    .language(parsedEpub.metadata().language())
                    .publisher(parsedEpub.metadata().publisher())
                    .description(parsedEpub.metadata().description())
                    .isbn(parsedEpub.metadata().isbn())
                    .fileHash(parsedEpub.fileHash())
                    .totalWords(parsedEpub.totalWords())
                    .opdsEntryId(opdsEntryId)
                    .userId(userId)
                    .build();

            // Save to database
            book = bookRepository.save(book);

            // Store the file
            storageService.storeBook(book.getId(), new java.io.ByteArrayInputStream(epubData));

            // Store cover: prefer external cover, fallback to embedded cover
            if (coverData != null && coverData.length > 0) {
                storageService.storeCover(book.getId(), new java.io.ByteArrayInputStream(coverData));
                log.debug("Stored external cover for book: {}", book.getId());
            } else if (parsedEpub.hasCover()) {
                storageService.storeCover(book.getId(),
                    new java.io.ByteArrayInputStream(parsedEpub.coverData()));
                log.debug("Stored embedded cover for book: {}", book.getId());
            }

            // Set cover URL
            book.setCoverUrl("/api/books/" + book.getId() + "/cover");
            book = bookRepository.save(book);

            log.info("Imported book{}: {} (id: {})",
                    opdsEntryId != null ? " from OPDS" : "",
                    book.getTitle(), book.getId());
            return mapToResponse(book);
        } catch (IOException e) {
            log.error("Error importing book from OPDS", e);
            throw new RuntimeException("Error importing book", e);
        }
    }

    @Transactional
    public void deleteBook(String id, String userId) {
        if (!bookRepository.existsByIdAndUserId(id, userId)) {
            throw new BookNotFoundException(id);
        }

        storageService.deleteBook(id);
        bookRepository.deleteById(id);
    }

    public byte[] getBookCover(String id, String userId) {
        if (!bookRepository.existsByIdAndUserId(id, userId)) {
            throw new BookNotFoundException(id);
        }
        return storageService.loadCover(id);
    }

    private BookResponse mapToResponse(Book book) {
        return BookResponse.builder()
                .id(book.getId())
                .title(book.getTitle())
                .authors(book.getAuthors())
                .language(book.getLanguage())
                .publisher(book.getPublisher())
                .description(book.getDescription())
                .isbn(book.getIsbn())
                .coverUrl(book.getCoverUrl())
                .fileHash(book.getFileHash())
                .totalWords(book.getTotalWords())
                .createdAt(book.getCreatedAt())
                .updatedAt(book.getUpdatedAt())
                .build();
    }
}
