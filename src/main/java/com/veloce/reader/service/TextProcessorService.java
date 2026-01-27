package com.veloce.reader.service;

import com.veloce.reader.domain.model.Chapter;
import com.veloce.reader.domain.model.ParsedEpub;
import com.veloce.reader.dto.response.BookContentResponse;
import com.veloce.reader.util.ORPCalculator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Service for RSVP tokenization of text content.
 */
@Service
@RequiredArgsConstructor
public class TextProcessorService {

    private final ORPCalculator orpCalculator;

    private static final Pattern WORD_PATTERN = Pattern.compile("\\S+");
    private static final Pattern PARAGRAPH_PATTERN = Pattern.compile("\\n\\s*\\n");

    public BookContentResponse tokenize(ParsedEpub parsedEpub) {
        List<BookContentResponse.TokenizedChapterResponse> chapters = new ArrayList<>();
        int globalPosition = 0;

        for (Chapter chapter : parsedEpub.chapters()) {
            List<BookContentResponse.RSVPTokenResponse> tokens = new ArrayList<>();
            String[] paragraphs = PARAGRAPH_PATTERN.split(chapter.plainText());

            for (int pIdx = 0; pIdx < paragraphs.length; pIdx++) {
                String paragraph = paragraphs[pIdx].trim();
                if (paragraph.isEmpty()) continue;

                String[] words = paragraph.split("\\s+");
                for (int wIdx = 0; wIdx < words.length; wIdx++) {
                    String word = words[wIdx];
                    if (word.isEmpty()) continue;

                    boolean isParagraphEnd = (wIdx == words.length - 1);
                    boolean isSentenceEnd = isSentenceEnding(word);
                    int delay = calculateDelay(word, isSentenceEnd, isParagraphEnd);

                    tokens.add(BookContentResponse.RSVPTokenResponse.builder()
                            .word(word)
                            .orpIndex(orpCalculator.calculateORP(word))
                            .delayMs(delay)
                            .isParagraphEnd(isParagraphEnd)
                            .isSentenceEnd(isSentenceEnd)
                            .position(globalPosition++)
                            .chapterId(chapter.id())
                            .build());
                }
            }

            chapters.add(BookContentResponse.TokenizedChapterResponse.builder()
                    .chapterId(chapter.id())
                    .title(chapter.title())
                    .order(chapter.order())
                    .tokens(tokens)
                    .build());
        }

        return BookContentResponse.builder()
                .bookHash(parsedEpub.fileHash())
                .chapters(chapters)
                .totalTokens(globalPosition)
                .build();
    }

    private boolean isSentenceEnding(String word) {
        return word.endsWith(".") || word.endsWith("!") || word.endsWith("?");
    }

    private int calculateDelay(String word, boolean isSentenceEnd, boolean isParagraphEnd) {
        int delay = 0;
        // Use Unicode categories: \p{L} for letters (including accented), \p{N} for numbers
        int length = word.replaceAll("[^\\p{L}\\p{N}]", "").length();

        // Length-based delay
        if (length > 12) {
            delay += 100;
        } else if (length > 8) {
            delay += 50;
        }

        // Punctuation-based delay
        if (isParagraphEnd) {
            delay += 200;
        } else if (isSentenceEnd) {
            delay += 150;
        } else if (word.endsWith(";") || word.endsWith(":")) {
            delay += 100;
        } else if (word.endsWith(",")) {
            delay += 80;
        }

        return delay;
    }
}
