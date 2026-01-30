package com.veloce.reader.service;

import com.veloce.reader.domain.entity.Book;
import com.veloce.reader.domain.entity.ReadingProgress;
import com.veloce.reader.dto.request.UpdateProgressRequest;
import com.veloce.reader.dto.response.ReadingProgressResponse;
import com.veloce.reader.exception.BookNotFoundException;
import com.veloce.reader.exception.ProgressNotFoundException;
import com.veloce.reader.repository.BookRepository;
import com.veloce.reader.repository.ReadingProgressRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Service for reading progress management.
 */
@Service
@RequiredArgsConstructor
public class ReadingProgressService {

    private final ReadingProgressRepository progressRepository;
    private final BookRepository bookRepository;

    public ReadingProgressResponse getProgress(String bookId, String userId) {
        // Verify book exists for this user
        if (!bookRepository.existsByIdAndUserId(bookId, userId)) {
            throw new BookNotFoundException(bookId);
        }

        // Return existing progress or default "zero progress"
        return progressRepository.findByBookIdAndUserId(bookId, userId)
                .map(this::mapToResponse)
                .orElseGet(() -> ReadingProgressResponse.builder()
                        .bookId(bookId)
                        .position(0)
                        .percentage(0.0)
                        .wpm(300) // Default WPM
                        .estimatedMinutesRemaining(0)
                        .build());
    }

    @Transactional
    public ReadingProgressResponse updateProgress(String bookId, UpdateProgressRequest request, String userId) {
        // Verify book exists for this user
        Book book = bookRepository.findByIdAndUserId(bookId, userId)
                .orElseThrow(() -> new BookNotFoundException(bookId));

        // Calculate percentage and estimated time
        int totalTokens = book.getTotalWords(); // Using totalWords as proxy for tokens
        double percentage = totalTokens > 0
                ? (double) request.getPosition() / totalTokens * 100
                : 0.0;
        int remainingTokens = totalTokens - request.getPosition();
        int estimatedMinutes = request.getWpm() > 0
                ? remainingTokens / request.getWpm()
                : 0;

        // Find existing or create new
        ReadingProgress progress = progressRepository.findByBookIdAndUserId(bookId, userId)
                .orElse(ReadingProgress.builder()
                        .bookId(bookId)
                        .userId(userId)
                        .build());

        // Update fields
        progress.setPosition(request.getPosition());
        progress.setChapterId(request.getChapterId());
        progress.setWpm(request.getWpm());
        progress.setPercentage(percentage);
        progress.setEstimatedMinutesRemaining(estimatedMinutes);
        progress.setLastReadAt(Instant.now());

        progress = progressRepository.save(progress);
        return mapToResponse(progress);
    }

    @Transactional
    public void deleteProgress(String bookId, String userId) {
        // Verify book exists for this user
        if (!bookRepository.existsByIdAndUserId(bookId, userId)) {
            throw new BookNotFoundException(bookId);
        }

        // Idempotent delete - just delete if exists, no error if not
        progressRepository.deleteByBookIdAndUserId(bookId, userId);
    }

    private ReadingProgressResponse mapToResponse(ReadingProgress progress) {
        return ReadingProgressResponse.builder()
                .bookId(progress.getBookId())
                .position(progress.getPosition())
                .chapterId(progress.getChapterId())
                .percentage(progress.getPercentage())
                .wpm(progress.getWpm())
                .estimatedMinutesRemaining(progress.getEstimatedMinutesRemaining())
                .lastReadAt(progress.getLastReadAt())
                .build();
    }
}
