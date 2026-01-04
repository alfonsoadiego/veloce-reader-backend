package com.veloce.reader.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * DTO for reading progress responses in the API.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReadingProgressResponse {
    private String bookId;
    private int position;
    private String chapterId;
    private double percentage;
    private int wpm;
    private int estimatedMinutesRemaining;
    private Instant lastReadAt;
}
