package com.veloce.reader.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

/**
 * DTO for book responses in the API.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BookResponse {
    private String id;
    private String title;
    private List<String> authors;
    private String language;
    private String publisher;
    private String description;
    private String isbn;
    private String coverUrl;
    private String fileHash;
    private int totalWords;
    private Instant createdAt;
    private Instant updatedAt;
}
