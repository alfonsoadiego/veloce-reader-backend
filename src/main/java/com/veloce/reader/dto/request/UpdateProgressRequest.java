package com.veloce.reader.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO for updating reading progress.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateProgressRequest {

    @NotNull(message = "Position is required")
    @Min(value = 0, message = "Position must be non-negative")
    private Integer position;

    @NotBlank(message = "Chapter ID is required")
    private String chapterId;

    @NotNull(message = "WPM is required")
    @Min(value = 50, message = "WPM must be at least 50")
    private Integer wpm;
}
