package com.veloce.reader.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * DTO for tokenized book content response.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BookContentResponse {
    private String bookHash;
    private List<TokenizedChapterResponse> chapters;
    private int totalTokens;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TokenizedChapterResponse {
        private String chapterId;
        private String title;
        private int order;
        private List<RSVPTokenResponse> tokens;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RSVPTokenResponse {
        private String word;
        private int orpIndex;
        private int delayMs;
        private boolean isParagraphEnd;
        private boolean isSentenceEnd;
        private int position;
        private String chapterId;
    }
}
