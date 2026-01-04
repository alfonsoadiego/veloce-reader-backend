package com.veloce.reader.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * DTO for error responses in the API.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErrorResponse {
    private String message;
    private String code;
    private Instant timestamp;

    /**
     * Creates a new error response with the current timestamp.
     *
     * @param message Error message
     * @param code    Error code
     * @return ErrorResponse instance
     */
    public static ErrorResponse of(String message, String code) {
        return ErrorResponse.builder()
                .message(message)
                .code(code)
                .timestamp(Instant.now())
                .build();
    }
}
