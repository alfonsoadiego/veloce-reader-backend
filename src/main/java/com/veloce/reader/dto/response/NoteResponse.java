package com.veloce.reader.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * DTO for note responses in the API.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NoteResponse {
    private String id;
    private String bookId;
    private String chapterId;
    private String content;
    private Instant createdAt;
    private Instant updatedAt;
}
